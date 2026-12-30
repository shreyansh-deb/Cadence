import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File
import java.util.Properties

fun resolveGitHubCoordinates(projectRoot: File, fallbackOwner: String, fallbackRepo: String): Pair<String, String> {
    val rawUrl = runCatching {
        val process = ProcessBuilder("git", "remote", "get-url", "origin")
            .directory(projectRoot)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText().trim()
        if (process.waitFor() == 0 && output.isNotBlank()) output else null
    }.getOrNull() ?: runCatching {
        val gitConfig = File(projectRoot, ".git/config")
        if (!gitConfig.exists()) {
            null
        } else {
            val lines = gitConfig.readLines()
            val originIdx = lines.indexOfFirst { it.trim().equals("""[remote "origin"]""", ignoreCase = true) }
            if (originIdx >= 0) {
                lines.drop(originIdx + 1)
                    .takeWhile { !it.trim().startsWith("[") }
                    .firstOrNull { it.trim().startsWith("url") }
                    ?.substringAfter("=")
                    ?.trim()
            } else {
                null
            }
        }
    }.getOrNull()

    if (!rawUrl.isNullOrBlank()) {
        val regex = Regex("""github\.com[:/]([^/\s]+)/([^/\s]+?)(?:\.git)?/?$""")
        val match = regex.find(rawUrl.trim())
        if (match != null) {
            return match.groupValues[1] to match.groupValues[2]
        }
    }
    return fallbackOwner.trim() to fallbackRepo.trim()
}

fun escapeBuildConfig(value: String): String =
    value.replace("\\", "\\\\").replace("\"", "\\\"")

val (resolvedGitHubOwner, resolvedGitHubRepo) = resolveGitHubCoordinates(
    projectRoot = rootProject.projectDir,
    fallbackOwner = (findProperty("cadence.githubOwner") as? String).orEmpty(),
    fallbackRepo = (findProperty("cadence.githubRepo") as? String).orEmpty(),
)

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.cadence.routine"
    compileSdk = 35
    buildToolsVersion = "35.0.1"

    defaultConfig {
        applicationId = "com.cadence.routine"
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "1.4.2"

        buildConfigField("String", "GITHUB_OWNER", "\"${escapeBuildConfig(resolvedGitHubOwner)}\"")
        buildConfigField("String", "GITHUB_REPO", "\"${escapeBuildConfig(resolvedGitHubRepo)}\"")

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            val keystorePropsFile = rootProject.file("keystore.properties")
            if (keystorePropsFile.exists()) {
                val props = Properties().apply {
                    keystorePropsFile.inputStream().use { load(it) }
                }
                val storePath = props.getProperty("storeFile")
                if (!storePath.isNullOrBlank()) {
                    storeFile = rootProject.file(storePath)
                }
                storePassword = props.getProperty("storePassword")
                keyAlias = props.getProperty("keyAlias")
                keyPassword = props.getProperty("keyPassword")
            } else {
                initWith(getByName("debug"))
            }
            enableV2Signing = true
            enableV3Signing = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlin {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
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

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.generateKotlin", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.ui.text.google.fonts)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.dev.chrisbanes.haze)
    implementation(libs.dev.chrisbanes.haze.materials)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.google.material)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    debugImplementation(libs.androidx.compose.ui.tooling)
}
