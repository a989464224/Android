# 新人上手指南

这份文档的目标是让你在**一个下午**内跑起来、看懂主链路、改出第一个能提 PR 的东西。按顺序做，别跳。

## 0. 先看这句话：当前默认跑不起来

仓库现在的依赖状态是「被自动化升级过、但与 AGP 不兼容」的：

| 项 | 当前值 | 兼容性 |
|---|---|---|
| Gradle Wrapper | 9.9.2 | ❌ AGP 2.3.0 最高只支持 Gradle 3.x |
| Android Gradle Plugin | 2.3.0 | ❌ 找不到支持 Gradle 9 的版本 |
| ButterKnife | 10.2.3 | ❌ 10.x 要求 `@BindView`，代码全是 7.x 的 `@Bind` |
| qiniu / retrofit / okhttp | 8.11.0 / 3.0.0 / 5.5.1 | ⚠️ 部分要求 AndroidX，项目还是 support 25.3.1 |

所以第一次 clone 下来直接 `./gradlew assembleDebug` 一定失败，**这不是你的环境问题**。要跑起来，先把这几个依赖退回兼容版本（改动只在本地，不要提交）：

```bash
# 1. Gradle Wrapper 退回 3.3
sed -i 's|gradle-9.9.2-all.zip|gradle-3.3-all.zip|' gradle/wrapper/gradle-wrapper.properties

# 2. ButterKnife 退回 7.0.1
sed -i "s|com.jakewharton:butterknife:10.2.3|com.jakewharton:butterknife:7.0.1|" app/build.gradle

# 3. retrofit / okhttp 变量退回 2.2.0 / 3.6.0
sed -i "s|retrofitVersion = '3.0.0'|retrofitVersion = '2.2.0'|" build.gradle
sed -i "s|okhttpVersion = '5.5.1'|okhttpVersion = '3.6.0'|" build.gradle
```

改完还需要能访问 jcenter（已下线），这一层得靠镜像或本地缓存；[ROADMAP.md](ROADMAP.md) 的「技术债」一节给了完整的迁移方案，但那是几周的工作量，不是上手阶段要碰的。

**如果你只是想读代码、写文档**，跳过编译，直接进第 2 节。

## 1. 环境准备

| 需要 | 版本 | 说明 |
|---|---|---|
| JDK | 8 | 项目用 Java 8 语法，JDK 11+ 编译 AGP 2.3 会报错 |
| Android SDK Platform | 25 | `compileSdkVersion 25` |
| Build Tools | 25.0.2 | 与 `buildToolsVersion` 一致 |
| Gradle | 由 Wrapper 决定 | 不要用本机全局 Gradle |
| 设备/模拟器 | ARM，API 16+ | **x86 模拟器装不上**，`abiFilters` 只有 `armeabi-v7a` / `arm64-v8a` |

七个 UI 库是 git submodule，**必须递归拉取**，否则编译时找不到 `:lqr-adapter` 等模块：

```bash
git clone --recursive https://github.com/sufan721/Android.git
# 已经 clone 过但忘了 --recursive：
git submodule update --init --recursive
```

`libraries/` 下应该有 7 个目录：`LQRAdapterLibrary`、`LQRAudioRecord`、`LQREmojiLibrary`、`LQRImagePicker`、`LQRNineGridImageView`、`LQROptionItemView`、`LQRRecyclerViewLibrary`。目录是空的话，`settings.gradle` 的 `include` 会直接失败。

`app/libs` 下有 27 个 jar 与 4 个 `.so`（融云、支付宝、ShareSDK、腾讯位置服务），它们已经在仓库里，不需要额外下载。

## 2. 一小时阅读路径

按这个顺序读，每份文档都标了「读完应该知道什么」：

| 顺序 | 文件 | 时长 | 读完你应该知道 |
|---|---|---|---|
| 1 | [GLOSSARY.md](GLOSSARY.md) | 10 min | `At` / `Fg` 是什么缩写，MVP 三层分别在哪 |
| 2 | [ARCHITECTURE.md](ARCHITECTURE.md) | 15 min | 12 个包的职责、数据从哪来到哪去 |
| 3 | [modules/CHAT.md](modules/CHAT.md) | 20 min | 一次「发消息」的完整调用链 |
| 4 | [DATABASE.md](DATABASE.md) | 10 min | 三张表的字段与写入时机 |
| 5 | [MESSAGE_PROTOCOL.md](MESSAGE_PROTOCOL.md) | 10 min | 消息类型、自定义消息怎么注册 |

读完这五份，你已经能回答「聊天页的未读红点是谁算的」「群成员头像为什么是空的」这类问题。

## 3. 代码地图

```
app/src/main/java/com/lqr/wechat/
├── api/                 Retrofit 封装（ApiRetrofit 单例 + MyApi 接口）
│   ├── base/            OkHttp/Cookie/缓存 基础设施
│   └── redpacket/       红包接口
├── app/                 Application（MyApp）、全局常量（AppConst）
├── db/                  LitePal 实体与 DBManager
├── manager/             BroadcastManager（广播）、JsonMananger
├── model/               请求/响应/消息/异常/缓存模型
├── thread/              线程池封装
├── ui/
│   ├── activity/        26 个页面
│   ├── fragment/        4 个主 Tab + FragmentFactory
│   ├── presenter/       18 个 Presenter
│   ├── view/            18 个 View 接口
│   ├── adapter/         列表适配器
│   └── base/            MVP 基类
├── util/                20 个工具类
├── widget/              7 个自定义控件
└── wxapi/               微信分享回调
```

三个「先看这里」的入口文件：

1. `app/MyApp.java` —— 所有 SDK 的初始化顺序，出了启动崩溃先看它
2. `ui/activity/MainActivity.java` —— 四个 Tab 的装配，跳转方法都在这
3. `api/ApiRetrofit.java` —— 所有网络请求的唯一出口

## 4. 第一次跑通要验的流程

装到设备上之后，按这个顺序点一遍，任何一步失败都能立刻定位模块：

| 步骤 | 操作 | 失败时看哪 |
|---|---|---|
| 1 | 启动 → 权限弹窗全同意 | `SplashActivity.init()` 的 PermissionGen |
| 2 | 注册新账号 | `RegisterAtPresenter`，接口是 SealTalk |
| 3 | 登录 | `LoginAtPresenter`，成功后写 `UserCache` |
| 4 | 进主界面看到四个 Tab | `MainActivity` + `FragmentFactory` |
| 5 | 搜另一个账号加好友 | `SearchUserActivity` → `AddFriendActivity` |
| 6 | 对方同意，出现在联系人 | `NewFriendActivity` → `agreeFriends` |
| 7 | 发一条文本 | `SessionAtPresenter.sendTextMsg()` |
| 8 | 发图片 / 语音 / 位置 | 分别验证相册、录音、腾讯定位三条链路 |
| 9 | 建群，拉两个人 | `CreateGroupActivity.createGroup()` |
| 10 | 群里发消息、撤回 | 融云控制台是否开启撤回 |

第 2 步的账号是注册到融云官方 Demo 服务器（`http://api.sealtalk.im/`）上的，不是本地库；这意味着**你的测试账号在公网上真实存在**，别用真实手机号。

## 5. 第一个改动的建议

不要一上来动聊天页 —— 那是全项目耦合最重的地方（`SessionActivity` 736 行、用 `@Bind` 绑了 18 个控件，加上 617 行的 `SessionAtPresenter`）。从这三类里挑：

| 类型 | 例子 | 风险 |
|---|---|---|
| 文案 / 样式 | 改 `strings.xml`、调 `colors.xml` | 低，但注意布局里还有 75 处硬编码中文 |
| 工具类 | 给 `StringUtils` / `TimeUtils` 加方法并补单测 | 低，`app/src/test` 已有 4 个测试类可参考 |
| 文档 | 补一份模块说明 | 零风险，且能逼你把链路读透 |

单测命令：

```bash
./gradlew testDebugUnitTest --tests "com.lqr.wechat.util.*"
```

现有 4 个测试类覆盖 `PinyinUtils`、`RegularUtils`、`StringUtils`、`TimeUtils`，都是纯 Java 逻辑，不依赖 Android 框架，跑得很快。

## 6. 提交前必读

- 分支模型与提交信息格式：[GIT_WORKFLOW.md](GIT_WORKFLOW.md)
- 代码风格与命名：[CODE_STYLE.md](CODE_STYLE.md)
- 提 PR 前自检：[TESTING.md](TESTING.md)

一句话版本：从 `main` 切 `feat/xxx` 或 `docs/xxx`，提交信息用 `type(scope): 描述`，PR 描述里写清「改了什么 / 为什么 / 怎么验」。

## 7. 卡住了看哪

| 症状 | 文档 |
|---|---|
| 编译报错、依赖拉不下来 | [TROUBLESHOOTING.md](TROUBLESHOOTING.md) |
| 运行崩溃、消息收不到 | [DEBUG.md](DEBUG.md) |
| 某个类不知道干什么的 | [GLOSSARY.md](GLOSSARY.md) |
| 想知道某个功能到底实现了没 | [ROADMAP.md](ROADMAP.md) 的「已实现 / 未实现」清单 |
| 三方库的授权与来源 | [THIRD_PARTY.md](THIRD_PARTY.md) |
