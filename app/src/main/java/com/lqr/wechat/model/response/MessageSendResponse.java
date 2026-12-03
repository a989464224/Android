package com.lqr.wechat.model.response;

/**
 * 发送文字消息的响应
 */
public class MessageSendResponse {
    private int code;
    private MessageBean result;

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public MessageBean getResult() {
        return result;
    }

    public void setResult(MessageBean result) {
        this.result = result;
    }
}
