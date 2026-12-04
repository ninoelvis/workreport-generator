plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.workreport.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.workreport.app"
        // 最低支持 Android 12 (API 31)
        // 原因：v1.7.0 起底部导航栏改为液态玻璃，需要 RenderEffect（API 31+）做背景模糊；
        //       低于 Android 12 没有这个 API，做不出真玻璃，只能半透明降级。
        minSdk = 31
        targetSdk = 34
        // ── 正式版 v2.2.0：versionCode = 42 ──
        // 已发布的正式版 v2.1.2 是 41 → 42 才能**直接覆盖安装**，
        // 装完之后旧数据（Room 历史报告、草稿、敏感词、模板、SAF 目录授权）全部原样保留。
        // Beta 测试版是独立包名（com.workreport.app.beta），versionCode 在下面 androidComponents 里单设。
        versionCode = 42
        versionName = "2.2.0"

        // Beta 开关：正式版为 false，beta 构建为 true。
        //
        // Beta 版用**独立包名**（com.workreport.app.beta），
        // 所以数据、数据库、文件、SAF 授权、通知全部与正式版隔离，
        // 两个 App 可以同时装在手机上，互不覆盖、互不影响。
        buildConfigField("boolean", "WR_BETA", "false")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        create("release") {
            // 签名证书与历史版本保持一致，保证可直接覆盖安装。
            // 证书路径按优先级依次尝试：环境变量 WR_KEYSTORE → 工程内 keystore/ → 工程上一级 keystore/。
            // 用「存在性」判断而不是直接取第一个，避免环境变量指向失效路径时构建失败。
            val keystoreCandidates = listOfNotNull(
                System.getenv("WR_KEYSTORE"),
                "keystore/release.keystore",
                "../keystore/release.keystore",
            )
            storeFile = keystoreCandidates
                .map { file(it) }
                .firstOrNull { it.exists() }
                ?: file("keystore/release.keystore")
            storePassword = System.getenv("WR_KEYSTORE_PASS") ?: "workreport2026"
            keyAlias = System.getenv("WR_KEY_ALIAS") ?: "workreport"
            keyPassword = System.getenv("WR_KEY_PASS") ?: "workreport2026"
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("release")
        }

        // ── Beta 测试版 ──
        //
        // ⚠️ 目的：装到手机上试新功能时，**完全不影响已装的正式版**。
        //
        //  - applicationIdSuffix = ".beta" → 包名 com.workreport.app.beta
        //    Android 按包名隔离一切：数据目录、Room 库、SharedPreferences、
        //    通知、定时任务、SAF 授权，全部独立；两个图标并存，可同时使用。
        //  - 用**同一张证书**签名 → 以后出 beta2 能直接覆盖升级 beta1。
        //  - versionNameSuffix → 桌面与「关于」页能一眼认出是测试版。
        create("beta") {
            initWith(getByName("release"))
            matchingFallbacks += listOf("release")
            applicationIdSuffix = ".beta"
            versionNameSuffix = "-beta14"
            // ⚠️ versionCode 只能在 defaultConfig / productFlavor 里直接设，
            //    buildType 里写会报 Unresolved reference —— beta 的 versionCode 在下面的
            //    androidComponents 里单独覆盖（beta14 = 55，新 beta 从 56 起）。
            buildConfigField("boolean", "WR_BETA", "true")
            signingConfig = signingConfigs.getByName("release")
        }
    }

    // ── Beta 测试版的 versionCode 单独设 ──
    //
    // 包名不同（com.workreport.app.beta）→ 两边的数据、数据库、SAF 授权完全隔离，
    // 但**必须用同一张证书签名**，才能覆盖升级上一版 beta（草稿不丢）。
    // beta14 = 55 → 下一个 beta 用 56（必须比之前所有 beta 都大）。
    androidComponents {
        onVariants(selector().withBuildType("beta")) { variant ->
            variant.outputs.forEach { output ->
                output.versionCode.set(56)
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
        isCoreLibraryDesugaringEnabled = false
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        // 「关于」页要显示版本号，直接读 BuildConfig.VERSION_NAME，避免手写死
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "/META-INF/DEPENDENCIES",
                "/META-INF/*.kotlin_module",
                "DebugProbesKt.bin",
            )
        }
        // AGP 在 minSdk ≥ 28 时默认把 DEX 以「不压缩」方式打进 APK，
        // 下载体积会涨到 3 倍多（12 MB → 44 MB）。
        // 这里强制压缩 DEX：APK 体积回到 12 MB 上下，下载快得多；
        // 代价只是安装时多一步解压，忽略不计。
        dex {
            useLegacyPackaging = true
        }
    }

    // 导出文件名含中文，保留 UTF-8
    androidResources {
        noCompress += listOf()
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    debugImplementation(libs.androidx.ui.tooling)

    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.documentfile)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.okhttp)
    implementation(libs.zip4j)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
}
