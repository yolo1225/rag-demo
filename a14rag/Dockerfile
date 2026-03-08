# 构建阶段
FROM maven:3.9-eclipse-temurin-21-alpine AS builder

WORKDIR /app

# 复制pom.xml和源代码
COPY pom.xml .
COPY src ./src

# 构建应用
RUN mvn clean package -DskipTests

# 运行阶段
FROM eclipse-temurin:21-jdk-alpine

WORKDIR /app

# 安装必要的工具
RUN apk add --no-cache curl

# 复制构建好的jar包
COPY --from=builder /app/target/*.jar app.jar

# 暴露端口
EXPOSE 8081 9092

# 运行应用
ENTRYPOINT ["java", "-jar", "app.jar"]
