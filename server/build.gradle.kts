plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
}

application {
    mainClass = "com.example.taskmanager.server.ApplicationKt"
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.ktor.server.call.id)
    implementation(libs.ktor.server.call.logging)
    implementation(libs.ktor.server.auth)
    implementation(libs.ktor.server.auth.jwt)
    implementation(libs.bouncycastle.prov)
    implementation(libs.exposed.core)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.java.time)
    implementation(libs.flyway.core)
    runtimeOnly(libs.flyway.database.postgresql)
    implementation(libs.postgresql)
    implementation(libs.hikari)
    implementation(libs.logback.classic)

    testImplementation(kotlin("test"))
    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.exposed.migration.jdbc)
}

tasks.test {
    // The integration tests need TEST_DATABASE_URL (set in the api container): see TestApp.
    testLogging {
        events("failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

// User administration and development data (DATABASE_URL must be set), e.g.
// `./gradlew :server:users --args="create carol@example.com secret-password Carol"`. See Users.kt.
tasks.register<JavaExec>("users") {
    group = "application"
    description = "Seeds development users and tasks, creates users, and changes roles."
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass = "com.example.taskmanager.server.UsersKt"
}
