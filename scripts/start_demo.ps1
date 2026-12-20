[CmdletBinding()]
param(
    [switch]$WithHadoop,
    [switch]$Rebuild,
    [switch]$NoBrowser
)

$ErrorActionPreference = 'Stop'

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$ComposeFile = Join-Path $RepoRoot 'docker\docker-compose.yml'
$WebJar = Join-Path $RepoRoot 'web-demo\target\web-demo-1.0.0.jar'
$MrJar = Join-Path $RepoRoot 'mr-kmeans\target\mr-kmeans-1.0.0.jar'
$SummaryJson = Join-Path $RepoRoot 'output\web-data\summary.json'

Write-Host "=== MR-KMeans Quick Demo Launcher ==="

# 1. Verify Docker daemon is running
& docker info *> $null
if ($LASTEXITCODE -ne 0) {
    throw "Docker Desktop chua chay. Hay mo Docker Desktop cho den khi bao 'Engine running', sau do chay lai lenh nay."
}

# 2. Verify pre-computed web-data exists
if (-not (Test-Path $SummaryJson)) {
    throw "Khong tim thay $SummaryJson. Hay kiem tra thu muc output\web-data\."
}

# 3. Build JAR(s) inside Docker Maven builder if missing or -Rebuild specified
$needWebBuild = $Rebuild -or (-not (Test-Path $WebJar))
$needMrBuild = $WithHadoop -and ($Rebuild -or (-not (Test-Path $MrJar)))

if ($needMrBuild) {
    Write-Host "[1/3] Dang bien dich ca mr-kmeans va web-demo bang Docker Maven..."
    & docker compose -f $ComposeFile --profile build run --rm builder mvn -B -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "Bien dich Maven that bai (exit code $LASTEXITCODE)."
    }
} elseif ($needWebBuild) {
    Write-Host "[1/3] Dang bien dich nhanh web-demo bang Docker Maven..."
    & docker compose -f $ComposeFile --profile build run --rm builder mvn -B -pl web-demo -am -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "Bien dich web-demo that bai (exit code $LASTEXITCODE)."
    }
} else {
    Write-Host "[1/3] Da co san JAR — bo qua buoc bien dich (dung -Rebuild de bien dich lai)."
}

# 4. Start Docker containers
$upArgs = @('compose', '-f', $ComposeFile, 'up', '-d')
if ($needWebBuild -or $needMrBuild) {
    $upArgs += '--force-recreate'
}
if ($WithHadoop) {
    Write-Host "[2/3] Dang khoi dong du 5 container (Hadoop HDFS + YARN + Web Demo)..."
} else {
    Write-Host "[2/3] Dang khoi dong container Web Demo (http://localhost:18080)..."
    $upArgs += 'web-demo'
}
& docker @upArgs
if ($LASTEXITCODE -ne 0) {
    throw "Khong the khoi dong Docker Compose (exit code $LASTEXITCODE)."
}

# 5. Wait for Web Demo HTTP readiness
Write-Host "[3/3] Dang cho Web Demo san sang tai http://localhost:18080 ..."
$ready = $false
for ($i = 1; $i -le 30; $i++) {
    try {
        $resp = Invoke-WebRequest -Uri 'http://localhost:18080/api/health' -UseBasicParsing -TimeoutSec 2
        if ($resp.StatusCode -eq 200) {
            $ready = $true
            break
        }
    } catch {
        Start-Sleep -Seconds 1
    }
}

if (-not $ready) {
    Write-Warning "Web Demo chua phan hoi sau 30 giay. Kiem tra log bang: docker logs duckmeans-web-demo"
    exit 1
}

Write-Host ""
Write-Host "SAN SANG DEMO!"
Write-Host "  - Web Demo MR-KMeans : http://localhost:18080"
if ($WithHadoop) {
    Write-Host "  - HDFS NameNode UI   : http://localhost:9870"
    Write-Host "  - YARN RM UI         : http://localhost:18088"
}
Write-Host ""
Write-Host "De tat container sau khi demo: docker compose -f docker\docker-compose.yml down"

if (-not $NoBrowser) {
    Start-Process 'http://localhost:18080'
}
