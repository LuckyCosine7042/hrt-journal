# hrt＆Journal

**hrt＆Journal** 是基于 Journal Android Multilingual 11.9 的本地 Android 应用，用于记录体验、物质摄入和长期 HRT。日记和健康记录保存在设备上，无需注册账号。

[下载 Android APK](https://github.com/LuckyCosine7042/hrt-journal/releases/latest) · [从 0.1.0 开始的更新日志](CHANGELOG.md)

## 主要功能

- **日志与统计**：记录体验、摄入、评分和定时笔记，从时间线、日历和统计页回顾记录。
- **物质时间线**　默认将同次体验中的物质叠加到一条时间轴上；点选物质可按它的时长独立查看。双指缩放、水平拖动，或使用加减和方向按钮调整范围；点「适应曲线」回到全貌。自定义物质可填写半衰期和达峰时间（小时），预览并保存单次摄入的相对曲线。
- **物质库**：按分类浏览物质，也可以查看全部、搜索或添加自定义物质。部分物质详情提供主观体验、问答与参考资料的原文链接。HRT 药物和抗抑郁药与其他物质使用相同的摄入记录和提醒流程。
- **用药提醒**：为物质设置定时通知，记录服药确认和历史。
- **HRT 长期记录**：在底栏查看用药记录、计划、化验和库存。HRT 摄入与日志共用记录。浓度趋势可查看模型估算和已录入的化验结果。
- **激素换算**：换算常用激素单位，并查看最近一次雌二醇和总睾酮实测值及采样时间，与适用的参考范围对照。
- **本地备份和恢复**：可导入兼容的 Journal 11.9 日记备份，包含 HRT 附加数据的备份需要口令加密。
- **多语言与显示设置**：支持简体中文、繁体中文和英语，提供浅色、深色及关闭界面动效的选项。
- **自定义壁纸**　从「设置 → 偏好设置 → 外观」选择照片作为六个主页面的背景，也可以随时移除。照片只保存在本机。

浓度曲线是模型估算。解读化验结果时，请结合检验报告所列参考区间与医生建议。

## 构建

用 Android Studio 打开仓库根目录并安装 Android SDK API 37。应用最低支持 Android 8.0（API 26）。工程自带 Gradle Wrapper，构建已在 Android Studio 附带的 JDK 上验证。实际依赖版本见 [Gradle 版本目录](gradle/libs.versions.toml)。

在 Windows PowerShell 中运行：

```powershell
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:testDebugUnitTest :core:security:testDebugUnitTest
```

Debug APK 生成在 `app/build/outputs/apk/debug/app-debug.apk`，应用 ID 为 `org.localjournal.mobile`。自行构建时，签名一致的 APK 才能覆盖安装。

## 应用更新

从 2.5.0 起，应用在启动时和后台约每 12 小时检查公开版本清单。发现新版会通过当前网络下载 APK，核对 SHA-256、版本、应用标识和签名。打开应用或点更新通知即可进入系统安装确认。首次使用时 Android 可能要求允许此应用安装更新。「设置 → 应用更新」可关闭自动检查和下载，也可手动检查。旧版也可以直接[下载安装包](https://github.com/LuckyCosine7042/hrt-journal/releases/latest/download/app-debug.apk)覆盖安装。

维护者每次提高 `versionCode`、提交并推送 `main` 后，可在具备原调试签名的电脑上运行以下发布命令。脚本会构建 APK、检查签名、上传到 GitHub Releases，然后更新只包含版本信息和校验值的公开清单。

```powershell
.\scripts\Publish-DebugUpdate.ps1
```

## 共同创作者

- [Yakutori872](https://github.com/Yakutori872) · 提供主观体验资料包，整理体验报告、问答及参考资料的索引。
- [LuckyCosine7042](https://github.com/LuckyCosine7042) · 项目仓库。
- **toyo** · 参与项目开发与维护。

## 上游与许可

本项目基于 Journal Android Multilingual 11.9。保留了 [上游介绍和作者署名](docs/UPSTREAM_11.9_README.md)及 [GPLv3 正文](COPYING)。物质资料、翻译和其他第三方内容的使用条件见 [数据来源与许可](docs/data-sources-and-licenses.md)。
