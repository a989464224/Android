# ADR 0006: 持久 Cookie 与离线缓存的隔离策略

- 状态：accepted
- 日期：2026-11-29
- 相关：`docs/NETWORK_STACK.md`、`docs/SESSION_STATE.md`、`docs/API.md`

## 背景

服务端用 Cookie 维持会话，客户端需要在进程重启后免登录。同时 App 有离线查看联系人/群组的需求。两者都依赖 OkHttp 缓存，若处理不当会出现账号串数据：下一个账号离线时读到上一个账号的响应，或复用上一个账号的 Set-Cookie。

## 决策

1. 使用 `PersistentCookieJar`（`SetCookieCache` + `SharedPrefsCookiePersistor`）持久保存 Cookie。
2. HTTP 响应缓存限制为 10 MiB，仅缓存成功的 GET。
3. 带 `Set-Cookie`、非 2xx/3xx 成功响应、或服务端标记 `no-store` 的响应一律改写为 `no-store`。
4. 移除 `Pragma`、`ETag`、`Last-Modified`，避免 304 合并旧 `Set-Cookie` 进缓存。
5. 离线时通过 `maxStale(28, DAYS)` 接受陈旧缓存。
6. 退出登录时同时调用 `clearCookies()` 与 `clearResponseCache()`，并清理 `UserCache` 与本地用户表。

## 理由

- Cookie 必须跨进程重启保留，SharedPrefs 持久化是最低成本方案。
- OkHttp 默认会缓存部分带 Cookie 的响应，离线重放会把 Set-Cookie 重新注入 cookieJar，因此必须显式 `no-store`。
- 网络拦截器（而非应用拦截器）改写响应，才能影响真正被写入缓存的内容。
- 28 天的 maxStale 是离线可用性与数据新鲜度的折中；联系人和群组数据变化不频繁。

## 后果

- 登录态在重启后保留；切换账号需显式清理四类状态，遗漏任一项都可能导致串号。
- 所有 POST/PUT 请求不会被缓存；GET 响应即使 `max-age=0` 也会每次联网校验，离线时才用旧缓存。
- 调试时 `BuildConfig.DEBUG` 下的 `LoggingInterceptor` 会打印 header（含 Cookie），发布包不会添加该拦截器。
