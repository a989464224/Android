# 线程模型

工程里有两套并发机制：RxJava 1 的调度器（网络与页面回调）和 `thread` 包的线程池（本地耗时任务）。二者互不隶属。

## 1. RxJava 调度器

网络请求的统一写法（`LoginAtPresenter.login()`、`ApiRetrofit` 的各接口订阅处）：

```java
api.login(...)
   .subscribeOn(Schedulers.io())
   .observeOn(AndroidSchedulers.mainThread())
   .subscribe(onNext, onError);
```

- `subscribeOn(Schedulers.io())`：请求在 IO 线程发起。
- `observeOn(AndroidSchedulers.mainThread())`：回调切回主线程，因此订阅回调里可以直接操作 View 和弹 Toast。
- 依赖：`io.reactivex:rxandroid:1.2.1` 与 `adapter-rxjava`（版本见根 `build.gradle` 的 `retrofitVersion`）。

## 2. thread 包

`com.lqr.wechat.thread` 有两个类：

### ThreadPoolFactory

单例工厂，双重检查加锁（`synchronized (ThreadPoolFactory.class)`）：

| 方法 | 参数 | 用途 |
|---|---|---|
| `getNormalPool()` | `new ThreadPoolProxy(5, 5, 3000)` | 普通任务 |
| `getDownLoadPool()` | `new ThreadPoolProxy(3, 3, 3000)` | 下载任务 |

`keepAliveTime = 3000`，单位是毫秒。

### ThreadPoolProxy

包装一个 `ThreadPoolExecutor`：

- 构造参数：corePoolSize、maximumPoolSize、keepAliveTime。
- `initThreadPoolExecutor()` 也用双重检查加锁，内部：
  - `workQueue = new LinkedBlockingDeque<>()` —— 无界队列
  - `threadFactory = Executors.defaultThreadFactory()`
  - `handler = new ThreadPoolExecutor.AbortPolicy()` —— 任务超限时丢弃并抛异常
  - `unit = TimeUnit.MILLISECONDS`
- 对外方法：`execute(Runnable)`、`submit(Runnable)`（返回 `Future<?>`）、`remove(Runnable)`（取消任务）。

## 3. 并发注意点

1. **无界队列 + AbortPolicy 的组合**：`LinkedBlockingDeque` 无界，maximumPoolSize 实际不会触发，超长任务堆积在队列里。`AbortPolicy` 在 Executor 被 shutdown 后才会真正抛 `RejectedExecutionException`。大量下载任务时内存会增长。
2. **单例的锁粒度**：`ThreadPoolFactory` 锁 class 对象，`ThreadPoolProxy` 锁自身 class 对象，两处各写各的，没有跨类竞争。
3. **手动切回主线程**：`ThreadPoolProxy` 本身不做线程切换。若任务结果要更新 UI，需自行 `runOnUiThread()` 或改用 RxJava。

## 4. 与生命周期的关系

`BasePresenter` 在页面销毁时对 View 用弱引用，但 RxJava 的订阅没有在 `onDestroy` 里统一取消。网络回调在页面关闭后仍可能到达，这是已知风险，见 `adr/0003-mvp-presenter-layer.md` 与 `ROADMAP.md` 的技术债清单。

## 5. 相关文档

- `LOGIN_FLOW.md`：RxJava 调度的具体调用示例
- `CRASH_AND_EXCEPTIONS.md`：错误回调如何统一处理
- `NETWORK_STACK.md`：OkHttp 层的超时设置
