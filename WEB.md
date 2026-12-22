# Mementos web

Servidor + web de Mementos para escuchar tus podcasts en el ordenador. Va en un contenedor Docker.
La app de Android funciona sola: este servidor es opcional Si lo usas, se sincroniza con él desde Ajustes → General → Sincronización (dirección, usuario y contraseña; la primera vez manda la app, después gana el cambio más reciente). La pantalla **Mementos** está también en la web.

## Instalar (la primera vez)
En la máquina de Proxmox donde tienes Docker (la misma que Agendario), como **root**:
1. Copia `mementos-X.Y.Z.zip` a `/opt` (con WinSCP, `scp`, o arrastrándolo en la consola).
2. Saca el script del zip y ejecútalo:
   ```
   cd /opt && unzip -o -j mementos-*.zip mementos/actualizar-mementos.sh -d /opt && bash /opt/actualizar-mementos.sh
   ```
3. Al final te pide un **usuario y contraseña** para la web.
4. Entra en `http://IP-DEL-SERVIDOR:8095`.

## Actualizar
Copia el zip nuevo a `/opt` y ejecuta `bash /opt/actualizar-mementos.sh`. El script (que solo busca el zip en `/opt` y lo borra de ahí al acabar bien):
- construye la imagen nueva mientras la anterior sigue funcionando;
- copia la base de datos en `/opt/mementos/copias` (guarda las 10 últimas);
- arranca la nueva y, si no responde, vuelve sola a la anterior;
- crea en GitHub la etiqueta `vX.Y.Z`, y GitHub compila la APK firmada y la publica en Releases.
  Para eso necesita permiso de escritura en GitHub: si git no tiene ya credenciales en esa máquina, pon en
  `/opt/mementos/.env` un token fine-grained (solo el repo Mementos, permiso *Contents: Read and write*) en `GITHUB_TOKEN=`.

Otras órdenes:
- Cambiar la contraseña o crear otro usuario: `bash /opt/actualizar-mementos.sh --usuario`
- Ver el registro: `docker logs -f mementos`

## Ajustes (`/opt/mementos/.env`)
- `MEMENTOS_PUERTO=8095` — puerto de acceso. Si lo cambias, vuelve a ejecutar el script.
- `REFRESCO_HORAS=1` — cada cuántas horas busca episodios nuevos (0 = solo a mano).
- `TZ=Europe/Madrid`.

## Acceso desde fuera de casa (Nginx Proxy Manager)
Proxy Host nuevo: dominio `mementos.tudominio`, esquema `http`, IP de la máquina Docker, puerto `8095`,
marca *Websockets* (no hace falta, pero no molesta) y en SSL pide el certificado de Let's Encrypt con *Force SSL*.
La sesión dura 90 días; tras 8 contraseñas fallidas seguidas desde la misma IP bloquea 15 minutos.

## Copias de seguridad
Todo lo tuyo está en `/opt/mementos/data/mementos.db` (más `.db-wal`). Si haces copias de la máquina con Proxmox
(Backup de la VM/LXC) ya va incluido.

## Como aplicación de Windows
En Chrome o Edge, icono de «Instalar» en la barra de direcciones: se abre en su propia ventana, con icono en el menú Inicio.

## Para Claude (desarrollo)
- `npm ci && npm run build && npm test` en la raíz. Servidor: `server/` (Fastify + `node:sqlite`). Web: `web/` (React + Vite).
- El zip lo crea `bash tools/zip-web.sh` (carpeta raíz `mementos/`, con el fichero `COMMIT`).
- Migraciones de base de datos: añadir al final de `MIGRATIONS` en `server/src/db.ts`; nunca cambiar una ya publicada.
