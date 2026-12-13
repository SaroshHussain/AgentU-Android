import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

fun buildConfigString(value: String): String =
    "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"")
        .replace("\r", "\\r").replace("\n", "\\n").replace("\t", "\\t") + "\""

val localAgentuConfig = providers.fileContents(rootProject.layout.projectDirectory.file("agentu.local.properties"))
    .asText.orElse("").map { contents ->
        Properties().apply { contents.reader().use { load(it) } }
    }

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

        val apiRoutes = mapOf(
            "AUTH_EXCHANGE" to "api/auth/exchange",
            "SESSION" to "api/auth/session",
            "SIGN_OUT" to "api/signout",
            "DASHBOARD" to "api/dashboard",
            "ASSIGNMENTS" to "api/assignments",
            "REFRESH_JOBS" to "api/jobs/sync",
            "REFRESH_CLASSROOM" to "api/sync",
            "GENERATE_NOTES" to "api/notes",
            "GENERATION_STATUS" to "api/notes/generation",
            "RETRY_DRIVE" to "api/notes/drive-retry",
        ).entries.joinToString(";") { (operation, path) -> "$operation=$path" }
        val googleScopes = listOf(
            "openid",
            "email",
            "profile",
            "https://www.googleapis.com/auth/gmail.readonly",
            "https://www.googleapis.com/auth/classroom.courses.readonly",
            "https://www.googleapis.com/auth/classroom.student-submissions.me.readonly",
            "https://www.googleapis.com/auth/classroom.courseworkmaterials.readonly",
            "https://www.googleapis.com/auth/classroom.announcements.readonly",
            "https://www.googleapis.com/auth/drive.file",
            "https://www.googleapis.com/auth/drive.readonly",
        ).joinToString(" ")
        val defaults = mapOf("agentuBackendRoutes" to apiRoutes, "agentuGoogleScopes" to googleScopes)
        mapOf(
            "BACKEND_URL" to "agentuBackendUrl",
            "BACKEND_ROUTES" to "agentuBackendRoutes",
            "GOOGLE_SERVER_CLIENT_ID" to "agentuGoogleServerClientId",
            "GOOGLE_SCOPES" to "agentuGoogleScopes",
        ).forEach { (field, property) ->
            val localValue = localAgentuConfig.map { it.getProperty(property, defaults[property].orEmpty()) }
            val value = providers.gradleProperty(property).orElse(localValue).get()
            buildConfigField("String", field, buildConfigString(value))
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
    implementation(libs.markwon.core)
    implementation(libs.markwon.tables)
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
