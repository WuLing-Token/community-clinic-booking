ARG DOCKER_REGISTRY=docker.m.daocloud.io/library/
FROM ${DOCKER_REGISTRY}maven:3.9-eclipse-temurin-17 AS build
ARG MAVEN_MIRROR=https://maven.aliyun.com/repository/public
WORKDIR /src

# 配置国内 Maven 镜像源（阿里云），加速依赖解析
RUN mkdir -p /root/.m2 && \
    printf '<settings><mirrors><mirror><id>cn-mirror</id><mirrorOf>*</mirrorOf><url>%s</url></mirror></mirrors></settings>\n' "$MAVEN_MIRROR" > /root/.m2/settings.xml

COPY pom.xml .
RUN mvn -B -q -DskipTests dependency:resolve dependency:resolve-plugins || true
COPY src ./src
RUN mvn -B -q -DskipTests package

FROM ${DOCKER_REGISTRY}eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /src/target/clinic-appointment-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-Duser.timezone=Asia/Shanghai", "-jar", "/app/app.jar"]
