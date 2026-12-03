# Despliegue de ChangeScout en Azure

## Estado

La suscripción Azure for Students está activa. Los recursos existentes revisados corresponden a otra aplicación y a SQL; esta preparación no los modifica. Todavía no hay un backend ChangeScout publicado en Azure. Supabase continúa siendo el servicio de autenticación existente.

Se prepara Azure Container Apps con 0–1 réplicas, 0.5 CPU, 1 GiB de memoria y HTTPS. La escala a cero puede reducir consumo cuando no hay tráfico, pero **no garantiza costo cero**: el registro de imágenes, la construcción, la ejecución, tráfico y las consultas Apify/Groq pueden consumir crédito o generar cargos según los planes. Verificar disponibilidad regional, crédito Students y presupuesto antes de crear recursos. No habilitar autoscaling a más de una réplica sin reemplazar los límites de consultas por un mecanismo compartido.

## Antes de publicar

1. Disponer de las claves vigentes de Apify y Groq y comprobar sus límites. Guardarlas en secretos de Azure; nunca en Git, Dockerfile o APK. No se necesita una clave administrativa de Supabase.
2. Elegir un grupo de recursos exclusivo, región y presupuesto. La plantilla crea un entorno Container Apps y una aplicación; no crea ni altera SQL o la web académica existente.
3. Construir la imagen con Docker desde la raíz: `docker build -t changescout:1.1 .`. El Dockerfile ejecuta pruebas del backend y genera la distribución con JDK 21; la imagen final usa un usuario sin privilegios. La lista permitida de `.dockerignore` excluye la app y las credenciales locales.
4. Publicar la imagen en un registro autorizado. Elegir un registro existente o aprobar el costo de uno nuevo. Fijar el digest de la imagen para poder recuperar exactamente una versión.
5. Validar `main.bicep` con `az bicep build --file deploy/azure/main.bicep`. La validación sintáctica local no garantiza cuota ni permisos en la suscripción.

## Parámetros y revisión

`main.bicep` recibe `image`, `supabaseUrl`, `apifyToken` y `groqApiKey`; los tokens son parámetros seguros. Opcionalmente admite `registryServer`, `registryUsername` y `registryPassword` para una imagen privada. Usar un archivo `*.parameters.local.json` excluido de Git o un almacén de secretos; no pegar valores en el historial del terminal.

Con el grupo y los parámetros preparados, revisar el cambio sin desplegar:

```powershell
az deployment group what-if --resource-group <GRUPO_CHANGE_SCOUT> --template-file deploy/azure/main.bicep --parameters @deploy/azure/azure.parameters.local.json
```

Solo después de revisar recursos y consumo, ejecutar el mismo comando con `create` en lugar de `what-if`. La salida `backendUrl` es la dirección HTTPS que debe configurarse en la app. Los secretos no aparecen en las salidas de la plantilla.

Los registros persistentes están deshabilitados en esta plantilla inicial; se puede inspeccionar la salida en vivo con `az containerapp logs show`. Si se necesita retención, configurar Azure Monitor y revisar su costo.

## Verificación y actualización

1. `/health` debe devolver 200. `/ready` debe devolver 200; comprueba configuración, no ejecuta consultas de pago.
2. Sin token, `/marketplace/search?query=consola` debe devolver 401. No desactivar autenticación para solucionar errores.
3. Iniciar sesión con una cuenta de pruebas propia desde `debug`, registrar un producto y ejecutar una lectura real. Comprobar resultados y consumo en Apify/Groq; no hacerlo mediante la variante `demo` o `expo`.
4. Comprobar cambio de cuenta, edición durante una consulta, errores de red, caducidad e historial.
5. Configurar `MARKETPLACE_BACKEND_URL`, incrementar versión cuando corresponda y generar `assembleRelease` usando el certificado original. Las claves privadas de Apify/Groq permanecen en el servidor.
6. Registrar versión, digest, fecha y comprobaciones realizadas. Para volver atrás, actualizar la app de Container Apps a la imagen con el digest anterior y comprobar salud y autenticación. No eliminar la imagen anterior antes de verificar la nueva.

La app guarda inventario localmente: cambiar la imagen del servidor no migra ni respalda los datos del teléfono. No desinstalar una app con datos para resolver un problema de firma.

## Referencias verificadas

- [Container Apps y escala a cero](https://learn.microsoft.com/en-us/azure/container-apps/overview).
- [Configuración de entrada HTTPS y puerto](https://learn.microsoft.com/en-us/azure/container-apps/ingress-how-to).
- [Contrato de recursos Container Apps](https://learn.microsoft.com/en-us/rest/api/resource-manager/containerapps/container-apps/create-or-update?view=rest-resource-manager-containerapps-2025-07-01).
- [API Responses y modelo de Groq](https://console.groq.com/docs/responses-api).
