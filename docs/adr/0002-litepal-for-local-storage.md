# ADR 0002：本地存储选用 LitePal

- 状态：已采纳
- 日期：2026-11-29
- 决策者：维护者

## 背景

项目需要本地持久化三类数据：好友（含备注与拼音）、群（含角色）、群成员。规模很小 —— 好友几百条、群几十个、成员每群几十人，总记录数不超过一万。

2017 年的约束条件：

1. `compileSdkVersion 25`，support 库停在 25.3.1，**不能引入 AndroidX**（Room 是 Architecture Components 的一部分，当时绑定 AndroidX 前身 `android.arch.persistence`，但版本矩阵与 support 25 冲突）
2. 团队只有一个人，没有精力维护 SQL 与 Cursor 的样板代码
3. 数据模型变更频繁（好友字段在几个版本里加了备注、拼音、区号）
4. 需要在 `Friend` 上直接用 `Comparable` 做拼音排序，不希望再包一层 DAO

## 决策

使用 **LitePal 1.5.0**（`org.litepal.android:core:1.5.0`），三张表全部由实体类映射，不手写 `CREATE TABLE`。

```xml
<!-- app/src/main/assets/litepal.xml -->
<litepal>
    <dbname value="lqr_wechat"></dbname>
    <version value="1"></version>
    <list>
        <mapping class="com.lqr.wechat.db.model.Friend"></mapping>
        <mapping class="com.lqr.wechat.db.model.Groups"></mapping>
        <mapping class="com.lqr.wechat.db.model.GroupMember"></mapping>
    </list>
</litepal>
```

实体继承 `DataSupport`，CRUD 都是静态方法：

```java
DataSupport.findAll(Friend.class);
DataSupport.where("userId = ?", userId).find(Friend.class);
friend.saveOrUpdate("userid = ?", friend.getUserId());
```

统一的入口是 `db/DBManager.java`，业务层只调 `DBManager`，不直接碰 `DataSupport`。

## 后果

得到的：

- 零 SQL、零 Cursor。加一个字段只需改实体类 + `litepal.xml` 版本号 +1，建表与升级由框架完成
- 实体可以直接实现 `Comparable`，`SortUtils.sortContacts(mData)` 里 `Collections.sort` 直接对 `Friend` 排序，不需要 DTO 转换
- 与 Retrofit 的响应模型解耦：网络层返回 `FriendResponse`，落库时转成 `Friend`，两边字段可以不一致

失去的：

- **没有加密**。`lqr_wechat.db` 是明文 SQLite，root 设备或 debug 包可以直接读。会话内容本身不落这张库（在融云 SDK 内部），但好友关系、备注、群成员是明文
- **迁移能力弱**。LitePal 只支持「版本号 +1 然后自动加列」，改列名、改类型、拆表都要手写 `Migration` 或直接删库重建。目前 `version` 仍是 `1`，说明从没做过迁移
- **查询能力受限**。`DataSupport.where` 只支持简单条件与 `order`，多表 join、聚合统计要绕路（例如「统计每个群的成员数」得先 `findAll(GroupMember.class)` 再在内存里 group）
- **依赖体积**。为一个只有三张表的应用引入一个 ORM，APK 多出几百 KB
- **框架已停止维护**。LitePal 1.5.0 是 2017 年的版本，issue 无人处理，遇到框架 bug 只能自己 fork

## 备选方案

| 方案 | 为什么没选 |
|---|---|
| **Room** | 需要 `android.arch.persistence` / AndroidX，与 `support 25.3.1` 的依赖矩阵冲突；且编译期注解处理会让当时已经很慢的构建再慢一截 |
| **原生 `SQLiteOpenHelper`** | 完全可控，但要为三张表手写建表、升级、Cursor 映射、事务，一个人的项目里属于纯负担；`Friend` 的拼音排序还得手动把 Cursor 转成对象 |
| **greenDAO** | 需要单独的 generator 模块与 schema 版本管理，学习成本高于收益；且同样绑定 AndroidX 前身 |
| **Realm** | 性能好、支持加密，但 so 体积大（每个 ABI 加 3~4 MB），与项目已有的 `abiFilters 'armeabi-v7a','arm64-v8a'` 叠加后包体明显变大；且 Realm 的对象是「活对象」，跨线程传递容易踩坑 |
| **只存 SharedPreferences** | 好友几百条、群成员上千条，SP 会变成几 MB 的 XML，每次读写全量解析，列表滚动直接卡死 |

## 如果要换掉它

不是不能换，但要按这个顺序：

1. 先写 `DBManager` 的接口化改造（现在它是单例具体类，业务层直接依赖），抽出 `IFriendStore` / `IGroupStore`
2. 用新实现对同一份数据做双写，跑一段时间对比结果
3. 迁移脚本要处理「用户已有数据」：从旧库读全量 → 写新库 → 校验条数 → 删旧库
4. `RecentMessageFgPresenter.filterData()` 依赖 `DBManager.getGroupMembers` 与 `isMyFriend`，这两个方法的语义必须在新实现里保持完全一致，否则会话列表会出现「该显示的没显示」

在没有明确收益（比如需要加密、需要复杂查询）之前，不建议动。
