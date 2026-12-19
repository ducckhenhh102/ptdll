[CmdletBinding()]
param(
    [string]$WebDataDir = 'output/web-data',
    [string]$ChartsDir = 'output/charts',
    [string]$ScreenshotsDir = 'output/screenshots',
    [string]$OutDocx = 'docs/report/Bao_cao_BigData_MapReduce_KMeans_Java.docx'
)

$ErrorActionPreference = 'Stop'

$RepoRoot = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$ComposeFile = Join-Path $RepoRoot 'docker\docker-compose.yml'

function To-ContainerPath {
    param([string]$PathValue)
    $normalized = ($PathValue -replace '\\', '/').Trim()
    if ($normalized.StartsWith('/workspace/') -or $normalized.StartsWith('/output/')) {
        return $normalized
    }
    return '/workspace/' + $normalized.TrimStart('/')
}

$cWebData = To-ContainerPath $WebDataDir
$cCharts = To-ContainerPath $ChartsDir
$cScreens = To-ContainerPath $ScreenshotsDir
$cOutDocx = To-ContainerPath $OutDocx

Write-Host "Exporting 5 high-DPI PNG charts via Docker builder..."
& docker compose -f $ComposeFile --profile build run --rm builder mvn -pl mr-kmeans -q -DskipTests compile exec:java `
    "-Dexec.classpathScope=compile" `
    "-Dexec.mainClass=com.duckmeans.cli.PipelineMain" `
    "-Dexec.args=charts --web-data-dir $cWebData --charts-dir $cCharts"
if ($LASTEXITCODE -ne 0) {
    throw "Chart export failed with exit code $LASTEXITCODE"
}

Write-Host "Generating 5-chapter Word report (.docx) via Docker builder..."
& docker compose -f $ComposeFile --profile build run --rm builder mvn -pl mr-kmeans -q -DskipTests compile exec:java `
    "-Dexec.classpathScope=compile" `
    "-Dexec.mainClass=com.duckmeans.cli.PipelineMain" `
    "-Dexec.args=report --web-data-dir $cWebData --charts-dir $cCharts --screenshots-dir $cScreens --out $cOutDocx"
if ($LASTEXITCODE -ne 0) {
    throw "Report generation failed with exit code $LASTEXITCODE"
}

Write-Host "Report generated successfully at: $OutDocx"
