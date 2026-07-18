# ============================================================
# Stage 1: Maven build
# 注意：如果 Docker Hub 无法访问，请将以下镜像替换为本地 Harbor 地址，例如：
#   192.168.x.x:30500/library/maven:3.9-eclipse-temurin-17
# ============================================================
FROM maven:3.9-eclipse-temurin-17 AS maven_build

COPY pom.xml /tmp/
COPY src     /tmp/src/
WORKDIR /tmp/

# 使用阿里云 Maven 镜像加速依赖下载
RUN mkdir -p /root/.m2 && \
    echo '<settings><mirrors><mirror><id>aliyun</id><mirrorOf>central</mirrorOf><url>https://maven.aliyun.com/repository/central</url></mirror></mirrors></settings>' \
    > /root/.m2/settings.xml && \
    mvn package -DskipTests

# ============================================================
# Stage 2: Runtime
# 注意：如果 Docker Hub 无法访问，请将以下镜像替换为本地 Harbor 地址，例如：
#   192.168.x.x:30500/library/eclipse-temurin:17-jre
# ============================================================
FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=maven_build /tmp/target/demo-mcp-server.jar /app/demo-mcp-server.jar

EXPOSE 8000

CMD ["java", "-Dserver.port=8000", "-jar", "/app/demo-mcp-server.jar"]
