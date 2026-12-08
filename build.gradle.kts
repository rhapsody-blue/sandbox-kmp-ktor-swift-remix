plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.kotlin.serialization) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.ktlint)
}

// ktlint for every module and the Gradle scripts: `./gradlew ktlintCheck` / `ktlintFormat`
// (`make lint-kotlin` / `make format-kotlin`). Rules come from .editorconfig.
val ktlintVersion = libs.versions.ktlint.get()

allprojects {
    apply(plugin = "org.jlleitschuh.gradle.ktlint")
    configure<org.jlleitschuh.gradle.ktlint.KtlintExtension> {
        version = ktlintVersion
    }
}
