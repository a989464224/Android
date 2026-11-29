# 网络层：Retrofit + OkHttp 配置

本文只描述仓库里实际存在的配置，入口是 `com.lqr.wechat.api.base.BaseApiRetrofit`，业务接口集中在 `com.lqr.wechat.api.ApiRetrofit`。

## 1. OkHttpClient 配置

`BaseApiRetrofit` 构造 `OkHttpClient` 时设置了：

| 项 | 值 | 说明 |
|---|---|---|
| connectTimeout | 15s | 显式覆盖 OkHttp 默认 10s |
| readTimeout | 30s | 慢网下传输图片等较大 body |
| writeTimeout | 30s | 同上 |
| cache | 10 MiB | 目录 `context.getCacheDir()/response` |
| cookieJar | `PersistentCookieJar` | `SetCookieCache` + `SharedPrefsCookiePersistor` |

版本由根目录 `build.gradle` 的 `ext` 统一声明：`retrofitVersion = 3.0.0`、`okhttpVersion = 5.5.1`、`supportLibVersion = 25.3.1`。

## 2. 三个拦截器

1. `REWRITE_HEADER_CONTROL_INTERCEPTOR`（application）：给每个请求加 `Content-Type: application/json`。
2. `OFFLINE_CACHE_INTERCEPTOR`（application）：`NetUtils.isNetworkAvailable()` 为 false 时，用 `CacheControl.maxStale(28, DAYS)` 允许读旧缓存，避免直接失败。
3. `REWRITE_CACHE_CONTROL_INTERCEPTOR`（network）：只有成功且无 `Set-Cookie`、未被服务端标记 `no-store` 的 GET 响应才改写为 `public, max-age=0`；其余响应统一 `no-store`。同时移除 `Pragma`、`ETag`、`Last-Modified`。

网络拦截器而不是应用拦截器负责改写，是因为只有前者写回的响应才会被 OkHttp 缓存。

`ETag`/`Last-Modified` 被移除的原因：若保留，304 会把旧的 `Set-Cookie` 合并进缓存，进而污染下一个账号的 cookieJar。`Set-Cookie` 存在时强制 `no-store` 也是为了避免离线期间把 Set-Cookie 重放给 cookie jar。

## 3. 日志

`LoggingInterceptor` 只在 `BuildConfig.DEBUG` 下添加，使用 `peekBody(1024 * 1024)` 读取最多 1 MiB 的响应体。发布包不会带这个拦截器，因此日志中不会泄漏 cookie 和用户数据。代码中原本的 `HttpLoggingInterceptor` 配置被保留为注释，当前不生效。

## 4. 退出登录的清理

`clearCookies()` 清掉持久 cookie，`clearResponseCache()` 清掉 `response` 目录。两者都由退出登录链路调用；只清 `UserCache` 而不清这两项，会让下一个账号离线时读到上一个账号的缓存响应或复用会话。

## 5. 与其他模块的关系

- `UserCache`：保存 id / phone / token 到 SharedPreferences，并负责删除本地库中的用户信息。
- `BroadcastManager`：登录态变化后通过 action 广播通知各页面刷新。
- `NetUtils`：由离线缓存拦截器调用，判断当前是否联网。

修改网络层时，请同时检查 `MESSAGE_PROTOCOL.md` 与 `API.md`，避免请求结构与服务端约定脱节。
