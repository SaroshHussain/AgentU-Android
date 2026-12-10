plugins {
    alias(libs.plugins.android.application)
}

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
        .replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t") + "\""

android {
    namespace = "com.agentu.app"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.agentu.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        mapOf(
            "BACKEND_URL" to "agentuBackendUrl",
            "BACKEND_ROUTES" to "agentuBackendRoutes",
            "GOOGLE_SERVER_CLIENT_ID" to "agentuGoogleServerClientId",
            "GOOGLE_SCOPES" to "agentuGoogleScopes",
        ).forEach { (field, property) ->
            buildConfigField("String", field, buildConfigString(providers.gradleProperty(property).orElse("").get()))
        }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        javaCompileOptions {
            annotationProcessorOptions {
                arguments["room.schemaLocation"] = file("schemas").absolutePath
            }
        }
    }

    buildFeatures {
        viewBinding = true
        buildConfig = true
    }

    buildTypes {
        release {
            optimization {
                enable = true
                packageScope = setOf("androidx.**", "kotlin.**", "kotlinx.**")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    implementation(libs.recyclerview)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.gson)
    implementation(libs.google.auth)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    implementation(libs.firebase.messaging)
    implementation(libs.core.splashscreen)
    implementation(libs.lifecycle.livedata)
    implementation(libs.lifecycle.viewmodel)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}
