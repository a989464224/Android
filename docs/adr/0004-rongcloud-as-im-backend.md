# ADR 0004：IM 底座选用融云 + SealTalk 服务端

- 状态：已采纳
- 日期：2026-11-29
- 决策者：维护者

## 背景

这是「仿微信」项目，IM 是核心而不是附属功能。需要的能力：

- 单聊、群聊、消息漫游、离线推送
- 自定义消息（红包、删好友通知）
- 消息撤回、草稿、未读数、会话置顶
- 语音消息的录制与播放
- 群成员管理、群通知

2017 年的约束：

1. 单人开发，没有后端团队。「自己写一套 IM 服务端」不现实
2. 需要有**可用的测试服务端**，否则连「登录后能不能收到消息」都验不了
3. `compileSdkVersion 25`、support 25.3.1，SDK 必须兼容这个矩阵
4. 中国大陆网络环境，服务必须国内可直连

## 决策

IM 底座用**融云（RongCloud）**，服务端直接连融云官方的 IM Demo —— **SealTalk**，地址 `http://api.sealtalk.im/`。

集成方式：

```gradle
// app/build.gradle —— 注意是本地 jar，不是 maven 依赖
compile files('libs/Rong_IMLib.jar')
```

```xml
<!-- AndroidManifest.xml -->
<meta-data android:name="RONG_CLOUD_APP_KEY" android:value="n19jmcy59f1q9" />
```

初始化必须按进程名守卫，因为 `Application.onCreate` 会被多进程重入：

```java
if (getApplicationInfo().packageName.equals(getCurProcessName(getApplicationContext())) ||
        "io.rong.push".equals(getCurProcessName(getApplicationContext()))) {
    RongIMClient.init(this);
}
```

自定义消息要显式注册，否则收到会被当未知类型丢弃：

```java
RongIMClient.registerMessageType(RedPacketMessage.class);
RongIMClient.registerMessageType(DeleteContactMessage.class);
```

同时接入了融云的**红包 SDK**（`RedPacket.getInstance().initRedPacket(...)`），因为红包消息需要服务端的发放/领取闭环，不是纯前端能做的。

## 后果

得到的：

- **一周内能跑通完整 IM 链路**。连接、收发、漫游、推送、群管理全部由 SDK 提供，项目里真正写的 IM 代码只有「怎么展示」和「怎么调 API」
- **有现成的测试服务端**。`api.sealtalk.im` 是融云官方 Demo 后端，注册即用，不需要自己搭账号体系
- **自定义消息机制够用**。`@MessageTag` + `registerMessageType` + `SessionAdapter` 里加 `instanceof` 分支，就能扩展新消息类型（红包、删好友通知都这么做）
- **推送不用自己接厂商通道**。`io.rong.push` 独立进程负责，项目里一行通知代码都没有

失去的：

- **数据全在别人的服务器上**。`http://api.sealtalk.im/` 是 Demo 服务，没有 SLA、随时可能变；好友关系、群资料、消息记录都不在自己手里
- **明文 HTTP**。`BASE_URL` 是 `http://`，登录密码与 token 在网络上裸奔；Android 9+ 默认禁止明文流量，得靠 `network_security_config` 放行（见 [COMPATIBILITY.md](../COMPATIBILITY.md)）
- **AppKey 是公开的**。`n19jmcy59f1q9` 写死在 Manifest 里，任何人反编译都能拿到，等于共用同一个融云应用配额
- **SDK 以 jar 形式入库**。`app/libs/Rong_IMLib.jar` 没有版本号、没有 maven 坐标，升级只能整包替换；也意味着**无法通过依赖管理工具审计它的传递依赖**
- **能力边界由 SDK 决定**。想改消息存储结构、想加端到端加密、想自定义同步策略，都做不到
- **红包 SDK 与 IM SDK 强绑定**。想换 IM 就得连红包一起换，迁移成本翻倍

## 备选方案

| 方案 | 为什么没选 |
|---|---|
| **环信（Easemob）** | 能力与融云接近，但当时环信的 Demo 服务端（EaseMob Demo）稳定性更差，且自定义消息的注册方式更繁琐；另外融云有配套的红包 SDK，能省掉一整套支付闭环 |
| **腾讯云 IM** | 2017 年腾讯云 IM 还没有现在这么成熟，群成员管理与消息漫游的限制较多；且它的服务端 API 需要自己搭一层转发，单人项目里是额外负担 |
| **自建 XMPP（Openfire / ejabberd）** | 完全可控、数据自主，但要自己部署、自己写离线推送、自己处理多端同步；一个人维护 XMPP 集群不现实 |
| **自建 WebSocket + 自研协议** | 最灵活，等于从零写一个 IM。会话、漫游、未读、推送、群管理全部要自己实现，工作量以人年计 |
| **MQTT（如 EMQX）** | 适合 IoT 场景的轻量消息，但缺少会话模型、消息漫游、群成员这些「IM 语义」，等于只拿到了传输层 |

## 如果要换掉它

迁移难度取决于「有多少业务逻辑泄漏到了 SDK 概念里」。当前状态是泄漏得比较深：

1. `RecentMessageFgPresenter` 直接操作 `Conversation` 对象（置顶、未读数、删除会话）
2. `SessionAtPresenter` 直接调 `RongIMClient.getInstance().sendXxx()` 七种方法
3. `SessionAdapter` 直接判断 `MessageContent` 的具体子类
4. `DBManager` 里存的 `Friend` / `Groups` 字段名与 SealTalk 的接口字段一一对应

所以真要换，第一步不是接新 SDK，而是**抽一层 `IMService` 接口**，把「发消息 / 取会话 / 取历史 / 撤回」这些操作抽象出来，融云作为其中一个实现。这一步做完，后面才有得选。

在那之前，现实的改法是「换服务端不换 SDK」：融云支持私有部署，把 `BASE_URL` 指向自己的 SealTalk 实例，同时换掉 `RONG_CLOUD_APP_KEY`。这样至少能把数据拿回自己手里，代码一行不用改。
