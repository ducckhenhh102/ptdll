[CmdletBinding()]
param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$MavenArgs
)

$ErrorActionPreference = 'Stop'

$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot '..')
$ComposeFile = Join-Path $RepoRoot 'docker\docker-compose.yml'

if (-not $MavenArgs -or $MavenArgs.Count -eq 0) {
    $MavenArgs = @('test', 'package')
}

Write-Host "Building MR-KMeans multi-module Maven project via Docker (maven:3.9-eclipse-temurin-8)..."
& docker compose -f $ComposeFile --profile build run --rm builder mvn @MavenArgs
if ($LASTEXITCODE -ne 0) {
    throw "Docker Maven build failed with exit code $LASTEXITCODE"
}

Write-Host "Build completed successfully."
