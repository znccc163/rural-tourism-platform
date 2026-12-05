# 阶段 1：使用 Maven + 阿里云加速镜像打包 Spring Boot
FROM maven:3.8.8-eclipse-temurin-8 AS builder
WORKDIR /build
COPY settings-docker.xml /root/.m2/settings.xml
COPY pom.xml .
RUN mvn -B dependency:go-offline
COPY src ./src
RUN mvn -B clean package -DskipTests

# 阶段 2：轻量 JRE 8 运行镜像
FROM eclipse-temurin:8-jre-alpine
WORKDIR /app
ENV TZ=Asia/Shanghai
RUN mkdir -p /app/uploads
COPY --from=builder /build/target/*.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-Xms256m", "-Xmx512m", "-jar", "/app/app.jar"]
