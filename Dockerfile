# Mementos: servidor + web en un solo contenedor. La app de Android (app/) no entra aquí.
FROM node:26-alpine AS build
WORKDIR /src
COPY package.json package-lock.json ./
COPY server/package.json server/
COPY web/package.json web/
RUN npm ci --no-audit --no-fund
COPY server server
COPY web web
RUN npm run build && npm test && npm prune --omit=dev

FROM node:26-alpine
ENV NODE_ENV=production DATA_DIR=/data MUSICA_DIR=/musica PORT=3000 NODE_NO_WARNINGS=1
WORKDIR /app
COPY --from=build /src/package.json ./
COPY --from=build /src/node_modules node_modules
COPY --from=build /src/server/package.json server/
COPY --from=build /src/server/dist server/dist
COPY --from=build /src/web/dist web/dist
# ffmpeg: para escribir etiquetas en los archivos de música (solo se usa si montas la carpeta de música)
RUN apk add --no-cache ffmpeg
RUN rm -f server/dist/*.test.js && mkdir -p /data && chown node:node /data
USER node
EXPOSE 3000
VOLUME /data
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s CMD wget -qO- http://127.0.0.1:3000/api/version >/dev/null || exit 1
CMD ["node", "server/dist/index.js"]
