import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    id("com.android.kotlin.multiplatform.library")
}

kotlin {
    android {
        namespace = "com.mocharealm.accompanist.lyrics.ui"
        compileSdk = 37
        minSdk = 33
        compilerOptions { jvmTarget.set(JvmTarget.JVM_21) }
    }
    jvm()
    sourceSets {
        commonMain.dependencies {
            implementation(compose.animation)
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation(compose.components.uiToolingPreview)
            implementation(compose.components.resources)
            implementation(libs.coroutines.core)
            implementation(project(":accord-lyrics-core"))
            implementation("com.mocharealm.gaze:capsule:2.1.1-patch2")
        }
        jvmMain.dependencies {
            implementation(libs.icu4j)
        }
    }
}
