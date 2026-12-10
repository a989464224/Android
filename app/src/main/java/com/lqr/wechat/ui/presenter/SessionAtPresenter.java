package com.lqr.wechat.ui.presenter;

import android.content.Intent;
import android.graphics.drawable.AnimationDrawable;
import android.net.Uri;
import android.text.TextUtils;
import android.util.Base64;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import com.lqr.audio.AudioPlayManager;
import com.lqr.audio.IAudioPlayListener;
import com.lqr.wechat.api.ApiRetrofit;
import com.lqr.wechat.R;
import com.lqr.wechat.db.DBManager;
import com.lqr.wechat.db.model.GroupMember;
import com.lqr.wechat.model.cache.UserCache;
import com.lqr.wechat.model.data.LocationData;
import com.lqr.wechat.model.message.RedPacketMessage;
import com.lqr.wechat.model.response.MessageBean;
import com.lqr.wechat.ui.activity.SessionActivity;
import com.lqr.wechat.ui.activity.ShowBigImageActivity;
import com.lqr.wechat.ui.adapter.SessionAdapter;
import com.lqr.wechat.ui.base.BaseFragmentActivity;
import com.lqr.wechat.ui.base.BaseFragmentPresenter;
import com.lqr.wechat.ui.view.ISessionAtView;
import com.lqr.wechat.util.FileOpenUtils;
import com.lqr.wechat.util.LogUtils;
import com.lqr.wechat.util.MediaFileUtils;
import com.lqr.wechat.util.RedPacketUtil;
import com.lqr.wechat.util.UIUtils;
import com.lqr.wechat.widget.CustomDialog;
import com.yunzhanghu.redpacketsdk.RPSendPacketCallback;
import com.yunzhanghu.redpacketsdk.bean.RedPacketInfo;
import com.yunzhanghu.redpacketsdk.constant.RPConstant;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import io.rong.imlib.IRongCallback;
import io.rong.imlib.MessageTag;
import io.rong.imlib.RongIMClient;
import io.rong.imlib.model.Conversation;
import io.rong.imlib.model.Message;
import io.rong.imlib.model.MessageContent;
import io.rong.imlib.model.UserInfo;
import io.rong.message.FileMessage;
import io.rong.message.GroupNotificationMessage;
import io.rong.message.ImageMessage;
import io.rong.message.LocationMessage;
import io.rong.message.RecallNotificationMessage;
import io.rong.message.TextMessage;
import io.rong.message.VoiceMessage;
import rx.Observable;
import rx.android.schedulers.AndroidSchedulers;
import rx.schedulers.Schedulers;


public class SessionAtPresenter extends BaseFragmentPresenter<ISessionAtView> {

    public Conversation.ConversationType mConversationType;
    private String mSessionId;
    private String mPushCotent = "";//接收方离线时需要显示的push消息内容。
    private String mPushData = "";//接收方离线时需要在push消息中携带的非显示内容。
    private int mMessageCount = 5;//一次获取历史消息的最大数量

    private List<Message> mData = new ArrayList<>();
    private SessionAdapter mAdapter;
    private CustomDialog mSessionMenuDialog;

    public SessionAtPresenter(BaseFragmentActivity context, String sessionId, Conversation.ConversationType conversationType) {
        super(context);
        mSessionId = sessionId;
        mConversationType = conversationType;
    }

    public void loadMessage() {
        loadData();
        setAdapter();
    }

    private void loadData() {
        getLocalHistoryMessage();
        setAdapter();
    }

    public void loadMore() {
        getLocalHistoryMessage();
        mAdapter.notifyDataSetChangedWrapper();
    }

    public void receiveNewMessage(Message message) {
        mData.add(message);
        setAdapter();
        RongIMClient.getInstance().clearMessagesUnreadStatus(mConversationType, mSessionId);
    }

    public void resetDraft() {
        Observable.just(RongIMClient.getInstance().getTextMessageDraft(mConversationType, mSessionId))
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(s -> {
                    if (!TextUtils.isEmpty(s)) {
                        getView().getEtContent().setText(s);
                        RongIMClient.getInstance().clearTextMessageDraft(mConversationType, mSessionId);
                    }
                }, this::loadError);
    }

    public void saveDraft() {
        String draft = getView().getEtContent().getText().toString();
        if (!TextUtils.isEmpty(draft)) {
            RongIMClient.getInstance().saveTextMessageDraft(mConversationType, mSessionId, draft);
        }
    }

    public void setAdapter() {
        if (mAdapter == null) {
            mAdapter = new SessionAdapter(mContext, mData, this);
            mAdapter.setOnItemClickListener((helper, parent, itemView, position) -> {
                Message message = mData.get(position);
                MessageContent content = message.getContent();
                if (content instanceof ImageMessage) {
                    ImageMessage imageMessage = (ImageMessage) content;
                    Intent intent = new Intent(mContext, ShowBigImageActivity.class);
                    intent.putExtra("url", imageMessage.getLocalUri() == null ? imageMessage.getRemoteUri().toString() : imageMessage.getLocalUri().toString());
                    mContext.jumpToActivity(intent);
                } else if (content instanceof RedPacketMessage) {
                    RedPacketMessage rpMsg = (RedPacketMessage) content;
                    RedPacketUtil.showOpenRedPacketDialog(mContext, rpMsg.getBribery_ID());
                } else if (content instanceof FileMessage) {
                    FileMessage fileMessage = (FileMessage) content;
                    if (MediaFileUtils.isVideoFileType(fileMessage.getName())) {
                        helper.getView(R.id.bivPic).setOnClickListener(v -> {
                            boolean isSend = message.getMessageDirection() == Message.MessageDirection.SEND ? true : false;
                            if (isSend) {
                                if (fileMessage.getLocalPath() != null && new File(fileMessage.getLocalPath().getPath()).exists()) {
                                    FileOpenUtils.openFile(mContext, fileMessage.getLocalPath().getPath());
                                } else {
                                    downloadMediaMessage(message);
                                }
                            } else {
                                Message.ReceivedStatus receivedStatus = message.getReceivedStatus();
                                if (receivedStatus.isDownload() || receivedStatus.isRetrieved()) {
                                    if (fileMessage.getLocalPath() != null) {
                                        FileOpenUtils.openFile(mContext, fileMessage.getLocalPath().getPath());
                                    } else {
                                        UIUtils.showToast(UIUtils.getString(R.string.file_out_of_date));
                                    }
                                } else {
                                    downloadMediaMessage(message);
                                }
                            }
                        });
                    }
                } else if (content instanceof VoiceMessage) {
                    VoiceMessage voiceMessage = (VoiceMessage) content;
                    final ImageView ivAudio = helper.getView(R.id.ivAudio);
                    AudioPlayManager.getInstance().startPlay(mContext, voiceMessage.getUri(), new IAudioPlayListener() {
                        @Override
                        public void onStart(Uri var1) {
                            if (ivAudio != null && ivAudio.getBackground() instanceof AnimationDrawable) {
                                AnimationDrawable animation = (AnimationDrawable) ivAudio.getBackground();
                                animation.start();
                            }
                        }

                        @Override
                        public void onStop(Uri var1) {
                            if (ivAudio != null && ivAudio.getBackground() instanceof AnimationDrawable) {
                                AnimationDrawable animation = (AnimationDrawable) ivAudio.getBackground();
                                animation.stop();
                                animation.selectDrawable(0);
                            }

                        }

                        @Override
                        public void onComplete(Uri var1) {
                            if (ivAudio != null && ivAudio.getBackground() instanceof AnimationDrawable) {
                                AnimationDrawable animation = (AnimationDrawable) ivAudio.getBackground();
                                animation.stop();
                                animation.selectDrawable(0);
                            }
                        }
                    });
                }
            });
            getView().getRvMsg().setAdapter(mAdapter);
            mAdapter.setOnItemLongClickListener((helper, viewGroup, view, position) -> {
                View sessionMenuView = View.inflate(mContext, R.layout.dialog_session_menu, null);
                mSessionMenuDialog = new CustomDialog(mContext, sessionMenuView, R.style.MyDialog);
                TextView tvReCall = (TextView) sessionMenuView.findViewById(R.id.tvReCall);
                TextView tvDelete = (TextView) sessionMenuView.findViewById(R.id.tvDelete);

                //根据消息类型控制显隐
                Message message = mData.get(position);
                MessageContent content = message.getContent();
                if (content instanceof GroupNotificationMessage || content instanceof RecallNotificationMessage) {
                    return false;
                }
                if (content instanceof RedPacketMessage || !message.getSenderUserId().equalsIgnoreCase(UserCache.getId())) {
                    tvReCall.setVisibility(View.GONE);
                }

                tvReCall.setOnClickListener(v -> {
                    dismissSessionMenu();
                    ApiRetrofit.getInstance().recallMessage(message.getMessageId())
                            .subscribeOn(Schedulers.io())
                            .observeOn(AndroidSchedulers.mainThread())
                            .subscribe(response -> {
                                if (response != null && response.getCode() == 200) {
                                    // 服务端已标记为撤回，直接重载历史：撤回提示 messageId 正确，
                                    // 且与"重新进入页面"走同一路径，避免本地构造提示丢失 id 导致轮询重复追加原消息
                                    getLocalHistoryMessage();
                                    UIUtils.showToast(UIUtils.getString(R.string.recall_success));
                                } else {
                                    UIUtils.showToast(UIUtils.getString(R.string.recall_fail));
                                }
                            }, throwable -> UIUtils.showToast(UIUtils.getString(R.string.recall_fail)));
                });
                tvDelete.setOnClickListener(v -> {
                    dismissSessionMenu();
                    ApiRetrofit.getInstance().deleteMessage(message.getMessageId())
                            .subscribeOn(Schedulers.io())
                            .observeOn(AndroidSchedulers.mainThread())
                            .subscribe(response -> {
                                if (response != null && response.getCode() == 200) {
                                    mData.remove(position);
                                    mAdapter.notifyDataSetChangedWrapper();
                                    UIUtils.showToast(UIUtils.getString(R.string.delete_success));
                                } else {
                                    UIUtils.showToast(UIUtils.getString(R.string.delete_fail));
                                }
                            }, throwable -> UIUtils.showToast(UIUtils.getString(R.string.delete_fail)));
                });
                mSessionMenuDialog.show();
                return false;
            });
            UIUtils.postTaskDelay(() -> getView().getRvMsg().smoothMoveToPosition(mData.size() - 1), 200);
        } else {
            mAdapter.notifyDataSetChangedWrapper();
            if (getView() != null && getView().getRvMsg() != null)
                rvMoveToBottom();
        }
    }

    private void dismissSessionMenu() {
        if (mSessionMenuDialog != null) {
            mSessionMenuDialog.dismiss();
            mSessionMenuDialog = null;
        }
    }

    private void rvMoveToBottom() {
        getView().getRvMsg().smoothMoveToPosition(mData.size() - 1);
    }

    private void updateMessageStatus(Message message) {
        for (int i = 0; i < mData.size(); i++) {
            Message msg = mData.get(i);
            if (msg.getMessageId() == message.getMessageId()) {
                mData.remove(i);
                mData.add(i, message);
                mAdapter.notifyDataSetChangedWrapper();
                break;
            }
        }
    }

    private void updateMessageStatus(int messageId) {
        RongIMClient.getInstance().getMessage(messageId, new RongIMClient.ResultCallback<Message>() {
            @Override
            public void onSuccess(Message message) {
                for (int i = 0; i < mData.size(); i++) {
                    Message msg = mData.get(i);
                    if (msg.getMessageId() == message.getMessageId()) {
                        mData.remove(i);
                        mData.add(i, message);
                        mAdapter.notifyDataSetChangedWrapper();
                        break;
                    }
                }
            }

            @Override
            public void onError(RongIMClient.ErrorCode errorCode) {

            }
        });
    }

    public void sendTextMsg() {
        sendTextMsg(getView().getEtContent().getText().toString());
        getView().getEtContent().setText("");
    }

    public void sendTextMsg(String content) {
        if (TextUtils.isEmpty(content)) {
            return;
        }
        ApiRetrofit.getInstance().sendMessage(mSessionId, content)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(messageSendResponse -> {
                    if (messageSendResponse.getCode() == 200 && messageSendResponse.getResult() != null) {
                        Message message = toMessage(messageSendResponse.getResult());
                        mAdapter.addLastItem(message);
                        rvMoveToBottom();
                    }
                }, this::loadError);
    }

    /**
     * 把 mock 返回的消息转成融云的 Message（复用现有 SessionAdapter）
     */
    private Message toMessage(MessageBean bean) {
        // 撤回消息：沿用融云的 RecallNotificationMessage，复用现有 UI 渲染
        // 同时兼容 recalled 布尔字段和 type=="recall"（服务端不同版本两种都可能）
        if (bean.isRecalled() || "recall".equals(bean.getType())) {
            String operatorId = bean.getOperatorId() == null ? bean.getFromId() : bean.getOperatorId();
            String objectName = TextMessage.class.getAnnotation(MessageTag.class) == null
                    ? "" : TextMessage.class.getAnnotation(MessageTag.class).value();
            RecallNotificationMessage recallContent = new RecallNotificationMessage(operatorId, bean.getRecallTime(), objectName);
            Message recallMsg = Message.obtain(mSessionId, mConversationType, recallContent);
            recallMsg.setMessageId(bean.getId());
            recallMsg.setSentTime(bean.getRecallTime() > 0 ? bean.getRecallTime() : bean.getSentTime());
            recallMsg.setSenderUserId(operatorId);
            recallMsg.setMessageDirection(Message.MessageDirection.RECEIVE);
            return recallMsg;
        }
        MessageContent content;
        if ("image".equals(bean.getType())) {
            String imgUrl = bean.getImgUrl() == null ? "" : bean.getImgUrl();
            content = ImageMessage.obtain(Uri.parse(imgUrl), Uri.parse(imgUrl));
        } else if ("redpacket".equals(bean.getType())) {
            String rpId = bean.getRedPacketId() == null ? "" : bean.getRedPacketId();
            String msg = bean.getContent() == null ? "" : bean.getContent();
            content = RedPacketMessage.obtain(rpId, "", msg, msg);
        } else if ("location".equals(bean.getType())) {
            double lat = bean.getLat() == null ? 0 : bean.getLat();
            double lng = bean.getLng() == null ? 0 : bean.getLng();
            String imgUrl = bean.getImgUrl() == null ? "" : bean.getImgUrl();
            content = LocationMessage.obtain(lat, lng, bean.getPoi(), Uri.parse(imgUrl));
        } else {
            content = TextMessage.obtain(bean.getContent());
        }
        Message message = Message.obtain(mSessionId, mConversationType, content);
        message.setMessageId(bean.getId());
        message.setSentTime(bean.getSentTime());
        message.setReceivedTime(bean.getSentTime());
        message.setSenderUserId(bean.getFromId());
        message.setMessageDirection(bean.getFromId().equals(UserCache.getId())
                ? Message.MessageDirection.SEND : Message.MessageDirection.RECEIVE);
        // 标记为已发送，避免图片气泡显示"0%"进度
        message.setSentStatus(Message.SentStatus.SENT);
        message.setExtra("100");
        return message;
    }

    public void sendImgMsg(Uri imageFileThumbUri, Uri imageFileSourceUri) {
        // 读取图片 -> base64 -> 上传 -> 发送图片消息
        Observable.fromCallable(() -> uriToBase64(imageFileSourceUri))
                .subscribeOn(Schedulers.io())
                .flatMap(base64 -> ApiRetrofit.getInstance().uploadImage(base64).subscribeOn(Schedulers.io()))
                .flatMap(uploadResponse -> {
                    if (uploadResponse.getCode() == 200 && uploadResponse.getResult() != null) {
                        return ApiRetrofit.getInstance().sendImageMessage(mSessionId, uploadResponse.getResult().getUrl());
                    }
                    return Observable.error(new RuntimeException("图片上传失败"));
                })
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(messageSendResponse -> {
                    if (messageSendResponse.getCode() == 200 && messageSendResponse.getResult() != null) {
                        Message message = toMessage(messageSendResponse.getResult());
                        mAdapter.addLastItem(message);
                        rvMoveToBottom();
                    }
                }, this::loadError);
    }

    private String uriToBase64(Uri uri) throws IOException {
        InputStream is;
        // file:// 走 FileInputStream，content:// 走 ContentResolver（Android 10+ 对 file:// 的 openInputStream 可能返回 null）
        if ("file".equalsIgnoreCase(uri.getScheme())) {
            is = new FileInputStream(new File(uri.getPath()));
        } else {
            is = mContext.getContentResolver().openInputStream(uri);
        }
        if (is == null) {
            throw new IOException("无法打开图片: " + uri);
        }
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) {
            baos.write(buf, 0, n);
        }
        is.close();
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
    }

    public void sendImgMsg(File imageFileThumb, File imageFileSource) {
        Uri imageFileThumbUri = Uri.fromFile(imageFileThumb);
        Uri imageFileSourceUri = Uri.fromFile(imageFileSource);
        sendImgMsg(imageFileThumbUri, imageFileSourceUri);
    }

    public void sendFileMsg(File file) {
        Message fileMessage = Message.obtain(mSessionId, mConversationType, FileMessage.obtain(Uri.fromFile(file)));
        RongIMClient.getInstance().sendMediaMessage(fileMessage, mPushCotent, mPushData, new IRongCallback.ISendMediaMessageCallback() {
            @Override
            public void onProgress(Message message, int progress) {
                //发送进度
                message.setExtra(progress + "");
                updateMessageStatus(message);
            }

            @Override
            public void onCanceled(Message message) {

            }

            @Override
            public void onAttached(Message message) {
                //保存数据库成功
                mAdapter.addLastItem(message);
                rvMoveToBottom();
            }

            @Override
            public void onSuccess(Message message) {
                //发送成功
                updateMessageStatus(message);
            }

            @Override
            public void onError(Message message, RongIMClient.ErrorCode errorCode) {
                //发送失败
                updateMessageStatus(message);
            }
        });
    }

    public void sendLocationMessage(LocationData locationData) {
        String imgUrl = locationData.getImgUrl() == null ? "" : locationData.getImgUrl();
        ApiRetrofit.getInstance().sendLocationMessage(mSessionId, locationData.getLat(), locationData.getLng(), locationData.getPoi(), imgUrl)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(messageSendResponse -> {
                    if (messageSendResponse.getCode() == 200 && messageSendResponse.getResult() != null) {
                        Message message = toMessage(messageSendResponse.getResult());
                        mAdapter.addLastItem(message);
                        rvMoveToBottom();
                    }
                }, this::loadError);
    }

    public void sendAudioFile(Uri audioPath, int duration) {
        if (audioPath != null) {
            File file = new File(audioPath.getPath());
            if (!file.exists() || file.length() == 0L) {
                LogUtils.sf(UIUtils.getString(R.string.send_audio_fail));
                return;
            }
            VoiceMessage voiceMessage = VoiceMessage.obtain(audioPath, duration);
            RongIMClient.getInstance().sendMessage(Message.obtain(mSessionId, mConversationType, voiceMessage), mPushCotent, mPushData, new IRongCallback.ISendMessageCallback() {
                @Override
                public void onAttached(Message message) {
                    //保存数据库成功
                    mAdapter.addLastItem(message);
                    rvMoveToBottom();
                }

                @Override
                public void onSuccess(Message message) {
                    //发送成功
                    updateMessageStatus(message);
                }

                @Override
                public void onError(Message message, RongIMClient.ErrorCode errorCode) {
                    //发送失败
                    updateMessageStatus(message);
                }
            });
        }
    }

    public void sendRedPacketMsg() {
        RedPacketUtil.showSendRedPacketDialog(mContext, mConversationType, mSessionId, this::loadMessage);
    }

    RPSendPacketCallback RPSendPacketCallback = new RPSendPacketCallback() {
        @Override
        public void onGenerateRedPacketId(String redPacketId) {

        }

        @Override
        public void onSendPacketSuccess(RedPacketInfo redPacketInfo) {
            RedPacketMessage rpMsg = RedPacketMessage.obtain(redPacketInfo.redPacketId, redPacketInfo.fromNickName, redPacketInfo.redPacketType, redPacketInfo.redPacketGreeting);
            RongIMClient.getInstance().sendMessage(Message.obtain(mSessionId, mConversationType, rpMsg), mPushCotent, mPushData, new IRongCallback.ISendMessageCallback() {
                @Override
                public void onAttached(Message message) {
                    //保存数据库成功
                    mAdapter.addLastItem(message);
                    rvMoveToBottom();
                }

                @Override
                public void onSuccess(Message message) {
                    //发送成功
                    updateMessageStatus(message);
                }

                @Override
                public void onError(Message message, RongIMClient.ErrorCode errorCode) {
                    //发送失败
                    updateMessageStatus(message);
                }
            });
        }
    };

    public void downloadMediaMessage(Message message) {
        RongIMClient.getInstance().downloadMediaMessage(message, new IRongCallback.IDownloadMediaMessageCallback() {
            @Override
            public void onSuccess(Message message) {
                message.getReceivedStatus().setDownload();
                updateMessageStatus(message);
            }

            @Override
            public void onProgress(Message message, int progress) {
                //发送进度
                message.setExtra(progress + "");
                updateMessageStatus(message);
            }

            @Override
            public void onError(Message message, RongIMClient.ErrorCode errorCode) {
                updateMessageStatus(message);
            }

            @Override
            public void onCanceled(Message message) {
                updateMessageStatus(message);
            }
        });
    }


    //获取会话中的历史消息（从本地 mock 后端拉取全部文字消息）
    public void getLocalHistoryMessage() {
        ApiRetrofit.getInstance().getMessageHistory(mSessionId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(messageHistoryResponse -> {
                    getView().getRefreshLayout().endRefreshing();
                    if (messageHistoryResponse.getCode() == 200) {
                        List<MessageBean> beans = messageHistoryResponse.getResult();
                        mData.clear();
                        if (beans != null) {
                            for (MessageBean bean : beans) {
                                mData.add(toMessage(bean));
                            }
                        }
                        if (mAdapter != null) {
                            mAdapter.notifyDataSetChangedWrapper();
                        }
                        if (!mData.isEmpty()) {
                            rvMoveToBottom();
                        }
                    }
                }, throwable -> {
                    getView().getRefreshLayout().endRefreshing();
                    loadError(throwable);
                });
    }

    // 轮询拉取新消息（替代融云的实时推送）
    public void refreshNewMessages() {
        ApiRetrofit.getInstance().getMessageHistory(mSessionId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(messageHistoryResponse -> {
                    if (messageHistoryResponse.getCode() != 200) {
                        return;
                    }
                    List<MessageBean> beans = messageHistoryResponse.getResult();
                    if (beans == null || beans.isEmpty()) {
                        return;
                    }
                    // 先按 messageId 给本地消息建索引，用于检测撤回等状态变化
                    Map<Integer, Message> localById = new HashMap<>();
                    for (Message msg : mData) {
                        localById.put(msg.getMessageId(), msg);
                    }
                    boolean changed = false;
                    for (MessageBean bean : beans) {
                        Message existing = localById.get(bean.getId());
                        if (existing == null) {
                            // 新消息：追加
                            mData.add(toMessage(bean));
                            changed = true;
                        } else if ((bean.isRecalled() || "recall".equals(bean.getType()))
                                && !(existing.getContent() instanceof RecallNotificationMessage)) {
                            // 已被对方撤回，但本地还显示为原消息：就地替换为撤回提示
                            int idx = mData.indexOf(existing);
                            if (idx >= 0) {
                                mData.set(idx, toMessage(bean));
                                changed = true;
                            }
                        }
                    }
                    if (changed && mAdapter != null) {
                        mAdapter.notifyDataSetChangedWrapper();
                        rvMoveToBottom();
                    }
                }, this::loadError);
    }

    private void saveHistoryMsg(List<Message> messages) {
        //messages的时间顺序从新到旧排列，所以必须反过来加入到mData中
        if (messages != null && messages.size() > 0) {
            for (Message msg : messages) {
                mData.add(0, msg);
            }
            getView().getRvMsg().moveToPosition(messages.size() - 1);
        }
    }

    private void loadMessageError(RongIMClient.ErrorCode errorCode) {
        LogUtils.sf("拉取历史消息失败，errorCode = " + errorCode);
    }

    private void loadError(Throwable throwable) {
        LogUtils.sf(throwable.getLocalizedMessage());
    }

    public void recallMessageFromListener(int messageId, RecallNotificationMessage recallNotificationMessage) {
        for (int i = 0; i < mData.size(); i++) {
            Message message = mData.get(i);
            if (message.getMessageId() == messageId) {
                recallMessageAndInsertMessage(recallNotificationMessage, i);
                break;
            }
        }
    }

    private void recallMessageAndInsertMessage(RecallNotificationMessage recallNotificationMessage, int position) {
        // 融云已禁用，直接替换本地列表项即可（服务端已标记 recalled）
        if (position >= 0 && position < mData.size()) {
            mData.remove(position);
        }
        Message notice = Message.obtain(mSessionId, mConversationType, recallNotificationMessage);
        notice.setSentTime(recallNotificationMessage.getRecallTime());
        mData.add(notice);
        mAdapter.notifyDataSetChangedWrapper();
    }
}
