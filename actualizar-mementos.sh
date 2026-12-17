#!/usr/bin/env bash
# ──────────────────────────────────────────────────────────────────────────────
#  Instala o actualiza Mementos (servidor + web) en Docker a partir del zip de la versión.
#
#  Uso (como root, sin sudo):
#     bash /opt/actualizar-mementos.sh                 → usa el mementos-X.Y.Z.zip más nuevo de /opt
#     bash /opt/actualizar-mementos.sh /ruta/al.zip    → usa ese zip
#     bash /opt/actualizar-mementos.sh --usuario       → crea un usuario o cambia su contraseña
#
#  Coge el zip de /opt (déjalo ahí: /opt/mementos-X.Y.Z.zip). Al terminar bien, lo borra de /opt
#  (se queda una copia en /opt/mementos/versiones, las 5 últimas).
#  Todo vive en /opt/mementos:  .env (ajustes) · data/ (base de datos, NO se toca) · copias/ · versiones/ · app/
#  Antes de cada actualización copia la base de datos en /opt/mementos/copias (guarda las 10 últimas).
#  Si la versión nueva no arranca, vuelve sola a la anterior.
#  Al terminar crea en GitHub la etiqueta vX.Y.Z, y GitHub publica la Release con la APK firmada.
# ──────────────────────────────────────────────────────────────────────────────
set -euo pipefail

BASE=/opt/mementos
REPO=https://github.com/Dagarin-es/Mementos.git
CONTENEDOR=mementos

verde() { printf '\033[1;32m%s\033[0m\n' "$*"; }
aviso() { printf '\033[1;33m%s\033[0m\n' "$*"; }
error() { printf '\033[1;31m%s\033[0m\n' "$*" >&2; exit 1; }

[ "$(id -u)" -eq 0 ] || error "Ejecútalo como root (sin sudo): bash $0"
command -v docker >/dev/null || error "Docker no está instalado en esta máquina."
docker compose version >/dev/null 2>&1 || error "Falta «docker compose» (plugin compose de Docker)."

mkdir -p "$BASE/data" "$BASE/copias" "$BASE/versiones"
chown 1000:1000 "$BASE/data"   # el contenedor escribe como el usuario «node» (1000)

if [ ! -f "$BASE/.env" ]; then
  cat > "$BASE/.env" <<'ENV'
# Ajustes de Mementos (los lee actualizar-mementos.sh)
# Puerto de acceso desde la red (http://IP-DEL-SERVIDOR:PUERTO). Si lo cambias, vuelve a ejecutar el script.
MEMENTOS_PUERTO=8095
TZ=Europe/Madrid
# Cada cuántas horas busca episodios nuevos (0 = nunca, solo a mano)
REFRESCO_HORAS=1
# Opcional: token de GitHub (fine-grained, solo el repo Mementos, permiso Contents: Read and write)
# para crear la etiqueta de la versión. Si git ya tiene credenciales en esta máquina, déjalo vacío.
GITHUB_TOKEN=
ENV
  chmod 600 "$BASE/.env"
  verde "Creado $BASE/.env (puerto 8095)."
fi
set -a; . "$BASE/.env"; set +a
PUERTO="${MEMENTOS_PUERTO:-8095}"

compose() { MEMENTOS_DATOS="$BASE/data" docker compose --env-file "$BASE/.env" --project-directory "$1" -f "$1/compose.yaml" "${@:2}"; }

crear_usuario() {
  echo
  verde "Usuario para entrar en la web de Mementos"
  read -rp "Nombre de usuario: " U
  [ -n "$U" ] || error "El usuario no puede estar vacío."
  while true; do
    read -rsp "Contraseña (mínimo 8): " P1; echo
    read -rsp "Repítela: " P2; echo
    [ "$P1" = "$P2" ] && [ ${#P1} -ge 8 ] && break
    aviso "No coinciden o es demasiado corta. Otra vez."
  done
  printf '%s\n' "$P1" | docker exec -i "$CONTENEDOR" node server/dist/cli.js usuario "$U"
}

if [ "${1:-}" = "--usuario" ]; then
  docker ps --format '{{.Names}}' | grep -qx "$CONTENEDOR" || error "Mementos no está en marcha."
  crear_usuario
  exit 0
fi

# ── 1. El zip ──
ZIP="${1:-}"
if [ -z "$ZIP" ]; then
  ZIP=$(ls -1 /opt/mementos-*.zip 2>/dev/null | sort -V | tail -n1 || true)
fi
[ -n "$ZIP" ] && [ -f "$ZIP" ] || error "No encuentro ningún mementos-X.Y.Z.zip en /opt. Cópialo a /opt y vuelve a ejecutar."
echo "Zip: $ZIP"

TMP=$(mktemp -d)
trap 'rm -rf "$TMP"' EXIT
if command -v unzip >/dev/null; then unzip -q "$ZIP" -d "$TMP"
elif command -v python3 >/dev/null; then python3 -m zipfile -e "$ZIP" "$TMP"
else error "Falta unzip (apt install unzip)."; fi
SRC="$TMP/mementos"
[ -f "$SRC/compose.yaml" ] && [ -f "$SRC/package.json" ] || error "El zip no parece de Mementos."
VER=$(sed -n 's/^ *"version": *"\([^"]*\)".*/\1/p' "$SRC/package.json" | head -n1)
COMMIT=$(cat "$SRC/COMMIT" 2>/dev/null || true)
ANTES=$(cat "$BASE/app/VERSION" 2>/dev/null || echo "ninguna")
verde "Mementos $VER (instalada: $ANTES)"

# ── 2. Construir la imagen nueva (la versión actual sigue funcionando mientras) ──
rm -rf "$BASE/app.new"
cp -a "$SRC" "$BASE/app.new"
echo "$VER" > "$BASE/app.new/VERSION"
verde "Construyendo la imagen (unos minutos la primera vez)…"
MEMENTOS_VERSION="$VER" compose "$BASE/app.new" build --pull

# ── 3. Parar, copiar la base de datos y cambiar de versión ──
if [ -d "$BASE/app" ]; then compose "$BASE/app" down || true; fi
docker rm -f "$CONTENEDOR" >/dev/null 2>&1 || true
COPIA=""
if [ -f "$BASE/data/mementos.db" ]; then
  COPIA="$BASE/copias/mementos-$ANTES-$(date +%Y%m%d-%H%M%S)"
  mkdir -p "$COPIA"
  cp -a "$BASE"/data/mementos.db* "$COPIA"/
  echo "Copia de la base de datos: $COPIA"
  ls -1dt "$BASE"/copias/mementos-* 2>/dev/null | tail -n +11 | xargs -r rm -rf
fi
rm -rf "$BASE/app.prev"
[ -d "$BASE/app" ] && mv "$BASE/app" "$BASE/app.prev"
mv "$BASE/app.new" "$BASE/app"
MEMENTOS_VERSION="$VER" compose "$BASE/app" up -d

# ── 4. Comprobar que arranca; si no, volver a la anterior ──
echo -n "Esperando a que arranque"
OK=""
for _ in $(seq 1 40); do
  if docker exec "$CONTENEDOR" wget -qO- http://127.0.0.1:3000/api/version 2>/dev/null | grep -q "\"$VER\""; then OK=1; break; fi
  echo -n "."; sleep 2
done
echo
if [ -z "$OK" ]; then
  aviso "La versión $VER no arranca. Últimas líneas del registro:"
  docker logs --tail 30 "$CONTENEDOR" || true
  if [ -d "$BASE/app.prev" ]; then
    aviso "Vuelvo a la versión $ANTES…"
    compose "$BASE/app" down || true
    rm -rf "$BASE/app.fallida"; mv "$BASE/app" "$BASE/app.fallida"; mv "$BASE/app.prev" "$BASE/app"
    if [ -n "$COPIA" ]; then
      rm -f "$BASE/data/mementos.db-wal" "$BASE/data/mementos.db-shm"
      cp -a "$COPIA"/mementos.db* "$BASE/data/"
    fi
    chown -R 1000:1000 "$BASE/data"
    MEMENTOS_VERSION="$ANTES" compose "$BASE/app" up -d
  fi
  error "Actualización cancelada. Pásale a Claude el registro de arriba."
fi
verde "Mementos $VER en marcha."

# ── 5. Usuario (la primera vez) ──
if ! docker exec "$CONTENEDOR" node server/dist/cli.js hay-usuarios; then
  crear_usuario
fi

# ── 6. Guardar el zip, el script y limpiar imágenes viejas ──
cp -f "$ZIP" "$BASE/versiones/" 2>/dev/null || true
# El zip ya está instalado y guardado: se borra de /opt (y los demás mementos-*.zip viejos de /opt).
case "$(cd "$(dirname "$ZIP")" && pwd)" in
  /opt) rm -f /opt/mementos-*.zip && echo "Zip borrado de /opt." ;;
esac
ls -1t "$BASE"/versiones/mementos-*.zip 2>/dev/null | tail -n +6 | xargs -r rm -f
cp -f "$BASE/app/actualizar-mementos.sh" /opt/actualizar-mementos.sh && chmod 700 /opt/actualizar-mementos.sh
docker images mementos --format '{{.Repository}}:{{.Tag}}' | grep -v ":$VER\$" | grep -v ":$ANTES\$" | xargs -r docker rmi >/dev/null 2>&1 || true
docker image prune -f >/dev/null 2>&1 || true

# ── 7. GitHub: etiqueta vX.Y.Z → GitHub compila la APK firmada y crea la Release ──
etiqueta() {
  command -v git >/dev/null || { aviso "Sin git: no creo la etiqueta v$VER (apt install git)."; return 1; }
  [ -n "$COMMIT" ] || { aviso "El zip no trae COMMIT: no creo la etiqueta."; return 1; }
  local G="$BASE/git" AUTH=()
  [ -d "$G" ] || { git init -q --bare "$G" && git -C "$G" remote add origin "$REPO"; }
  if [ -n "${GITHUB_TOKEN:-}" ]; then
    AUTH=(-c "http.https://github.com/.extraheader=Authorization: Basic $(printf 'x-access-token:%s' "$GITHUB_TOKEN" | base64 -w0)")
  fi
  if git "${AUTH[@]}" -C "$G" ls-remote --tags origin "refs/tags/v$VER" | grep -q .; then
    echo "La etiqueta v$VER ya existe en GitHub."; return 0
  fi
  git "${AUTH[@]}" -C "$G" fetch -q origin "$COMMIT" || git "${AUTH[@]}" -C "$G" fetch -q origin main || return 1
  git -C "$G" tag -f "v$VER" "$COMMIT" >/dev/null
  git "${AUTH[@]}" -C "$G" push -q origin "v$VER" || return 1
  verde "Etiqueta v$VER subida: la APK firmada saldrá en la Release de GitHub en unos minutos."
}
if ! GIT_TERMINAL_PROMPT=0 etiqueta; then
  aviso "No pude crear la etiqueta v$VER en GitHub. Pon un token en GITHUB_TOKEN de $BASE/.env y vuelve a"
  aviso "ejecutar el script, o crea la Release a mano en GitHub (Releases → Draft a new release → etiqueta v$VER)."
fi

IP=$(hostname -I 2>/dev/null | awk '{print $1}')
echo
verde "Listo: http://${IP:-IP-DEL-SERVIDOR}:$PUERTO"
echo "Para entrar desde fuera, en Nginx Proxy Manager apunta tu dominio a ${IP:-esta máquina}:$PUERTO (con SSL)."
