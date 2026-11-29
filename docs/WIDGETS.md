# 自定义控件目录

`com.lqr.wechat.widget` 下共有 7 个自定义 View，均被 `app/src/main/res/layout` 中的布局直接引用。

| 类 | 基类 | 作用 |
|---|---|---|
| `QuickIndexBar` | `View` | 联系人右侧字母导航条；`LETTERS` 含 `↑`、`☆`、A–Z、`#` |
| `BubbleImageView` | `ImageView` | 聊天气泡形状头像/图片，通过 `LOCATION_LEFT` 等常量区分方向 |
| `AutoToolbar` | `android.support.v7.widget.Toolbar` | 带自动布局适配的标题栏，内部持有 `AutoLayoutHelper` |
| `AutoCardView` | `android.support.v7.widget.CardView` | 自动布局适配的卡片容器 |
| `CircularProgressBar` | `View` | 圆形进度条 |
| `ProgressWebView` | `WebView` | 带进度显示的网页容器 |
| `CustomDialog` | `Dialog` | 统一风格的对话框 |

`QuickIndexBar` 的 `mTextSize` 使用 `TypedValue.applyDimension(COMPLEX_UNIT_DIP, 14, metrics)` 计算，字号随系统密度变化；`mCellHeight` 按可用高度与字母数均分，触摸事件映射为字母选择。

`BubbleImageView` 使用 `BitmapShader` 与 `Path` 裁剪，支持左右气泡方向；修改绘制逻辑时注意 `Shader` 矩阵需要随图片尺寸重新设置，否则大图会重复采样。

`AutoToolbar` 通过反射与 `R.styleable.Toolbar` 读取标题/子标题字号，并借助 `com.zhy.autolayout` 的 `AutoLayoutHelper` 做尺寸适配。`AutoCardView` 同理，因此这两个控件不应脱离 auto-layout 的基布局单独使用。

相关文档：`DESIGN.md`（颜色与字号）、`SCREEN_ADAPTATION.md`（密度与 dp/px）、`modules/CONTACTS.md`（`QuickIndexBar` 的实际使用场景）、`modules/CHAT.md`（`BubbleImageView` 的使用场景）。
