rootProject.name = "hyzor-morphe-patches"

pluginManagement {
    repositories {
        gradlePluginPortal()
        google()
    }
}

// Security floor for the Bouncy Castle that the Morphe and Android Gradle plugins pull in
// (GHSA-9pwp-9qqc-pr26, GHSA-574f-3g2m-x479). Keep in step with build.gradle.kts, and drop both
// once the plugins resolve 1.85 or later themselves.
buildscript {
    dependencies {
        constraints {
            listOf("bcprov", "bcpkix", "bcutil").forEach {
                classpath("org.bouncycastle:$it-jdk18on:1.85")
            }
        }
    }
}

plugins {
    id("software.morphe.patches") version "2.3.1"
}

configure<app.morphe.patches.gradle.SettingsExtension> {
    extensions {
        proguardFiles(rootProject.projectDir.resolve("extensions/proguard-rules.pro").toString())
    }
}
