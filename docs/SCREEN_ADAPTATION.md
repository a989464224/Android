# 屏幕与多密度适配

这个项目的视觉稿是照着 1080×1920（xxhdpi）做的，尺寸单位混用了 `dp`、`sp` 和 `px`，是最容易在不同机器上「看起来不一样」的地方。本文记录现状、已知偏差和建议做法。

## 1. 资源目录现状

| 目录 | 文件数 | 说明 |
|---|---|---|
| `layout` | 64 | 只有一套，**没有 `layout-land`、`layout-sw600dp`、`layout-w600dp`** |
| `drawable` | 52 | 矢量/形状/selector 等与密度无关的资源 |
| `drawable-xhdpi` | 49 | 位图切图只有这一档 |
| `drawable-hdpi` | 1 | 只有一张 |
| `mipmap-hdpi` | 135 | 应用图标与大部分小图标 |
| `mipmap-xxhdpi` | 41 | 同上，部分图标只有 xxhdpi |
| `anim` | 4 | `slide_left_in/out`、`slide_right_in/out`，页面进出场动画 |
| `color` | 1 | `selector_login_btn.xml` |
| `values` | — | `colors.xml`（47 色）、`dimens.xml`（9 项）、`styles.xml`、`strings.xml`（218 条） |

缺的后缀（`drawable-mdpi`、`mipmap-mdpi`、`mipmap-xhdpi`、`drawable-xxhdpi`）不必补齐 —— Android 会按比例缩放已有的最近一档，代价是 mdpi 设备上略微模糊，不影响布局。

真正的问题是**没有横屏与平板布局**：`land` 场景下 64 个布局全部是竖屏结构，横屏时会拉长或被挤压；`sw600dp` 缺失导致平板上是「放大的手机界面」。这两项属于设计层面的工作，不是改几行代码能解决的。

## 2. 单位使用情况

统计自 `res/layout` 下所有 XML：

| 单位 | 出现次数 | 评价 |
|---|---|---|
| `dp` | 181 | 正确 |
| `px` | 150 | **问题所在**，同一份布局在不同密度设备上物理尺寸不同 |
| `sp`（`textSize`） | 148 | 正确 |
| `px`（`textSize`） | 66 | **问题所在**，字号不随系统字体缩放 |

`dimens.xml` 里 9 个尺寸**全部是 `px`**：

```xml
<dimen name="activity_horizontal_margin">32px</dimen>
<dimen name="main_bottom_iv_horizontal_size">58px</dimen>
<dimen name="item_margin_left_and_right">25px</dimen>
<dimen name="option_item_margin_top">42px</dimen>
```

这些值是按 xxhdpi（density 3.0）量出来的：`32px` 在 xxhdpi 上等于 `10.67dp`，在 xhdpi 上等于 `16dp`，在 hdpi 上等于 `21.3dp`。也就是说**同一份布局在低密度设备上留白会明显变大，在高密度设备上会变小**。

`textSize` 的分布更能说明问题：

| 值 | 次数 |
|---|---|
| `12sp` | 67 |
| `14sp` | 34 |
| `16sp` | 29 |
| `24px` | 23 |
| `28px` | 22 |
| `15sp` | 10 |
| `35px` | 5 |
| `30px` | 5 |
| `32px` | 4 |
| `25px` | 3 |

`24px` / `28px` 这批集中在聊天页与登录页的大标题上，是「看起来刚好」的经验值；但用 `px` 写的字号**不会跟随系统「字体大小」设置变化**，用户把字体调大后这些标题纹丝不动，属于无障碍缺陷。

## 3. 换算基准

项目按 xxhdpi 设计，所以 px → dp 的换算就是除以 3：

| px | dp（xxhdpi） |
|---|---|
| 15 | 5 |
| 24 | 8 |
| 25 | 8.33 → 8 |
| 28 | 9.33 → 9 |
| 30 | 10 |
| 32 | 10.67 → 11 |
| 35 | 11.67 → 12 |
| 40 | 13.33 → 13 |
| 42 | 14 |
| 58 | 19.33 → 19 |
| 150 | 50 |

改造时建议直接用上表的 dp 值替换，不要保留小数（Android 会按设备密度自己折算）。

## 4. 推荐做法

### 4.1 布局里的固定尺寸

```xml
<!-- 不推荐 -->
<TextView android:textSize="24px" android:layout_marginLeft="25px" />

<!-- 推荐 -->
<TextView android:textSize="16sp" android:layout_marginStart="8dp" />
```

优先级：`dp`/`sp` > `wrap_content`/`match_parent` > `weight` > 固定值。能用 `wrap_content` 的地方不要写死宽高，`ImageView` 的图标类尺寸才用固定 dp。

### 4.2 边距与字号收进 dimens

```xml
<!-- values/dimens.xml -->
<dimen name="space_page">16dp</dimen>
<dimen name="text_title">16sp</dimen>
<dimen name="text_body">14sp</dimen>
<dimen name="text_caption">12sp</dimen>
```

收进 `dimens.xml` 之后，要适配平板只需新建 `values-sw600dp/dimens.xml` 覆盖同名项，布局文件一行都不用改。这是本项目最省力的改造路径。

### 4.3 横屏

若只是想让横屏不崩，可以在 `AndroidManifest.xml` 给主要页面锁竖屏：

```xml
<activity android:name=".ui.activity.SessionActivity"
          android:screenOrientation="portrait" />
```

代价是平板上也被锁死。要真正支持横屏，得为聊天页、主界面补 `layout-land`，工作量远大于锁屏。

### 4.4 长屏与刘海屏

`minSdk 16` + `targetSdk 25` 的组合下，没有 `WindowInsets` 的通用方案。项目用 `StatusBarUtil` 手动染状态栏，在 18:9 以上的长屏上表现正常（因为布局大量使用 `match_parent` 与 `weight`），但在刘海屏上顶部内容可能被裁。若要支持，需要 `values-v28/styles.xml` 里加 `android:windowLayoutInDisplayCutoutMode="shortEdges"`，并把顶部栏内边距改为动态计算。

## 5. 自测清单

改完尺寸相关的东西，至少在以下四种设备/模拟器上过一遍：

| 配置 | density | 关注点 |
|---|---|---|
| 480×800 hdpi | 1.5 | 低密度下 px 值会变大，检查文字是否换行、按钮是否被挤 |
| 720×1280 xhdpi | 2.0 | 主流中端机，检查列表项高度与图标比例 |
| 1080×1920 xxhdpi | 3.0 | 设计基准，应与设计稿一致 |
| 1440×2560 560dpi | 3.5 | 高密度，检查 px 值是否偏小、点击区是否低于 48dp |

同时把系统字体调到「最大」，确认没有文字被裁切 —— 这一步能立刻暴露所有用 `px` 写的字号。

## 6. 其它资源现状

- `mipmap-hdpi` 有 135 个文件、`mipmap-xxhdpi` 只有 41 个：缺的那部分会被缩放，视觉上只在 4K 屏放大查看时能看出模糊，日常使用无感。
- `drawable-hdpi` 只有 1 张：同上。
- `anim` 只有 4 个滑动动画：页面转场统一，没有冗余。
- `colors.xml` 里有 47 个具名颜色，但布局中仍有 **46 处硬编码色值**（`#99ffffff`、`#E5E5E5`、`#989898`、`#000`、`#fff` 之类），改主题时要连这些一起全局搜索替换，只改 `colors.xml` 是不够的。
