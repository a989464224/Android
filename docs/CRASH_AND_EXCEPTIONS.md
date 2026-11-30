# 异常与错误处理约定

本文汇总源码里已有的异常处理方式，供新增代码时沿用。不涉及全局崩溃捕获 —— 工程里没有注册 `UncaughtExceptionHandler`。

## 1. ServerException

`model/exception/ServerException.java` 继承 `Exception`，两个构造器：

```java
public ServerException(int errorCode) { this(UIUtils.getString(R.string.error_code) + errorCode); }
public ServerException(String message) { super(message); }
```

服务端返回非 200 时，Presenter 主动构造它（见 `LOGIN_FLOW.md`），而不是让 RxJava 抛错。

## 2. Presenter 的错误回调

典型写法是 `LoginAtPresenter.loginError(Throwable)`：

```java
LogUtils.e(throwable.getLocalizedMessage());
UIUtils.showToast(throwable.getLocalizedMessage());
mContext.hideWaitingDialog();
```

要点：
- 同时记日志和提示用户，`getLocalizedMessage()` 为空时两者都空，这是已知粗糙点。
- 一定要关掉等待框。成功分支也关。
- 错误来自 HttpException 时没有统一解析 HTTP 状态码，直接展示原始信息。

## 3. BroadcastManager 里的异常

`manager/BroadcastManager.java` 的多个方法用 `try/catch (Exception e) { e.printStackTrace(); }` 吞掉异常：

- `register()` 注册 receiver 失败时吞掉。
- `sendBroadcastWithObjct()` 只 catch `HttpException`（其实 `JsonMananger.beanToJson()` 不一定抛这个类型），其他异常会逃逸。

`MyApp.onReceived()` 中解析 `ContactNotificationMessage` 的 extra 时分别 catch `HttpException` 与 `JSONException`，失败则 `return false` 放弃该消息，不崩溃。

## 4. Activity 入参校验

`WebViewActivity.init()` 用 `try/catch (Exception e)` 包住 `getIntent().getExtras()`、`getString("url")`，任何异常都 `e.printStackTrace(); finish();`。`mUrl` 为空也 `finish()`。这是页面入参的防御式写法，新增带参数跳转的页面可参照。

## 5. 日志

`util/LogUtils.java` 提供 `e()`、`sf()` 等静态方法，格式由类内部统一。Debug 构建下网络层还有 `LoggingInterceptor`（见 `NETWORK_STACK.md`）。发布包 `minifyEnabled false`，日志里的类名可读，因此不要在日志中打印手机号、token、消息正文（与 `SECURITY.md` 一致）。

## 6. 已知缺口

- 没有全局崩溃上报。
- RxJava 订阅未统一在页面销毁时取消，回调可能在页面关闭后到达并触发 `getView()` 相关 NPE。
- `ServerException(int)` 依赖 `UIUtils.getString()`，需要上下文已初始化。

这些记录在 `ROADMAP.md` 的技术债清单中。

## 7. 相关文档

- `LOGIN_FLOW.md`、`THREADING.md`、`DEBUG.md`
