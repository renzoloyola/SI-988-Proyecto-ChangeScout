import java.util.Properties
import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val localProperties = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.isFile) {
        file.inputStream().use(::load)
    }
}

fun configValue(name: String, default: String = ""): String {
    return providers.gradleProperty(name)
        .orElse(providers.environmentVariable(name))
        .orElse(localProperties.getProperty(name, default))
        .get()
}

val marketplaceBackendUrl = configValue(
    name = "MARKETPLACE_BACKEND_URL",
    default = "https://changescout-backend.invalid/"
)
    .let { value ->
        val url = value.trim()
        if (url.endsWith("/")) url else "$url/"
    }
val supabaseUrl = configValue("SUPABASE_URL")
val supabaseAnonKey = configValue("SUPABASE_PUBLISHABLE_KEY", configValue("SUPABASE_ANON_KEY"))
val releaseStoreFile = configValue("RELEASE_STORE_FILE")
val releaseStorePassword = configValue("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = configValue("RELEASE_KEY_ALIAS")
val releaseKeyPassword = configValue("RELEASE_KEY_PASSWORD")

fun String.asBuildConfigString(): String {
    return "\"${replace("\\", "\\\\").replace("\"", "\\\"")}\""
}

android {
    signingConfigs {
        if (releaseStoreFile.isNotBlank()) {
            create("distribucion") {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }
    namespace = "com.app.changescout"
    compileSdk {
        version = release(36) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.app.changescout"
        minSdk = 24
        targetSdk = 36
        versionCode = 2
        versionName = "1.1"
        buildConfigField("boolean", "DEMO_MODE", "false")
        buildConfigField("boolean", "LOCAL_DEMO_LOGIN", "false")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            buildConfigField("String", "MARKETPLACE_BACKEND_URL", marketplaceBackendUrl.asBuildConfigString())
            buildConfigField("String", "SUPABASE_URL", supabaseUrl.asBuildConfigString())
            buildConfigField("String", "SUPABASE_ANON_KEY", supabaseAnonKey.asBuildConfigString())
        }
        create("pruebas") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".pruebas"
            versionNameSuffix = "-azure"
            matchingFallbacks += listOf("debug")
        }
        create("examen") {
            initWith(getByName("pruebas"))
            applicationIdSuffix = ".examen"
            versionNameSuffix = "-examen-u2"
            matchingFallbacks += listOf("debug")
        }
        create("demo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".demo"
            versionNameSuffix = "-demo"
            matchingFallbacks += listOf("debug")
            buildConfigField("boolean", "DEMO_MODE", "true")
            buildConfigField("boolean", "LOCAL_DEMO_LOGIN", "true")
            // La demostracion no usa servicios ni credenciales externos.
            buildConfigField("String", "MARKETPLACE_BACKEND_URL", "\"https://demo.invalid/\"")
            buildConfigField("String", "SUPABASE_URL", "\"\"")
            buildConfigField("String", "SUPABASE_ANON_KEY", "\"\"")
        }
        create("expo") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".expo"
            versionNameSuffix = "-expo"
            matchingFallbacks += listOf("debug")
            buildConfigField("boolean", "DEMO_MODE", "true")
            buildConfigField("boolean", "LOCAL_DEMO_LOGIN", "false")
            buildConfigField("String", "MARKETPLACE_BACKEND_URL", "\"https://demo.invalid/\"")
        }
        release {
            signingConfig = signingConfigs.findByName("distribucion")
            buildConfigField("String", "MARKETPLACE_BACKEND_URL", marketplaceBackendUrl.asBuildConfigString())
            buildConfigField("String", "SUPABASE_URL", supabaseUrl.asBuildConfigString())
            buildConfigField("String", "SUPABASE_ANON_KEY", supabaseAnonKey.asBuildConfigString())
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets.getByName("androidTest").assets.srcDir("$projectDir/schemas")
}

val verificarConfiguracionRelease by tasks.registering {
    doLast {
        val host = runCatching { URI(marketplaceBackendUrl).host }.getOrNull()
        check(marketplaceBackendUrl.startsWith("https://") && !host.isNullOrBlank() &&
            !host.endsWith(".invalid") && !host.contains("YOUR_APP")) {
            "Configura MARKETPLACE_BACKEND_URL con el servidor HTTPS verificado antes de generar release."
        }
        check(supabaseUrl.startsWith("https://") && supabaseAnonKey.isNotBlank() &&
            !supabaseUrl.contains("YOUR_PROJECT")) { "Configura Supabase antes de generar release." }
        check(!supabaseAnonKey.startsWith("sb_secret_")) { "La app solo admite una clave publica de Supabase." }
        check(releaseStoreFile.isNotBlank() && rootProject.file(releaseStoreFile).isFile &&
            releaseStorePassword.isNotBlank() && releaseKeyAlias.isNotBlank() && releaseKeyPassword.isNotBlank()) {
            "Configura RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS y RELEASE_KEY_PASSWORD. Conserva el certificado original."
        }
    }
}
tasks.matching { it.name == "preReleaseBuild" }.configureEach { dependsOn(verificarConfiguracionRelease) }

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.core)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    coreLibraryDesugaring(libs.desugar.jdk.libs)
    testImplementation(libs.junit)
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    testImplementation(libs.androidx.room.testing)
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    debugImplementation(libs.androidx.compose.ui.tooling)
}
