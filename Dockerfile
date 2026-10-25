# Etapa de build: usamos uma imagem com JDK 21 porque o projeto foi configurado para Java 21 no Gradle.
FROM eclipse-temurin:21-jdk-alpine AS build

# Definimos o diretório de trabalho dentro do container para organizar os arquivos do projeto.
WORKDIR /app

# Copiamos primeiro os arquivos do Gradle para aproveitar o cache de camadas quando o código muda.
COPY gradlew ./
COPY gradle ./gradle
COPY build.gradle settings.gradle ./

# Copiamos o código-fonte da aplicação para dentro do container.
COPY src ./src

# Garantimos permissão de execução no wrapper do Gradle e geramos o JAR sem rodar testes no build
RUN chmod +x gradlew && ./gradlew bootJar -x test --no-daemon

# Etapa de runtime: usamos uma imagem menor apenas com JRE para executar a aplicação.
FROM eclipse-temurin:21-jre-alpine

# Criamos o diretório de execução da aplicação.
WORKDIR /app

# Copiamos o JAR gerado na etapa de build para a imagem final.
COPY --from=build /app/build/libs/*.jar app.jar

# Expomos a porta padrão da aplicação Spring Boot.
EXPOSE 8080

# Inicia a aplicação respeitando a porta atribuída pelo Render ($PORT) ou 8080 como fallback,
# aplicando otimizações de arranque rápido da JVM para containers de baixo consumo de recursos (Render Free Tier)
ENTRYPOINT ["sh", "-c", "java ${JAVA_OPTS:--XX:TieredStopAtLevel=1 -XX:MaxRAMPercentage=75.0} -Dserver.port=${PORT:-8080} -jar /app/app.jar"]
