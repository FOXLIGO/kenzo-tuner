import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
}

val versionTag: String = (project.findProperty("versionName") as String?)?.removePrefix("v") ?: "1.0.0"
val verCode: Int = (project.findProperty("versionCode") as String?)?.toIntOrNull() ?: 1

android {
    namespace = "com.kenzo.tuner"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.kenzo.tuner"
        minSdk = 26
        targetSdk = 27
        versionCode = verCode
        versionName = versionTag
    }

    signingConfigs {
        create("release") {
            val envKeystore = System.getenv("SIGNING_KEYSTORE_PATH")
            val envStorePass = System.getenv("KEY_STORE_PASSWORD")
            val envAlias = System.getenv("KEY_ALIAS")
            val envKeyPass = System.getenv("KEY_PASSWORD")

            if (!envKeystore.isNullOrBlank() && file(envKeystore).exists()) {
                storeFile = file(envKeystore)
                storePassword = envStorePass
                keyAlias = envAlias
                keyPassword = envKeyPass
            } else {
                val localProps = Properties()
                val localFile = rootProject.file("signing.properties")
                if (localFile.exists()) {
                    FileInputStream(localFile).use { localProps.load(it) }
                    val path = localProps.getProperty("storeFile")
                    if (!path.isNullOrBlank() && rootProject.file(path).exists()) {
                        storeFile = rootProject.file(path)
                        storePassword = localProps.getProperty("storePassword")
                        keyAlias = localProps.getProperty("keyAlias")
                        keyPassword = localProps.getProperty("keyPassword")
                    }
                }
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            val relConfig = signingConfigs.getByName("release")
            if (relConfig.storeFile != null) {
                signingConfig = relConfig
            }
        }
        debug {
            isMinifyEnabled = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    packaging {
        resources {
            excludes += listOf("META-INF/**", "kotlin/**", "DebugProbesKt.bin")
        }
    }

    lint {
        disable += listOf("ExpiredTargetSdkVersion")
    }
}

dependencies {
    // Zero external dependencies — pure native Android SDK (< 1 MB APK)
}
