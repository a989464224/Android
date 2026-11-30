# 红包链路

红包由云账户 SDK（`app/libs/redpacket-alipay-1.1.2.aar` 及 `com.yunzhanghu.redpacketsdk`）实现，融云负责承载 `RedPacketMessage` 消息。

## 1. 初始化

`MyApp.initRedPacket()`（约 344 行）用签名鉴权模式：

```java
RedPacket.getInstance().initRedPacket(this, RPConstant.AUTH_METHOD_SIGN, new RPInitRedPacketCallback() { ... });
```

回调 `initTokenData(RPValueCallback<TokenData> callback)` 在 token 不存在、切换用户、过期时由 SDK 触发：

1. 用一个新的 `Retrofit.Builder()`（空配置，只加 `GsonConverterFactory`）请求签名。
2. `baseUrl("https://rpv2.yunzhanghu.com/")`，接口是 `api/redpacket/SignService`：

   ```java
   @GET("api/demo-sign/")
   Call<SignModel> getSignInfo(@Query("uid") String userId, @Query("token") String token);
   ```

3. 参数：`UserCache.getId()` 与硬编码 `token = "tempValue"`（源码注释说明这是 demo 值，生产要换成真实 token）。
4. `call.enqueue()` 成功后把 `SignModel` 的 partner / sign / user_id / timestamp 填进 `TokenData`，`callback.onSuccess(tokenData)`；失败则 `callback.onError(...)`。

注意这里**没有复用** `ApiRetrofit.getInstance()` 的 OkHttpClient，而是新建了一个 Retrofit 实例，因此不共享持久 Cookie、缓存和超时配置。

## 2. 业务组件

| 类 | 作用 |
|---|---|
| `util/RedPacketUtil` | 发红包/拆红包封装 |
| `model/redpacket/SignModel` | 签名响应模型 |
| `api/redpacket/SignService` | 签名接口 |
| `model/message/RedPacketMessage` | 自定义 IM 消息 |
| `app/libs/redpacket-alipay-1.1.2.aar` | 云账户 SDK |

## 3. 发红包

`RedPacketUtil.startRedPacket()` 有两个重载：

- 单人：`RPConstant.RP_ITEM_TYPE_SINGLE` + `genPersonalRedPacketInfo(userId, name, portraitUri)`。若 `toUserInfo == null` 直接 return。
- 群聊：`RPConstant.RP_ITEM_TYPE_GROUP` + `genGroupRedPacketInfo(groupId, memberCount, false)`。

两者都调 `RPRedPacketUtil.getInstance().startRedPacket(...)` 并传入 `RPSendPacketCallback`。

## 4. 拆红包

`RedPacketUtil.openRedPacket(activity, chatType, redPacketId, redPacketType, receiverId, messageDirect)`：

- 参数类型必须是 `FragmentActivity`（SDK 内部用 `DialogFragment`）。
- 构造 `RedPacketInfo`，填入 `redPacketId`、`messageDirect`、`chatType`。
- `RPOpenPacketCallback`：`onSuccess(senderId, senderNickname, myAmount)` 弹 Toast 显示金额；`showLoading()` / `hideLoading()` 控制 `ProgressDialog`（`setCanceledOnTouchOutside(false)`）。
- 拆开成功后要发回执消息到聊天窗口（见 `MESSAGE_PROTOCOL.md` 的 7 种消息类型）。

## 5. 安全边界

`SECURITY.md` 把「红包金额、支付回调可被客户端篡改」列为有效漏洞。改动红包链路时：

- 不要在客户端计算或信任金额，一切以服务端签名为准。
- `SignService` 的 demo URL 与 `tempValue` 必须替换。
- token / 签名不要打进日志：`MyApp` 里有 `LogUtils.sf(signModel.toString())`，发布前应移除。

## 6. 相关文档

- `SDK_INIT.md`：MyApp 中全部第三方 SDK 的初始化顺序
- `THIRD_PARTY.md`：红包 SDK 的来源与许可证
- `MESSAGE_PROTOCOL.md`：红包消息类型
