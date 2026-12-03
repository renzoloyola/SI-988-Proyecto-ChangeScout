# Resultado de estabilización · 25 de octubre de 2026

## Resultado

Base integrada localmente en la carpeta `ChangeScout(Android)`, que permanece abierta en VS Code. Rama: `chore/estabilizacion-sm2`. La integración conserva el historial original de la aplicación y el académico hasta `13fa283`. La carpeta académica anterior se conserva y sus borradores Daily 02 y 03 se incorporaron sin completar datos ficticios. No se publicó código en GitHub.

Antes de modificar fuentes se guardaron copias de los archivos versionados y no ignorados, además de un bundle del historial, en `../tmp/respaldo-estabilizacion-20261025`. Las credenciales locales permanecen fuera de Git. El SDK local se corrigió sin cambiar las claves de Supabase.

## Cambios comprobados

- Lecturas obsoletas conservan ese estado y permanecen visibles en el radar, con filtro para actualizar. La vigencia se recalcula cada minuto al observar los datos.
- Cada lectura registra identidad de la ficha y contexto de mercado. Costos, nombre, búsqueda o margen cambiados invalidan la vigencia. Las tendencias excluyen búsquedas, proveedores, algoritmos, modelos y versiones de instrucciones del filtro incompatibles. El filtrado precede al límite histórico en Room.
- Una evaluación no se guarda si la ficha cambió durante la consulta o si el producto no pertenece a la cuenta activa. Las consultas se cancelan al cambiar de sesión.
- Una renovación tardía no restaura una sesión cerrada ni borra otra cuenta. Los errores temporales del proveedor conservan la sesión; los rechazos de renovación definitivos la invalidan y actualizan la pantalla.
- La migración Room 6→7 agrega campos sin eliminar inventario ni historial. Las notas se conservan al editar; se rechazan valores no finitos y búsquedas excesivas.
- La fecha del tipo de cambio usa la zona de Lima, se conserva la fuente publicada y no se reemplaza una fecha inválida por la actual. Se advierte si supera tres días naturales.
- No se muestra una estimación de ganancia de lote a partir de lecturas inconclusas u obsoletas. Las tarjetas tienen más espacio para cifras y etiquetas.
- Backend: modelo Groq corregido, entradas NLP acotadas y validadas, respuestas incompletas controladas, cuerpo máximo de 64 KiB y límites de consultas/concurrencia. `/health` y `/ready` tienen responsabilidades distintas.
- Versión Android 1.1 (2), configuración de servidor externa y controles previos de configuración/firma de release. Demo y expo conservan sus paquetes separados.
- Dockerfile, plantilla Azure, instrucciones de despliegue y CI incorporados. Acuerdos académicos adaptados al trabajo individual, sin inventar una revisión independiente.

## Verificación ejecutada

| Comprobación | Resultado |
|---|---|
| Tests JVM de Android | 75 aprobados |
| Tests backend | 20 aprobados, incluidos JWT ES256, emisor, audiencia, rol y caducidad |
| Tests instrumentados Android API 36.1 | 2 aprobados: migración real y propiedad de lecturas |
| Total | 97 aprobados; 0 fallos, errores u omitidos |
| Android lint demo | 0 errores, 45 advertencias |
| APK demo | Compilada, con datos simulados y sin credenciales externas |
| SQL 6→7 contra esquemas Room | Conserva filas, índices y claves foráneas; coincide con esquema 7 |
| Backend sin módulo Android | Compilación y distribución verificadas con `-PbackendOnly=true` |
| Plantilla Bicep Azure | Compila localmente |
| Supabase configurado | Responde; JWKS publica una clave ES256 |
| Azure | Suscripción Students activa; consulta de recursos realizada, sin crear ni modificar recursos |

La prueba instrumentada inicial detectó una incompatibilidad binaria al cargar esquemas con `MigrationTestHelper`. Se reemplazó ese mecanismo por la creación de una base v6 desde el esquema exportado y su apertura mediante Room v7 con la migración real. Se mantuvo la validación del esquema y de los datos; no se omitió la prueba ni se forzaron versiones de dependencias de la app.

Los errores de lint corregidos fueron la ubicación de `forceDarkAllowed` (ahora en recursos API 29+) y el escape de la ruta SDK. Las 45 advertencias restantes corresponden principalmente a actualizaciones de dependencias, recursos sin uso y estilo. No se hizo una actualización masiva de bibliotecas en esta estabilización.

## Pendiente antes de publicar

1. Configurar las claves de Apify y Groq de forma privada; no están disponibles como variables de entorno en este equipo.
2. Elegir presupuesto, región, registro de imagen y grupo exclusivo de recursos Azure. La plantilla propone 0–1 réplicas con 0.5 CPU y 1 GiB. Revisar crédito y costos antes de ejecutar el despliegue.
3. Construir y publicar la imagen. El motor Docker no estaba iniciado; no se afirma haber construido ni ejecutado el contenedor. La distribución Java del servidor sí fue compilada.
4. Desplegar, validar HTTPS/JWT y realizar una lectura real con una cuenta de pruebas propia. No se consumieron consultas reales Apify/Groq ni se probaron contraseñas del usuario.
5. Configurar la nueva URL y el certificado original de firma, generar una release y comprobar actualización sobre la versión previamente distribuida. No desinstalar teléfonos con datos para resolver conflictos de firma.
6. Publicar la rama al remoto académico y ejecutar CI remoto. Los workflows se prepararon, pero aún no se ejecutaron en GitHub.

## Incrementos posteriores

Respaldar/exportar inventario, estudiar sincronización remota, definir recuperación de registros antiguos `sin_sesion`, recuperación de contraseña y revocación remota de sesiones, mejorar la representación temporal del historial y validar la utilidad comercial con usuarios. Las consultas en segundo plano aún dependen del proceso de la app; no se añadió ejecución persistente tras terminar el proceso. Estas capacidades no se presentan como implementadas.

El siguiente punto de partida es `deploy/azure/README.md`. Las demos, capturas y documentos anteriores siguen siendo evidencia histórica; no acreditan el funcionamiento de los nuevos servicios en Azure.
