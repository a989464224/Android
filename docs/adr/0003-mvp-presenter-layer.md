# ADR 0003：用 MVP + 泛型基类组织页面

- 状态：已采纳
- 日期：2026-11-29
- 决策者：维护者

## 背景

项目有 26 个 Activity 和 4 个 Fragment，页面之间的差异很大：登录页只有表单校验，聊天页要处理录音、图片、位置、红包、撤回、草稿；但它们共享同一套生命周期与「取控件 → 更新 UI」的重复代码。

2017 年的约束：

1. 没有 Jetpack。`ViewModel`、`LiveData`、`Lifecycle` 都还不存在（Architecture Components 1.0 在 2017 年底才发布，且绑定 AndroidX 前身）
2. `compileSdkVersion 25`，不能引 AndroidX
3. 大量异步回调来自融云 SDK（`RongIMClient.ResultCallback`）与 Retrofit + RxJava 1，需要有一个地方统一处理「回调来了但页面已经销毁」
4. 所有页面都已经用 ButterKnife 7 的 `@Bind` 绑控件，希望把「绑控件」与「写业务」分开

## 决策

采用 **MVP + 泛型基类**，把「页面」拆成三部分：

```java
// 1. View 接口：只声明页面能对外提供什么
public interface ISessionAtView {
    BGARefreshLayout getRefreshLayout();
    LQRRecyclerView getRvMsg();
    EditText getEtContent();
}

// 2. Presenter：持有 View 的弱引用，写业务
public class BasePresenter<V> {
    public BaseActivity mContext;              // 强引用，用于弹 Dialog / 跳转
    protected Reference<V> mViewRef;            // 弱引用，避免持有已销毁页面

    public void attachView(V view) { mViewRef = new WeakReference<>(view); }
    public void detachView() { if (mViewRef != null) { mViewRef.clear(); mViewRef = null; } }
    public V getView() { return mViewRef != null ? mViewRef.get() : null; }
}

// 3. 基类：把泛型绑起来，自动 attach / detach
public abstract class BaseActivity<V, T extends BasePresenter<V>> extends AppCompatActivity {
    protected T mPresenter;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mPresenter = createPresenter();
        if (mPresenter != null) mPresenter.attachView((V) this);
    }

    @Override protected void onDestroy() {
        super.onDestroy();
        if (mPresenter != null) mPresenter.detachView();
    }

    protected abstract T createPresenter();
}
```

命名上区分页面类型：Activity 对应的 Presenter 叫 `XxxAtPresenter`、接口叫 `IXxxAtView`；Fragment 对应的叫 `XxxFgPresenter` / `IXxxFgView`。看文件名就能判断它服务谁。

子类只实现四个方法，生命周期由基类管：

```java
public void init()          // 取 Intent 参数、初始化成员
public void initView()      // 找控件、设初始状态
public void initData()      // 发起第一次数据请求
public void initListener()  // 挂事件
```

## 后果

得到的：

- **生命周期安全（机制在，但没被用起来）**。`attachView` 用 `WeakReference`，`onDestroy` 里 `detachView` 清引用；`BasePresenter` 也提供了 `isViewAttached()`。但实际代码里 **`isViewAttached()` 一次都没被调用过**，Presenter 的回调普遍直接 `getView().setXxx(...)`，一旦回调晚于 `onDestroy`，`getView()` 返回 `null` 就会 NPE。这套机制目前只是「提供了」，不等于「用上了」
- **业务与页面分离**。网络请求、数据拼装、数据库读写都落在 Presenter 里，Activity 只做「取控件 → 调 Presenter」。理论上 Presenter 可测，但现状是 `app/src/test` 下的 4 个测试类只覆盖 `PinyinUtils` / `RegularUtils` / `StringUtils` / `TimeUtils`，**没有任何 Presenter 测试** —— 因为 `BasePresenter` 构造时要传 `BaseActivity`，脱离 Android 环境不好造
- **模板统一**。26 个页面结构完全一致，新人看一个就会看全部
- **`At` / `Fg` 前缀降低了认知成本**，比 `XxxContract.Presenter` 这种嵌套接口更直观

失去的：

- **`mContext` 是强引用**。`BasePresenter` 里 `public BaseActivity mContext` 直接存了 Activity，虽然 `detachView` 会清 `mViewRef`，但 `mContext` 一直指着已销毁的 Activity。只要 Presenter 实例被某个静态变量、RxJava 订阅或融云回调持有，就会泄漏。项目里的规避方式是 Presenter 不自己持有静态引用，但这是**约定，不是机制**
- **配置变更会重建页面**。横竖屏切换时 Activity 重建，新的 Presenter 从零开始拉数据，聊天页的历史消息、输入框草稿都要靠融云 SDK 的 draft 与本地库重新拼，体验上有一次可见的闪烁
- **View 接口退化成控件 getter**。`ISessionAtView` 里全是 `getXxx()`，实际等价于「把 findViewById 结果暴露出去」，Presenter 直接操作控件，MVC 那层抽象没真正建立
- **页面容易变胖**。`SessionActivity` 736 行、`SessionAtPresenter` 617 行，因为「哪些逻辑该留 View、哪些该进 Presenter」没有硬约束，最后都堆在 Presenter 里
- **没有 Contract 文件**。接口在 `ui/view/`、实现在 `ui/presenter/`、页面在 `ui/activity/`，三处分开放，改一个功能要跳三个目录

## 备选方案

| 方案 | 为什么没选 |
|---|---|
| **MVC（Activity 全包）** | 最简单，但 26 个页面里聊天页那种复杂度会让 Activity 涨到 1500 行以上；且异步回调无法统一管理 |
| **MVVM + DataBinding** | 2017 年 DataBinding 的编译速度极差（每次改布局全量重编），且与 ButterKnife 的 `@Bind` 冲突；`ViewModel` 当时还不存在 |
| **MVP + Contract 嵌套接口（Google 官方示例写法）** | 每个页面一个 `XxxContract` 类里嵌 `View` 与 `Presenter` 两个接口。更规范，但会让类数量翻倍（26 → 52），单人项目里收益不明显 |
| **RxJava 全响应式（无 Presenter）** | Activity 直接订阅 Observable，回调里操作 UI。省掉一层，但错误处理与线程切换要每个页面重写一遍 |
| **Dagger 注入 Presenter** | 依赖注入能解决 Presenter 的构造问题，但引入编译期注解处理器后构建时间从 40 秒涨到 3 分钟以上，与当时的开发节奏冲突 |

## 如果要演进

真要改成 MVVM 的话，代价最小的是渐进式：

1. 先给 `BasePresenter` 的 `mContext` 改成 `WeakReference<BaseActivity>`，堵住已知泄漏（10 行改动，风险低）
2. 抽 `XxxContract` 嵌套接口，把 View 的 getter 换成有语义的 `showXxx()` / `hideXxx()`（这一步不改变架构，只是把「直接操作控件」收敛成「通知页面」）
3. 新页面用 MVVM，老页面不动，两者共存（需要先解决 AndroidX 依赖 —— 那是 [ROADMAP.md](../ROADMAP.md) 里独立的一条）

在 `compileSdk 25` + support 库的前提下，第 3 步做不到；所以第 1、2 步是当前唯一现实的改进方向。
