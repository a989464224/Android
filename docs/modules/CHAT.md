# 会话与聊天模块走读

本文按调用顺序走一遍「会话列表 → 聊天页 → 消息发送」这条主链路，标注每一步落在哪个类和哪个方法上，便于改需求时快速定位。

## 1. 会话列表

| 层 | 文件 |
|---|---|
| View | `ui/fragment/RecentMessageFragment.java` |
| Presenter | `ui/presenter/RecentMessageFgPresenter.java` |
| 接口 | `ui/view/IRecentMessageFgView.java` |
| Adapter | `ui/adapter/SessionAdapter.java` 的列表侧由 `LQRAdapterForRecyclerView<Conversation>` 承担 |

`RecentMessageFgPresenter` 持有三个关键字段：

```java
private List<Conversation> mData = new ArrayList<>();
private LQRAdapterForRecyclerView<Conversation> mAdapter;
private int mUnreadCountTotal = 0;
```

流程：

1. `getConversations()` → `loadData()` → `RongIMClient.getInstance().getConversationList(...)`
2. `filterData()` 做三件事，命中即从列表里移除：
   - 会话类型不是 `PRIVATE` 也不是 `GROUP` 的（例如系统消息）直接丢弃
   - 群会话如果本地查不到群成员（`DBManager.getGroupMembers` 返回空），顺手删掉这条 `Groups` 记录再丢弃
   - 私聊会话如果 `DBManager.isMyFriend(targetId)` 为 false（已删好友），丢弃
3. 遍历剩余会话累加 `getUnreadMessageCount()` 得到 `mUnreadCountTotal`，`updateTotalUnreadView()` 把它写到 `MainActivity.getTvMessageCount()`，没有未读时隐藏
4. `setAdapter()` 里通过 `convert(helper, item, position)` 填充头像、昵称、最后一条消息摘要、时间与未读角标

会话项长按会弹出 `CustomDialog`（`mConversationMenuDialog`），提供置顶 / 取消置顶 / 删除。删除调用融云的 `removeConversation`，置顶调用 `setConversationToTop`，两者都是 `RongIMClient` 的会话级操作，不走自己的数据库。

群聊头像用 `LQRNineGridImageViewAdapter<GroupMember>`（`mNgivAdapter`）把前几位成员头像拼成九宫格。

## 2. 跳转到聊天页

`RecentMessageFragment` 点击某一项时启动 `SessionActivity`，通过 Intent 传两个参数：

```java
intent.putExtra("sessionId", ...);
intent.putExtra("sessionType", SessionActivity.SESSION_TYPE_PRIVATE); // 或 SESSION_TYPE_GROUP
```

`SessionActivity` 里对应两个常量：

```java
public final static int SESSION_TYPE_PRIVATE = 1;
public final static int SESSION_TYPE_GROUP   = 2;
```

`init()` 用 `switch (sessionType)` 把常量映射成融云的 `Conversation.ConversationType`，存入 `mConversationType`（默认 `PRIVATE`）。标题由 `setTitle()` 设置：私聊取好友备注/昵称，群聊取群名称。

## 3. 聊天页结构

`SessionActivity` 继承 `BaseFragmentActivity<ISessionAtView, SessionAtPresenter>`，同时实现三个接口：

```java
implements ISessionAtView, IEmotionSelectedListener, BGARefreshLayout.BGARefreshLayoutDelegate
```

布局绑定（ButterKnife 7 的 `@Bind`）可以分成四块：

| 区域 | 控件 |
|---|---|
| 消息列表 | `refreshLayout`（BGARefreshLayout，下拉加载历史）、`rvMsg`（RecyclerView） |
| 输入区 | `etContent`、`btnAudio`、`ivAudio`、`ivEmo`、`ivMore`、`btnSend` |
| 表情面板 | `flEmotionView` + `elEmotion` |
| 更多面板 | `llMore` 下的 `rlAlbum`（相册）、`rlTakePhoto`（拍照）、`rlLocation`（位置）、`rlRedPacket`（红包） |

`EmotionKeyboard`（`mEmotionKeyboard`）负责表情面板与软键盘的互斥切换：点 `ivEmo` 时收起键盘、展开表情；点 `etContent` 时收起表情、弹出键盘。这一层封装来自 LQR 的 UI 库，不在本仓库内。

## 4. 语音消息

`initAudioRecordManager()` 初始化录音管理器，内部创建了一个 `PopupWindow` 提示窗，按状态切换四套文案/图标：

- `initTipView()` — 初始「按住说话」
- `setRecordingTipView()` — 录音中
- `setCancelTipView()` — 上滑取消
- `setAudioShortTipView()` — 时长过短

音量条按 `db / 5` 分段，`case 0..6` 分别对应 1~7 格。松手时 `onFinish(Uri audioPath, int duration)` 回调，交给 `mPresenter.sendAudioFile(audioPath, duration)`。

## 5. 消息发送

所有发送方法都在 `SessionAtPresenter`，统一走 `RongIMClient.getInstance().sendMessage(conversationType, sessionId, content, pushContent, pushData, callback)`，`pushContent` / `pushData` 用于离线推送。

| 方法 | 消息类型 | 说明 |
|---|---|---|
| `sendTextMsg()` / `sendTextMsg(String)` | `TextMessage.obtain(content)` | 文本 |
| `sendImgMsg(Uri, Uri)` | `ImageMessage.obtain(thumb, source)` | 相册选图，走 `sendImageMessage` |
| `sendImgMsg(File, File)` | `ImageMessage` | 拍照后压缩出的缩略图与原图 |
| `sendFileMsg(File)` | `FileMessage` | 走 `sendMediaMessage` |
| `sendLocationMessage(LocationData)` | `LocationMessage` | 坐标来自 `MyLocationActivity` 回传 |
| `sendAudioFile(Uri, int)` | `VoiceMessage` | 语音时长单位是秒 |
| `sendRedPacketMsg()` | `RedPacketMessage` | 自定义消息，见 `model/message/RedPacketMessage.java` |

图片与文件走的是「媒体消息」通道，需要先上传再发送，因此回调类型不同（`SendImageMessageCallback` / `ISendMediaMessageCallback`）；文本、位置、语音、红包走普通 `ISendMessageCallback`。

## 6. 消息渲染

`SessionAdapter` 在 `convert()` 里按 `MessageContent` 的具体类型分支渲染：

```java
if (content instanceof ImageMessage) { ... }
else if (content instanceof FileMessage) { ... }
else if (content instanceof VoiceMessage) { ... }
else if (content instanceof RedPacketMessage) { ... }
```

气泡背景用 `widget/BubbleImageView`，根据发送方（自己 / 对方）切换左右与配色。

长按菜单在 `setOnItemLongClickListener` 里，按类型区别对待：

- `GroupNotificationMessage`、`RecallNotificationMessage` 不给菜单（系统提示，不可操作）
- `RedPacketMessage` 或非本人发送的消息，只给「删除」
- 其余给「复制 / 撤回 / 删除」，撤回调用 `RongIMClient.getInstance().recallMessage(message, "", callback)`

## 7. 草稿、已读与历史

| 能力 | 实现 |
|---|---|
| 已读 | `clearMessagesUnreadStatus(mConversationType, mSessionId)`，进页面即调用 |
| 草稿读取 | `getTextMessageDraft(...)`，用 `Observable.just(...)` 包一层再回主线程 |
| 草稿保存 | `saveTextMessageDraft(...)`，在 `onPause` 前写入 |
| 草稿清除 | 发送成功后 `clearTextMessageDraft(...)` |
| 本地历史 | `getHistoryMessages(type, id, messageId, count, callback)`，翻页用 |
| 远端历史 | `getRemoteHistoryMessages(type, id, dateTime, count, callback)`，本地没有时兜底 |

## 8. 系统返回结果

聊天页涉及三个 `startActivityForResult`，请求码都定义在 `SessionActivity` 顶部：

```java
public static final int REQUEST_IMAGE_PICKER = 1000;
public final static int REQUEST_TAKE_PHOTO   = 1001;
// 位置页用 REQUEST_MY_LOCATION
```

`onActivityResult` 的 `switch (requestCode)` 分别处理：相册结果压缩后发图、拍照结果同时发缩略图与原图、位置页回传 `LocationData` 后发位置消息。

## 9. 改动这块代码时的检查清单

1. 新增消息类型：`model/message/` 加实体 → `SessionAdapter.convert()` 加分支 → `SessionAtPresenter` 加发送方法 → `SessionActivity` 的更多面板加入口。
2. 改输入区布局：注意 `EmotionKeyboard` 依赖 `etContent`、`flEmotionView`、`llMore` 三个 id，改名会直接导致面板错位。
3. 改会话列表：`filterData()` 与 `updateTotalUnreadView()` 是两处必须同步的地方，只改一处会出现「列表少了会话但红点还在」。
4. 撤回依赖融云服务端配置，本地调试时若撤回无反应，先查控制台是否开启了消息撤回。
