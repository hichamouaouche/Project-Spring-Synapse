# Front Angular : compilation Node puis service statique Nginx.
FROM node:24-alpine AS build
WORKDIR /src
COPY angular-front/package*.json ./
RUN npm ci --no-audit --no-fund
COPY angular-front/ ./
RUN npx ng build

FROM nginx:1.27-alpine
COPY docker/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist/angular-front/browser /usr/share/nginx/html
