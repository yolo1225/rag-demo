# 构建阶段
FROM node:20-alpine AS builder

# 接收构建参数
ARG VITE_WS_URL=http://localhost:9092
ENV VITE_WS_URL=${VITE_WS_URL}

WORKDIR /app

# 复制package.json
COPY package*.json ./

# 安装依赖
RUN npm ci

# 复制源代码
COPY . .

# 构建应用
RUN npm run build

# 运行阶段（使用Nginx）
FROM nginx:alpine

# 复制构建好的文件到Nginx目录
COPY --from=builder /app/dist /usr/share/nginx/html

# 复制自定义Nginx配置
COPY nginx.conf /etc/nginx/conf.d/default.conf

# 暴露端口
EXPOSE 80

# 启动Nginx
CMD ["nginx", "-g", "daemon off;"]
