# 内置浏览器与分享

`ui/activity/WebViewActivity.java` 是工程的内置浏览器页面，同时承载 ShareSDK 的一键分享入口。布局为 `activity_webview.xml`，进度条控件是 `widget/ProgressWebView`。

## 1. 入参

`init()` 从 Intent extras 读取：

| 键 | 用途 |
|---|---|
| `url` | 要加载的地址，为空则 `finish()` |
| `title` | Toolbar 标题；为空时用 `mWebView.getTitle()` |

`getExtras()` 为空或读取抛异常时都 `e.printStackTrace(); finish();`，属于防御式写法（见 `CRASH_AND_EXCEPTIONS.md`）。

## 2. WebSettings 配置

`initView()` 中逐项设置：

```java
settings.setRenderPriority(WebSettings.RenderPriority.HIGH);
settings.setSupportMultipleWindows(true);
settings.setJavaScriptEnabled(true);
settings.setSavePassword(false);
settings.setJavaScriptCanOpenWindowsAutomatically(true);
settings.setMinimumFontSize(settings.getMinimumLogicalFontSize() + 8);
settings.setAllowFileAccess(false);
settings.setTextSize(WebSettings.TextSize.NORMAL);
```

要点：
- `setJavaScriptEnabled(true)` 但**没有** `addJavascriptInterface()`，即没有向 JS 暴露 Java 对象，这降低了 `SECURITY.md` 中提到的 JS 接口风险。
- `setAllowFileAccess(false)` 关闭了 file 协议访问。
- `setSavePassword(false)` 不让 WebView 保存密码。
- `setSupportMultipleWindows(true)` 与 `setJavaScriptCanOpenWindowsAutomatically(true)` 组合允许 JS 弹新窗口；`WebSettings` 没有设置 `setSupportZoom` 等项。

注意：`setAllowFileAccessFromFileURLs` 与 `setAllowUniversalAccessFromFileURLs` 没有被显式设置（默认 false）。`SECURITY.md` 要求新增页面时显式关闭这两项。

## 3. 客户端与导航

- `MyWebViewClient.shouldOverrideUrlLoading()`：所有链接都在当前 WebView 内 `loadUrl(url)`，返回 true 不交给系统浏览器。
- `onPageStarted` / `onPageFinished`：维护 `isLoading` 标志（源码中该标志未被其他逻辑读取）。
- `onBackPressed()`：`isLoading = false` 后，若 `mWebView.canGoBack()` 则 `goBack()`，否则 `finish()`。
- `onDestroy()`：`removeAllViews()`、`destroy()`（try/catch）、置空引用，避免 WebView 泄漏。

## 4. 分享

Toolbar 右侧按钮（`ib_toolbar_more`）触发 `showShare()`：

- `ShareSDK.initSDK(this)`
- `OnekeyShare` 配置 `disableSSOWhenAuthorize()`、`setTitle(mWebView.getTitle())`、`setTitleUrl(mUrl)`、`setText("哇，这家伙做的高仿微信跟真的一样耶")`、`setUrl(mUrl)`、`setSite(...)`、`setSiteUrl(mUrl)`
- `oks.show(this)` 打开分享面板

分享文案是硬编码字符串，见 `I18N.md` 关于中文硬编码的说明。

## 5. 自定义控件

`widget/ProgressWebView` 继承 `WebView`，配合 `drawable/progressbar_webview.xml` 显示加载进度。`WIDGETS.md` 列出了它与其他 6 个自定义 View。

## 6. 相关文档

- `SECURITY.md`：WebView 的安全要求
- `THIRD_PARTY.md`：ShareSDK 的 jar 来源
- `PERMISSIONS.md`：网络与存储权限
