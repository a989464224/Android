package com.lqr.wechat.model.request;

/**
 * 按消息 id 操作（撤回 / 删除）
 */
public class MessageIdRequest {
    private int messageId;

    public MessageIdRequest(int messageId) {
        this.messageId = messageId;
    }

    public int getMessageId() {
        return messageId;
    }

    public void setMessageId(int messageId) {
        this.messageId = messageId;
    }
}
