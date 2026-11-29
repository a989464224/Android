# 发现、我、设置模块走读

这三个页面本身逻辑很薄，几乎都是「点一下跳到别处」；真正值得记的是跳转目标、哪些是占位、以及退出登录时到底清了什么。

## 1. 发现页

| 层 | 文件 |
|---|---|
| View | `ui/fragment/DiscoveryFragment.java` |
| Presenter | `ui/presenter/DiscoveryFgPresenter.java` |
| 布局 | `res/layout/fragment_discovery.xml` |

`DiscoveryFgPresenter` 是空壳（只有构造函数），页面没有任何异步逻辑。三个入口：

| 控件 | 行为 | 真实/占位 |
|---|---|---|
| `oivScan` | 跳 `ScanActivity` | 真实功能 |
| `oivShop` | `jumpToWebViewActivity(AppConst.WeChatUrl.JD)` | 占位，打开京东 H5 |
| `oivGame` | `jumpToWebViewActivity(AppConst.WeChatUrl.GAME)` | 占位，打开游戏中心 H5 |

微信原版的「朋友圈」「扫一扫」「摇一摇」「看一看」「搜一搜」「附近的人」「购物」「游戏」「小程序」在这个克隆里只保留了「扫一扫」一个真实功能，其余没有对应页面 —— 这也是 [ROADMAP.md](../ROADMAP.md) 里「发现页补全」被列为长期项的原因。

## 2. 我的页

| 层 | 文件 |
|---|---|
| View | `ui/fragment/MeFragment.java` |
| Presenter | `ui/presenter/MeFgPresenter.java` |
| 布局 | `res/layout/fragment_me.xml` |

### 数据加载

`MeFgPresenter.loadUserInfo()` 是「先本地、再远端」的典型写法：

```java
mUserInfo = DBManager.getInstance().getUserInfo(UserCache.getId());
if (mUserInfo == null || isFirst) {
    isFirst = false;
    ApiRetrofit.getInstance().getUserInfoById(UserCache.getId())...
        // 成功后：new UserInfo(...) → 补头像兜底 → 写回 Friend 表 → fillView()
} else {
    fillView();
}
```

两个细节：

- 头像是 `Uri.parse(result.getPortraitUri())`，如果服务端返回空串，会退到 `DBManager.getPortraitUri(userInfo)` 用昵称生成默认头像（融云的头像生成规则，见 `util/RongGenerate.java`）
- 拉完自己的资料会顺手 `saveOrUpdateFriend(new Friend(...))`，把自己也写进 `friend` 表 —— 建群时 `getFriendById(UserCache.getId())` 依赖这条记录

`refreshUserInfo()` 是给广播回调用的：改完昵称/头像后重新读本地，本地没有才重新请求。

### 入口

| 控件 | 行为 |
|---|---|
| `llMyInfo` | `jumpToActivityAndClearTop(MyInfoActivity.class)` 个人信息页 |
| `ivHeader` / `tvName` / `tvAccount` | 纯展示，昵称来自 `mUserInfo.getName()`，账号文案是 `R.string.my_chat_account`（「微信号：%s」） |
| `ivQRCordCard` | `showQRCard()` 弹出二维码名片（`include_qrcode_card.xml` + `CustomDialog`），不是新页面 |
| `oivAlbum` | 打开作者简书主页 |
| `oivCollection` | 打开作者 CSDN 主页 |
| `oivWallet` | 打开作者 OSChina 主页 |
| `oivCardPaket` | 打开作者 GitHub 主页 |
| `oivSetting` | `jumpToActivityAndClearTop(SettingActivity.class)` |

注意：这四行「我的相册 / 我的收藏 / 我的钱包 / 我的卡包」在本项目里是**指向作者主页的外链**，属于占位实现，不是微信原版的业务功能。看到 `AppConst.WeChatUrl.MY_*` 就知道是占位。

## 3. 个人信息相关页面

| 页面 | 作用 | 成功后广播 |
|---|---|---|
| `MyInfoActivity` | 个人信息主页：头像、昵称、二维码、性别、地区、个性签名 | 接收 `CHANGE_INFO_FOR_CHANGE_NAME` |
| `ChangeMyNameActivity` | 修改昵称 | 发 `CHANGE_INFO_FOR_ME` 与 `CHANGE_INFO_FOR_CHANGE_NAME` |
| `QRCodeCardActivity` | 二维码名片全屏页（与 `MeFragment` 的弹窗版是两套入口） | — |
| `MyLocationActivity` | 选位置：地图选点 + 周边 POI 列表，`setResult` 回传 `LocationData` | — |
| `TakePhotoActivity` | 拍照 + 裁剪，供头像与聊天图片使用 | — |
| `ShowBigImageActivity` | 查看大图，支持缩放与保存 | — |

`MyLocationActivity` 的回传契约要记住：

```java
LocationData locationData = (LocationData) data.getSerializableExtra("location");
```

`SessionActivity` 的 `REQUEST_MY_LOCATION` 分支直接取这个 key，改名会导致发位置消息时 NPE。

## 4. 设置页

`SettingActivity` 只有三个条目，`createPresenter()` 返回 `null` —— 它继承的是 `BaseActivity`，没有 MVP 的 P 层，属于纯静态页。

| 控件 | 行为 |
|---|---|
| `oivAbout` | 跳 `AboutActivity` |
| `oivHelpFeedback` | 打开 `AppConst.WeChatUrl.HELP_FEED_BACK`（微信客服 H5） |
| `oivExit` | 弹出 `dialog_exit.xml`，两个选项 |

退出弹窗的两个分支差别很大，别混：

```java
// 退出登录
RongIMClient.getInstance().logout();      // 断开并清融云会话
UserCache.clear();                        // 清用户缓存
ApiRetrofit.getInstance().clearCookies(); // 清 Cookie
ApiRetrofit.getInstance().clearResponseCache(); // 清响应缓存
jumpToActivityAndClearTask(LoginActivity.class);

// 退出应用
RongIMClient.getInstance().disconnect();  // 只断开，不清登录态
MyApp.exit();                             // 关掉所有 Activity 并杀进程
```

「退出登录」不会清本地数据库（好友、群、会话记录都还在），下次登录同一账号仍能看到历史；要彻底清干净得手动删 `lqr_wechat.db`。

## 5. 关于页与 WebView

| 页面 | 说明 |
|---|---|
| `AboutActivity` | 版本号 `1.0`、开源协议、作者信息；文案里有「不涉及任何版权问题」的声明 |
| `WebViewActivity` | 通用 H5 容器，`ProgressWebView` 带进度条，地址通过 Intent extra 传入 |

`WebViewActivity` 是所有外链的统一出口（`MainActivity.jumpToWebViewActivity(url)`），改 UA、加 JS 桥、处理下载都应该改这一个地方。

## 6. 相关广播

| 广播 | 触发场景 | 接收方 |
|---|---|---|
| `CHANGE_INFO_FOR_ME` | 我的资料变更 | `MeFragment` → `refreshUserInfo()` |
| `CHANGE_INFO_FOR_CHANGE_NAME` | 昵称变更 | `MyInfoActivity` |
| `CHANGE_INFO_FOR_USER_INFO` | 他人资料变更 | `UserInfoActivity` |
| `CLOSE_CURRENT_SESSION` | 会话被删/退群 | `SessionActivity` 自动关闭 |

广播都定义在 `app/AppConst.java`，收发统一走 `manager/BroadcastManager.java`：

```java
BroadcastManager.getInstance(context).register(action, receiver);   // 注册
BroadcastManager.getInstance(context).sendBroadcast(action);        // 发送
BroadcastManager.getInstance(context).unregister(action);           // 反注册
```

它内部是**普通 `registerReceiver`**（`mContext` 取的是 `getApplicationContext()`），不是 `LocalBroadcastManager`，因此：

- 广播是全局的，同进程内任何模块都能收到，也能被 `adb shell am broadcast` 触发（调试时很有用）
- 接收器挂在 Application 上，`unregister` 必须与 `register` 成对，否则会泄漏
- 内部用 `HashMap<String, BroadcastReceiver>` 按 action 存一条，**同一个 action 注册两次会覆盖映射**，之后 `unregister(action)` 只反注册后一个 —— 需要多个接收器时不要共用一个 action

## 7. 改动这块代码时的检查清单

1. 改「我的」页条目：先确认目标是不是 `AppConst.WeChatUrl.MY_*` 占位，别把外链当成待实现功能去做。
2. 改退出逻辑：分清「退出登录」和「退出应用」，前者要清缓存与 Cookie，后者只断连。
3. 改二维码名片：`MeFragment` 用弹窗、`QRCodeCardActivity` 用整页，两处都要改，否则风格会不一致。
4. 改 WebView：所有外链都过 `WebViewActivity`，改一处即可全局生效；但要注意它同时承担了 H5 支付、客服等场景，改 JS 开关前先确认没有依赖。
