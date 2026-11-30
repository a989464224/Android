# ADR 0007：沿用 RxJava 1 + Retrofit 3 的网络响应式栈

- 状态：accepted
- 日期：2026-11-30
- 决策者：维护者
- 相关：ADR 0005、`docs/THREADING.md`、`docs/LOGIN_FLOW.md`

## 背景

源码中的网络与异步调用建立在 RxJava 1 之上，证据包括：

- `app/build.gradle`：`io.reactivex:rxandroid:1.2.1`
- 根 `build.gradle`：`retrofitVersion = 3.0.0`，依赖 `converter-gson` 与 `adapter-rxjava`
- `LoginAtPresenter.login()` 返回 `Observable`，用 `subscribeOn(Schedulers.io())` / `observeOn(AndroidSchedulers.mainThread())`
- `ScanActivity` 用 `rx.Observable`、`rx.functions.Func1`、`rx.schedulers.Schedulers`
- `MyApp` 中 `retrofit2.adapter.rxjava.HttpException` 被多处 catch

全仓库没有 RxJava 2 的 `io.reactivex.Observable` 用法，类型都来自 `rx.*` 包。

## 决策

在整理仓库与补文档时，**保留 RxJava 1 + Retrofit 3 + Gson 的组合**，不迁移到 RxJava 2/3 或协程。

## 理由

1. 本次目标是整理提交历史与文档，不是重写异步架构。迁移需要改动 18 个 Presenter、5 个 Fragment 和多个 Activity，超出范围。
2. 现有代码能自洽：所有订阅都显式指定了 `subscribeOn` / `observeOn`，错误通过 `onError` 或手工 `ServerException` 处理（见 `CRASH_AND_EXCEPTIONS.md`）。
3. 与 ADR 0005 保持一致——先记录现状和风险，技术债单独排期。

## 后果

- 正面：历史 diff 干净，读者能看清原始技术选型。
- 负面：
  - RxJava 1 已停止维护，`adapter-rxjava` 只适配 RxJava 1；升级 Retrofit 或 OkHttp 时容易踩兼容问题（见 `BUILD_TOOLCHAIN.md` 的版本矩阵）。
  - `Disposable` 概念在 RxJava 1 中是 `Subscription`，代码里没有统一在页面销毁时取消订阅，存在回调逃逸风险。
  - 新贡献者更熟悉 RxJava 2/3 或协程，学习成本偏高。
- 后续：若要迁移，建议作为独立分支，按 Presenter → Activity/Fragment → 网络层的顺序分批替换，并用 `TESTING.md` 的清单回归。

## 备选方案

- **RxJava 2 + Retrofit 2 `adapter-rxjava2`**：改动面大，且与当前 Retrofit 3 + OkHttp 5.5.1 的组合仍需重新验证。
- **Kotlin 协程**：工程是纯 Java，引入 Kotlin 会同时改变构建链，风险更高。
- **不用响应式，改回调**：会退化掉现有的线程切换封装，不采用。
