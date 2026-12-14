buildscript {
    dependencies {
        // AGP 9 compiles Kotlin itself ("built-in Kotlin"); this pins the Kotlin
        // compiler to the same version as the Compose compiler plugin below.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:${libs.versions.kotlin.get()}")
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.room) apply false
}
