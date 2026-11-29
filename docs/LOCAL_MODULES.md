# 本地模块与子模块

## 1. settings.gradle 的映射

`settings.gradle` 只有一行显式 include：`:app`。其余 7 个模块由一段 Groovy 循环动态加入：

```groovy
def lqrLibraries = [
        'lqr-adapter'          : 'LQRAdapterLibrary',
        'lqr-recyclerview'     : 'LQRRecyclerViewLibrary',
        'lqr-imagepicker'      : 'LQRImagePicker',
        'lqr-ninegridimageview': 'LQRNineGridImageView',
        'lqr-optionitemview'   : 'LQROptionItemView',
        'lqr-emoji'            : 'LQREmojiLibrary',
        'lqr-audio'            : 'LQRAudioRecord',
]
lqrLibraries.each { name, repo ->
    include ":$name"
    project(":$name").projectDir = new File(rootDir, "libraries/$repo/library")
}
```

也就是说 Gradle 模块名与目录名不同：`:lqr-adapter` 指向 `libraries/LQRAdapterLibrary/library`。

## 2. 为什么用源码而不是 Maven

`settings.gradle` 中的注释写明：lqr 系列库已随 jcenter 下线，以 git submodule 引入源码。`.gitmodules` 中对应 7 条记录，URL 均为 `https://github.com/GitLqr/<RepoName>.git`。

`app/build.gradle` 用 `compile project(':lqr-xxx')` 依赖它们（见 `BUILD_TOOLCHAIN.md` 关于 `compile` 配置的说明）。

## 3. 克隆与同步

带子模块克隆：

```bash
git clone --recurse-submodules https://github.com/sufan721/Android.git
```

已有克隆：

```bash
git submodule update --init --recursive
```

本地仓库目前只跟踪子模块指针（gitlink），`libraries/` 下的源码不在主仓库树中。如果子模块未初始化，Gradle 会因 `projectDir` 不存在而报 "Project directory does not exist"。

## 4. 版本锁定

子模块指针锁定了每个库的 commit，升级时应逐个更新子模块并验证：

```bash
git -C libraries/LQREmojiLibrary checkout <new-commit>
git add libraries/LQREmojiLibrary
```

不要只更新 URL 而忘记提交指针变更，否则其他开发者拉到的仍是旧代码。

## 5. 与其他文档的关系

- `BUILD_TOOLCHAIN.md`：这些模块通过 `compile project(...)` 参与构建。
- `THIRD_PARTY.md`：远端 Maven 依赖与本地 jar/so 的清单。
- `DEVELOPMENT.md`：环境准备与首次构建步骤。
