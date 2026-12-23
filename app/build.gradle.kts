plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

val signingKeyNames = listOf("TL_KEYSTORE_PATH", "TL_KEYSTORE_PASSWORD", "TL_KEY_ALIAS", "TL_KEY_PASSWORD")
fun signingKey(name: String): String? = (findProperty(name) as String?)?.takeIf { it.isNotBlank() }
val missingSigningKeys = signingKeyNames.filter { signingKey(it) == null }

android {
    namespace = "com.github.terminallauncher"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.github.terminallauncher"
        minSdk = 26
        targetSdk = 37
        versionCode = 3
        versionName = "1.0.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        compose = true
    }

    // Release signing comes from ~/.gradle/gradle.properties, outside the repo; debug and tests never need it
    if (missingSigningKeys.isEmpty()) {
        signingConfigs {
            create("release") {
                storeFile = file(signingKey("TL_KEYSTORE_PATH")!!)
                storePassword = signingKey("TL_KEYSTORE_PASSWORD")
                keyAlias = signingKey("TL_KEY_ALIAS")
                keyPassword = signingKey("TL_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (missingSigningKeys.isEmpty()) signingConfig = signingConfigs.getByName("release")
        }
        debug {
            // https://developer.android.com/studio/test/coverage-report
            enableUnitTestCoverage = true
            enableAndroidTestCoverage = true
        }
    }

    lint {
        // Lint's spell checker is English: Italian command names read as typos
        disable += "Typos"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2026.06.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.10.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    debugImplementation("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    // JVM unit tests run the JSON codecs; the android.jar stub of org.json throws
    testImplementation("org.json:json:20240303")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test:runner:1.7.0")
}

// Never an unsigned release by accident: the release build stops and names what is missing
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    doFirst {
        if (missingSigningKeys.isNotEmpty()) {
            throw GradleException(
                "release signing: add ${missingSigningKeys.joinToString()} to ~/.gradle/gradle.properties",
            )
        }
    }
}
