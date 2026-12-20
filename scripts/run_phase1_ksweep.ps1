[CmdletBinding()]
param(
    [int]$SampleSize = 50000,
    [int]$VocabLimit = 15000,
    [int]$MinDf = 5,
    [int[]]$KValues = @(8, 10, 12, 15),
    [long]$Seed = 2026,
    [int]$MaxIter = 20,
    [double]$Tol = 1e-4,
    [switch]$SkipPrepare,
    [switch]$SkipTfIdf
)

$ErrorActionPreference = 'Stop'

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$ComposeFile = Join-Path $RepoRoot 'docker\docker-compose.yml'
$MrJarHost = Join-Path $RepoRoot 'mr-kmeans\target\mr-kmeans-1.0.0.jar'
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

if (-not (Test-Path $MrJarHost)) {
    Write-Host "mr-kmeans shaded JAR not found. Building via scripts/build.ps1..."
    & (Join-Path $PSScriptRoot 'build.ps1') -DskipTests package
}

$namenodePort = Resolve-HostPort -ContainerName 'duckmeans-namenode' -ContainerPort 9870 -PreferredHostPort 9870 -FallbackHostPort 9870
$yarnPort = Resolve-HostPort -ContainerName 'duckmeans-resourcemanager' -ContainerPort 8088 -PreferredHostPort 8088 -FallbackHostPort 18088
$webPort = Resolve-HostPort -ContainerName 'duckmeans-web-demo' -ContainerPort 8080 -PreferredHostPort 8080 -FallbackHostPort 18080

$env:NAMENODE_UI_PORT = "$namenodePort"
$env:YARN_UI_PORT = "$yarnPort"
$env:WEB_DEMO_PORT = "$webPort"

Write-Host "Starting Hadoop 3.3.6 cluster (namenode, datanode, resourcemanager, nodemanager)..."
& docker compose -f $ComposeFile up -d namenode datanode resourcemanager nodemanager
if ($LASTEXITCODE -ne 0) {
    throw "Failed to start Hadoop cluster containers."
}

Wait-HadoopReady

Write-Host "Active UI URLs:"
Write-Host "  NameNode UI : http://localhost:$namenodePort"
Write-Host "  YARN UI     : http://localhost:$yarnPort"
Write-Host "  Web Demo    : http://localhost:$webPort (starts in Phase 2)"

if (-not $SkipPrepare) {
    Write-Host "=== Stage 1: PrepareDataTool (SampleSize=$SampleSize, Seed=$Seed) ==="
    Invoke-HadoopCli @(
        'prepare',
        '--questions', '/workspace/data/raw/Questions.csv',
        '--tags', '/workspace/data/raw/Tags.csv',
        '--out-dir', '/workspace/data/staged/phase1',
        '--sample-size', "$SampleSize",
        '--seed', "$Seed",
        '--min-year', '2013',
        '--max-year', '2016',
        '--min-score', '1'
    )

    Write-Host "Uploading staged files to HDFS /duckmeans/raw/..."
    & docker exec duckmeans-namenode hdfs dfs -mkdir -p /duckmeans/raw
    if ($LASTEXITCODE -ne 0) { throw "hdfs dfs -mkdir failed" }
    & docker exec duckmeans-namenode hdfs dfs -put -f /workspace/data/staged/phase1/questions.tsv /duckmeans/raw/questions.tsv
    if ($LASTEXITCODE -ne 0) { throw "hdfs dfs -put questions.tsv failed" }
    & docker exec duckmeans-namenode hdfs dfs -put -f /workspace/data/staged/phase1/tags.csv /duckmeans/raw/tags.csv
    if ($LASTEXITCODE -ne 0) { throw "hdfs dfs -put tags.csv failed" }
}

$stagedTsvHost = Join-Path $RepoRoot 'data\staged\phase1\questions.tsv'
$effectiveSampleSize = $SampleSize
if (Test-Path $stagedTsvHost) {
    $lineCount = 0
    $sr = [System.IO.StreamReader]::new($stagedTsvHost)
    try {
        while ($null -ne $sr.ReadLine()) { $lineCount++ }
    } finally {
        $sr.Close()
    }
    if ($lineCount -gt 0) {
        $effectiveSampleSize = $lineCount
        Write-Host "Detected actual staged question count: $effectiveSampleSize"
    }
}

if (-not $SkipTfIdf) {
    Write-Host "=== Stage 2: CleanAndDfJob + TfIdfVectorizeJob (VocabLimit=$VocabLimit, MinDf=$MinDf) ==="
    Invoke-HadoopCli @(
        'tfidf',
        '--input-tsv', '/duckmeans/raw/questions.tsv',
        '--cleaned-dir', '/duckmeans/cleaned/docs',
        '--df-dir', '/duckmeans/cleaned/df_tmp',
        '--vocab-out', '/duckmeans/vocab/vocab.tsv',
        '--vectors-out', '/duckmeans/vectors',
        '--vocab-limit', "$VocabLimit",
        '--min-df', "$MinDf"
    )
}

$runDirs = @()
foreach ($k in $KValues) {
    $runDir = "/duckmeans/runs/phase1_k$k"
    $runDirs += $runDir
    Write-Host "=== Phase 1 K-Sweep: K = $k ==="
    Invoke-HadoopCli @(
        'init',
        '--vectors-dir', '/duckmeans/vectors',
        '--out-centroids', "$runDir/centroids/iter_0/centroids.tsv",
        '--k', "$k",
        '--init', 'kmeans++',
        '--sample-cap', '10000',
        '--seed', "$Seed"
    )
    Invoke-HadoopCli @(
        'kmeans',
        '--vectors-dir', '/duckmeans/vectors',
        '--init-centroids', "$runDir/centroids/iter_0/centroids.tsv",
        '--run-dir', $runDir,
        '--k', "$k",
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
        '--run-dir', $runDir,
        '--eval-out-dir', "$runDir/eval",
        '--k', "$k",
        '--sample-size', "$effectiveSampleSize",
        '--year-range', '2013-2016',
        '--seed', "$Seed",
        '--init', 'kmeans++',
        '--mode', 'inmapper',
        '--tol', "$Tol"
    )
}

Write-Host "=== Exporting Phase 1 K-Sweep Summary ==="
Invoke-HadoopCli @(
    'phase1-export',
    '--runs', ($runDirs -join ','),
    '--phase1-out-dir', 'file:///output/phase1_ksweep',
    '--web-data-dir', 'file:///output/web-data'
)

Write-Host ""
Write-Host "Phase 1 K-Sweep completed!"
Write-Host "  Summary markdown : output/phase1_ksweep/ksweep_summary.md"
Write-Host "  Candidates JSON  : output/phase1_ksweep/ksweep_candidates.json"
Write-Host "  Labels template  : output/phase1_ksweep/cluster_labels_template.json"
Write-Host "Next: Review ksweep_summary.md, save approved labels to output/cluster_labels.json, then run:"
Write-Host "  .\scripts\run_phase2_benchmarks.ps1 -K <K*>"
