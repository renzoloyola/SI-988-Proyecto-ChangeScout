# Backend en Azure VM B1s

Ubuntu 24.04 x64, Java 21 en Docker, 1 GiB de RAM y 2 GiB de swap en el host. Compilar en el PC; la VM solo copia y ejecuta la distribucion. Configuracion inicial para poca concurrencia: medirla con consultas reales.

## Correcciones a la guia generica

- Este proyecto usa `application` de Gradle: `installDist` genera JAR, dependencias y lanzadores. No existe `buildFatJar`; no ejecutar el JAR suelto con `java -jar`.
- Usar el Dockerfile de esta carpeta con el paquete precompilado. El Dockerfile de la raiz compila con Gradle y no es el elegido para construir dentro de la B1s.
- Supabase se verifica con `SUPABASE_ISSUER`, `SUPABASE_JWKS_URL` y `SUPABASE_AUDIENCE`. No requiere `SUPABASE_KEY`, `service_role` ni `JWT_SECRET`.
- Completar `APIFY_TOKEN` y `GROQ_API_KEY`. `KTOR_ENV` y `SUNAT_API_URL` no son variables utilizadas por este backend.
- Heap de Java: 320 MiB; Java consume memoria adicional para hilos, clases y buffers. Limite del contenedor: 512 MiB de RAM y 768 MiB entre RAM y swap. Compose no crea la swap del host.
- 8080 solo se publica en localhost. Caddy proporciona HTTPS en 443 y redirige HTTP desde 80. No abrir 8080 en Azure.

## 1. Preparar la VM

Entrar con `ssh usuario@20.94.81.102`. Verificar la huella SSH por un canal confiable en la primera conexion; no desactivar su comprobacion.

```bash
sudo apt update
sudo apt upgrade -y
free -h
swapon --show
df -h
docker --version
docker compose version
```

Si existe `/var/run/reboot-required`, reiniciar en un momento sin usuarios y reconectar. Confirmar que los 2 GiB de swap se conservan o se recrean al reiniciar. No volver a crear/formatear swap existente. Si falta Docker Engine o el plugin Compose, seguir la guia oficial enlazada al final. Los comandos siguientes usan `sudo docker` sin requerir agregar al usuario al grupo docker.

## 2. Crear el paquete en Windows

En PowerShell, dentro de `ChangeScout(Android)`, con Java 21 disponible:

```powershell
.\scripts\Preparar-BackendAzureVM.ps1
```

El script ejecuta las pruebas y crea `build/azure-vm/changescout-vm-FECHA-ID.tar.gz` y su `.sha256`. No incluye codigo Android, credenciales ni configuracion local de Supabase.

## 3. Transferir y extraer

Sustituir `FECHA-ID` por el nombre exacto que devolvio el script:

```powershell
scp .\build\azure-vm\changescout-vm-FECHA-ID.tar.gz .\build\azure-vm\changescout-vm-FECHA-ID.tar.gz.sha256 usuario@20.94.81.102:~/
```

En la VM:

```bash
cd ~
sha256sum -c changescout-vm-FECHA-ID.tar.gz.sha256
mkdir -p ~/change-scout-backend/releases
tar -xzf changescout-vm-FECHA-ID.tar.gz -C ~/change-scout-backend/releases
cd ~/change-scout-backend/releases/changescout-vm-FECHA-ID
umask 077
cp -n backend.env.example backend.env
chmod 600 backend.env
nano backend.env
```

Completar el proyecto Supabase en ambas URLs y los tokens de Apify/Groq. Mantener `AUTH_REQUIRED=true` y `SUPABASE_AUDIENCE=authenticated`. No pegar secretos en chats, Git ni capturas. Supabase mantiene autenticacion; Room mantiene inventario en el telefono.

## 4. Arrancar y comprobar localmente

```bash
sudo docker compose config --quiet
sudo docker compose up -d --build backend
sudo docker compose ps
curl --fail http://127.0.0.1:8080/health
curl --fail http://127.0.0.1:8080/ready
curl -s -o /dev/null -w '%{http_code}\n' 'http://127.0.0.1:8080/marketplace/search?q=prueba'
sudo docker compose logs --tail=100 backend
sudo docker stats --no-stream
```

Esperado: 200, 200 y 401, respectivamente. `/ready` solo verifica presencia de configuracion, no saldo ni validez de claves de proveedores. No publicar si una ruta protegida responde sin sesion.

## 5. DNS gratuito y HTTPS

En Azure, abrir la IP publica `Change-Scout-ip`, buscar Configuracion y establecer una etiqueta DNS disponible. Copiar el **nombre DNS completo mostrado por Azure**, que puede incluir un sufijo adicional; no deducirlo del nombre de la VM. No hace falta comprar un dominio. DuckDNS tambien sirve si apunta a la IP correcta.

Verificar que el nombre resuelva a `20.94.81.102`. En el grupo de seguridad de Azure, permitir TCP 80 y 443 desde Internet y TCP 22 solo desde tu IP de administracion. Mantener 8080 cerrado y comprobar tambien el firewall local si esta habilitado.

```bash
cp -n deployment.env.example .env
nano .env
# BACKEND_DOMAIN: nombre DNS real, sin https:// ni barras.
sudo docker compose -f compose.yaml -f compose.https.yaml config --quiet
sudo docker compose -f compose.yaml -f compose.https.yaml up -d --build
sudo docker compose -f compose.yaml -f compose.https.yaml logs --tail=100 caddy
```

Desde el PC o una red externa, sustituir `NOMBRE_DNS_REAL`:

```powershell
curl.exe --fail https://NOMBRE_DNS_REAL/health
curl.exe --fail https://NOMBRE_DNS_REAL/ready
curl.exe -s -o NUL -w '%{http_code}' 'https://NOMBRE_DNS_REAL/marketplace/search?q=prueba'
```

Esperar 200, 200 y 401. No usar `-k`: el certificado debe ser valido. Si falla, revisar DNS, puertos y logs de Caddy. Sus volumenes conservan certificados; no eliminarlos durante actualizaciones.

Una vez validado HTTPS, configurar `MARKETPLACE_BACKEND_URL=https://NOMBRE_DNS_REAL/` en `local.properties` del proyecto Android y compilar la variante real. La demo sigue siendo sin conexion. Probar una sesion real Supabase, una busqueda y un filtrado IA. La recuperacion de contrasenas requiere completar su flujo Android y redirecciones de Supabase; este despliegue no lo implementa.

## Operacion y actualizaciones

Usar ambos `-f` para administrar el despliegue HTTPS. Los contenedores reinician tras reiniciar la VM si Docker arranca. `restart` no detecta un proceso bloqueado que sigue vivo.

Para actualizar, extraer un nuevo paquete en otra carpeta de version, copiar localmente y de forma segura `backend.env` y `.env` de la anterior, mantener permisos 600 y ejecutar Compose con ambos archivos desde la nueva carpeta. El nombre de proyecto `changescout` conserva red y volumenes. Guardar el paquete anterior para reconstruirlo si hace falta volver atras. Una sola instancia puede tener una breve interrupcion al actualizar.

Revisar `free -h`, `vmstat 1`, `sudo docker stats --no-stream` y creditos CPU de Azure durante consultas simultaneas. Swap ocupada por si sola no indica problemas; intercambio continuo, lentitud, reinicios u OOM si requieren ajuste. La swap no aumenta rendimiento de CPU. Conservar configuraciones y claves en una copia segura fuera de la VM por si se elimina su disco.

## Referencias

- [Distribucion Gradle](https://docs.gradle.org/current/userguide/application_plugin.html)
- [Docker Engine en Ubuntu](https://docs.docker.com/engine/install/ubuntu/)
- [Servicios y limites Compose](https://docs.docker.com/reference/compose-file/services/)
- [HTTPS de Caddy](https://caddyserver.com/docs/automatic-https)
- [Swap en Azure Linux](https://learn.microsoft.com/en-us/troubleshoot/azure/virtual-machines/linux/create-swap-file-linux-vm)
