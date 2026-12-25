FROM eclipse-temurin:17-jre-jammy
WORKDIR /app
COPY observation-ai-service/target/observation-ai.jar /app/app.jar
ENV JAVA_OPTS="-Xms96m -Xmx256m -XX:MaxMetaspaceSize=128m"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
