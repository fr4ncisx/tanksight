FROM oven/bun:1.5.0-alpine@sha256:7e147893b5d516a55e86dddb9e2613c9ff255533f43d88ae870f5fc86e897645 AS builder
WORKDIR /workspace
COPY package.json bun.lock ./
RUN --mount=type=cache,id=bun-cache,target=/root/.bun/install/cache bun install --frozen-lockfile
COPY index.html tsconfig.json vite.config.ts ./
COPY public ./public
COPY src ./src
ARG VITE_SITE_URL=https://tanksight.localhost
ENV VITE_SITE_URL=$VITE_SITE_URL
RUN bun run build

FROM nginx:1.31.0-alpine@sha256:2f07d83bf561b506400dc183b1b2003803e39efbd22451f848adaba14d28c7c7
RUN rm -f /etc/nginx/conf.d/default.conf \
    && sed -i -E \
        -e '/^[[:space:]]*user[[:space:]]+/d' \
        -e 's|pid[[:space:]]+/run/nginx\.pid;|pid /tmp/nginx.pid;|g' \
        -e 's|error_log[[:space:]]+/var/log/nginx/error\.log|error_log /dev/stderr|g' \
        -e 's|access_log[[:space:]]+/var/log/nginx/access\.log|access_log /dev/stdout|g' \
        /etc/nginx/nginx.conf
COPY --chmod=0444 nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=builder /workspace/dist /usr/share/nginx/html
RUN chmod -R a+rX /usr/share/nginx/html
USER 101:101
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --retries=5 --start-period=10s CMD ["sh", "-c", "wget -qO- http://127.0.0.1:8080/healthz | grep -q ok"]
ENTRYPOINT ["nginx", "-g", "daemon off;"]
