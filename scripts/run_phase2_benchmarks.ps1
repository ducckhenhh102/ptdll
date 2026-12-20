[CmdletBinding()]
param(
    [Parameter(Mandatory = $true)]
    [int]$K,
    [int]$SampleSize = 50000,
    [long]$Seed = 2026,
    [int]$MaxIter = 20,
    [double]$Tol = 1e-4,
    [string]$LabelsJson = 'output/cluster_labels.json'
)

$ErrorActionPreference = 'Stop'

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$ComposeFile = Join-Path $RepoRoot 'docker\docker-compose.yml'
$MrJarHost = Join-Path $RepoRoot 'mr-kmeans\target\mr-kmeans-1.0.0.jar'
$WebJarHost = Join-Path $RepoRoot 'web-demo\target\web-demo-1.0.0.jar'
$MrJarContainer = '/workspace/mr-kmeans/target/mr-kmeans-1.0.0.jar'

function Resolve-HostPort {
    param(
        [string]$ContainerName,
        [int]$ContainerPort,
        [int]$PreferredHostPort,
        [int]$FallbackHostPort
    )
    try {
        $portOut = & docker port $ContainerName "$ContainerPort/tcp" 2>$null
        if ($LASTEXITCODE -eq 0 -and $portOut) {
            if (($portOut | Out-String) -match ':(\d+)\s*$') {
                return [int]$Matches[1]
            }
        }
    } catch {}
    try {
        $existingListen = Get-NetTCPConnection -LocalPort $PreferredHostPort -State Listen -ErrorAction SilentlyContinue
        if ($existingListen) {
            return $FallbackHostPort
        }
        foreach ($addr in @([System.Net.IPAddress]::Any, [System.Net.IPAddress]::IPv6Any)) {
            $listener = [System.Net.Sockets.TcpListener]::new($addr, $PreferredHostPort)
            $listener.Start()
            $listener.Stop()
        }
        return $PreferredHostPort
    } catch {
        return $FallbackHostPort
    }
}

function Invoke-HadoopCli {
    param([string[]]$CliArgs)
    & docker exec -e HADOOP_CLIENT_OPTS="-Xmx2560m" duckmeans-namenode hadoop jar $MrJarContainer @CliArgs
    if ($LASTEXITCODE -ne 0) {
        throw "hadoop jar failed (exit=$LASTEXITCODE): $($CliArgs -join ' ')"
    }
}

function Wait-HadoopReady {
    Write-Host "Waiting for HDFS NameNode and DataNode..."
    $hdfsReady = $false
    for ($i = 0; $i -lt 30; $i++) {
        & docker exec duckmeans-namenode hdfs dfsadmin -safemode wait 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) {
            $report = (& docker exec duckmeans-namenode hdfs dfsadmin -report 2>$null) -join "`n"
            if ($report -match 'Live datanodes\s*\((\d+)\)' -and [int]$Matches[1] -ge 1) {
                $hdfsReady = $true
                break
            }
        }
        Start-Sleep -Seconds 2
    }
    if (-not $hdfsReady) {
        throw "HDFS NameNode/DataNode did not become ready in time."
    }

    Write-Host "Waiting for YARN NodeManager..."
    $yarnReady = $false
    for ($i = 0; $i -lt 30; $i++) {
        $nodes = (& docker exec duckmeans-namenode yarn node -list 2>$null) -join "`n"
        if ($LASTEXITCODE -eq 0 -and $nodes -match 'RUNNING') {
            $yarnReady = $true
            break
        }
        Start-Sleep -Seconds 2
    }
    if (-not $yarnReady) {
        throw "YARN NodeManager did not register in time."
    }
}

if (-not (Test-Path $MrJarHost) -or -not (Test-Path $WebJarHost)) {
    Write-Host "Shaded JAR(s) missing. Building via scripts/build.ps1..."
    & (Join-Path $PSScriptRoot 'build.ps1') -DskipTests package
}

$namenodePort = Resolve-HostPort -ContainerName 'duckmeans-namenode' -ContainerPort 9870 -PreferredHostPort 9870 -FallbackHostPort 9870
$yarnPort = Resolve-HostPort -ContainerName 'duckmeans-resourcemanager' -ContainerPort 8088 -PreferredHostPort 8088 -FallbackHostPort 18088
$webPort = Resolve-HostPort -ContainerName 'duckmeans-web-demo' -ContainerPort 8080 -PreferredHostPort 8080 -FallbackHostPort 18080

$env:NAMENODE_UI_PORT = "$namenodePort"
$env:YARN_UI_PORT = "$yarnPort"
$env:WEB_DEMO_PORT = "$webPort"

Write-Host "Starting Hadoop 3.3.6 cluster..."
& docker compose -f $ComposeFile up -d namenode datanode resourcemanager nodemanager
if ($LASTEXITCODE -ne 0) {
    throw "Failed to start Hadoop cluster."
}
Wait-HadoopReady

$initKppFile = "/duckmeans/runs/phase2_k${K}_init_kpp/centroids.tsv"
$initRandFile = "/duckmeans/runs/phase2_k${K}_init_rand/centroids.tsv"
$basicRun = "/duckmeans/runs/phase2_k${K}_basic"
$combinerRun = "/duckmeans/runs/phase2_k${K}_combiner"
$inmapperRun = "/duckmeans/runs/phase2_k${K}_inmapper"
$randomRun = "/duckmeans/runs/phase2_k${K}_random"

Write-Host "=== Experiment 2: Shuffle Mode Comparison (basic vs combiner vs inmapper at K=$K) ==="
Invoke-HadoopCli @(
    'init',
    '--vectors-dir', '/duckmeans/vectors',
    '--out-centroids', $initKppFile,
    '--k', "$K",
    '--init', 'kmeans++',
    '--sample-cap', '10000',
    '--seed', "$Seed"
)

foreach ($mode in @('basic', 'combiner', 'inmapper')) {
    $runDir = "/duckmeans/runs/phase2_k${K}_${mode}"
    Write-Host "Running KMeans mode=$mode at K=$K..."
    Invoke-HadoopCli @(
        'kmeans',
        '--vectors-dir', '/duckmeans/vectors',
        '--init-centroids', $initKppFile,
        '--run-dir', $runDir,
        '--k', "$K",
        '--vocab-file', '/duckmeans/vocab/vocab.tsv',
        '--mode', $mode,
        '--tol', "$Tol",
        '--max-iter', "$MaxIter"
    )
}

Write-Host "=== Experiment 3: Init Comparison (random vs kmeans++ at K=$K) ==="
Invoke-HadoopCli @(
    'init',
    '--vectors-dir', '/duckmeans/vectors',
    '--out-centroids', $initRandFile,
    '--k', "$K",
    '--init', 'random',
    '--sample-cap', '10000',
    '--seed', "$Seed"
)
Invoke-HadoopCli @(
    'kmeans',
    '--vectors-dir', '/duckmeans/vectors',
    '--init-centroids', $initRandFile,
    '--run-dir', $randomRun,
    '--k', "$K",
    '--vocab-file', '/duckmeans/vocab/vocab.tsv',
    '--mode', 'inmapper',
    '--tol', "$Tol",
    '--max-iter', "$MaxIter"
)
Invoke-HadoopCli @(
    'eval',
    '--vectors-dir', '/duckmeans/vectors',
    '--questions-tsv', '/duckmeans/raw/questions.tsv',
    '--tags-csv', '/duckmeans/raw/tags.csv',
    '--vocab-file', '/duckmeans/vocab/vocab.tsv',
    '--run-dir', $randomRun,
    '--eval-out-dir', "$randomRun/eval",
    '--k', "$K",
    '--sample-size', "$SampleSize",
    '--year-range', '2013-2016',
    '--seed', "$Seed",
    '--init', 'random',
    '--mode', 'inmapper',
    '--tol', "$Tol"
)

Write-Host "=== Experiment 4: Canonical Evaluation & Web Data Export ==="
$labelsHostPath = Join-Path $RepoRoot $LabelsJson
if (-not (Test-Path $labelsHostPath)) {
    $templatePath = Join-Path $RepoRoot 'output\phase1_ksweep\cluster_labels_template.json'
    if (Test-Path $templatePath) {
        New-Item -ItemType Directory -Force -Path (Split-Path $labelsHostPath -Parent) | Out-Null
        Copy-Item $templatePath $labelsHostPath
        Write-Host "Created default $LabelsJson from phase1 template."
    }
}

$evalArgs = @(
    'eval',
    '--vectors-dir', '/duckmeans/vectors',
    '--questions-tsv', '/duckmeans/raw/questions.tsv',
    '--tags-csv', '/duckmeans/raw/tags.csv',
    '--vocab-file', '/duckmeans/vocab/vocab.tsv',
    '--run-dir', $inmapperRun,
    '--web-data-dir', 'file:///output/web-data',
    '--eval-out-dir', "$inmapperRun/eval",
    '--k', "$K",
    '--sample-size', "$SampleSize",
    '--year-range', '2013-2016',
    '--seed', "$Seed",
    '--init', 'kmeans++',
    '--mode', 'inmapper',
    '--tol', "$Tol",
    '--copy-web-artifacts'
)

if (Test-Path $labelsHostPath) {
    $relLabels = ($LabelsJson -replace '\\', '/').TrimStart('/')
    $evalArgs += @('--labels-json', "file:///workspace/$relLabels")
}

Invoke-HadoopCli $evalArgs

Invoke-HadoopCli @(
    'phase2-export',
    '--k', "$K",
    '--basic-run', $basicRun,
    '--combiner-run', $combinerRun,
    '--inmapper-run', $inmapperRun,
    '--random-run', $randomRun,
    '--kpp-run', $inmapperRun,
    '--vocab-file', '/duckmeans/vocab/vocab.tsv',
    '--tol', "$Tol",
    '--web-data-dir', 'file:///output/web-data',
    '--ksweep-json', 'file:///output/phase1_ksweep/ksweep_candidates.json'
)

Write-Host "=== Generating High-DPI PNG Charts ==="
Invoke-HadoopCli @(
    'charts',
    '--web-data-dir', '/output/web-data',
    '--charts-dir', '/output/charts'
)

Write-Host "=== Starting Javalin Web Demo ==="
& docker compose -f $ComposeFile up -d --force-recreate web-demo
if ($LASTEXITCODE -ne 0) {
    throw "Failed to start web-demo container."
}

Write-Host ""
Write-Host "Phase 2 Benchmarks and Web Demo completed!"
Write-Host "Active UI URLs:"
Write-Host "  NameNode UI : http://localhost:$namenodePort"
Write-Host "  YARN UI     : http://localhost:$yarnPort"
Write-Host "  Web Demo    : http://localhost:$webPort"
Write-Host "Charts saved to: output/charts/"
