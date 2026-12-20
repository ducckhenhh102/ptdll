[CmdletBinding()]
param(
    [int]$SampleSize = 5000,
    [int]$K = 10,
    [int]$VocabLimit = 8000,
    [int]$MinDf = 2,
    [long]$Seed = 2026,
    [int]$MaxIter = 8,
    [double]$Tol = 1e-4,
    [switch]$UpdateWebDemo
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
    & docker exec duckmeans-namenode hadoop jar $MrJarContainer @CliArgs
    if ($LASTEXITCODE -ne 0) {
        throw "hadoop jar failed (exit=$LASTEXITCODE): $($CliArgs -join ' ')"
    }
}

function Wait-HadoopReady {
    for ($i = 0; $i -lt 30; $i++) {
        & docker exec duckmeans-namenode hdfs dfsadmin -safemode wait 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) {
            $report = (& docker exec duckmeans-namenode hdfs dfsadmin -report 2>$null) -join "`n"
            if ($report -match 'Live datanodes\s*\((\d+)\)' -and [int]$Matches[1] -ge 1) {
                break
            }
        }
        Start-Sleep -Seconds 2
    }
    for ($i = 0; $i -lt 30; $i++) {
        $nodes = (& docker exec duckmeans-namenode yarn node -list 2>$null) -join "`n"
        if ($LASTEXITCODE -eq 0 -and $nodes -match 'RUNNING') {
            return
        }
        Start-Sleep -Seconds 2
    }
    throw "Hadoop cluster did not become ready in time."
}

if (-not (Test-Path $MrJarHost)) {
    Write-Host "mr-kmeans JAR chua co; dang bien dich nhanh bang Docker Maven..."
    & docker compose -f $ComposeFile --profile build run --rm builder mvn -B -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "Docker Maven build failed with exit code $LASTEXITCODE"
    }
}

$namenodePort = Resolve-HostPort -ContainerName 'duckmeans-namenode' -ContainerPort 9870 -PreferredHostPort 9870 -FallbackHostPort 9870
$yarnPort = Resolve-HostPort -ContainerName 'duckmeans-resourcemanager' -ContainerPort 8088 -PreferredHostPort 8088 -FallbackHostPort 18088
$webPort = Resolve-HostPort -ContainerName 'duckmeans-web-demo' -ContainerPort 8080 -PreferredHostPort 8080 -FallbackHostPort 18080

$env:NAMENODE_UI_PORT = "$namenodePort"
$env:YARN_UI_PORT = "$yarnPort"
$env:WEB_DEMO_PORT = "$webPort"

& docker compose -f $ComposeFile up -d namenode datanode resourcemanager nodemanager
if ($LASTEXITCODE -ne 0) {
    throw "Failed to start Hadoop cluster."
}
Wait-HadoopReady

Write-Host "Active UI URLs (watch live MapReduce jobs on YARN):"
Write-Host "  NameNode UI : http://localhost:$namenodePort"
Write-Host "  YARN UI     : http://localhost:$yarnPort"
Write-Host "  Web Demo    : http://localhost:$webPort"

$sw = [System.Diagnostics.Stopwatch]::StartNew()

$rawQuestions = Join-Path $RepoRoot 'data\raw\Questions.csv'
$rawTags = Join-Path $RepoRoot 'data\raw\Tags.csv'
$stagedQuestions = Join-Path $RepoRoot 'data\staged\live_demo\questions.tsv'
$stagedTags = Join-Path $RepoRoot 'data\staged\live_demo\tags.csv'

if ((Test-Path $rawQuestions) -and (Test-Path $rawTags)) {
    Write-Host "=== Live Demo Step 1/5: Sampling $SampleSize real StackSample questions ==="
    Invoke-HadoopCli @(
        'prepare',
        '--questions', '/workspace/data/raw/Questions.csv',
        '--tags', '/workspace/data/raw/Tags.csv',
        '--out-dir', '/workspace/data/staged/live_demo',
        '--sample-size', "$SampleSize",
        '--seed', "$Seed",
        '--min-year', '2013',
        '--max-year', '2016',
        '--min-score', '1'
    )
} elseif ((Test-Path $stagedQuestions) -and (Test-Path $stagedTags)) {
    Write-Host "=== Live Demo Step 1/5: Using pre-staged 5,000 real StackSample subset (data/staged/live_demo/) ==="
} else {
    throw "Khong tim thay data\raw\Questions.csv hoac data\staged\live_demo\questions.tsv."
}

& docker exec duckmeans-namenode hdfs dfs -mkdir -p /duckmeans/live/raw
if ($LASTEXITCODE -ne 0) { throw "hdfs dfs -mkdir failed" }
& docker exec duckmeans-namenode hdfs dfs -put -f /workspace/data/staged/live_demo/questions.tsv /duckmeans/live/raw/questions.tsv
if ($LASTEXITCODE -ne 0) { throw "hdfs dfs -put questions.tsv failed" }
& docker exec duckmeans-namenode hdfs dfs -put -f /workspace/data/staged/live_demo/tags.csv /duckmeans/live/raw/tags.csv
if ($LASTEXITCODE -ne 0) { throw "hdfs dfs -put tags.csv failed" }

Write-Host "=== Live Demo Step 2/5: MapReduce TF-IDF Vectorization ==="
Invoke-HadoopCli @(
    'tfidf',
    '--input-tsv', '/duckmeans/live/raw/questions.tsv',
    '--cleaned-dir', '/duckmeans/live/cleaned/docs',
    '--df-dir', '/duckmeans/live/cleaned/df_tmp',
    '--vocab-out', '/duckmeans/live/vocab/vocab.tsv',
    '--vectors-out', '/duckmeans/live/vectors',
    '--vocab-limit', "$VocabLimit",
    '--min-df', "$MinDf"
)

$liveRun = '/duckmeans/live/run'
Write-Host "=== Live Demo Step 3/5: Spherical K-Means++ Initialization (K=$K) ==="
Invoke-HadoopCli @(
    'init',
    '--vectors-dir', '/duckmeans/live/vectors',
    '--out-centroids', "$liveRun/centroids/iter_0/centroids.tsv",
    '--k', "$K",
    '--init', 'kmeans++',
    '--sample-cap', "$SampleSize",
    '--seed', "$Seed"
)

Write-Host "=== Live Demo Step 4/5: Iterative MapReduce K-Means (inmapper) on YARN ==="
Invoke-HadoopCli @(
    'kmeans',
    '--vectors-dir', '/duckmeans/live/vectors',
    '--init-centroids', "$liveRun/centroids/iter_0/centroids.tsv",
    '--run-dir', $liveRun,
    '--k', "$K",
    '--vocab-file', '/duckmeans/live/vocab/vocab.tsv',
    '--mode', 'inmapper',
    '--tol', "$Tol",
    '--max-iter', "$MaxIter"
)

Write-Host "=== Live Demo Step 5/5: Post-hoc Evaluation (Zero Tag Leakage) ==="
$outTarget = if ($UpdateWebDemo) { 'file:///output/web-data' } else { 'file:///output/live-demo-data' }
Invoke-HadoopCli @(
    'eval',
    '--vectors-dir', '/duckmeans/live/vectors',
    '--questions-tsv', '/duckmeans/live/raw/questions.tsv',
    '--tags-csv', '/duckmeans/live/raw/tags.csv',
    '--vocab-file', '/duckmeans/live/vocab/vocab.tsv',
    '--run-dir', $liveRun,
    '--web-data-dir', $outTarget,
    '--k', "$K",
    '--sample-size', "$SampleSize",
    '--year-range', '2013-2016',
    '--seed', "$Seed",
    '--init', 'kmeans++',
    '--mode', 'inmapper',
    '--tol', "$Tol",
    '--copy-web-artifacts'
)

$sw.Stop()
Write-Host ""
Write-Host ("Live Demo finished in {0:N1}s. Output written to {1}" -f $sw.Elapsed.TotalSeconds, $outTarget)
