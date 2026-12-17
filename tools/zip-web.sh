#!/usr/bin/env bash
# Crea mementos-X.Y.Z.zip (servidor + web) a partir del último commit, con la carpeta raíz mementos/.
# Uso: bash tools/zip-web.sh   (desde la raíz del repo, con todo ya subido)
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"
VER=$(node -p 'require("./package.json").version')
OUT="mementos-$VER.zip"
TMP=$(mktemp -d); trap 'rm -rf "$TMP"' EXIT
git archive --format=tar --prefix=mementos/ HEAD \
  package.json package-lock.json .dockerignore Dockerfile compose.yaml actualizar-mementos.sh \
  server web WEB.md CHANGELOG.md | tar -x -C "$TMP"
git rev-parse HEAD > "$TMP/mementos/COMMIT"
rm -f "$OUT"
(cd "$TMP" && zip -qr -X "$OLDPWD/$OUT" mementos)
# Comprobación: nada de claves ni restos de compilación.
if unzip -l "$OUT" | grep -Eiq 'node_modules/|/dist/|\.jks|\.keystore|\.env$|local\.properties'; then
  echo "El zip lleva ficheros que no debe" >&2; exit 1
fi
if unzip -p "$OUT" | grep -Eaq 'BEGIN [A-Z ]*PRIVATE KEY|ghp_[A-Za-z0-9]{20}|github_pat_[A-Za-z0-9_]{20}|GOCSPX-'; then
  echo "El zip parece llevar una clave" >&2; exit 1
fi
echo "$OUT ($(du -h "$OUT" | cut -f1)) · commit $(cat "$TMP/mementos/COMMIT" | cut -c1-7)"
