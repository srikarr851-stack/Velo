import java.net.URL
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "com.velo.vault"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.velo.vault"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("debug") {
            // Debug-only key, committed so repeated debug installs retain the vault.
            storeFile = file("debug-keystore.p12")
            storePassword = "velo-debug"
            keyAlias = "velo-debug"
            keyPassword = "velo-debug"
            storeType = "PKCS12"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("debug")
        }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources {
        noCompress += "tflite"
    }
    packaging {
        resources {
            excludes += setOf(
                "META-INF/AL2.0",
                "META-INF/LGPL2.1",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE",
                "META-INF/LICENSE.txt",
                "META-INF/NOTICE",
                "META-INF/NOTICE.txt"
            )
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2025.12.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.17.0")
    implementation("androidx.activity:activity-compose:1.11.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.biometric:biometric:1.4.0")
    implementation("androidx.fragment:fragment-ktx:1.8.6")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.room:room-runtime:2.7.2")
    implementation("androidx.room:room-ktx:2.7.2")
    ksp("androidx.room:room-compiler:2.7.2")
    implementation("net.zetetic:sqlcipher-android:4.22.0@aar")
    implementation("androidx.sqlite:sqlite:2.7.0")
    implementation("androidx.sqlite:sqlite-framework:2.7.0")

    implementation("com.google.android.gms:play-services-mlkit-document-scanner:16.0.0")
    implementation("com.google.mlkit:text-recognition:16.0.1")
    implementation("com.google.mlkit:text-recognition-devanagari:16.0.1")
    implementation("com.google.mediapipe:tasks-text:0.10.29")
    implementation("com.google.mlkit:genai-prompt:1.0.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.10.2")

    testImplementation("junit:junit:4.13.2")
}

val useModelOutput = layout.projectDirectory.file("src/main/assets/universal_sentence_encoder.tflite")
tasks.register("downloadUseModel") {
    val expectedSha256 = "89ad3c74175dd8caa398cc22b657296d94302d20c525c12b58b29420f7249749"
    val modelUrl = "https://storage.googleapis.com/mediapipe-models/text_embedder/universal_sentence_encoder/float32/1/universal_sentence_encoder.tflite"
    inputs.property("modelSha256", expectedSha256)
    outputs.file(useModelOutput)
    outputs.upToDateWhen { false }
    doLast {
        val output = useModelOutput.asFile
        if (!output.exists()) {
            output.parentFile.mkdirs()
            val connection = URL(modelUrl).openConnection()
            connection.connectTimeout = 30_000
            connection.readTimeout = 120_000
            val bytes = connection.getInputStream().use { it.readBytes() }
            val actualSha256 = MessageDigest.getInstance("SHA-256")
                .digest(bytes)
                .joinToString("") { "%02x".format(it.toInt() and 0xff) }
            check(actualSha256 == expectedSha256) {
                "Universal Sentence Encoder checksum mismatch: $actualSha256"
            }
            output.writeBytes(bytes)
        }
        val existing = output.readBytes()
        val actualSha256 = MessageDigest.getInstance("SHA-256")
            .digest(existing)
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        check(actualSha256 == expectedSha256) {
            "Bundled Universal Sentence Encoder has an invalid checksum"
        }
        println("Velo: verified on-device Universal Sentence Encoder (${existing.size} bytes)")
    }
}
tasks.named("preBuild") {
    dependsOn("downloadUseModel")
}
