plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.ksp)
    alias(libs.plugins.hilt)
}

import java.util.Properties

val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
// APK para publicar en GitHub: si existe .public_build con "1", se compila SIN ninguna clave ni dato privado
// (ni las claves iniciales ni el secreto de Trakt), pase lo que pase en local.properties.
val publicBuild: Boolean = rootProject.file(".public_build").let { it.exists() && it.readText().trim() == "1" }
val seedKeys: Boolean = !publicBuild && localProps.getProperty("seedKeys")?.trim()?.lowercase() == "true"
fun seed(name: String): String = if (seedKeys) localProps.getProperty(name) ?: "" else ""
fun privateProp(name: String): String = if (publicBuild) "" else localProps.getProperty(name)?.trim() ?: ""
val rdToken: String = seed("rdToken")
val subdlApiKey: String = seed("subdlApiKey")
val tmdbApiKey: String = seed("tmdbApiKey")
// Client ID de la aplicación «Pepino+» en Trakt. Va a la vista: es una app PKCE, sin secreto, y el ID solo no da acceso
// a ninguna cuenta. Se puede cambiar con traktClientId en local.properties o el secreto TRAKT_CLIENT_ID de GitHub.
val traktClientId: String = localProps.getProperty("traktClientId")?.trim()?.takeIf { it.isNotEmpty() }
    ?: "FyeM7E52FdBhe3SjxCpxJGlQb-Cx5_u9X2gxQaa25UU"
val traktClientSecret: String = privateProp("traktClientSecret")
val buildNumber: Int = (project.findProperty("buildNumber") as String?)?.toIntOrNull() ?: 1
// Llave de firma de Pepino+ (app/pepino.p12, cifrada): no está en el repositorio (es público); GitHub la escribe al
// compilar desde el secreto SIGNING_KEY_B64. Su contraseña la pone GitHub desde el secreto SIGNING_PASSWORD
// (o, en un ordenador, -PsigningPassword=...). Sin ella el APK de release sale sin firmar.
val signingPass: String? = System.getenv("SIGNING_PASSWORD")?.takeIf { it.isNotBlank() }
    ?: (project.findProperty("signingPassword") as String?)?.takeIf { it.isNotBlank() }
val traktRedirectUri: String = localProps.getProperty("traktRedirectUri")?.trim() ?: "urn:ietf:wg:oauth:2.0:oob"

android {
    namespace = "com.shieldstream.tv"
    compileSdk = 37

    defaultConfig {
        // Mismo identificador que el Pepino+ anterior: se instala encima de él y conserva su sistema de actualizaciones.
        applicationId = "com.suso.pepinoplus"
        minSdk = 26
        targetSdk = 35
        // Número de compilación de GitHub Actions (-PbuildNumber). Coincide con la etiqueta vN de la versión publicada.
        versionCode = buildNumber
        versionName = "2.$buildNumber"
        manifestPlaceholders["appLabel"] = "@string/app_name"

        buildConfigField("String", "RD_TOKEN", "\"$rdToken\"")
        buildConfigField("String", "SUBDL_API_KEY", "\"$subdlApiKey\"")
        buildConfigField("String", "TMDB_API_KEY", "\"$tmdbApiKey\"")
        buildConfigField("String", "TRAKT_CLIENT_ID", "\"$traktClientId\"")
        buildConfigField("String", "TRAKT_CLIENT_SECRET", "\"$traktClientSecret\"")
        buildConfigField("String", "TRAKT_REDIRECT_URI", "\"$traktRedirectUri\"")
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }

    signingConfigs {
        create("release") {
            storeFile = file("pepino.p12")
            storeType = "pkcs12"
            storePassword = signingPass
            keyAlias = "pepino"
            keyPassword = signingPass
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-pruebas"
            manifestPlaceholders["appLabel"] = "Pepino+ (pruebas)"
        }
        release {
            // R8: quita el código y los recursos que no se usan y optimiza el resto (ver proguard-rules.pro).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (signingPass != null) signingConfigs.getByName("release") else null
        }
        // Release-like performance testing without touching the stable app or enabling self-updates.
        // Shares the debug package/data, but is non-debuggable so AGP packages the baseline profile.
        create("benchmark") {
            initWith(getByName("release"))
            isDebuggable = false
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-benchmark"
            manifestPlaceholders["appLabel"] = "Pepino+ (benchmark)"
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:strings"))
    implementation(project(":core:domain"))
    implementation(project(":core:network"))
    implementation(project(":core:data"))
    implementation(project(":core:media"))
    implementation(project(":core:ui"))
    implementation(project(":feature:home"))
    implementation(project(":feature:details"))
    implementation(project(":feature:player"))
    implementation(project(":feature:settings"))

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.okhttp)
    implementation(libs.androidx.hilt.work)
    implementation(libs.androidx.tvprovider)
    implementation(libs.coil)
    implementation(files("libs/media3-decoder-av1-1.6.0.aar"))
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    ksp(libs.androidx.hilt.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.mockk)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
