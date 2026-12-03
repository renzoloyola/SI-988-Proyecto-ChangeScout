param([switch]$Todas)
$ErrorActionPreference = "Stop"
$proyecto = Split-Path $PSScriptRoot -Parent
Push-Location $proyecto
try {
    $evidencias = Join-Path $proyecto "docs/examen-u2/evidencias"
    New-Item -ItemType Directory -Force $evidencias | Out-Null
    $argumentos = @(':app:testDebugUnitTest', '--console=plain')
    $clases = @('com.app.changescout.privacy.ConsentimientoTest',
                'com.app.changescout.privacy.DatosMinimosTest')
    if (-not $Todas) {
        foreach ($clase in $clases) { $argumentos += @('--tests', $clase) }
    }
    $nombre = if ($Todas) { '08-suite-completa' } else { '07-pruebas-examen' }
    $reporte = Join-Path $evidencias "$nombre.txt"
    $comando = './gradlew.bat ' + ($argumentos -join ' ')
    Write-Host $comando
    Set-Content -LiteralPath $reporte -Value $comando -Encoding utf8
    & ./gradlew.bat @argumentos 2>&1 | Tee-Object -FilePath (Join-Path $evidencias "$nombre-gradle.txt")
    if ($LASTEXITCODE -ne 0) { throw "Gradle devolvió $LASTEXITCODE" }
    Write-Host "`nComando ejecutado: $comando"
    $total = 0
    $fallos = 0
    foreach ($clase in $clases) {
        $ruta = "app/build/test-results/testDebugUnitTest/TEST-$clase.xml"
        if (-not (Test-Path $ruta)) { throw "Falta el resultado de $clase" }
        [xml]$resultado = Get-Content -LiteralPath $ruta -Raw
        Copy-Item -LiteralPath $ruta -Destination (Join-Path $evidencias "TEST-$($clase.Split('.')[-1]).xml") -Force
        foreach ($caso in $resultado.testsuite.testcase) {
            $total++
            $ok = -not ($caso.failure -or $caso.error -or $caso.skipped)
            $estado = if ($ok) { 'PASS' } else { 'FAIL' }
            if (-not $ok) { $fallos++ }
            $linea = "$estado $($clase.Split('.')[-1]).$($caso.name)"
            Write-Host $linea -ForegroundColor $(if ($ok) { 'Green' } else { 'Red' })
            Add-Content -LiteralPath $reporte -Value $linea -Encoding utf8
        }
    }
    if ($total -ne 5 -or $fallos -ne 0) { throw "Se esperaban exactamente 5 pruebas PASS" }
    $resumen = 'PASS: 5/5 pruebas de los ítems 4 y 5. Sin emulador ni red.'
    Write-Host $resumen -ForegroundColor Green
    Add-Content -LiteralPath $reporte -Value $resumen -Encoding utf8
} finally {
    Pop-Location
}
