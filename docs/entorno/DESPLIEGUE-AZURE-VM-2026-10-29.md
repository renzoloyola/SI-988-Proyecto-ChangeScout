# Despliegue Azure VM — 29 de octubre de 2026

Servidor: `Change-Scout`, grupo `Proyectos`, IP `20.94.81.102`.
URL: https://changescout-api.eastus2.cloudapp.azure.com/

Se verifico la transferencia del paquete `changescout-vm-20261029-115628-f31977.tar.gz` contra SHA256 `b0397c9bf37a4f4f24d2aceb6cfc5f89e14987b3f2ca93038277fc1cae75fe6f` y se desplego mediante Azure Run Command usando la sesion de Azure existente. No se requirio compartir la contrasena SSH.

Directorio activo: `/home/usuario/change-scout-backend/releases/changescout-vm-20261029-115628-f31977`.

Docker ejecuta el backend Java 21 y Caddy. El puerto 8080 esta vinculado a `127.0.0.1`; Caddy publica 80/443. Se confirmaron 2 GiB de swap activa. `backend.env` tiene permisos 600, las URLs publicas del proyecto Supabase y autenticacion obligatoria. No contiene claves de administracion de Supabase.

## Verificacion externa realizada

| Comprobacion | Resultado |
|---|---|
| DNS | Resuelve a 20.94.81.102 |
| HTTPS /health | 200, certificado validado sin omitir comprobaciones TLS |
| HTTP /health | 308 hacia HTTPS |
| GET /marketplace/search sin sesion | 401 |
| POST /nlp/filter sin sesion | 401 |
| /ready | 503: faltan APIFY_TOKEN y GROQ_API_KEY |

Medicion inicial sin consultas reales: backend 130,8 MiB y Caddy 13,59 MiB; ambos sin reinicios ni eventos OOM. El host reporto 449 MiB disponibles y 30 MiB de swap usada. Docker esta habilitado al arranque y `/swapfile` esta registrado en `/etc/fstab`. No se reinicio la VM para comprobarlo y estos valores no representan consumo bajo carga.

Se actualizo `MARKETPLACE_BACKEND_URL` en `local.properties` de Android. No se recompilo ni instalo una APK en este paso; las aplicaciones ya instaladas conservan la URL con la que fueron compiladas.

## Pendiente para consultas reales

Introducir los tokens directamente en la sesion SSH, sin enviarlos al chat:

```bash
cd ~/change-scout-backend/releases/changescout-vm-20261029-115628-f31977
nano backend.env
```

Completar `APIFY_TOKEN` y `GROQ_API_KEY`. Guardar y recrear el backend para que lea el entorno nuevo:

```bash
sudo docker compose -f compose.yaml -f compose.https.yaml up -d --force-recreate backend
curl --fail https://changescout-api.eastus2.cloudapp.azure.com/ready
```

Un 200 en `/ready` solo confirma presencia de configuracion. Todavia debe probarse una sesion real Supabase y una consulta a cada proveedor para verificar permisos y saldo. No se ha realizado una prueba de carga. La recuperacion de contrasenas en Android sigue siendo una tarea separada.

## Actualizacion — 30 de octubre de 2026

El usuario guardo los tokens y recreo el backend. Verificacion posterior:

- HTTPS `/health` y `/ready`: 200. La falta de configuracion registrada el dia 29 esta resuelta.
- Ruta de mercado sin sesion: 401.
- Contenedor activo desde el directorio de releases indicado arriba, sin reinicios ni eventos OOM.
- Apify `/v2/users/me`: 200 usando la clave del contenedor, sin mostrar datos de cuenta ni credenciales.
- Groq `/openai/v1/models`: 200; el modelo configurado aparece disponible.

Estas comprobaciones no ejecutaron extraccion de productos ni inferencia de IA. Quedan pendientes las consultas reales con una sesion Supabase y la validacion de resultados de Mercado Libre para Peru. Los errores de comando `-f` incompleto y la desconexion SSH comunicados por el usuario no impiden el funcionamiento actual del servicio.

## Pruebas de integraciones y APK — 30 de octubre

Tras la solicitud del usuario, se ejecutaron pruebas reales con una instancia temporal del mismo backend publicada exclusivamente en localhost de la VM. La instancia de prueba omitio autenticacion para comprobar las integraciones sin necesitar una cuenta personal; la instancia publica mantuvo su autenticacion obligatoria. La instancia temporal se retiro al terminar.

- Groq `/nlp/filter`: HTTP 200. Para dos publicaciones sinteticas, acepto un mouse Logitech M185 a S/55 y descarto una funda. Se verifico el procesamiento de la respuesta por el codigo real del backend.
- Apify/Mercado Libre: una busqueda de `Logitech M185`, pais PE, limite 1. Backend HTTP 502. La ejecucion Apify `PK4cAXWodJdSnZauj` termino SUCCEEDED pero su dataset contenia un error de bloqueo por verificacion de trafico de Mercado Libre, sin productos. No confundir SUCCEEDED del actor con una busqueda util.
- Apify reporto `usageTotalUsd=0.02`; el mensaje del extractor afirmaba que no cobraba por resultados fallidos. No se asume que el consumo total de plataforma sea cero.
- Se agrego la variante Android `pruebas`, con servicios reales, nombre `ChangeScout pruebas` y paquete independiente `com.app.changescout.pruebas`, para conservar la instalacion y los datos anteriores del usuario.

La prueba integral con una sesion Supabase personal y la obtencion de precios reales siguen pendientes. No se cambio de proveedor ni se contrato un plan de pago.

APK entregada en `entregables/azure-2026-10-30` de la carpeta contenedora del proyecto: `ChangeScout-1.1-Azure-pruebas.apk`, 19.319.375 bytes, SHA256 `30c8f6c8e3a852da63b33966d49bbf58fca306627949c8b3c62dacc08a5e077f`. Firma APK v2 verificada; Android minimo API 24. Compilacion `assemblePruebas`, 75 pruebas `testDebugUnitTest` sin fallos y `lintPruebas` con 0 errores / 44 advertencias. Configuracion generada comprobada: Azure HTTPS, Supabase con clave publica publishable, modo demo desactivado y paquete independiente.

## Correccion de la fuente de precios — 30 de octubre

Ante el bloqueo reproducido en el celular, se probaron alternativas con el credito existente, sin contratar planes. `parsebird/mercadolibre-search-scraper` no inicio dentro del tiempo acotado; se solicito detener la ejecucion. `sourabhbgp/mercadolibre-scraper` si devolvio dos resultados reales para `laptop hp`, PE, en la ejecucion `zwgGU9QQ0xyaRpeZV`.

Se adapto Marketplace.kt al formato de entrada `mode=search`, `searchQuery`, `country=PE`, `condition=new`, `maxItems`. La conversion de resultados admite `itemId` con `productId` nulo y conserva el enlace de la oferta concreta (`listingUrl`), condicion y moneda. Se mantiene compatibilidad con el formato del actor anterior. Se rechazan precios no finitos. Los mensajes de fallo ya no prometen que esperar resuelva un bloqueo del proveedor.

Validacion: 24 pruebas del backend, sin fallos. Actualizacion del JAR y de `APIFY_ACTOR_ID` en la VM conservando respaldo en `backup-extractor-20261030` dentro del release activo. Se reconstruyo la imagen sin Gradle en la VM. La APK anterior sigue siendo valida y no requiere reinstalacion.

Verificacion posterior con el codigo actualizado, en una instancia temporal local del mismo backend (retirada al finalizar):

- Mercado: HTTP 200, dos publicaciones nuevas en PEN; HP Omnibook a S/5599 y HP AI 15-fd2351la a S/2449.
- Groq con esas publicaciones reales y el objetivo HP AI 15-fd2351la: HTTP 200, conserva la oferta a S/2449 y descarta Omnibook por modelo diferente.
- API publica: HTTPS `/health` y `/ready` 200; busqueda sin sesion 401.

Esta muestra confirma funcionamiento en la prueba, no disponibilidad permanente de la fuente ni suficiencia estadistica con una sola oferta comparable. Para comparar costos, el nombre y busqueda deben precisar modelo, RAM y almacenamiento; `laptop hp` mezcla equipos de prestaciones y precios distintos.

Referencias: [extractor integrado](https://apify.com/sourabhbgp/mercadolibre-scraper), [permisos de la API oficial](https://developers.mercadolibre.com.ar/en_us/error-403).
