import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.util.Properties

// [INPUT]: 依赖根 build.gradle.kts 的版本目录（Android 应用、Compose、Roborazzi、JUnit 与 Robolectric）、版本目录中的 appVersionName，以及根目录可选文件 keystore.properties 与其中的 keystore 文件
// [OUTPUT]: Android 应用模块 :app（namespace 与 applicationId 均为 com.liyifan.oneamp，compileSdk 36，minSdk 26，targetSdk 36），versionCode 取本文件 appVersionCode，versionName 取 libs.versions.appVersionName，release 签名读 keystore.properties 缺失时回退 debug，开启 BuildConfig，单向依赖 :core，截图输出到 app/src/test/screenshots
// [POS]: 仓库唯一的 Android 模块。截图测试仅在 Roborazzi 任务下运行，普通单测排除，避免 Robolectric 初始化影响其他测试。appVersionCode 由 scripts/release.sh 递增，本文件是 versionCode 唯一来源。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

gradle.taskGraph.whenReady {
    val roborazziTaskPrefixes = listOf("recordRoborazzi", "verifyRoborazzi", "compareRoborazzi")
    val runsRoborazzi = allTasks.any { task -> roborazziTaskPrefixes.any { task.name.startsWith(it) } }
    tasks.withType<Test>().configureEach {
        filter {
            if (runsRoborazzi) {
                includeTestsMatching("com.liyifan.oneamp.ui.screenshots.ScreenshotTest")
            } else {
                excludeTestsMatching("com.liyifan.oneamp.ui.screenshots.ScreenshotTest")
            }
        }
    }
}

val appVersionCode = 10

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) {
        keystorePropertiesFile.inputStream().use { stream -> load(stream) }
    }
}
val releaseKeystoreFile = keystoreProperties.getProperty("storeFile")?.let { path -> rootProject.file(path) }
val hasReleaseKeystore = keystorePropertiesFile.exists() && releaseKeystoreFile?.exists() == true

android {
    namespace = "com.liyifan.oneamp"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.liyifan.oneamp"
        minSdk = 26
        targetSdk = 36
        versionCode = appVersionCode
        versionName = libs.versions.appVersionName.get()
    }

    signingConfigs {
        if (hasReleaseKeystore) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKeystore) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperties["robolectric.graphicsMode"] = "NATIVE"
                it.systemProperties["robolectric.pixelCopyRenderMode"] = "hardware"
                it.maxHeapSize = "2048m"
            }
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.test.ext.junit)
    testImplementation(libs.androidx.test.core.ktx)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}
