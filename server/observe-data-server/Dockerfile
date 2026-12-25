FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY core/target/observe-data-server.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java ${JAVA_OPTS:-} -jar /app/app.jar"]
