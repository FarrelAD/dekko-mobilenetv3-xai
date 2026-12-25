param(
    [string]$RootDir = (Resolve-Path (Join-Path $PSScriptRoot "..")).Path
)

$ErrorActionPreference = "Stop"
$mappingFile = Join-Path $RootDir "app\build\outputs\mapping\release\mapping.txt"

if (-not (Test-Path $mappingFile)) {
    Write-Error "Missing R8 mapping file: $mappingFile"
    exit 1
}

$expectedEntries = @(
    "ai.onnxruntime.OrtException -> ai.onnxruntime.OrtException:",
    "ai.onnxruntime.OrtSession -> ai.onnxruntime.OrtSession:",
    "ai.onnxruntime.OrtEnvironment -> ai.onnxruntime.OrtEnvironment:"
)

$content = Get-Content -Path $mappingFile -Raw
foreach ($expected in $expectedEntries) {
    if (-not $content.Contains($expected)) {
        Write-Error "R8 mapping check failed: missing un-obfuscated '$expected' in $mappingFile"
        exit 1
    }
    Write-Output "OK [release]: $expected"
}
