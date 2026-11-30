# 扫码与二维码名片

扫码页是 `ui/activity/ScanActivity.java`，二维码名片页是 `ui/activity/QRCodeCardActivity.java`，共用布局片段 `include_qrcode_card.xml`。

## 1. 扫码页结构

`ScanActivity` 声明：

```java
public class ScanActivity extends BaseActivity<IScanAtView, ScanAtPresenter>
        implements IScanAtView, QRCodeView.Delegate
```

- Presenter：`ScanAtPresenter` 是空壳，只继承 `BasePresenter` 并持有 context，没有业务逻辑。扫码逻辑全部在 Activity 里。
- 控件：`@Bind(R.id.zxingview) ZXingView mZxingview`，来自 `cn.bingoogolapple.qrcode.zxing`。
- `IMAGE_PICKER = 100`：从相册选图识别的请求码。

依赖（见 `app/build.gradle`）：`com.google.zxing:core:3.2.1`、`cn.bingoogolapple:bga-qrcodecore:1.1.7@aar`、`cn.bingoogolapple:bga-zxing:1.1.7@aar`。

## 2. 扫码页的功能入口

`ScanActivity` 的四个功能按钮绑定在 `llSaoma`（扫码）、`llFengmian`（封面）、`llJiejing`（街景）、`llFanyi`（翻译）四个 LinearLayout 上。后三个是仿微信界面占位，未接入实际功能（与 `DISCOVERY_SETTINGS.md` 记录的占位项性质相同）。

工具栏更多按钮 `ibToolbarMore` 打开相册选图：`ImagePicker` + `ImageGridActivity`，选中后用 `QRCodeDecoder` 从图片解码。

## 3. 扫码结果处理

`ScanActivity` 引入 `ApiRetrofit`、`AppConst`、`DBManager`、`Groups`、`GetGroupInfoResponse`、`JoinGroupResponse`、`ServerException`、`Vibrator`、`PopupWindowUtils`，说明识别结果按以下规则分发：

1. 扫到群二维码：调 `ApiRetrofit` 的群信息/加入群接口，成功后写 `DBManager` 并弹窗提示。
2. 扫到加好友二维码：走好友申请链路（见 `CONTACTS.md`）。
3. 识别成功时 `Vibrator` 振动反馈。
4. 结果走 RxJava：`Observable` + `subscribeOn(Schedulers.io())` + `observeOn(AndroidSchedulers.mainThread())`，错误处理构造 `ServerException`。

（具体分支以 `ScanActivity.java` 中的 `onScanQRCodeSuccess` 实现为准。）

## 4. 二维码名片

`QRCodeCardActivity` 展示自己的二维码名片，布局片段 `include_qrcode_card.xml`。图标资源含 `ic_scan.png`、`ic_scan_blue.png`、`ic_scan_white.png`（`mipmap-hdpi`）。

## 5. 安全提示

`SECURITY.md` 明确把「二维码、深链接可被外部应用劫持并注入参数」列为需认真对待的问题。修改扫码结果解析时要：

- 不把扫码内容直接拼进 URL 或 SQL
- 校验群 id / 用户 id 的格式与来源
- 结果作为 Intent extra 传递时按 `CRASH_AND_EXCEPTIONS.md` 做空值校验

## 6. 相关文档

- `CONTACTS.md`：扫码加好友
- `MESSAGE_PROTOCOL.md`：扫码结果可能触发的消息
- `PERMISSIONS.md`：相机与存储权限
