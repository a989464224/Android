package com.lqr.wechat.model.response;

import java.util.List;

/**
 * 会话列表响应
 */
public class ConversationListResponse {
    private int code;
    private List<ConversationBean> result;

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public List<ConversationBean> getResult() {
        return result;
    }

    public void setResult(List<ConversationBean> result) {
        this.result = result;
    }
}
