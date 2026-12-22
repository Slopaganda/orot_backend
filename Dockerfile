## 1단계: 빌드 (소스 코드 -> jar 파일)
# Java 25 개발 도구(SDK) 이미지에서 시작, build 단계
FROM eclipse-temurin:25-jdk AS build
# 컨테이너 안의 작업 폴더
WORKDIR /app

# 빌드 설정 파일 먼저 복사 (안 바뀌면 캐시를 재사용)
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
# 라이브러리 미리 내려받기
RUN ./gradlew dependencies --no-daemon

# 소스 코드 복사 후 실행 가능한 jar 만들기
COPY src ./src
RUN ./gradlew bootJar --no-daemon

## 2단계: 실행 (jar만 옮겨 담기)
# 실행에는 JRE만 있으면 돼서 이미지가 작아짐
FROM eclipse-temurin:25-jre
WORKDIR /app
# 한국 시간 사용 (기본값 UTC는 마감 시각이 9시간 어긋남)
ENV TZ=Asia/Seoul

# 관리자(root)가 아닌 전용 계정을 만들고, 첨부 파일 폴더의 주인으로 지정
RUN useradd --system --no-create-home app && mkdir uploads && chown app uploads

# 빌드 단계에서 만든 jar만 가져오기
COPY --from=build /app/build/libs/*.jar app.jar

# 이후부터 전용 계정으로 실행
USER app
# 이 앱이 쓰는 포트 표시
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]