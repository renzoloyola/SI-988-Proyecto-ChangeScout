[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $projectRoot
try {
    & .\gradlew.bat -PbackendOnly=true :backend:test :backend:installDist --no-daemon
    if ($LASTEXITCODE -ne 0) { throw 'Fallo la compilacion o las pruebas del backend.' }

    $releaseName = 'changescout-vm-' + (Get-Date -Format 'yyyyMMdd-HHmmss') + '-' + ([guid]::NewGuid().ToString('N').Substring(0, 6))
    $outputRoot = Join-Path $projectRoot 'build\azure-vm'
    $releasePath = Join-Path $outputRoot $releaseName
    New-Item -ItemType Directory -Path $releasePath | Out-Null
    Copy-Item -LiteralPath (Join-Path $projectRoot 'backend\build\install\backend') -Destination (Join-Path $releasePath 'backend') -Recurse
    foreach ($name in @('Dockerfile', '.dockerignore', 'compose.yaml', 'compose.https.yaml', 'Caddyfile', 'deployment.env.example', 'README.md')) {
        Copy-Item -LiteralPath (Join-Path $projectRoot "deploy\azure-vm\$name") -Destination $releasePath
    }
    Copy-Item -LiteralPath (Join-Path $projectRoot 'deploy\backend.env.example') -Destination $releasePath

    # El lanzador de Linux debe usar saltos LF aunque se genere en Windows.
    $launcher = Join-Path $releasePath 'backend\bin\backend'
    $utf8 = New-Object System.Text.UTF8Encoding($false)
    [IO.File]::WriteAllText($launcher, [IO.File]::ReadAllText($launcher).Replace("`r`n", "`n"), $utf8)
    $archive = Join-Path $outputRoot ($releaseName + '.tar.gz')
    & tar.exe -czf $archive -C $outputRoot $releaseName
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo generar el paquete de despliegue.' }
    $hash = (Get-FileHash -LiteralPath $archive -Algorithm SHA256).Hash.ToLowerInvariant()
    [IO.File]::WriteAllText(($archive + '.sha256'), "$hash  $releaseName.tar.gz`n", $utf8)
    Write-Output "Paquete: $archive"
    Write-Output "SHA256: $hash"
    Write-Output 'Incluye ejemplos de configuracion, nunca backend.env ni claves locales.'
} finally {
    Pop-Location
}
