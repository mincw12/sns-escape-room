plugins {
    java
    kotlin("jvm") version "2.3.21"
    kotlin("plugin.spring") version "2.3.21"
    id("org.springframework.boot") version "4.1.2"
    id("io.spring.dependency-management") version "1.1.7"
    kotlin("plugin.lombok") version "2.3.21"
}

group = "com.single"
version = "0.0.1-SNAPSHOT"
description = "열세 시 — SNS 방탈출"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

kotlin {
    compilerOptions {
        // Java 코드에서 넘어오는 @Nullable/@NonNull 어노테이션을 Kotlin 타입에 엄격하게 반영
        freeCompilerArgs.addAll("-Xjsr305=strict")
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("com.twelvemonkeys.imageio:imageio-webp:3.12.0")
    implementation("org.springframework.boot:spring-boot-starter-actuator")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    // 화면: 서버에서 HTML 템플릿 렌더링 (templates/*.html)
    implementation("org.springframework.boot:spring-boot-starter-thymeleaf")
    // 가입 인증 메일 (운영 prod 에서만 보낸다. 로컬은 화면에 인증번호를 보여 주는 데모 방식)
    implementation("org.springframework.boot:spring-boot-starter-mail")
    implementation("org.flywaydb:flyway-mysql")

    // Kotlin DTO 지원 (Jackson 3가 Kotlin data class를 JSON으로 변환할 수 있게)
    implementation("org.jetbrains.kotlin:kotlin-reflect")
    implementation("tools.jackson.module:jackson-module-kotlin")

    // JWT 생성·검증. Spring Security 7.1 이 내부에서 쓰는 것과 같은 버전 (Jackson 의존 없음)
    implementation("com.nimbusds:nimbus-jose-jwt:10.9.1")

    // Swagger UI: http://localhost:8080/swagger-ui/index.html
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.0")

    compileOnly("org.projectlombok:lombok")
    developmentOnly("org.springframework.boot:spring-boot-devtools")
    developmentOnly("org.springframework.boot:spring-boot-docker-compose")
    // contextLoads 가 compose.yaml 의 MySQL 로 앱 전체를 띄울 수 있게 테스트에도 넣는다
    // (developmentOnly 는 bootRun 에만 들어가서, 없으면 테스트가 DB 접속 정보를 못 받는다)
    testRuntimeOnly("org.springframework.boot:spring-boot-docker-compose")
    runtimeOnly("com.mysql:mysql-connector-j")
    annotationProcessor("org.projectlombok:lombok")
    testImplementation("org.springframework.boot:spring-boot-starter-actuator-test")
    testImplementation("org.springframework.boot:spring-boot-starter-data-jpa-test")
    testImplementation("org.springframework.boot:spring-boot-starter-flyway-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.springframework.boot:spring-boot-starter-validation-test")
    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testCompileOnly("org.projectlombok:lombok")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testAnnotationProcessor("org.projectlombok:lombok")
    testImplementation(kotlin("test"))
}

tasks.withType<Test> {
    useJUnitPlatform()
}
