# 联系人与群组模块走读

本文覆盖四个页面族：联系人列表、好友资料与添加好友、群列表、群成员管理。数据几乎全部来自本地 SQLite，只有「加好友 / 建群」这类写操作才走 HTTP。

## 1. 联系人列表

| 层 | 文件 |
|---|---|
| View | `ui/fragment/ContactsFragment.java` |
| Presenter | `ui/presenter/ContactsFgPresenter.java` |
| 布局 | `res/layout/fragment_contacts.xml` + `header_rv_contacts.xml`（header）/ `item_contact.xml` |

数据不是从网络拉的，而是本地库：

```java
Observable.just(DBManager.getInstance().getFriends())
        .subscribeOn(Schedulers.io())
        .observeOn(AndroidSchedulers.mainThread())
        .subscribe(friends -> { ... SortUtils.sortContacts(mData); ... });
```

`SortUtils.sortContacts()` 按 `Friend.getDisplayNameSpelling()`（拼音）排序，首字母相同的保持原顺序；页脚通过 `R.string.count_of_contacts` 显示「共 N 位联系人」。

### 字母索引栏

`QuickIndexBar`（`widget/QuickIndexBar.java`）发出 `onLetterUpdate(letter)`，`ContactsFragment` 收到后：

- `↑` 或 `☆` → `mRvContacts.moveToPosition(0)`
- 其他字母 → 遍历内部数据，找到 `displayNameSpelling` 首字母匹配的第一项并 `moveToPosition(i)`
- `onLetterCancel()` → 隐藏中间的字母提示框

索引栏的显隐由 `showQuickIndexBar(boolean)` 控制，`MainActivity` 在切换 Tab 时调用（第 0 个 Tab 隐藏、第 1 个 Tab 显示），因为会话列表不需要索引栏。

### 头部两个入口

| 控件 | 行为 |
|---|---|
| `llNewFriend` | 跳 `NewFriendActivity`，同时把 `MainActivity.mTvContactRedDot` 与自己的未读角标置为 `GONE` |
| `llGroup` | 跳 `GroupListActivity` |

## 2. 好友资料与添加好友

| 页面 | 作用 | 关键点 |
|---|---|---|
| `UserInfoActivity` | 好友/陌生人资料页 | 按是否已是好友决定按钮是「发消息」还是「添加到通讯录」 |
| `AddFriendActivity` | 搜索并添加 | 结果来自用户搜索接口，成功后写 `Friend` 表并发广播 |
| `SearchUserActivity` | 账号/手机号搜索 | 输入校验用 `RegularUtils` |
| `PostScriptActivity` | 填写验证申请 | 邀请语随请求一起提交 |
| `SetAliasActivity` | 设置备注 | 调 `setFriendDisplayName` 接口，成功后更新 `Friend.displayName` 与 `displayNameSpelling` |
| `NewFriendActivity` | 新朋友（好友申请列表） | 列表来自 `getAllUserRelationship()`，同意走 `agreeFriends(friendId)`，成功后拉用户资料入库 |
| `ScanActivity` | 扫一扫 | 二维码用 ZXing，扫到后按内容判断是加好友还是加群 |

添加好友后的刷新靠广播，不是靠回调：

```java
// AppConst 中的广播 action
UPDATE_FRIEND            // 好友信息变更（备注、昵称、头像）
UPDATE_RED_DOT           // 联系人 Tab 红点
```

`ContactsFragment` 在 `registerBR()` 里注册、`unregisterBR()` 里反注册，`onDestroy()` 必须调用后者，否则页面销毁后广播仍会持有引用。

`Friend` 表结构见 [DATABASE.md](../DATABASE.md)，其中 `displayName` 是「有备注取备注、否则取昵称」的计算结果，`displayNameSpelling` 是它的拼音，两者在写入时一起算好，避免列表滚动时反复转拼音。

## 3. 群列表

| 层 | 文件 |
|---|---|
| View | `ui/activity/GroupListActivity.java` |
| Presenter | `ui/presenter/GroupListAtPresenter.java` |
| 布局 | `res/layout/activity_group_list.xml` |

`loadGroups()` → `loadData()` → `DBManager.getInstance().getGroups()`，同样是先本地后展示。列表为空时把 `llGroups` 置为 `GONE`，露出「暂无群聊」的提示区。

群数据在三个时机写入本地库：

1. 建群成功时 `DBManager.saveOrUpdateGroup(new Groups(id, name, null, "0"))`
2. 收到群通知消息（`GroupNotificationMessage`）时按类型更新
3. 打开群会话、拉取群信息时补全

对应广播：

```java
GROUP_LIST_UPDATE     // 群列表需要刷新
UPDATE_GROUP          // 群信息变更
UPDATE_GROUP_NAME     // 群名称变更
UPDATE_GROUP_MEMBER   // 成员变更
GROUP_DISMISS         // 群解散
```

## 4. 建群与加人：一个 Activity 两种模式

`CreateGroupActivity` 是复用页面，靠 Intent 里有没有 `selectedMember` 区分模式：

```java
mSelectedTeamMemberAccounts = getIntent().getStringArrayListExtra("selectedMember");
```

右上角「确定」的分支：

```java
if (mSelectedTeamMemberAccounts == null) {
    mPresenter.createGroup();      // 建群
} else {
    mPresenter.addGroupMembers();  // 加人，把结果回传给调用方
}
```

| 入口 | 模式 | 结果 |
|---|---|---|
| `MainActivity` 右上角「+」 | 建群 | 调 `ApiRetrofit.createGroup(name, ids)`，成功后写库并直接跳进新群的 `SessionActivity` |
| `SessionInfoActivity`（群设置页）「+」 | 加人 | `setResult(RESULT_OK, intent)` 回传 `selectedIds`，由群设置页去调加人接口 |

建群时群名是自动拼的：勾选人数大于 3 只取前 3 个昵称，否则全取，用「、」连接后再去掉末尾的分隔符。自己会被 `add(0, ...)` 插到选中列表首位，所以群成员里一定包含创建者。

`CreateGroupAtPresenter.addGroupMembers()` 本身不发请求，只负责回传 —— 这点容易看错：真正调接口的是 `SessionInfoAtPresenter`。

## 5. 群成员管理

| 页面 | 作用 |
|---|---|
| `SessionInfoActivity` | 群设置：成员九宫格、群名称、加人、退群/解散 |
| `SetGroupNameActivity` | 改群名，成功后发 `UPDATE_GROUP_NAME` |
| `RemoveGroupMemberActivity` | 移除成员，仅群主可用 |
| `SessionInfoAtPresenter` | 以上页面的公共逻辑，含 `addGroupMember(ArrayList<String>)` 与 `quit()` |

`quit()` 是「退群 / 解散」的同一个入口，按 `Groups.role` 分流（该字段 `"0"` 表示群主、`"1"` 表示普通成员）：

```java
if ("0".equals(groups.getRole())) {
    tip = "确定解散该群？";
    quitGroupResponseObservable = ApiRetrofit.getInstance().dissmissGroup(mSessionId);  // 解散
} else {
    tip = "退出后将不再接收该群消息";
    quitGroupResponseObservable = ApiRetrofit.getInstance().quitGroup(mSessionId);      // 退群
}
```

按钮文案也随之切换成「解散该群」或「删除并退出」。

群成员头像用 `LQRNineGridImageView`（LQR 的九宫格控件），最多显示 9 个，超出显示「...」。

## 6. 数据库表

| 实体 | 关键字段 |
|---|---|
| `db/model/Friend.java` | `userId`、`name`、`portraitUri`、`displayName`、`displayNameSpelling`、`nameSpelling`、`letters`、`region`、`phoneNumber`、`status`、`timestamp` |
| `db/model/Groups.java` | `groupsId`、`name`、`portraitUri`、`displayName`、`role`（`"0"` 群主 / `"1"` 成员）、`bulletin`、`timestamp` |
| `db/model/GroupMember.java` | `userId`、`groupId`、`name`、`displayName`、`nameSpelling`、`displayNameSpelling`、`portraitUri`、`groupName` |

三张表都在 `assets/litepal.xml` 的 `<mapping>` 里显式声明，新增实体必须同步改这个文件，否则 LitePal 不会建表。

## 7. 改动这块代码时的检查清单

1. 加好友 / 删好友后要同时更新 `Friend` 表、`UPDATE_FRIEND` 广播、会话列表过滤（`RecentMessageFgPresenter.filterData` 会丢弃非好友的私聊会话），漏一处就会出现「已删好友但会话还在」。
2. 备注、昵称变更必须重算 `displayName` 与 `displayNameSpelling`，否则排序和索引栏会错位。
3. 群成员变更后要更新 `GroupMember` 表并发 `UPDATE_GROUP_MEMBER`，`RecentMessageFgPresenter` 的九宫格头像依赖这张表。
4. `CreateGroupActivity` 是双模式页面，改动时务必确认两条分支都还能走通。
