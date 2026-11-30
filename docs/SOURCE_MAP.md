# 源码包地图

`app/src/main/java` 下共有 226 个 Java 文件，其中 `com.lqr.wechat` 是业务包，`cn.sharesdk.onekeyshare` 是 ShareSDK 附带的源码。

## 1. 包与文件数

按当前 HEAD 统计（目录 → 文件数）：

| 包 | 文件数 | 职责 |
|---|---|---|
| `model/response` | 39 | 服务端响应数据类 |
| `ui/activity` | 26 | 页面 Activity |
| `model/request` | 26 | 服务端请求数据类 |
| `util` | 20 | 工具类（时间、图片、文件、拼音、正则等） |
| `ui/view` | 18 | Presenter 持有的 View 接口 |
| `ui/presenter` | 18 | MVP 的 Presenter |
| `widget` | 7 | 自定义 View，见 `WIDGETS.md` |
| `ui/fragment` | 5 | 主页三个 Tab 及两个子页 |
| `ui/base` | 5 | `BaseActivity` / `BaseFragment` / `BasePresenter` 等基类 |
| `model/data` | 3 | IM 消息的 extra 数据结构 |
| `db/model` | 3 | LitePal 三张表实体，见 `DATABASE.md` |
| `api/base/persistentcookiejar/{persistence,cache}` | 3 + 3 | 持久 Cookie 实现，见 `NETWORK_STACK.md` |
| `ui/adapter` | 2 | 列表适配器 |
| `thread` | 2 | `ThreadPoolFactory` / `ThreadPoolProxy` |
| `model/message` | 2 | 自定义 IM 消息 |
| `manager` | 2 | `BroadcastManager` / `JsonMananger` |
| `app` | 2 | `MyApp` / `AppConst` |
| `api` / `api/base` | 2 / 2 | Retrofit 接口与 OkHttp 配置 |
| `wxapi` / `sdk` / `apshare` | 各 1 | 微信回调入口、SDK 封装、分享 |
| `model/redpacket` / `model/exception` / `model/cache` | 各 1 | 红包签名模型、`ServerException`、`UserCache` |
| `db` / `api/redpacket` / `app/base` | 各 1 | `DBManager`、红包签名接口、`BaseApp` |

## 2. 命名约定

- Activity 与 Presenter 配对：`LoginActivity` ↔ `LoginAtPresenter`，View 接口为 `ILoginAtView`。`At` 表示 Activity，`Fg` 表示 Fragment，见 `GLOSSARY.md`。
- 请求/响应类以 `Request` / `Response` 结尾，集中在 `model/request`、`model/response`，见 `API.md`。
- 工具类以 `Utils` 结尾，如 `TimeUtils`、`PinyinUtils`、`FileUtils`。
- Presenter 通过 `@Bind` 绑定控件（ButterKnife 7 风格），见 `BUILD_TOOLCHAIN.md` 的版本冲突说明。

## 3. 阅读顺序建议

1. `app/MyApp.java` —— 全局初始化入口。
2. `ui/base/BaseActivity.java` 与 `ui/base/BasePresenter.java` —— MVP 骨架。
3. `ui/activity/MainActivity.java` 与 `ui/fragment/FragmentFactory.java` —— 主页与 Tab 装配。
4. 按 `modules/CHAT.md`、`modules/CONTACTS.md`、`modules/DISCOVERY_SETTINGS.md` 走读三条主链路。
5. 需要看数据出入口时再读 `api/ApiRetrofit.java`、`db/DBManager.java`、`manager/BroadcastManager.java`。

## 4. 其他目录

- `app/src/main/aidl`：跨进程接口（如有）。
- `app/src/main/assets`：`litepal.xml` 等配置。
- `app/libs`：本地 jar/so/aar，见 `THIRD_PARTY.md`。
- `libraries/`：7 个 git submodule，见 `LOCAL_MODULES.md`。
