# 会话状态与进程内事件

登录态由三类状态共同组成：SharedPreferences 中的用户凭证、持久 Cookie、以及本地数据库用户表。三者必须一起清理。

## 1. 应用入口

`com.lqr.wechat.app.MyApp` 继承 `app.base.BaseApp`，`onCreate()` 中依次初始化：

1. `LitePal.initialize(this)`
2. `initRongCloud()` —— 融云 IM
3. `initRedPacket()` —— 红包 SDK
4. `initImagePicker()` —— 图片选择器
5. `LQREmotionKit.init(...)` —— 表情库，图片加载回调使用 Glide 且 `DiskCacheStrategy.SOURCE`
6. ShareSDK

`MyApp` 同时实现 `RongIMClient.OnReceiveMessageListener`，消息回调在应用层接收后再分发。

## 2. UserCache

`com.lqr.wechat.model.cache.UserCache` 是对 `SPUtils` 的薄封装：

| 方法 | 键 |
|---|---|
| `getId()` / `save(id, ...)` | `AppConst.User.ID` |
| `getPhone()` | `AppConst.User.PHONE` |
| `getToken()` | `AppConst.User.TOKEN` |
| `clear()` | 删除上述三个键，并调用 `DBManager.getInstance().deleteAllUserInfo()` |

注意 `clear()` 不会清理 OkHttp 的 cookie 与响应缓存；那部分由 `BaseApiRetrofit.clearCookies()` 和 `clearResponseCache()` 完成。

## 3. BroadcastManager

`com.lqr.wechat.manager.BroadcastManager` 是单例，内部持有 `Map<String, BroadcastReceiver>`：

- `register(String action, BroadcastReceiver receiver)`：注册并把 receiver 存进 map。
- `sendBroadcast(String action)` / `sendBroadcast(String action, Parcelable obj)`：发送带 action 的广播。
- `sendBroadcastWithObjct(String action, Object obj)`：把对象经 `JsonMananger.beanToJson()` 序列化后放入 extra `"result"`；方法名中的 `Objct` 是源码中的实际拼写。

这是进程内页面刷新的主要手段。新增事件时先确认是否有已存在的 action 常量，避免重复定义；页面销毁时应注销对应 receiver，否则单例 map 会持有已销毁组件。

## 4. 退出登录与退出应用

`docs/modules/DISCOVERY_SETTINGS.md` 记录了「我的 → 设置」页两条不同路径：退出登录只清会话与回到登录页，退出应用还会结束进程。修改会话清理逻辑时请对照该文档，确认两条路径分别调用了哪些清理动作。

## 5. 调试建议

`docs/DEBUG.md` 列出了广播触发方式。排查「切换账号后仍能看到旧数据」时，按以下顺序检查：`UserCache` 三个键 → `DBManager.deleteAllUserInfo()` → `clearCookies()` → `clearResponseCache()` → 融云 disconnect/注销。
