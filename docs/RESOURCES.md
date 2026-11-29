# 资源目录与命名

`app/src/main/res` 的实际目录与文件数（按当前 HEAD 统计）：

| 目录 | 文件数 | 说明 |
|---|---|---|
| `mipmap-hdpi` | 135 | 图标密度桶，数量最多 |
| `layout` | 64 | 页面与列表项布局 |
| `drawable` | 52 | 通用 shape / selector |
| `drawable-xhdpi` | 49 | 图片资源 |
| `mipmap-xxhdpi` | 41 | 高密度图标 |
| `values` | 11 | strings / styles / colors / dims / attrs 等 |
| `anim` | 4 | 补间动画 |
| `values-en` | 3 | 英文限定词目录，仅少量字符串 |
| `values-sw` | 1 | 最小宽度限定词目录 |
| `drawable-hdpi` | 1 | 仅一张图 |
| `color` | 1 | 颜色状态列表 |

## 1. 密度桶与图标

图标同时放在 `mipmap-hdpi` 与 `mipmap-xxhdpi`，因此新增图标时应补齐两个密度桶，否则在低密度或高密度设备上会被系统缩放。图片主要放在 `drawable-xhdpi`。

`app/build.gradle` 中 `aaptOptions.cruncherEnabled = false` 与 `aaptOptions.useNewCruncher = false` 关闭了 aapt 的图片压缩，所以放入的资源以原始文件参与打包；大图会直接增大 APK 体积。

## 2. ABI 过滤

`build.gradle` 的 `ndk.abiFilters` 只保留 `armeabi-v7a` 与 `arm64-v8a`。`app/libs` 下的 `libRongIMLib.so` 与 `libtencentloc.so` 也只提供这两个架构。x86_64 设备缺少融云 so，因此不打包该架构，避免运行时加载失败。

## 3. 本地 so 与 jar

`sourceSets.main.jniLibs.srcDirs = ['libs']`，同时 `repositories { flatDir { dirs 'libs' } }`。`app/libs` 中的 jar/so/aar 及来源、许可证见 `THIRD_PARTY.md`。新增本地库时要同时确认 flatDir 与 jniLibs 两处配置是否覆盖。

## 4. 多语言

`values-en` 只有 3 个文件，当前主体仍是中文。完整现状与改造成本见 `I18N.md`。新增字符串时应先加入 `values/strings.xml`，再决定是否提供 `values-en` 对应项。

## 5. 修改资源的检查清单

1. 补齐所涉及的密度桶。
2. 同名资源是否已在 `values` 中定义。
3. 自定义控件是否引用了对应 `attrs`（见 `WIDGETS.md`）。
4. 大图是否走 Glide 而不是直接放进 drawable。
5. 运行 `docs/TESTING.md` 中的多分辨率检查项。
