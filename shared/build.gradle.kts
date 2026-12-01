import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.compose.multiplatform)
}

// TV1: mã truy cập Signaling Server (SIGNALING_TOKEN) gắn vào app lúc build, KHÔNG ghi trong code.
// Máy cá nhân: thêm damthoai.signalingToken=... vào ~/.gradle/gradle.properties.
// CI iOS: secret DAMTHOAI_SIGNALING_TOKEN. Để trống = app không gửi mã (máy chủ chưa bật mã vẫn vào được).
val signalingToken: String = ((findProperty("damthoai.signalingToken") as String?)
    ?: System.getenv("DAMTHOAI_SIGNALING_TOKEN") ?: "").trim()
require(signalingToken.matches(Regex("[A-Za-z0-9_\\-]*"))) {
    "damthoai.signalingToken chỉ được chứa chữ, số, dấu _ và -"
}
val generatedSecretsDir = layout.buildDirectory.dir("generated/damthoaiSecrets/kotlin")
val generateSignalingSecrets by tasks.registering {
    val token = signalingToken
    val outDir = generatedSecretsDir
    inputs.property("token", token)
    outputs.dir(outDir)
    doLast {
        val file = outDir.get().file("com/example/damthoai/network/SignalingSecrets.kt").asFile
        file.parentFile.mkdirs()
        file.writeText(
            "package com.example.damthoai.network\n\n" +
                "/** Sinh tự động lúc build từ shared/build.gradle.kts. Không sửa tay. */\n" +
                "internal object SignalingSecrets {\n" +
                "    const val TOKEN: String = \"$token\"\n" +
                "}\n"
        )
    }
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }

    // Framework "Shared" được nhúng vào app iOS (iosApp/). Chỉ build được trên macOS.
    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
        }
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets {
        commonMain.configure { kotlin.srcDir(generateSignalingSecrets) }
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            implementation(compose.ui)
            implementation(compose.components.resources)
            implementation(libs.kotlinx.coroutines.core)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.websockets)
            implementation(libs.multiplatform.settings)
            implementation(libs.atomicfu)
            implementation(libs.compose.ui.backhandler)
            implementation(compose.components.uiToolingPreview)
            implementation(libs.jb.lifecycle.viewmodel.compose)
            implementation(libs.jb.lifecycle.runtime.compose)
            implementation(libs.jb.navigation.compose)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(compose.uiTooling)
            implementation(libs.kotlinx.coroutines.android)
            implementation(libs.ktor.client.okhttp)
            implementation(libs.java.websocket)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
            implementation(libs.qrose)
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.example.damthoai.resources"
}

android {
    namespace = "com.example.damthoai.shared"
    compileSdk = 36
    defaultConfig {
        minSdk = 24
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
