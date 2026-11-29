# 兼容性适配说明

本文记录项目当前的 SDK 基线、已经做过的版本适配，以及几个**已知会崩**的兼容性风险。升级前请先看完第 4 节。

## 1. 版本基线

| 项 | 值 | 出处 |
|---|---|---|
| `minSdkVersion` | 16（Android 4.1） | `app/build.gradle` |
| `targetSdkVersion` | 25（Android 7.1） | 同上 |
| `compileSdkVersion` | 25 | 同上 |
| `buildToolsVersion` | 25.0.2 | 同上 |
| Java 兼容级别 | 1.8（`sourceCompatibility` / `targetCompatibility`） | 同上 |
| `multiDexEnabled` | `true` | 同上 |
| ABI | `armeabi-v7a`、`arm64-v8a` | `abiFilters` |
| 混淆 | `minifyEnabled false` | 同上 |

`minSdk 16` 意味着要照顾到没有 ART、没有运行时权限、没有 Material 波纹的机器；`compileSdk 25` 意味着所有 support 库必须停在 25.3.1，任何 AndroidX 依赖都进不来（这也是 [THIRD_PARTY.md](THIRD_PARTY.md) 里 ButterKnife 只能停在 7.0.1 的原因）。

## 2. 已经做过的适配

### 2.1 分包（API 16~20）

`BaseApp extends MultiDexApplication`，`MyApp` 继承 `BaseApp`，`multiDexEnabled true`。这是 API 20 及以下唯一正确的分包方式 —— 若继承普通 `Application` 再手动 `MultiDex.install()`，必须在 `attachBaseContext` 里调用，漏了就会在启动时 `NoClassDefFoundError`。

### 2.2 运行时权限（API 23+）

权限申请集中在两处，用的是 **PermissionGen**（`kr.co.namee.permissiongen`），不是 RxPermissions：

| 位置 | 申请内容 |
|---|---|
| `SplashActivity.init()` | `READ_PHONE_STATE`、`ACCESS_FINE_LOCATION`、`ACCESS_COARSE_LOCATION`、`RECORD_AUDIO`、`CAMERA`、`WRITE_EXTERNAL_STORAGE`（6 项，一次申请完） |
| `TakePhotoActivity.init()` | `CAMERA`、`WRITE_EXTERNAL_STORAGE`、`RECORD_AUDIO`（进入拍照页前再校验一次） |

`BaseActivity` / `BaseFragmentActivity` 的 `onRequestPermissionsResult` 里有一处防坑处理：

```java
// grantResults is empty when the request is interrupted, and PermissionGen would treat that as all granted
if (grantResults.length > 0) {
    PermissionGen.onRequestPermissionsResult(this, requestCode, permissions, grantResults);
}
```

这是 PermissionGen 的已知缺陷（回调数组为空时误判为同意），不拦会导致权限被拒后仍继续执行相机、定位等逻辑而崩溃。

`AndroidManifest.xml` 里一共静态声明了 21 条权限，除了上面 6 条，还包括 `BLUETOOTH` / `BLUETOOTH_ADMIN`（融云语音）、`MODIFY_AUDIO_SETTINGS`、`VIBRATE`、`WAKE_LOCK`、`RECEIVE_BOOT_COMPLETED`、`GET_ACCOUNTS` / `MANAGE_ACCOUNTS`（ShareSDK 第三方登录）、`CHANGE_WIFI_STATE` / `ACCESS_WIFI_STATE` / `CHANGE_NETWORK_STATE`（定位与网络状态）、`GET_TASKS`、`WRITE_SETTINGS`。

### 2.3 状态栏与 AppBar

`BaseActivity.setupAppBarAndToolbar()`：

```java
if (mAppBar != null && Build.VERSION.SDK_INT > 21) {
    mAppBar.setElevation(10.6f);   // 5.0+ 才有 elevation，低版本设置无效
}
```

`SplashActivity` 用 `StatusBarUtil.setColor(this, UIUtils.getColor(R.color.black))` 染状态栏，这个工具类内部对 4.4（半透明）与 5.0+（全透明）分别处理，本身已经带了版本判断。

### 2.4 通知

项目**没有任何 `NotificationCompat` / `NotificationManager` 代码**，通知完全由融云 SDK 自己发。因此不存在 Android 8.0 的 `NotificationChannel` 适配问题 —— 但这也意味着渠道名、重要性都无法自定义，属于「靠 SDK 兜底」。

## 3. 权限与设备的硬性依赖

| 能力 | 缺权限/缺硬件时的表现 |
|---|---|
| 语音消息 | 无 `RECORD_AUDIO` 直接录不了，`AudioRecordManager` 会抛异常 |
| 拍照/选图 | 无 `CAMERA` 或 `WRITE_EXTERNAL_STORAGE` 时 `TakePhotoActivity` 停在权限弹窗 |
| 位置消息 | 无定位权限时选点页空白，`LocationClient` 不回调 |
| 扫一扫 | 无相机权限时黑屏 |
| 蓝牙耳机 | 无 `BLUETOOTH` 时融云语音走听筒 |

`abiFilters` 只保留 `armeabi-v7a` 与 `arm64-v8a`，**x86 模拟器装不上**（会报 `INSTALL_FAILED_NO_MATCHING_ABIS`）。要在模拟器上跑，临时改成 `abiFilters 'x86'` 或加一个 `x86` 分支。

## 4. 已知风险（重要）

### 4.1 `file://` URI 在 Android 7.0+ 会抛 `FileUriExposedException`

项目里多处用 `Uri.fromFile(...)`：

```java
// ui/presenter/SessionAtPresenter.java
Uri imageFileThumbUri  = Uri.fromFile(imageFileThumb);
Uri imageFileSourceUri = Uri.fromFile(imageFileSource);
Message fileMessage    = Message.obtain(mSessionId, mConversationType, FileMessage.obtain(Uri.fromFile(file)));

// util/FileOpenUtils.java
intent.setDataAndType(Uri.fromFile(f), "image/*");
```

`targetSdkVersion` 已经是 25（≥ 24），按官方规则，把 `file://` URI 通过 Intent 传给**其它应用**会直接抛 `FileUriExposedException`。受影响的是 `FileOpenUtils` 打开文件这一路；发给融云 SDK 的图片/文件因为不跨进程传 Intent，通常不触发，但依赖 SDK 内部实现，不能当作保证。

**修法**：`AndroidManifest.xml` 里加 `FileProvider`（`android:authorities="${applicationId}.fileprovider"`、`android:exported="false"`、`android:grantUriPermissions="true"`），配 `res/xml/file_paths.xml`，然后把 `Uri.fromFile(f)` 换成：

```java
FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".fileprovider", f);
```

并对目标 Intent 加 `FLAG_GRANT_READ_URI_PERMISSION`。注意 support 库的 `FileProvider` 是 `android.support.v4.content.FileProvider`，不要误引 AndroidX 版本。

### 4.2 `WRITE_EXTERNAL_STORAGE` 在 Android 10+ 失效

`targetSdk 25` 的应用在 Android 10 上仍走 legacy 存储，暂时能写 `Environment.getExternalStorageDirectory()`（`TakePhotoActivity` 用它设视频保存路径）。一旦把 `targetSdk` 提到 29+，这些路径全部不可写，必须换 `getExternalFilesDir()` 或 MediaStore。

### 4.3 `GET_TASKS` 与 `WRITE_SETTINGS`

这两条权限在新系统上对普通应用基本无效（`GET_TASKS` 从 5.0 起被弃用，`WRITE_SETTINGS` 需要 `Settings.System.canWrite()` 校验）。它们来自三方 SDK 的旧清单，保留不影响运行，但上架审核时容易被质疑，建议逐条确认必要性。

### 4.4 64 位与 32 位 so 混用

`app/libs` 下同时有 `armeabi-v7a` 与 `arm64-v8a` 的 `.so`。如果某个 SDK 只提供了 32 位 so，在 64 位设备上会以 32 位进程运行（系统自动降级），此时若另一个 so 只有 64 位版本就会 `UnsatisfiedLinkError`。新增 SDK 时务必检查两个 ABI 目录是否都齐全。

## 5. 升级 targetSdk 的检查顺序

如果将来要把 `targetSdk` 往上提，按这个顺序改，出错概率最低：

1. **24 → 25**：已在此版本，无需处理
2. **26（8.0）**：加 `NotificationChannel`（本项目无通知代码，只需确认融云 SDK 版本支持）
3. **28（9.0）**：`http://` 明文流量默认禁止，`BASE_URL` 与所有外链都要换 HTTPS，或在 `network_security_config.xml` 里显式放行
4. **29（10.0）**：分区存储，改所有 `Environment.getExternalStorageDirectory()` 调用
5. **30（11.0）**：`<queries>` 声明（本项目要扫二维码、打开文件，需要声明对应 intent）
6. **31（12.0）**：所有带 `intent-filter` 的组件必须显式声明 `android:exported`。本项目清单里已经有一部分（`SplashActivity`、`WXEntryActivity` 等），升级时要逐个补全，否则安装即失败

每一步都要重新验一遍：登录、发文本/图片/语音/位置/红包、扫码、拍照、选文件、第三方分享。
