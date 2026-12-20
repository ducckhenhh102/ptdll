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

$MrKmeansJarHost = Join-Path $RepoRoot 'mr-kmeans\target\mr-kmeans-1.0.0.jar'
$MrKmeansJarContainer = '/workspace/mr-kmeans/target/mr-kmeans-1.0.0.jar'

if (-not (Test-Path $MrKmeansJarHost)) {
    Write-Host "mr-kmeans JAR not found; packaging mr-kmeans via Docker builder..."
    & docker compose -f $ComposeFile --profile build run --rm builder mvn -pl mr-kmeans -q -DskipTests package
    if ($LASTEXITCODE -ne 0) {
        throw "mr-kmeans package failed with exit code $LASTEXITCODE"
    }
}

Write-Host "Exporting 9 high-DPI PNG charts & diagrams via Docker builder..."
& docker compose -f $ComposeFile --profile build run --rm builder `
    java -cp $MrKmeansJarContainer com.duckmeans.cli.PipelineMain `
    charts --web-data-dir "$cWebData" --charts-dir "$cCharts"
if ($LASTEXITCODE -ne 0) {
    throw "Chart export failed with exit code $LASTEXITCODE"
}

Write-Host "Generating 5-chapter Word report (.docx) via Docker builder..."
& docker compose -f $ComposeFile --profile build run --rm builder `
    java -cp $MrKmeansJarContainer com.duckmeans.cli.PipelineMain `
    report --web-data-dir "$cWebData" --charts-dir "$cCharts" --screenshots-dir "$cScreens" --out "$cOutDocx"
if ($LASTEXITCODE -ne 0) {
    throw "Report generation failed with exit code $LASTEXITCODE"
}

$OutDocxFull = if ([System.IO.Path]::IsPathRooted($OutDocx)) { $OutDocx } else { Join-Path $RepoRoot $OutDocx }
$OutDocxFull = [System.IO.Path]::GetFullPath($OutDocxFull)

Write-Host "Attempting to update Word TOC & page numbers via Microsoft Word COM..."
$word = $null
$doc = $null
try {
    $word = New-Object -ComObject Word.Application
    $word.Visible = $false
    $word.DisplayAlerts = 0
    $doc = $word.Documents.Open($OutDocxFull, $false, $false)
    $doc.Repaginate()
    for ($i = 1; $i -le $doc.TablesOfContents.Count; $i++) {
        $doc.TablesOfContents.Item($i).Update()
    }
    $doc.Fields.Update() | Out-Null
    $doc.Repaginate()
    for ($i = 1; $i -le $doc.TablesOfContents.Count; $i++) {
        $doc.TablesOfContents.Item($i).UpdatePageNumbers()
    }
    $doc.Save()
    Write-Host "Updated $($doc.TablesOfContents.Count) Word TOC(s) with exact live page numbers."
} catch {
    Write-Warning "Word COM TOC auto-update skipped ($($_.Exception.Message)). Word will prompt to update fields on open."
} finally {
    if ($null -ne $doc) {
        try { $doc.Close($false) } catch {}
    }
    if ($null -ne $word) {
        try { $word.Quit() } catch {}
        [System.Runtime.Interopservices.Marshal]::ReleaseComObject($word) | Out-Null
    }
}

Write-Host "Report generated successfully at: $OutDocx"
