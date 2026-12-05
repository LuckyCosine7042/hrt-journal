# hrt＆Journal for iOS

原生 SwiftUI 工程，功能基准为 Android 1.9.0。最低系统为 iOS 18。工程使用系统 TabView、日期卡片缩放转场、Swift Charts、触感反馈和本地通知。在 iOS 26 上由系统为标准导航组件提供 Liquid Glass。

## 构建

在 Mac 上用符合 App Store 当前 SDK 要求的 Xcode 打开 `HrtJournal.xcodeproj`，选择 HrtJournal 方案。可先构建模拟器版本，再在 Signing & Capabilities 里设置开发团队和 App Store 分配用的 Bundle ID。

```sh
xcodebuild -project HrtJournal.xcodeproj -scheme HrtJournal \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

本地数据保存在应用沙盒，写入使用 iOS 文件保护，并排除在自动设备备份之外。用户可主动导出带独立口令的加密备份。导入目前支持 Android Journal JSON、JENC1 口令备份及 iOS JIOS1 备份，先显示合并范围，再原子写入。Android 计划、库存和偏好暂未迁移。测试时使用合成样本。

## 已实现

- 体验记录、摄入、定时笔记、评分、收藏、搜索及基础统计。
- 默认叠加的摄入时间线，单指读时、缩放和平移、自定义物质相对时间曲线。
- 从日志关联 HRT 摄入、记录化验、查询化验趋势和换算 E2／T 单位。
- 自定义物质、每天的本地提醒、深浅色主题和加密备份。
- 用户提供的应用图标、简繁中文及英文界面。

## 上架前验证

核对 Android 物质库、相互作用规则、成就、HRT 药代模型与计划库存的移植边界及分发许可。用 Xcode 和 iPhone 验证构建、动效、导入样本、通知和无障碍。现有 Android 算法与 Android 资料来源见仓库的许可证和数据来源说明。iOS 源码按 GPL-3.0-only 维护，App Store 分发许可需单独核对。
