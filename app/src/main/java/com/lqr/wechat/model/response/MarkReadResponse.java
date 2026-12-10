package com.lqr.wechat.model.response;

/**
 * 标记会话已读的响应
 */
public class MarkReadResponse {
    private int code;
    private Object result;

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public Object getResult() {
        return result;
    }

    public void setResult(Object result) {
        this.result = result;
    }
}
