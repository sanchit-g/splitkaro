# Node only builds the app. What it produces is static files, so what ships is nginx.
FROM node:22-slim AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:1.30-alpine
RUN apk add --no-cache openssl
COPY nginx/site.conf.template /etc/nginx/templates/default.conf.template
COPY nginx/security-headers.conf /etc/nginx/security-headers.conf
COPY nginx/tls-sync.sh /usr/local/bin/tls-sync
# Scripts here run before nginx starts.
COPY nginx/start-tls.sh /docker-entrypoint.d/30-start-tls.sh
RUN chmod +x /usr/local/bin/tls-sync /docker-entrypoint.d/30-start-tls.sh
COPY --from=build /app/dist /usr/share/nginx/html

# Only ${DOMAIN} is filled in from the environment; nginx's own $variables are left alone.
ENV NGINX_ENVSUBST_FILTER=^DOMAIN$
EXPOSE 80 443
