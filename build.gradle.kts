buildscript {
    dependencies {
        // AGP Kotlin'i kendisi getirir; Compose eklentisiyle aynı sürümde kalsın diye sabitliyoruz.
        classpath(libs.kotlin.gradle.plugin)
    }
}

plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.kotlin.compose) apply false
}