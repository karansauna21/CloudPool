import java.util.Properties
import org.gradle.api.GradleException
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use(::load)
    }
}

fun signingValue(propKey: String, envKey: String): String? =
    keystoreProperties.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() }

val releaseStoreFilePath = signingValue("storeFile", "KEYSTORE_PATH")
val releaseStorePassword = signingValue("storePassword", "KEYSTORE_PASSWORD")
val releaseKeyAlias = signingValue("keyAlias", "KEY_ALIAS")
val releaseKeyPassword = signingValue("keyPassword", "KEY_PASSWORD")

val validateReleaseSigning = tasks.register("validateReleaseSigning") {
    group = "verification"
    description = "Fails cleanly when release signing credentials or keystore file are missing."
    doLast {
        val missing = mutableListOf<String>()
        if (releaseStoreFilePath.isNullOrBlank()) missing += "storeFile / KEYSTORE_PATH"
        if (releaseStorePassword.isNullOrBlank()) missing += "storePassword / KEYSTORE_PASSWORD"
        if (releaseKeyAlias.isNullOrBlank()) missing += "keyAlias / KEY_ALIAS"
        if (releaseKeyPassword.isNullOrBlank()) missing += "keyPassword / KEY_PASSWORD"

        if (missing.isNotEmpty()) {
            throw GradleException(
                "Release signing credentials are missing: ${missing.joinToString(", ")}. " +
                    "Provide them in root keystore.properties (gitignored) or environment variables.",
            )
        }
        val ksFile = rootProject.file(releaseStoreFilePath!!)
        if (!ksFile.exists() || !ksFile.isFile) {
            throw GradleException(
                "Release keystore file not found at: ${ksFile.absolutePath}",
            )
        }
    }
}

val githubOwner = (project.findProperty("cloudpool.github.owner") as? String)?.takeIf { it.isNotBlank() }
    ?: System.getenv("CLOUDPOOL_GITHUB_OWNER")?.takeIf { it.isNotBlank() }
    ?: "karansauna21"
val githubRepo = (project.findProperty("cloudpool.github.repo") as? String)?.takeIf { it.isNotBlank() }
    ?: System.getenv("CLOUDPOOL_GITHUB_REPO")?.takeIf { it.isNotBlank() }
    ?: "CloudPool"

android {
    namespace = "com.ksm.cloudpool"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ksm.cloudpool"
        minSdk = 26
        targetSdk = 36
        versionCode = 7
        versionName = "3.0.4"

        buildConfigField("String", "GITHUB_OWNER", "\"${githubOwner.replace("\"", "")}\"")
        buildConfigField("String", "GITHUB_REPO", "\"${githubRepo.replace("\"", "")}\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (!releaseStoreFilePath.isNullOrBlank() &&
            !releaseStorePassword.isNullOrBlank() &&
            !releaseKeyAlias.isNullOrBlank() &&
            !releaseKeyPassword.isNullOrBlank()
        ) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFilePath)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

tasks.configureEach {
    if (name in setOf("assembleRelease", "bundleRelease", "packageRelease", "preReleaseBuild")) {
        dependsOn(validateReleaseSigning)
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:designsystem"))
    implementation(project(":domain"))
    implementation(project(":data"))
    implementation(project(":feature:login"))
    implementation(project(":feature:home"))
    implementation(project(":feature:files"))
    implementation(project(":feature:drives"))
    implementation(project(":feature:player"))
    implementation(project(":feature:backup"))
    implementation(project(":feature:gallery"))
    implementation(project(":feature:transfers"))
    implementation(project(":feature:settings"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.biometric)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)

    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.okhttp)
}
