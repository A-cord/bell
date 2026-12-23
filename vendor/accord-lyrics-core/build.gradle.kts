import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.kotlin.multiplatform.library")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    android {
        namespace = "com.mocharealm.accompanist.lyrics.core"
        compileSdk = 37
        minSdk = 33
        compilerOptions { jvmTarget.set(JvmTarget.JVM_21) }
    }
    jvm()
    sourceSets {
        commonMain.dependencies {
            implementation(libs.serialization.json)
        }
    }
}
