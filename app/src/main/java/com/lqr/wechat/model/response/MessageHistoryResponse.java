package com.lqr.wechat.model.response;

import java.util.List;

/**
 * 历史消息响应
 */
public class MessageHistoryResponse {
    private int code;
    private List<MessageBean> result;

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public List<MessageBean> getResult() {
        return result;
    }

    public void setResult(List<MessageBean> result) {
        this.result = result;
    }
}
