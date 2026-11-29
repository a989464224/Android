# 开发前后检查清单

这份清单把散落在其他文档里的检查项集中到一处，按「首次接触 → 改代码 → 提交前」三个阶段组织。

## 1. 首次接触工程

- [ ] 用 `git clone --recurse-submodules` 克隆，或执行 `git submodule update --init --recursive`（见 `LOCAL_MODULES.md`）。
- [ ] 阅读 `ONBOARDING.md`、`GLOSSARY.md`、`ARCHITECTURE.md`。
- [ ] 接受当前工程不可编译的事实，先看 `BUILD_TOOLCHAIN.md` 的版本矩阵与不兼容点。
- [ ] 确认本机 JDK / Gradle / SDK 版本，与 `DEVELOPMENT.md` 对照。

## 2. 改代码时

- [ ] 新增网络请求：同时更新 `API.md` 的 endpoint 表和 `model/request`、`model/response` 下的数据类。
- [ ] 改登录/退出链路：按 `SESSION_STATE.md` 检查 `UserCache`、cookie、响应缓存、融云连接是否都处理了。
- [ ] 改拦截器：注意 `NETWORK_STACK.md` 中 application 与 network 拦截器的分工，以及 `Set-Cookie` 的 `no-store` 规则。
- [ ] 新增页面：遵循 `ui/base` 下的 MVP 基类，参考 `modules/CHAT.md` 的 Presenter/View 组织方式。
- [ ] 新增自定义 View：先看 `WIDGETS.md`，避免重复造轮子。
- [ ] 新增资源：按 `RESOURCES.md` 补齐密度桶与多语言目录。
- [ ] 新增三方 SDK：按 `THIRD_PARTY.md` 记录来源与许可证，并在 `PERMISSIONS.md` 中核对权限。
- [ ] 改消息类型：按 `MESSAGE_PROTOCOL.md` 同步注册自定义消息，并检查 7 种已有类型是否受影响。

## 3. 提交前

- [ ] `git status` 确认没有把 `.workbuddy/` 或构建产物加入提交。
- [ ] 提交信息符合 `GIT_WORKFLOW.md` 的格式。
- [ ] 按 `CODE_STYLE.md` 检查命名与格式化。
- [ ] 按 `TESTING.md` 的手工清单回归聊天、联系人、设置三条主链路。
- [ ] 涉及界面改动时按 `SCREEN_ADAPTATION.md` 检查多分辨率表现。
- [ ] 涉及用户可见文案时按 `I18N.md` 检查中英文。
- [ ] 更新 `CHANGELOG.md` 与相关文档索引（README 顶部）。

## 4. 遇到问题时

先看 `TROUBLESHOOTING.md`；构建失败优先查 `BUILD_TOOLCHAIN.md`；运行时崩溃按 `DEBUG.md` 抓日志；仍未解决再按 `CONTRIBUTING.md` 的方式提 Issue。
