# 构建工具链现状与升级风险

本文记录当前仓库里实际存在的版本组合，以及为什么它无法直接用新版本 Gradle 打开。这是已知技术债的完整说明，状态与 `ROADMAP.md`、`TROUBLESHOOTING.md` 一致。

## 1. 版本矩阵

| 组件 | 版本 | 位置 |
|---|---|---|
| Gradle Wrapper | 9.9.2 | `gradle/wrapper/gradle-wrapper.properties` |
| Android Gradle Plugin | 2.3.0 | 根 `build.gradle` classpath |
| retrolambda 插件 | 3.2.5 | 根 `build.gradle` classpath |
| compileSdkVersion | 25 | `app/build.gradle` |
| buildToolsVersion | 25.0.2 | `app/build.gradle` |
| minSdk / targetSdk | 16 / 25 | `app/build.gradle` |
| support library | 25.3.1 | 根 `build.gradle` ext |
| Retrofit | 3.0.0 | 根 `build.gradle` ext |
| OkHttp | 5.5.1 | 根 `build.gradle` ext |
| ButterKnife | 10.2.3 | `app/build.gradle` |
| Glide | 3.7.0 | `app/build.gradle` |

## 2. 已知不兼容点

1. **AGP 2.3.0 与 Gradle 9.9.2**：AGP 2.3.0 只支持 Gradle 3.3 左右。Wrapper 被升到 9.9.2 后，配置阶段就会失败。
2. **`compile` / `testCompile` / `androidTestCompile` 配置**：这些配置在 Gradle 7 中移除，需改为 `implementation` / `testImplementation` / `androidTestImplementation`。
3. **ButterKnife 版本与注解不匹配**：代码使用 ButterKnife 7 风格的 `@Bind`、`@BindView` 注解，而依赖声明为 10.2.3（该版本的注解包名与 API 已变化），编译会报找不到符号或注解处理器错误。
4. **AndroidX 与 support library 混用**：部分新依赖要求 AndroidX，而工程仍用 `com.android.support:*:25.3.1`，同时引入会出现 duplicate class。
5. **jcenter 下线**：lqr 系列库改走 submodule（见 `LOCAL_MODULES.md`），但部分旧 Maven 坐标仍可能解析不到。

因此 CI 目前为红叉，工程不能原样编译。这是刻意保留的历史状态，不是文档遗漏。

## 3. 升级顺序建议

1. 先把 Wrapper 降到与 AGP 2.3.0 匹配的 Gradle 3.3，确认基线能编译。
2. 统一 ButterKnife 版本与注解（选 7 或 10，不要混用）。
3. 迁移 `compile` 系列配置到新 configuration，同时升级 AGP 到支持新 Gradle 的版本。
4. 一次性迁移 support library → AndroidX，`compileSdkVersion` 同步提升。
5. 重新验证 `LOCAL_MODULES.md` 中 7 个子模块在新 AGP 下的兼容性。

每一步单独提交，便于定位回归。升级过程中请用 `docs/TESTING.md` 的手工清单回归聊天、联系人、登录三条主链路。

## 4. 相关文件

- `gradle/wrapper/gradle-wrapper.properties`
- `build.gradle`
- `app/build.gradle`
- `settings.gradle`
