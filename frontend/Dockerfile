ARG DOCKER_REGISTRY=docker.m.daocloud.io/library/
FROM ${DOCKER_REGISTRY}node:22-alpine AS build
ARG NPM_REGISTRY=https://registry.npmmirror.com
WORKDIR /src
COPY package.json package-lock.json* ./
RUN npm config set registry "$NPM_REGISTRY" && \
    (npm ci --no-audit --no-fund || npm install --no-audit --no-fund)
COPY . .
RUN npm run build

FROM ${DOCKER_REGISTRY}nginx:1.27-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/dist /usr/share/nginx/html
EXPOSE 80
