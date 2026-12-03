$ErrorActionPreference = "Stop"
$raiz = Join-Path $PSScriptRoot "../app/src/main"
$hallazgos = Get-ChildItem $raiz -Recurse -Filter *.kt | Where-Object { $_.Name -ne "Privacidad.kt" } | Select-String -Pattern 'Log\s*\.|android\.util\.Log|println\s*\(|print\s*\(|printStackTrace|System\.(out|err)|Timber|Logger|loggingInterceptor'
if ($hallazgos) { $hallazgos; throw "Hay salidas que deben revisarse" }
Write-Output "PASS: ninguna salida directa fuera de RegistroSeguro."
Get-Content (Join-Path $raiz "java/com/app/changescout/privacy/Privacidad.kt") | Select-String 'Log.i|Enmascarador.limpiar|leer\(\).*analitica'

Get-Content (Join-Path $raiz "java/com/app/changescout/privacy/GestorConsentimiento.kt") | Select-String "leer\(\).*analitica"
