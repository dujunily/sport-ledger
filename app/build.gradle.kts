plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.dongzhang.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "cn.yiweiqiu.sportledger"
        minSdk = 26
        targetSdk = 35
        // 1.0.0 = 第一个对外发布的正式版：看板、喝水、同步、提醒都齐了，
        // 之后就是 1.x 的小步迭代。versionCode 从 100 起，给 1.0.0 之后留出空间
        versionCode = 111
        versionName = "1.0.11"
        resourceConfigurations += listOf("zh", "en")
    }

    buildTypes {
        release {
            // 发布包：R8 混淆 + 资源压缩，与课时簿同一套。
            // 不开的话 material-icons-extended 的全量图标资源会原样打进来，包体 12 MB；
            // 开完约 2 MB。规则见 proguard-rules.pro（data/sync/update/core 与枚举不改名）。
            isMinifyEnabled = true
            isShrinkResources = true
            isDebuggable = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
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
        // 应用内更新要拿本机 versionCode 跟云端比
        buildConfig = true
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/DEPENDENCIES")
    }

    lint {
        abortOnError = false
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.10.01")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("dev.chrisbanes.haze:haze:1.1.1")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")

    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")

    // 坚果云 WebDAV 备份：只要 PUT/GET/HEAD/MKCOL，用 OkHttp 直接发请求
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // 云端快照序列化：与课时簿同一套（json + gzip）
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")

    // 同步兜底：每 6 小时拉一次
    implementation("androidx.work:work-runtime-ktx:2.9.1")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
