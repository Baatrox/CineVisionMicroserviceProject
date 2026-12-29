# Build from the repository root, like the other images:
#   docker build -f frontend/Dockerfile -t cinevision-frontend .

# Stage 1: test and build the React app
FROM node:22-alpine AS build
WORKDIR /src
# Copy the package files first: libraries are only installed again when
# these change
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
# With CI=true, tests run once and any code warning stops the build
ENV CI=true
RUN npm test && npm run build

# Stage 2: a small web server with only the finished files. This version of
# nginx does not run as root.
FROM nginxinc/nginx-unprivileged:1.28-alpine
COPY frontend/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /src/build /usr/share/nginx/html
EXPOSE 8080
