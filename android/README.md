# 安卓壳

一个 Activity + 一个全屏 WebView，加载 `app/src/main/assets/index.html`。
网页就是整个 App，改网页不用动这里。

## 目录

```
app/src/main/
├─ java/com/kejian/blank/MainActivity.java   壳：状态栏配色、文件选择、JS 对话框
├─ assets/index.html                         打包进去的网页（由根目录 index.html 复制）
└─ res/                                     图标、主题、应用名
```

## 构建

需要 **JDK 17** 和 **Android SDK 34**（`compileSdk 34`，`minSdk 24`）。

```bash
# Windows
build.bat

# 或者直接 gradle
gradle assembleDebug
```

产物：`app/build/outputs/apk/debug/app-debug.apk`

当前版本：`versionCode 13600` / `versionName 1.00`。

> 仓库路径含中文（`校院一站通`）时，AGP 会报 “project path contains non-ASCII characters”。
> 本项目已在 `gradle.properties` 里设置 `android.overridePathCheck=true`，实测可正常构建；
> 如果换到别的机器仍有问题，把 `android/` 复制到纯英文路径再构建。

## 权限 / 联网

- 只声明了 `android.permission.INTERNET`：只有打开「AI 直连」时才会发网络请求，其余功能完全离线
- `usesCleartextTraffic="true"`：允许连本地 http 模型服务（如 Ollama / LM Studio）
- WebView 已开 `allowUniversalAccessFromFileURLs` 与 mixed content，`file://` 页面可以直接 fetch https 接口

## 改完网页后

把根目录的 `index.html` 复制到 `app/src/main/assets/index.html`（Windows 下双击 `sync-web.bat`），再重新构建。

## 为什么用 WebView

不用写两套界面；网页就是唯一实现，桌面/手机/平板都一套代码。壳只负责：

- 状态栏跟页面同色
- 把 `<input type="file">` 接到系统文件选择器（区分图片 / docx）
- 允许 `file://` 页面直接 fetch https（AI 功能需要）
- 返回键先走网页历史
