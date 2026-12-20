[CmdletBinding()]
param(
    [string]$WebDataDir = 'output/web-data',
    [string]$ChartsDir = 'output/charts',
    [string]$ScreenshotsDir = 'output/screenshots',
    [string]$OutPptx = 'docs/report/Slide_BigData_MapReduce_KMeans_Java.pptx'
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
$cOutPptx = To-ContainerPath $OutPptx

$MrKmeansJarHost = Join-Path $RepoRoot 'mr-kmeans\target\mr-kmeans-1.0.0.jar'
$MrKmeansJarContainer = '/workspace/mr-kmeans/target/mr-kmeans-1.0.0.jar'

if (-not (Test-Path $MrKmeansJarHost)) {
    Write-Host "mr-kmeans JAR not found; packaging mr-kmeans via Docker builder..."
    & docker compose -f $ComposeFile --profile build run --rm builder mvn -pl mr-kmeans -q -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "mr-kmeans package failed with exit code $LASTEXITCODE"
    }
}

Write-Host "Generating 13-slide PowerPoint defense deck (.pptx) via Docker builder..."
& docker compose -f $ComposeFile --profile build run --rm builder `
    java -cp $MrKmeansJarContainer com.duckmeans.cli.PipelineMain `
    slides --web-data-dir "$cWebData" --charts-dir "$cCharts" --screenshots-dir "$cScreens" --out "$cOutPptx"
if ($LASTEXITCODE -ne 0) {
    throw "Slide generation failed with exit code $LASTEXITCODE"
}

Write-Host "Slides generated successfully at: $OutPptx"
