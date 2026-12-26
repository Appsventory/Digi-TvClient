plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.appsventory.digiapps.digitv"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.appsventory.digiapps.digitv"
        minSdk = 23
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        aidl = true
        compose = true
        buildConfig = true
    }
    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/LICENSE",
                "/META-INF/LICENSE.txt",
                "/META-INF/NOTICE",
                "/META-INF/NOTICE.txt"
            )
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.tv.foundation)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.tvprovider)

    // Coil

    implementation("io.coil-kt.coil3:coil-compose:3.2.0")
    implementation("io.coil-kt.coil3:coil-network-okhttp:3.2.0")
    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.1")

    // ===== FFmpeg audio extension (AC3 / EAC3 / DTS / MP2) =====
    // TIDAK tersedia di Maven Central — Google sengaja tidak publish extension ini
    // karena lisensi codec (Dolby AC3/EAC3, DTS). Harus build manual dari source:
    //   1. Clone https://github.com/androidx/media3
    //   2. Install Android NDK (r26+) & ikuti libraries/decoder_ffmpeg/README.md
    //      -> jalankan build_ffmpeg.sh untuk target armeabi-v7a (sesuai CPU TT01) + arm64-v8a
    //   3. Hasil build ada di libraries/decoder_ffmpeg/src/main/jni/ffmpeg/android-libs/
    //   4. Copy folder "decoder_ffmpeg" itu jadi module lokal :media3-decoder-ffmpeg
    //      di settings.gradle.kts, lalu uncomment baris di bawah:
    // implementation(project(":media3-decoder-ffmpeg"))
    //
    // Kode player (VideoPlayer.kt) sudah siap pakai extension ini otomatis via
    // DefaultRenderersFactory.setExtensionRendererMode(EXTENSION_RENDERER_MODE_ON) —
    // dia deteksi class FFmpeg lewat reflection saat runtime. Kalau module di atas
    // belum di-attach, tidak error — cuma fallback ke decoder audio bawaan device
    // (yang biasanya TIDAK bisa AC3/EAC3/DTS di TV box murah seperti TT01).
    implementation(libs.androidx.compose.foundation)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}