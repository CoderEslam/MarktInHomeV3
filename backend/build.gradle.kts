plugins {
    java
    id("org.springframework.boot") version "4.2.1"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.doubleclick"
version = "0.0.1"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(17)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-webmvc")
    implementation("org.springframework.boot:spring-boot-starter-data-jpa")
    implementation("org.springframework.boot:spring-boot-starter-security")
    implementation("org.springframework.boot:spring-boot-starter-validation")
    implementation("org.springframework.boot:spring-boot-starter-websocket")
    implementation("org.springframework.boot:spring-boot-starter-flyway")
    implementation("org.flywaydb:flyway-mysql")
    implementation("com.google.firebase:firebase-admin:9.12.0")
    runtimeOnly("org.mariadb.jdbc:mariadb-java-client")
    implementation("org.jsoup:jsoup:1.24.1")
    implementation("org.springdoc:springdoc-openapi-starter-webmvc-ui:3.3.1")

    testImplementation("org.springframework.boot:spring-boot-starter-webmvc-test")
    testImplementation("org.springframework.boot:spring-boot-starter-security-test")
    testImplementation("org.awaitility:awaitility")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
    useJUnitPlatform()
    // A zone that is not UTC, so the time-zone tests (SchemaIT, DashboardIT) catch a UTC slip on any machine.
    systemProperty("user.timezone", "Africa/Cairo")
}

tasks.bootRun {
    systemProperty("spring.profiles.active", "dev")
}
