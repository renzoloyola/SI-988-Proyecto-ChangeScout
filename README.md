# ChangeScout · Soluciones Móviles II

**Curso:** SI-988 · **Institución:** Universidad Privada de Tacna.

Aplicación Android para registrar productos importados, calcular su costo unitario en soles y contrastarlo con publicaciones comparables de mercado. Continuación del proyecto de Soluciones Móviles I, mantenida individualmente por Renzo Fernando Loyola Vilca en Móviles II. Se conserva la autoría histórica del proyecto original.

Esta carpeta reúne el código Android, el backend y la documentación académica. El historial y las contribuciones de Soluciones Móviles I están en el [repositorio original de ChangeScout](https://github.com/Durdenxito/ChangeScout).

## Desarrollo local

Requisitos: JDK 21, Android SDK 36.1 y acceso a los repositorios de dependencias. El wrapper incluye Gradle 9.3.1. Copiar `local.properties.example` a `local.properties` y completar las propiedades locales. No versionar claves ni certificados.

```powershell
.\gradlew.bat :app:testDebugUnitTest :backend:test
.\gradlew.bat :app:assembleDemo
# APK de pruebas con servicios reales, instalable junto a la app original:
.\gradlew.bat :app:assemblePruebas
```

| Variante | Autenticación | Mercado, cambio e IA | Uso |
|---|---|---|---|
| `demo` | Local | Simulados | Demostración sin Internet; paquete independiente `.demo` |
| `expo` | Supabase real | Simulados | Mostrar autenticación; paquete independiente `.expo` |
| `debug` | Supabase real | Servicios reales | Desarrollo e integración |
| `pruebas` | Supabase real | Servicios reales | Prueba en celular sin reemplazar la app original; paquete `.pruebas` |
| `release` | Supabase real | Servicios reales | Distribución con certificado propio y servidor verificado |

La versión de trabajo es **1.1 (2)**. No confundir una demo funcional con una validación de Apify/Groq o un despliegue real. La VPS anterior ya no está disponible. El backend se configura con `MARKETPLACE_BACKEND_URL`, sin dirección pública fija en Git.

Prioridad de configuración: parámetros/propiedades Gradle, variables de entorno y finalmente `local.properties`. Para compilar una actualización instalable, usar el certificado con el que se distribuyó la aplicación anteriormente. `release` comprueba configuración HTTPS, Supabase y firma antes de compilar.

## Organización

- `app/`: Android, Compose, Room, Hilt, reglas comerciales y pruebas.
- `backend/`: servidor Ktor con autenticación JWT de Supabase, Apify y Groq.
- `docs/`: documentación académica y seguimiento de la estabilización.
- `deploy/`: configuración del servidor y plantilla para Azure.
- `scripts/`: verificaciones y herramientas operativas.
- `.github/workflows/ci.yml`: pruebas y APK demo en integración continua.
- `.github/workflows/scheduled.yml`: pruebas semanales y ejecución manual.

## Servidor

Puede compilarse sin Android SDK:

```powershell
.\gradlew.bat -PbackendOnly=true :backend:test :backend:installDist
```

Configurar las variables de `deploy/backend.env.example` y ejecutar `backend/build/install/backend/bin/backend.bat` en Windows o `bin/backend` en Linux. Mantener `AUTH_REQUIRED=true` en un servidor accesible por red. `/health` comprueba el proceso; `/ready` comprueba presencia de configuración, **no** validez de claves, saldo o disponibilidad de proveedores.

El proceso admite dos consultas externas simultáneas, seis solicitudes por usuario/minuto y treinta en total/minuto. Son límites por instancia; la plantilla inicial usa como máximo una réplica. El cuerpo de las solicitudes tiene un límite de 64 KiB.

Para la VM Ubuntu B1s, seguir [deploy/azure-vm/README.md](deploy/azure-vm/README.md): compilar en Windows y transferir el paquete a la VM. La alternativa anterior de Container Apps se conserva en [deploy/azure/README.md](deploy/azure/README.md).

## Datos y reglas

- Los productos y lecturas residen en Room en el dispositivo; Supabase se usa para autenticación. No hay sincronización de inventario ni respaldo remoto. Desinstalar puede perder los datos.
- La migración 6→7 agrega identidad de ficha y contexto de comparación sin borrar registros. Las lecturas antiguas quedan visibles, pero requieren nueva evaluación para vincularlas a la ficha actual.
- Cambiar nombre, búsqueda, costos o margen invalida la vigencia de la lectura. Cambiar stock o notas no altera el cálculo unitario.
- Las tendencias comparan únicamente búsquedas, proveedores y versiones de algoritmo compatibles. Conservan una ventana histórica de hasta 90 días.
- La vigencia es de doce horas y se recalcula cada minuto mientras se observa la información. Una fuente obsoleta nunca vuelve a ser vigente solo por ser una consulta reciente.
- La fecha del tipo de cambio usa `America/Lima`. La última publicación puede tener hasta tres días naturales de antigüedad, para tolerar fines de semana; superar ese umbral muestra datos obsoletos. No es una garantía de publicación diaria del proveedor.
- El cierre de sesión es local. La cancelación de consultas y la renovación protegida impiden restaurar una sesión cerrada; la revocación remota de todos los dispositivos queda pendiente.

## Verificación

```powershell
.\gradlew.bat :app:testDebugUnitTest :backend:test :app:lintDemo :app:assembleDemo
python scripts/verificar-migracion.py
# Con un dispositivo de pruebas disponible:
.\gradlew.bat :app:connectedDebugAndroidTest
```

No introducir datos reales ni credenciales en las pruebas. Los tests HTTP utilizan respuestas locales. Las validaciones con usuarios y los resultados de negocio se documentan únicamente cuando se hayan realizado.

### GitHub Actions

- **Integración continua** se ejecuta con cada push a `main` y en los pull requests. En el job **Android y backend**, abrir los pasos **Análisis Android**, **Pruebas de la app** y **Pruebas del backend**. El resumen de la corrida muestra los conteos de pruebas y los artefactos incluyen los reportes y el APK demo.
- **Tareas programadas** ejecuta las pruebas los lunes a las 06:00 de Perú. Para probarla en el momento, abrir **Actions → Tareas programadas → Run workflow**, elegir `main` y abrir el job `weekly` de la ejecución.


## Examen U2 - Tipo 3: privacidad y minimización

Implementación cliente para SI988. Repositorio individual de entrega: **examen-u2** (publicación a cargo del estudiante).

1. Al primer inicio se muestra Privacidad, antes del login, con ambos permisos apagados. Rechazar todo y Aceptar selección son `OutlinedButton` del mismo ancho. La decisión se guarda localmente en SharedPreferences privadas (`privacidad`) con política `1.0` y fecha UTC ISO-8601. Un fallo de escritura mantiene la pantalla abierta. Desde Cuenta > Privacidad se pueden consultar y cambiar los permisos. El login y Room no dependen del consentimiento opcional.
2. La petición elegida es `POST /nlp/filter`: la entidad `ProductoImportado` se convierte explícitamente en `BackendNlpProductoDto`. Se eliminó el id local que el servidor no utiliza. No hay coordenadas en esta petición. Las publicaciones son comparables públicos necesarios para el filtro.
3. `RegistroSeguro` es el único punto que escribe Logcat y enmascara correos, celulares de 9 dígitos y DNI de 8. Al guardar una ficha, las compilaciones de desarrollo registran tres datos sintéticos ya enmascarados. El evento `producto_guardado` solo se registra si Analítica de uso está aceptada; no hay proveedor externo de analítica. No se registran contraseñas, tokens, nombres ni entidades. Promociones conserva la preferencia; actualmente no existe servicio de campañas.

| Campo de ProductoImportado | Se envía | Motivo |
|---|---|---|
| id | No | Identificador local; el filtro no lo utiliza |
| nombre | Sí | Identificar el producto a comparar |
| queryCompetencia | Sí | Contexto de búsqueda para el filtro |
| componentesCosto | No | Cálculo local; no necesario para filtrar |
| cantidadDisponible | No | Inventario local |
| margenObjetivoPct | No | Regla comercial local |
| notas | No | Texto privado local |

Archivos móviles afectados:
- `app/src/main/java/com/app/changescout/privacy/Privacidad.kt`: almacenamiento, enmascarado y analítica condicional.
- `app/src/main/java/com/app/changescout/privacy/PantallaPrivacidad.kt`: pantalla y controles.
- `app/src/main/java/com/app/changescout/app/AplicacionChangeScout.kt`: consentimiento inicial.
- `app/src/main/java/com/app/changescout/ui/screens/account/PantallaCuenta.kt`: acceso desde perfil.
- `app/src/main/java/com/app/changescout/ui/viewmodel/ViewModelFormularioProducto.kt`: acción de evidencia y evento condicionado.
- `app/src/main/java/com/app/changescout/data/api/nlp/backend/BackendNlpApi.kt`: DTO mínimo.
- `app/src/test/java/com/app/changescout/privacy/EnmascaradorTest.kt`: datos sintéticos y repeticiones.
- `app/src/test/java/com/app/changescout/data/api/nlp/backend/ProveedorFiltroNlpBackendTest.kt`: lista exacta de campos.
- `app/src/test/java/com/app/changescout/data/api/nlp/backend/PeticionMinimaTest.kt`: captura HTTP local con Retrofit y MockWebServer.
- `scripts/Verificar-LogsPrivados.ps1`: búsqueda de salidas directas en todo el código principal móvil.

Validación reproducible:
```powershell
./gradlew.bat :app:testDebugUnitTest :app:assemblePruebas
./scripts/Verificar-LogsPrivados.ps1
```

Evidencia manual: abrir una instalación nueva (sin borrar datos de la app original), capturar ambos switches apagados; aceptar solo analítica; iniciar sesión; crear una ficha y capturar Logcat con filtro `ChangeScoutSeguro`; ir a Cuenta > Privacidad y capturar decisión, versión y fecha. Rechazar todo y guardar otra ficha: debe aparecer el log operativo enmascarado, sin evento de analítica. El test HTTP usa un servidor local de pruebas y no demuestra disponibilidad del backend desplegado. Para la evidencia final de red del celular usar el inspector de Android Studio sobre `/nlp/filter`, con un producto sintético y backend configurado. No incluir cabeceras de autorización ni credenciales en capturas.

La variante `examen` usa servicios reales y paquete `.examen`, instalable sin reemplazar otras apps. Compilar con `./gradlew.bat :app:assembleExamen`. Sus archivos adicionales son `app/build.gradle.kts` y `app/src/examen/res/values/strings.xml`.
Verificación del 30/10/2026: `:app:assemblePruebas` y 78 pruebas de `:app:testDebugUnitTest` satisfactorias. En el celular se guardó `AudifonosExamenU2` y se capturó Logcat con los tres marcadores de enmascarado y el evento de analítica autorizado.


### Ítem 4 - Tres pruebas unitarias del consentimiento

La lógica compartida por la app y las pruebas está en `app/src/main/java/com/app/changescout/privacy/GestorConsentimiento.kt`. Recibe `AlmacenConsentimiento`, `AnaliticaUso` y un reloj sustituible. `Consentimientos` conserva el adaptador Android y el formato previo de SharedPreferences; la pantalla usa el mismo método `opciones()` que se comprueba en los tests. `Enmascarador.kt` también queda separado de Android.

`app/src/test/java/com/app/changescout/privacy/ConsentimientoTest.kt` contiene exactamente estos tres casos:
- (a) sin decisión guardada, ambos permisos apagados y ningún evento registrado.
- (b) aceptar solo analítica persiste únicamente ese permiso, versión `1.0` y fecha fija, y permite recuperar la decisión con otro gestor.
- (c) un evento llega antes de retirar analítica; el siguiente evento no llega después de revocarla.

`DoblesConsentimiento.kt`, en el mismo directorio de pruebas, implementa almacenamiento aislado en memoria y una analítica simulada que registra las llamadas recibidas. Estas pruebas JVM no necesitan emulador, teléfono ni red.

### Ítem 5 - Dos pruebas con datos fijos

`app/src/test/java/com/app/changescout/privacy/DatosMinimosTest.kt` comprueba:
- (a) el texto exacto `cliente ana@correo.com cel 987654321 dni 45678912` queda enmascarado y no contiene ninguno de los tres valores originales.
- (b) la serialización del DTO de una entidad completa contiene exactamente `nombre` y `queryCompetencia`, y excluye id, costos, cantidad, margen y notas. La entidad y esta petición no contienen coordenadas: no aplica redondeo.

Ejecutar los cinco casos de los ítems 4 y 5 desde PowerShell en esta carpeta:
```powershell
./scripts/Probar-ExamenU2.ps1
# Toda la suite del cliente:
./scripts/Probar-ExamenU2.ps1 -Todas
```
El script ejecuta Gradle y deriva cada PASS verde de sus XML de JUnit, exige exactamente cinco casos aprobados y falla si falta alguno o queda omitido. La selección no incluye la prueba HTTP local. Los resultados de las cinco pruebas, los XML y la salida de Gradle se guardan en `docs/examen-u2/evidencias/07-*`, `TEST-ConsentimientoTest.xml` y `TEST-DatosMinimosTest.xml`; la suite completa usa `08-*`. Verificación actual: **5/5 casos del examen PASS; 83 pruebas totales, sin fallos, errores ni omisiones**.

Para las capturas académicas: dejar visible la terminal con el comando y los cinco PASS verdes; abrir en el IDE `ConsentimientoTest.kt`, `DoblesConsentimiento.kt` y `DatosMinimosTest.kt`. El PDF incorpora las explicaciones y los listados del código vigente, e identifica las capturas pendientes.

La pantalla de login también incluye un acceso a **Privacidad** para revisar la decisión guardada antes de autenticarse. La pantalla inicial solo se presenta automáticamente si no existe una decisión de la política vigente.
