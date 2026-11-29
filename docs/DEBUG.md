# 调试手册

本文汇总「怎么看到运行时发生了什么」：日志在哪、网络怎么抓、广播怎么手动触发、数据库怎么翻。按需查，不用从头读。

## 1. 日志

### 1.1 LogUtils

`util/LogUtils.java` 是对 `android.util.Log` 的薄封装，TAG 固定为 `AppConst.TAG`（值为 `GitLqr`）：

```java
LogUtils.d("xxx");          // debug
LogUtils.e(throwable);      // 打印异常堆栈
LogUtils.sf("xxx");         // System.out，带 ---------- 包裹，适合临时调试
```

级别开关在类初始化时就定了，没有 setter：

```java
private static int mDebuggable = BuildConfig.DEBUG ? LEVEL_ALL : LEVEL_OFF;
```

含义是：**debug 包打印全部，release 包一条都不打**。级别常量沿用 Android 的顺序（`VERBOSE 1` → `DEBUG 2` → `INFO 3` → `WARN 4` → `ERROR 5`，另有 `SYSTEM 6`、`ALL 7`、`OFF 0`），`sf()` 与 `s()` 这两条走 `System.out` 的也要 `mDebuggable >= LEVEL_ERROR` 才会输出。

要临时提高 release 包的日志量，改这一行即可（记得别提交）。

### 1.2 命令行过滤

```bash
adb logcat -s GitLqr            # 只看本应用日志
adb logcat | grep -i "rong"     # 融云 SDK 日志
adb logcat -c                   # 清空缓冲，复现前先执行
adb logcat -v time > d:/log.txt # 落盘，崩溃时好翻
```

融云 SDK 的日志量很大，排查 IM 问题（连接、收发、撤回）走 `grep -i rong`；排查自己的业务逻辑走 `-s GitLqr`。

### 1.3 崩溃栈

`LogUtils.e(Throwable)` 内部是 `Log.e(mTag, "", tr)`，异常会完整打到 logcat。`ApiRetrofit` 的 `loadError` 统一调它，所以网络异常在日志里的形态是：

```
E/GitLqr: 
    retrofit2.adapter.rxjava.HttpException: HTTP 401 Unauthorized
```

看到 `HttpException` 先查 token 是否过期（`UserCache.getToken()` 为空就是没登录或被踢）。

## 2. 网络

### 2.1 接口基址

```java
// api/MyApi.java
public static final String BASE_URL = "http://api.sealtalk.im/";
```

这是融云官方 Demo（SealTalk）的服务器，**不是你自己的后端**。登录、好友、群组全部打到这里，所以：

- 用自己的账号登录时，其实是往 SealTalk 注册/登录
- 想接自己的服务端，改这一个常量即可，接口路径见 [API.md](API.md)
- 是 `http://` 明文，Android 9.0+ 默认禁止明文流量，需要 `network_security_config` 放行（见 [COMPATIBILITY.md](COMPATIBILITY.md) 第 4 节）

### 2.2 抓包

debug 包已经在 OkHttp 上挂了 `LoggingInterceptor`（`BaseApiRetrofit` 的内部类，第 150 行）：

```java
if (BuildConfig.DEBUG) {
    builder.addInterceptor(new LoggingInterceptor());
}
```

它打印请求头（**包含 Cookie**）、请求体、响应体，最多 peek 每个 body 的 1 MiB。直接看 logcat 就能看到完整请求：

```bash
adb logcat -s GitLqr | grep -A5 -i "headers\|body"
```

release 包没有这个拦截器（原生的 `HttpLoggingInterceptor` 在代码里是注释掉的，级别设为 `NONE`），要抓 release 包得用 Charles / Fiddler / mitmproxy，并在设备上装证书。

### 2.3 Cookie 与缓存

| 项 | 位置 | 清理方式 |
|---|---|---|
| Cookie | `PersistentCookieJar` + `SharedPrefsCookiePersistor`，落在 SharedPreferences 里 | `ApiRetrofit.getInstance().clearCookies()` |
| 响应缓存 | `getCacheDir()/response`，上限 10 MiB | `ApiRetrofit.getInstance().clearResponseCache()` |
| 登录态 | `SPUtils`（SP 文件名 `common`），key 为 `AppConst.User.ID` / `PHONE` / `TOKEN` | `UserCache.clear()` |

三个都清掉就是「退出登录」做的事（见 [modules/DISCOVERY_SETTINGS.md](modules/DISCOVERY_SETTINGS.md) 第 4 节）。

排查「明明登录了却一直 401」时，按这个顺序看：`SPUtils` 里有没有 token → Cookie 是否为空 → 服务器时间是否偏差过大（SealTalk 会对时间戳做校验）。

## 3. 广播

`manager/BroadcastManager` 用的是普通 `registerReceiver`（Application 上下文），因此**可以被 adb 手动触发**，调试刷新逻辑非常方便：

```bash
adb shell am broadcast -a update_friend -p com.lqr.wechat
adb shell am broadcast -a update_red_dot -p com.lqr.wechat
adb shell am broadcast -a group_list_update -p com.lqr.wechat
adb shell am broadcast -a update_conversations -p com.lqr.wechat
```

常用 action（定义在 `AppConst`）：

| action | 效果 |
|---|---|
| `update_friend` | 联系人列表、好友资料刷新 |
| `update_red_dot` | 联系人 Tab 红点 |
| `update_conversations` | 会话列表刷新 |
| `update_current_session` | 聊天页刷新当前会话 |
| `group_list_update` | 群列表刷新 |
| `update_group_member` | 群成员变更 |
| `change_info_for_me` | 我的页资料刷新 |

注意 `BroadcastManager` 内部按 action 存单条映射，同一 action 注册两次会覆盖，排查「广播发了但界面没变」时先确认是不是这个原因（详见 [modules/DISCOVERY_SETTINGS.md](modules/DISCOVERY_SETTINGS.md) 第 6 节）。

## 4. 数据库

LitePal 1.5.0，库文件 `lqr_wechat.db`，三张表对应 `Friend` / `Groups` / `GroupMember`（结构见 [DATABASE.md](DATABASE.md)）。

debug 包可以直接把库拉出来看：

```bash
adb shell "run-as com.lqr.wechat cat databases/lqr_wechat.db > /sdcard/db.db"
adb pull /sdcard/db.db
```

用 DB Browser for SQLite 打开即可。`run-as` 只对 debuggable 包有效，release 包需要 root。

改表结构（加字段）必须同时做两件事，否则老用户升级后会崩：

1. 实体类加字段
2. `assets/litepal.xml` 的 `<version>` 加 1

LitePal 靠版本号判断是否执行 `onUpgrade`，不改版本号新字段不会被建出来。

## 5. 融云 IM

### 5.1 初始化

`MyApp.initRongCloud()` 有两个关键点：

```java
if (getApplicationInfo().packageName.equals(getCurProcessName(getApplicationContext())) ||
        "io.rong.push".equals(getCurProcessName(getApplicationContext()))) {
    RongIMClient.init(this);
}
```

- `RongIMClient.init()` 会被多进程重入，必须按进程名判断，否则 push 进程也会初始化一遍，导致连接数翻倍
- `io.rong.push` 是融云的 push 进程名，**不可修改**

自定义消息类型要显式注册，否则收到会当未知消息丢弃：

```java
RongIMClient.registerMessageType(RedPacketMessage.class);
RongIMClient.registerMessageType(DeleteContactMessage.class);
```

新增自定义消息时，这三步缺一不可：继承 `MessageContent` 并加 `@MessageTag` 注解 → 在 `initRongCloud()` 里 `registerMessageType` → 在 `SessionAdapter.convert()` 里加 `instanceof` 分支渲染（本项目没有用 `MessageItemProvider`，全部在 `SessionAdapter` 里手写分支，见 `RedPacketMessage` 的处理）。

### 5.2 常见现象

| 现象 | 排查方向 |
|---|---|
| 一直「连接中」 | 检查 `RONG_CLOUD_APP_KEY`（Manifest 里的 meta-data）是否与账号匹配 |
| 能发不能收 | `setOnReceiveMessageListener` 是否在 init 之后设置；`MyApp` 实现了 `OnReceiveMessageListener` |
| 收不到推送 | 融云控制台是否配置了厂商通道；`io.rong.push` 进程是否被系统杀掉 |
| 撤回无反应 | 融云控制台是否开启了消息撤回功能 |
| 群消息头像空白 | `GroupMember` 表是否为空，`RecentMessageFgPresenter` 依赖它拼九宫格 |

## 6. 常用 adb 命令

```bash
# 看当前 Activity（确认跳转对不对）
adb shell dumpsys activity activities | grep mResumedActivity

# 看进程（确认融云 push 进程是否活着）
adb shell ps | grep lqr.wechat

# 清数据重来（验证首次启动流程）
adb shell pm clear com.lqr.wechat

# 截图（提 issue 用）
adb exec-out screencap -p > d:/shot.png

# 看 SP 内容
adb shell "run-as com.lqr.wechat cat shared_prefs/common.xml"
```

`pm clear` 会删掉数据库、SP、缓存，等于全新安装，验证注册/登录/首次同步流程时最省事。

## 7. 布局调试

`SessionActivity` 的输入区最容易改坏，调布局时打开「显示布局边界」：

```bash
adb shell settings put global debug_layout true     # 开启
adb shell settings put global debug_layout false    # 关闭
```

或者在开发者选项里开「显示布局边界」，能直接看到 `llMore`、`flEmotionView`、`elEmotion` 三块的实际占位，比猜 `EmotionKeyboard` 的偏移量快得多。

`Tools → Layout Inspector` 更适合看层级，但要求 API 29+ 或使用旧版捕获，本项目 `minSdk 16`，老设备上只能用布局边界这一招。
