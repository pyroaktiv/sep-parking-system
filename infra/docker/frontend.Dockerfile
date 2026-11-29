# Zajednički Dockerfile za veb frontende: build Vite aplikacije, pa nginx koji je služi preko HTTPS-a
# i prosleđuje /api na backend svog sistema (isti origin, pa kolačić SameSite=Strict radi bez CORS-a).
#   docker build -f infra/docker/frontend.Dockerfile --build-arg APP=parking/frontend .
FROM node:20-alpine AS build
ARG APP
WORKDIR /src
COPY shared/ui-theme shared/ui-theme
COPY ${APP}/package.json ${APP}/package-lock.json* ${APP}/
RUN cd ${APP} && npm ci --no-audit --no-fund
COPY ${APP} ${APP}
RUN cd ${APP} && npm run build && cp -r dist /dist

FROM nginx:1.27-alpine
COPY --from=build /dist /usr/share/nginx/html
COPY infra/docker/nginx-frontend.conf.template /etc/nginx/templates/default.conf.template
