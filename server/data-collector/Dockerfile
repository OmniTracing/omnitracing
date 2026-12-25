FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY data-collector-web/target/omnitracing-data-collector.jar /app/app.jar
ENV JAVA_OPTS="-Xms96m -Xmx256m -XX:MaxMetaspaceSize=128m"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
