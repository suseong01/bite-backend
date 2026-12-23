# 1단계: 빌드. 테스트는 MySQL 이 필요하므로 여기서 돌리지 않고 ./mvnw verify 로 확인한다
FROM eclipse-temurin:25-jdk AS build
WORKDIR /app

# 의존성만 먼저 받아 두면, 소스만 바뀌었을 때 다시 내려받지 않는다
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN sh ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN sh ./mvnw -B -q -Dmaven.test.skip=true package

# 2단계: 실행. JRE 와 jar 만 담는다
FROM eclipse-temurin:25-jre
WORKDIR /app

# LocalDateTime.now() 가 한국 시간으로 저장되도록 고정
ENV TZ=Asia/Seoul

RUN useradd --system --no-create-home bite
COPY --from=build /app/target/*.jar app.jar
USER bite

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
