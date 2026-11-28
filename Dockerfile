FROM eclipse-temurin:17-jre-jammy
ARG MODULE
ARG REVISION
LABEL org.opencontainers.image.revision=$REVISION
WORKDIR /app
RUN if [ "$MODULE" = timetable-service ]; then apt-get update && apt-get install -y --no-install-recommends tesseract-ocr tesseract-ocr-chi-sim && rm -rf /var/lib/apt/lists/*; fi
COPY ${MODULE}/target/${MODULE}-0.1.0-SNAPSHOT.jar /app/service.jar
ENTRYPOINT ["java","-jar","/app/service.jar"]
