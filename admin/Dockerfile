# Builds the admin panel from the REPOSITORY ROOT, so ../shared is available.
# Railway: Root Directory = /   and   RAILWAY_DOCKERFILE_PATH = admin/Dockerfile
# Local:   docker build -f admin/Dockerfile --build-arg VITE_API_URL=https://your-api .
FROM node:22-alpine AS build
WORKDIR /repo
COPY shared ./shared
COPY admin/package.json admin/package-lock.json ./admin/
RUN cd admin && npm ci --no-audit --no-fund
COPY admin ./admin
# Vite bakes this into the browser bundle at build time.
ARG VITE_API_URL
ENV VITE_API_URL=$VITE_API_URL
RUN cd admin && npm run build

# Serve the static files; every unknown path falls back to index.html (single-page app routing).
FROM caddy:2-alpine
COPY --from=build /repo/admin/dist /srv
RUN printf ':{$PORT}\nroot * /srv\nencode gzip\nheader {\n  X-Content-Type-Options nosniff\n  X-Frame-Options DENY\n  Referrer-Policy strict-origin-when-cross-origin\n}\ntry_files {path} /index.html\nfile_server\n' > /etc/caddy/Caddyfile
ENV PORT=8080
EXPOSE 8080
