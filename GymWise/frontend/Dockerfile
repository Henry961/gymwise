FROM node:22-alpine AS build
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM caddy:alpine
COPY --from=build /app/dist/frontend/browser /srv
RUN printf ":{\$PORT:80} {\n  root * /srv\n  encode gzip zstd\n  @apk path *.apk\n  header @apk Content-Type \"application/vnd.android.package-archive\"\n  header @apk Content-Disposition \"attachment; filename=GymWise.apk\"\n  try_files {path} /index.html\n  file_server\n}\n" > /etc/caddy/Caddyfile
EXPOSE 80
CMD ["caddy", "run", "--config", "/etc/caddy/Caddyfile", "--adapter", "caddyfile"]

