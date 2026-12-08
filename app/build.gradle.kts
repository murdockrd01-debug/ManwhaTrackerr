plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.manhwatracker.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.manhwatracker.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 117
        versionName = "5.46.0"
    }

    // Clave fija: así cada APK nuevo se instala encima del anterior sin desinstalar.
    signingConfigs {
        create("shared") {
            // En GitHub la llave llega por secretos (variables de entorno). Sin ellas se usa el archivo del repositorio.
            storeFile = file(System.getenv("KEYSTORE_PATH") ?: "manhwa.keystore")
            storePassword = System.getenv("KEYSTORE_PASSWORD") ?: "android"
            keyAlias = System.getenv("KEY_ALIAS") ?: "manhwa"
            keyPassword = System.getenv("KEY_PASSWORD") ?: "android"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("shared")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("shared")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
        freeCompilerArgs += "-Xcontext-parameters"
    }
    // El análisis "lint" de AGP 8.5 trae un Kotlin viejo y no puede leer las librerías nuevas; no es necesario para compilar.
    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
    // Varias librerías traen los mismos archivos de información (META-INF); se descartan los repetidos.
    packaging {
        resources {
            excludes += setOf("META-INF/versions/**", "META-INF/INDEX.LIST", "META-INF/DEPENDENCIES", "META-INF/LICENSE*", "META-INF/NOTICE*", "META-INF/*.kotlin_module", "META-INF/AL2.0", "META-INF/LGPL2.1")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.09.00")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.5")

    // Base de datos local
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Portadas
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Leer el backup de Komikku/Mihon (.tachibk = gzip + protobuf)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-protobuf:1.9.0")
    // Leer los repositorios de extensiones (índice en JSON)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")

    // Motor de extensiones (lo que Komikku/Mihon les prestan a las extensiones)
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json-okio:1.9.0")
    // 1.11.0 como Mihon: las extensiones nuevas se compilan contra esta versión (usan runBlockingK).
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("com.squareup.okhttp3:okhttp:5.3.0")
    implementation("com.squareup.okhttp3:okhttp-brotli:5.3.0")
    implementation("com.squareup.okhttp3:okhttp-zstd:5.3.0")
    implementation("com.squareup.okhttp3:okhttp-dnsoverhttps:5.3.0")
    implementation("org.jsoup:jsoup:1.21.1")
    implementation("uy.kohesive.injekt:injekt-core:1.16.1")
    implementation("io.reactivex:rxjava:1.3.8")
    implementation("androidx.preference:preference-ktx:1.2.1")
    // Motor de JavaScript para extensiones (package app.cash.quickjs.QuickJs, el que esperan)
    implementation("app.cash.quickjs:quickjs-android:0.9.2")
    // Revisar capítulos nuevos en segundo plano
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    // Leer texto de imágenes (en el teléfono, sin internet)
    implementation("com.google.mlkit:text-recognition:16.0.1")
    // Código QR para emparejar la sincronización por wifi: dibujar (zxing) y escanear (lector de Google, sin permiso de cámara).
    implementation("com.google.zxing:core:3.5.3")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")

    testImplementation("junit:junit:4.13.2")
}
