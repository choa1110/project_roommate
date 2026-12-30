FROM amazoncorretto:21 AS build
WORKDIR /src
COPY gradle gradle
COPY settings.gradle build.gradle ./
COPY src src
# The minimal Corretto image lacks xargs, which the gradlew shell script requires.
RUN java -classpath gradle/wrapper/gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain --no-daemon bootJar
RUN cp build/libs/*.jar app.jar && java -Djarmode=tools -jar app.jar extract --destination /app

# Train CDS in the same JDK and directory as runtime. No live services or real credentials.
WORKDIR /app
RUN JWT_SECRET="$(head -c 64 /dev/urandom | base64 | tr -d '\n')" \
    GOOGLE_CLIENT_ID=offline.invalid GOOGLE_CLIENT_SECRET=unused DB_PASSWORD=unused \
    java -XX:ActiveProcessorCount=2 -XX:TieredStopAtLevel=1 -Xmx300m \
    -Dspring.context.exit=onRefresh -Dspring.main.lazy-initialization=true \
    -Dspring.datasource.url=jdbc:postgresql://127.0.0.1:1/training \
    -Dspring.jpa.hibernate.ddl-auto=none -Dspring.jpa.properties.hibernate.boot.allow_jdbc_metadata_access=false \
    -Dspring.flyway.enabled=false -Dserver.address=127.0.0.1 -Dserver.port=0 \
    -XX:ArchiveClassesAtExit=trained.jsa -jar app.jar && chmod 444 trained.jsa

FROM amazoncorretto:21
WORKDIR /app
COPY --from=build /app/ ./
USER 10001
ENTRYPOINT ["java","-Xshare:auto","-XX:SharedArchiveFile=trained.jsa","-jar","app.jar"]
