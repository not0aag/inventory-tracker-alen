FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/stockpilot-all.jar /app/stockpilot.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/stockpilot.jar"]
CMD ["serve", "--port", "8080", "--demo"]
