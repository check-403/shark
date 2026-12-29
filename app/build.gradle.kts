import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val keystorePropsFile = listOf(
    rootProject.file("keystore.properties"),
    rootProject.file("keystore/keystore.properties")
).firstOrNull { it.exists() }
val hasReleaseKeystore = keystorePropsFile != null
val keystoreProps = Properties().apply {
    if (keystorePropsFile != null) keystorePropsFile.inputStream().use { load(it) }
}
if (!hasReleaseKeystore) {
    logger.lifecycle(
        "未找到 keystore.properties，release 将回退使用默认 debug 签名" +
            "（正式发布请参考 keystore.properties.example）"
    )
}

android {
    namespace = "com.sharkledger.app"
    compileSdk = 34

    signingConfigs {
        if (keystorePropsFile != null) {
            create("release") {
                val rawStoreFile = keystoreProps.getProperty("storeFile")
                    ?.takeIf { it.isNotBlank() }
                    ?: error("${keystorePropsFile.path} 缺少 storeFile 配置")
                val resolvedStoreFile = listOf(
                    rootProject.file(rawStoreFile),
                    rootProject.file("keystore/$rawStoreFile")
                ).firstOrNull { it.exists() }
                    ?: error("找不到签名库文件：$rawStoreFile（已在项目根目录与 keystore/ 下查找）")
                storeFile = resolvedStoreFile
                storePassword = keystoreProps.getProperty("storePassword")
                    ?.takeIf { it.isNotBlank() }
                    ?: error("${keystorePropsFile.path} 缺少 storePassword 配置")
                keyAlias = keystoreProps.getProperty("keyAlias")
                    ?.takeIf { it.isNotBlank() }
                    ?: error("${keystorePropsFile.path} 缺少 keyAlias 配置")
                keyPassword = keystoreProps.getProperty("keyPassword")
                    ?.takeIf { it.isNotBlank() }
                    ?: error("${keystorePropsFile.path} 缺少 keyPassword 配置")
            }
        }
    }

    defaultConfig {
        applicationId = "com.sharkledger.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 2
        versionName = "1.1.0"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions { jvmTarget = "17" }

    buildFeatures { compose = true }

    composeOptions { kotlinCompilerExtensionVersion = "1.5.8" }

    packaging {
        resources.excludes += setOf(
            "/META-INF/{AL2.0,LGPL2.1}",
            "META-INF/DEPENDENCIES",
            "DebugProbesKt.bin"
        )
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.7.0")
    implementation("androidx.activity:activity-compose:1.8.2")

    implementation(platform("androidx.compose:compose-bom:2024.02.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.navigation:navigation-compose:2.7.7")
    implementation("androidx.biometric:biometric:1.1.0")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    testImplementation("junit:junit:4.13.2")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
