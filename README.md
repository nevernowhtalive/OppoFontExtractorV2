# OPPO 字体提取器 V2.0（Android 项目源码）

适配目标：OPPO Reno PCAM00 / ColorOS 11.1 / Android 11。

## 功能
- 请求 Android 11 的“所有文件访问权限”，扫描共享存储中可访问的文件。
- 列出 TTF、OTF 字体文件及 ZIP、ITZ、THEME、APK 等候选主题包。
- 支持通过系统文件选择器导入单个字体/主题压缩包。
- 从 ZIP 压缩包中提取 TTF/OTF，并保存到用户选择的文件夹。

## 重要限制
Android 11 会限制普通应用访问其他应用的私有目录，尤其是 `/Android/data` 和 `/Android/obb`。即使授予“所有文件访问权限”，也不能保证读取 OPPO 主题商店的私有缓存。本版本不会绕过系统权限，也不承诺解密 OPPO 专有/加密格式。RAR、专有主题包当前只列为候选文件，不会解析。

## 编译
使用 Android Studio 打开本目录，安装 Android SDK Platform 35 和 Android Gradle Plugin 所需组件，然后 Build > Build Bundle(s) / APK(s) > Build APK(s)。生成的 APK 通常位于 `app/build/outputs/apk/debug/app-debug.apk`。

本交付环境没有 Android SDK/Gradle 构建环境，因此交付的是项目源码 ZIP，不是已经编译、真机验证的 APK。
