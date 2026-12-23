// SPDX-License-Identifier: LicenseRef-Mocha-1.0
import java.util.Properties

plugins {
    id("com.android.application")
    kotlin("plugin.compose")
}

val signingProperties =
    Properties().apply {
        val propertiesFile = file("${System.getProperty("user.home")}/.gradle/gradle.properties")
        if (propertiesFile.isFile) propertiesFile.inputStream().use(::load)
    }

fun getSecretProperty(key: String): String? =
    System.getenv(key)?.takeIf { it.isNotBlank() }
        ?: (project.findProperty(key) as? String)?.takeIf { it.isNotBlank() }
        ?: signingProperties.getProperty(key)

val audioDir =
    rootProject.file(
        providers.gradleProperty("foundationAudioDir").getOrElse("vendor/foundation-audio")
    )
val bellVersionName = providers.gradleProperty("bellVersionName").get()
val bellVersionCode = providers.gradleProperty("bellVersionCode").get().toInt()
val bellVersionSuffix = providers.gradleProperty("bellVersionSuffix").orElse("").get()
val fullBellVersionName = bellVersionName + bellVersionSuffix

check(Regex("\\d+\\.\\d+\\.\\d+").matches(bellVersionName)) {
    "bellVersionName must be a stable major.minor.patch version: $bellVersionName"
}

check(bellVersionCode in 1..2_100_000_000) {
    "bellVersionCode must be between 1 and 2100000000: $bellVersionCode"
}

check(
    bellVersionSuffix.isEmpty() || Regex("-[0-9A-Za-z][0-9A-Za-z.-]*").matches(bellVersionSuffix)
) {
    "bellVersionSuffix must be empty or a hyphen-prefixed version suffix: $bellVersionSuffix"
}

android {
    namespace = "com.mocharealm.bell"
    compileSdk = 37
    defaultConfig {
        applicationId = "com.mocharealm.bell"
        minSdk = 33
        targetSdk = 37
        versionCode = bellVersionCode
        versionName = fullBellVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk {
            abiFilters +=
                providers
                    .gradleProperty("bell.abis")
                    .orElse("arm64-v8a")
                    .get()
                    .split(",")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    buildFeatures { compose = true }
    buildTypes {
        getByName("debug") {
            matchingFallbacks += listOf("release")
        }
        getByName("release") {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        create("performance") {
            initWith(getByName("release"))
            isDebuggable = false
            matchingFallbacks += listOf("release")
        }
    }
    sourceSets["main"].apply {
        jniLibs.srcDir(audioDir.resolve("jniLibs"))
        assets.srcDir(audioDir.resolve("build/generated/audioAssets"))
    }
    androidResources { noCompress += listOf("lpd", "tflite") }
    packaging {
        jniLibs.useLegacyPackaging = false
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warning += "MissingTranslation"
    }

    signingConfigs {
        val sFile = getSecretProperty("RELEASE_STORE_FILE")
        val sPassword = getSecretProperty("RELEASE_STORE_PASSWORD")
        val kAlias = getSecretProperty("RELEASE_KEY_ALIAS")
        val kPassword = getSecretProperty("RELEASE_KEY_PASSWORD")

        if (sFile != null && sPassword != null && kAlias != null && kPassword != null) {
            val releaseSigning =
                create("release") {
                    val keystoreFile = rootProject.file(sFile)
                    if (keystoreFile.exists()) {
                        storeFile = keystoreFile
                        storePassword = sPassword
                        keyAlias = kAlias
                        keyPassword = kPassword
                    } else {
                        logger.warn("Keystore file not found at: ${keystoreFile.absolutePath}")
                    }
                    enableV1Signing = true
                    enableV2Signing = true
                    enableV3Signing = true
                    enableV4Signing = true
                }
            buildTypes.getByName("release").signingConfig = releaseSigning
            buildTypes.getByName("debug").signingConfig = releaseSigning
            buildTypes.getByName("performance").signingConfig = releaseSigning
        }
    }
}

tasks.register("writeBellVersionMetadata") {
    val metadataFile = layout.buildDirectory.file("outputs/bell-version.properties")
    val buildCommit = providers.gradleProperty("bellBuildCommit").orElse("unknown")
    inputs.property("versionName", fullBellVersionName)
    inputs.property("versionCode", bellVersionCode)
    inputs.property("commit", buildCommit)
    outputs.file(metadataFile)
    doLast {
        val output = metadataFile.get().asFile
        output.parentFile.mkdirs()
        output.writeText(
            "versionName=$fullBellVersionName\n" +
                "versionCode=$bellVersionCode\n" +
                "commit=${buildCommit.get()}\n"
        )
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(project(":core:data"))
    implementation(project(":glasmio-scaffold"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.coroutines.android)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.koin.core)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.ktor3)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.uiautomator)
    androidTestImplementation(libs.ktor.client.okhttp)
    androidTestImplementation(libs.ktor.client.mock)
    androidTestImplementation(libs.coroutines.android)
}
