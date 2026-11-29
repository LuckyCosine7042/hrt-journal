# 技术栈和许可证

本机 Android Studio 的 product-info 记录版本 AI-262.10968.63.2622.16975389；其 JBR 为 25.0.4。另有 Oracle JDK 8、16、17、21，命令行 PATH 默认指向 16。本工程构建验证选用 JDK 21.0.4，Java／Kotlin 目标 17。Android SDK 已安装 android-37.0 和 Build Tools 36.0.0。应用 minSdk 26、compileSdk/targetSdk 37。

本机原有 AGP 8.13.2 与 Gradle 8.13 缓存，配套 Android API 范围未覆盖已安装的 37.0。采用稳定 AGP 9.2.0 与其指定 Gradle 9.4.1；AGP 内置 Kotlin，构建脚本显式对齐 Kotlin Gradle 插件与 Compose 编译器 2.3.10。KSP 2.3.6。Compose BOM 管理运行库，编译器与 Kotlin 对齐。使用稳定 Navigation Compose，避免继承旧项目 alpha 导航依赖。[AGP 兼容表](https://developer.android.com/build/releases/agp-9-2-0-release-notes) · [Compose 编译器](https://developer.android.com/develop/ui/compose/compiler) · [Compose BOM](https://developer.android.com/develop/ui/compose/bom)

## Wrapper 来源

由本机 Gradle 8.13 官方分发版的 wrapper 任务在独立暂存目录生成引导脚本和 JAR。引导 JAR 的 SHA-256 为 81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f，已和 Gradle 8.13 官方清单比对。目标发行包为 services.gradle.org 的 gradle-9.4.1-bin.zip，Wrapper 强制校验 SHA-256 2ab2958f2a1e51120c326cad6f385153bb11ee93b3c216c5fccebfdfbb7ec6cb。不使用原工程 Wrapper。 [Gradle 官方校验表](https://gradle.org/release-checksums/)

## 直接依赖登记

| 用途 | 坐标或插件 | 配置版本 | 上游许可 |
|---|---|---|---|
| 构建 | Gradle、com.android.application、com.android.library | 9.4.1、9.2.0 | Apache-2.0（内含第三方声明另核） |
| 编译 | org.jetbrains.kotlin:kotlin-gradle-plugin、org.jetbrains.kotlin.plugin.compose、com.google.devtools.ksp | 2.3.10、2.3.10、2.3.6 | Apache-2.0 |
| UI／设备测试 | androidx.compose:compose-bom、androidx.compose.ui:ui、androidx.compose.material3:material3、androidx.compose.ui:ui-test-junit4 | BOM 2025.10.01，受 BOM 约束的模块无独立覆盖 | Apache-2.0 |
| 页面、导航、状态 | androidx.activity:activity-compose、androidx.navigation:navigation-compose、androidx.lifecycle:lifecycle-runtime-compose | 1.11.0、2.9.5、2.9.4 | Apache-2.0 |
| 存储 | androidx.room:room-runtime、androidx.room:room-compiler | 2.8.4 | Apache-2.0 |
| 协程 | org.jetbrains.kotlinx:kotlinx-coroutines-android | 1.10.2 | Apache-2.0 |
| 单元测试 | junit:junit | 4.13.2 | EPL-1.0 |
| 设备测试 | androidx.test:runner、androidx.test.ext:junit | 1.7.0、1.3.0 | Apache-2.0 |

加密使用 Android/JCA API，当前没有第三方加密依赖。直接库的许可依据为 [AndroidX](https://github.com/androidx/androidx)、[Kotlin](https://github.com/JetBrains/kotlin)、[KSP](https://github.com/google/ksp)、[协程](https://github.com/Kotlin/kotlinx.coroutines)、[JUnit 4](https://github.com/junit-team/junit4/blob/main/LICENSE-junit.txt)。正式分发时按实际制品补齐传递依赖、NOTICE 和对应源码义务。版本声明与实际已完成验证请结合 PROJECT_STATUS 阅读。
