# 登录链路源码走读

本文描述从启动页到主页面的实际调用顺序，涉及 `SplashActivity`、`LoginActivity`、`LoginAtPresenter`、`ApiRetrofit`。

## 1. 启动页

`ui/activity/SplashActivity.java` 是入口页面。它检查本地是否已有登录态（读 `UserCache`），决定直接进入 `MainActivity` 还是跳到 `LoginActivity`。相关资源：`activity_splash.xml`、`mipmap-hdpi/splash.jpg`。

## 2. 登录页

`ui/activity/LoginActivity.java` 对应 `activity_login.xml`，持有手机号与密码输入框。`LoginAtPresenter` 通过 `@Bind` 绑定 View 中的控件，View 接口是 `ui/view/ILoginAtView`。

## 3. Presenter 的登录方法

`LoginAtPresenter.login()` 的实际流程：

1. 从 `getView().getEtPhone()` / `getEtPwd()` 取输入并 `trim()`。
2. 用 `TextUtils.isEmpty()` 校验，为空则 `UIUtils.showToast(R.string.phone_not_empty / password_not_empty)` 并返回。
3. `mContext.showWaitingDialog(please_wait)` 显示等待框。
4. 调用 `ApiRetrofit.getInstance().login(AppConst.REGION, phone, pwd)`，链式接 `subscribeOn(Schedulers.io())` 与 `observeOn(AndroidSchedulers.mainThread())`。
5. 成功回调中读 `loginResponse.getCode()`：
   - `code == 200`：`UserCache.save(id, phone, token)`，然后 `mContext.jumpToActivityAndClearTask(MainActivity.class)` 清空任务栈进入主页。
   - 其他值：`new ServerException(getString(R.string.login_error) + code)` 交给 `loginError()`。
6. 错误回调直接走 `loginError(Throwable)`。

注意 code 非 200 时不是走 RxJava 的 onError，而是 Presenter 主动构造 `ServerException` 传给同一个错误处理方法。

## 4. 错误处理

`loginError(Throwable)` 做三件事：`LogUtils.e(throwable.getLocalizedMessage())`、`UIUtils.showToast(...)`、`mContext.hideWaitingDialog()`。成功分支里也调用了 `hideWaitingDialog()`。

`model/exception/ServerException.java` 继承 `Exception`，提供两个构造器：`ServerException(int errorCode)` 会拼上 `R.string.error_code`，`ServerException(String message)` 直接透传。登录场景用的是后者。

## 5. 请求与响应模型

- 请求：`model/request/LoginRequest.java`
- 响应：`model/response/LoginResponse.java`，`getResult()` 提供 id 与 token
- 地区常量：`AppConst.REGION`

## 6. 登录后的状态

`UserCache.save()` 把 id / phone / token 写入 SharedPreferences（见 `SESSION_STATE.md`），但 Cookie 与响应缓存由 `BaseApiRetrofit` 的 `PersistentCookieJar` 维护，两者独立。退出登录时要同时清理，见 `NETWORK_STACK.md` 与 `SESSION_STATE.md`。

## 7. 相关文档

- `API.md`：登录 endpoint 与响应结构
- `NETWORK_STACK.md`：`ApiRetrofit` 的 OkHttp 配置
- `THREADING.md`：`Schedulers.io()` 与线程池的关系
- `CRASH_AND_EXCEPTIONS.md`：异常处理的整体约定
