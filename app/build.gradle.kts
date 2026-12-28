import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
}

val keystorePath = providers.environmentVariable("KEYSTORE_PATH")
    .orElse(providers.gradleProperty("KEYSTORE_PATH"))
    .orNull
    ?.takeIf { it.isNotBlank() }
val keystorePassword = providers.environmentVariable("KEYSTORE_PASSWORD")
    .orElse(providers.gradleProperty("KEYSTORE_PASSWORD"))
    .orNull
val releaseKeyAlias = providers.environmentVariable("KEY_ALIAS")
    .orElse(providers.gradleProperty("KEY_ALIAS"))
    .orNull
val releaseKeyPassword = providers.environmentVariable("KEY_PASSWORD")
    .orElse(providers.gradleProperty("KEY_PASSWORD"))
    .orNull

val keystoreFile = keystorePath?.let { file(it) }
if (keystoreFile != null && !keystoreFile.exists()) {
    logger.warn("KEYSTORE_PATH '{}' does not exist; falling back to debug signing for release builds.", keystorePath)
}

val hasReleaseSigning = keystoreFile != null &&
    keystoreFile.exists() &&
    !keystorePassword.isNullOrEmpty() &&
    !releaseKeyAlias.isNullOrEmpty() &&
    !releaseKeyPassword.isNullOrEmpty()

android {
    namespace = "com.pixel.classicsearch"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.pixel.classicsearch"
        minSdk = 31 // Android 12+ (Material You / Monet dynamic colors)
        targetSdk = 37
        versionCode = 33
        versionName = "2.1.0"
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = keystoreFile
                storePassword = keystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        checkReleaseBuilds = true
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity.ktx)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)

    testImplementation(libs.junit)
}
