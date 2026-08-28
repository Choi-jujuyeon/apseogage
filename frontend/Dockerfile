# 멀티스테이지 — 운영 이미지에 Node 를 남기지 않는다.
FROM node:24-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build

FROM nginx:1.27-alpine
ENV TZ=Asia/Seoul
RUN apk add --no-cache tzdata curl && \
    cp /usr/share/zoneinfo/Asia/Seoul /etc/localtime && \
    echo "Asia/Seoul" > /etc/timezone

COPY --from=build /app/dist /usr/share/nginx/html

# nginx.conf 는 이미지에 굽지 않고 Compose 에서 볼륨으로 마운트한다.
# 설정을 고칠 때마다 이미지를 다시 빌드하지 않기 위해서다.
