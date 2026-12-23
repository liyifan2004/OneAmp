import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// [INPUT]: 依赖根 build.gradle.kts 的版本目录（kotlin.jvm 插件与 JUnit）
// [OUTPUT]: 纯 Kotlin JVM 模块 :core，提供 GainPolicy、BoostSettings、BoostSettingsCodec 的编译与单测
// [POS]: 仓库唯一的领域模型模块。:app 单向依赖它；模块内禁止任何 Android 依赖。
// [PROTOCOL]: 变更时更新此头部，然后检查 CLAUDE.md
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(libs.junit)
}
