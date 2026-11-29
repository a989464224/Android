# 术语表

项目里的命名有一批自创缩写（`AtPresenter`、`FgPresenter`、`AtView`），加上融云 SDK 的专有概念，第一次读代码很容易卡住。这里按「本项目缩写 → 业务概念 → 三方 SDK」三类列出。

## 1. 本项目命名约定

| 写法 | 含义 | 例子 |
|---|---|---|
| `XxxActivity` | 页面 | `SessionActivity`（聊天页）、`LoginActivity` |
| `XxxFragment` | 主界面内的一个 Tab 页 | `RecentMessageFragment`、`ContactsFragment` |
| `XxxAtPresenter` | 该 Activity 的 Presenter，`At` = **A**ctivi**t**y | `SessionAtPresenter` |
| `XxxFgPresenter` | 该 Fragment 的 Presenter，`Fg` = **F**ra**g**ment | `RecentMessageFgPresenter` |
| `IXxxAtView` / `IXxxFgView` | 对应页面的 View 接口（MVP 契约） | `ISessionAtView` |
| `XxxAdapter` | RecyclerView / ListView 适配器 | `SessionAdapter`、`CommonFragmentPagerAdapter` |
| `AppConst` | 全局常量：广播 action、SP key、URL | `AppConst.UPDATE_FRIEND` |
| `UIUtils` | UI 相关静态方法（取色、取字符串、Toast、dp 换算） | `UIUtils.getString(R.string.xxx)` |
| `DBManager` | 本地数据库门面，封装 LitePal 的 `save` / `where` | `DBManager.getInstance().getFriends()` |

记住 `At` / `Fg` 这个规律，看文件名就能立刻判断它服务的是页面还是 Tab。

## 2. MVP 分层

| 术语 | 含义 | 本项目对应 |
|---|---|---|
| View | 只负责渲染与转交用户操作 | `ui/activity`、`ui/fragment` |
| Presenter | 业务逻辑，持有 View 接口的弱引用 | `ui/presenter` |
| Contract / View 接口 | 页面能对外暴露的方法集合 | `ui/view/IXxxAtView` |
| Base 类 | 生命周期骨架，子类只实现 `init()` / `initView()` / `initData()` / `initListener()` | `ui/base/BaseActivity`、`BaseFragmentActivity`、`BaseFragment` |

`BaseActivity<V, T extends BasePresenter<V>>` 是这套结构的核心：泛型把 View 接口与 Presenter 绑在一起，`createPresenter()` 返回实例后由基类自动 `attachView`。

## 3. IM 业务概念

| 术语 | 含义 | 落在哪 |
|---|---|---|
| 会话（Conversation） | 与某个人或某个群的聊天窗口，含最后一条消息、未读数、置顶状态 | 融云 `Conversation`，不落本地库 |
| 消息（Message） | 会话里的一条内容，由 `MessageContent` 决定类型 | 融云 `Message` + `MessageContent` |
| 私聊 / 群聊 | `ConversationType.PRIVATE` / `GROUP`，页面用 `SESSION_TYPE_PRIVATE(1)` / `SESSION_TYPE_GROUP(2)` 传参 | `SessionActivity` |
| 发送方 / 接收方 | `senderUserId` 与当前登录用户 `UserCache.getId()` 比较，决定气泡在左还是右 | `SessionAdapter` |
| 未读数 | 会话维度的 `getUnreadMessageCount()`，汇总后显示在底部 Tab | `RecentMessageFgPresenter` |
| 置顶 | `setConversationToTop`，融云侧的会话属性 | 同上 |
| 草稿 | 输入框未发送的文本，`saveTextMessageDraft` / `getTextMessageDraft` | `SessionAtPresenter` |
| 撤回 | `recallMessage`，需要服务端开关支持 | 同上 |
| 自定义消息 | 融云原生类型之外的消息，需 `@MessageTag` + `registerMessageType` | `RedPacketMessage`、`DeleteContactMessage` |
| 群通知消息 | 入群、退群、改群名等系统提示，`GroupNotificationMessage`，不可长按操作 | `SessionAdapter` |
| 好友关系 | 服务端的双向关系，本地用 `Friend` 表缓存 | `db/model/Friend` |
| 备注名 | 用户给好友改的显示名，对应 `Friend.displayName`（服务端字段名是 `displayName`，不是 `alias`） | `SetAliasActivity` |
| 拼音索引 | 联系人按 `displayNameSpelling` 首字母分组，`☆` 表示新朋友、`↑` 表示回到顶部 | `QuickIndexBar` |

## 4. 三方 SDK 与库

| 名称 | 作用 | 在本项目里的位置 |
|---|---|---|
| 融云 RongCloud | IM 能力：连接、收发消息、会话管理、推送 | `RongCloudSDK`、`MyApp.initRongCloud()`、`RONG_CLOUD_APP_KEY` |
| SealTalk | 融云官方的 IM Demo 服务端，本项目直接连它的接口 | `MyApi.BASE_URL = http://api.sealtalk.im/` |
| LitePal | 基于 SQLite 的 ORM，用注解与 `DataSupport` 操作表 | `db/`、`assets/litepal.xml` |
| ButterKnife | 编译期注解，代码里用的是 7.x 语法 `@Bind`（`build.gradle` 已被依赖机器人升到 10.2.3，而 10.x 要求 `@BindView`，因此当前版本编不过，见 [ROADMAP.md](ROADMAP.md)） | 所有 Activity / Fragment |
| BGA 系列 | `BGARefreshLayout`（下拉刷新）、`BGABanner` 等 | 聊天页下拉加载历史 |
| LQR 系列 | 作者自研的 UI 库：`LQRAdapterForRecyclerView`、`LQRNineGridImageView`、`LQREmotionKit`、`LQRRecyclerView` | `libraries/` 下的 submodule |
| Glide 3.7.0 | 图片加载与缓存 | 头像、聊天图片 |
| Retrofit + RxJava 1 | 网络请求与线程切换（`Observable`、`Schedulers.io()`、`AndroidSchedulers.mainThread()`），`build.gradle` 里 retrofit 版本变量现在是 `3.0.0` | `api/ApiRetrofit` |
| OkHttp | 底层 HTTP，带 Cookie 持久化与 10 MiB 响应缓存 | `api/base/BaseApiRetrofit` |
| Gson | JSON 序列化，`setLenient()` 容错解析 | 同上 |
| ShareSDK（Mob） | 第三方登录与分享 | `apshare/`、`wxapi/WXEntryActivity` |
| PermissionGen | 运行时权限申请（不是 RxPermissions） | `SplashActivity`、`TakePhotoActivity` |
| JCameraView | 自定义相机，支持拍照与短视频 | `TakePhotoActivity` |
| 融云红包 SDK | 红包的发放与领取 | `RedPacketUtil`、`MyApp.initRedPacket()` |
| 腾讯位置服务 | 位置选点与 POI 搜索（`TencentLocationSDK` + `TencentMapSDK` + `TencentSearch`） | `MyLocationActivity` |
| ZXing | 二维码生成与扫描，通过 BGA 的 `bga-zxing` 封装调用（`QRCodeEncoder` / `ZXingView`） | `QRCodeCardActivity`、`ScanActivity` |

## 5. 容易混淆的几组

| 对比 | 区别 |
|---|---|
| `SessionActivity` vs `SessionInfoActivity` | 前者是聊天页，后者是聊天设置页（群成员、群名、退群） |
| `MyInfoActivity` vs `UserInfoActivity` | 前者看自己，后者看别人（好友或陌生人） |
| `QRCodeCardActivity` vs `MeFragment.showQRCard()` | 同一个二维码名片的两个入口：整页 vs 弹窗 |
| 退出登录 vs 退出应用 | 前者 `logout()` + 清缓存，后者只 `disconnect()` 再杀进程 |
| `Groups` vs `GroupMember` | 前者是群本身（名称、角色），后者是群里的成员记录 |
| `Friend` vs `UserInfo` | `Friend` 是好友关系（含备注、拼音），`UserInfo` 是用户资料（昵称、头像、性别） |
| `LEVEL_OFF` vs `LEVEL_ALL` | 日志级别，release 包固定 `OFF`，debug 包固定 `ALL` |

## 6. 阅读顺序建议

第一次接触这个项目，按这个顺序看术语会更快落地：

1. 本文 1、2 节 —— 搞清 `At` / `Fg` 与 MVP 骨架
2. [ARCHITECTURE.md](ARCHITECTURE.md) —— 包结构与分层
3. [modules/CHAT.md](modules/CHAT.md) —— 最复杂的一条链路，术语密度最高
4. [DATABASE.md](DATABASE.md) —— 三张表的字段含义
5. [MESSAGE_PROTOCOL.md](MESSAGE_PROTOCOL.md) —— 消息类型与自定义消息的约定
