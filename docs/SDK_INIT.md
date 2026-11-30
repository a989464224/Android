# 第三方 SDK 初始化顺序

所有第三方 SDK 的初始化集中在 `com.lqr.wechat.app.MyApp.onCreate()`，继承的 `BaseApp` 先执行 `super.onCreate()`。顺序如下：

| 序号 | 调用 | 说明 |
|---|---|---|
| 1 | `LitePal.initialize(this)` | 本地数据库，见 `DATABASE.md` |
| 2 | `initRongCloud()` | 融云 IM，见 `adr/0004-rongcloud-as-im-backend.md` |
| 3 | `initRedPacket()` | 云账户红包，见 `RED_PACKET.md` |
| 4 | `initImagePicker()` | 仿微信图片选择器 |
| 5 | `LQREmotionKit.init(...)` | 表情库 |
| 6 | `ShareSDK.initSDK(getContext())` | 分享 SDK |

## 1. 表情库的图片加载回调

`LQREmotionKit.init()` 传入一个 lambda：

```java
(context, path, imageView) -> Glide.with(context)
        .load(path)
        .centerCrop()
        .diskCacheStrategy(DiskCacheStrategy.SOURCE)
        .into(imageView)
```

用 `DiskCacheStrategy.SOURCE` 缓存原图，因为表情图片小且复用频繁。

## 2. 融云

`initRongCloud()` 的具体实现在 `MyApp` 中，包含 `RongIMClient.init()`、`setOnReceiveMessageListener(this)` 等。MyApp 本身实现 `OnReceiveMessageListener`，`onReceived(Message, int)` 按 `MessageContent` 类型分发：

- `ContactNotificationMessage`：好友请求 → 发 `UPDATE_RED_DOT` 广播；同意请求 → 解析 extra、写 `DBManager.saveOrUpdateFriend()`、发 `UPDATE_FRIEND` 与 `UPDATE_RED_DOT`。
- `DeleteContactMessage`：删除好友通知。
- `GroupNotificationMessage`：群通知。
- `RedPacketMessage`：红包消息。

广播 action 常量在 `AppConst` 中，机制见 `SESSION_STATE.md`。

## 3. 红包

`initRedPacket()` 使用 `RPConstant.AUTH_METHOD_SIGN`，通过 `SignService` 异步取签名，见 `RED_PACKET.md`。

## 4. 图片选择器

`initImagePicker()` 配置 `ImagePicker`，用于聊天发图与扫码相册识别（`QRCODE.md`）。

## 5. ShareSDK

`ShareSDK.initSDK()` 在 Application 初始化，页面内再次调用 `ShareSDK.initSDK(this)` 是 `WebViewActivity.showShare()` 里的重复调用，属于冗余但无害。

## 6. 初始化顺序的约束

- `LitePal` 必须最先：融云消息回调里会读写 `DBManager`。
- `initRongCloud()` 要在 `MyApp` 注册消息监听前完成，否则消息到达时监听器为空。
- `UserCache` 依赖 `UIUtils.getContext()`，而后者依赖 Application 上下文已就绪。

新增 SDK 时，按 `DEVELOPMENT_CHECKLIST.md` 同步更新 `THIRD_PARTY.md` 与 `PERMISSIONS.md`。

## 7. 相关文档

- `SESSION_STATE.md`：MyApp 与 UserCache 的关系
- `THIRD_PARTY.md`：全部 jar/so/aar 清单
- `PERMISSIONS.md`：21 条 manifest 权限
