package com.lqr.wechat.model.request;

/**
 * 拆红包请求体
 */
public class RedPacketOpenRequest {
    private String redPacketId;

    public RedPacketOpenRequest(String redPacketId) {
        this.redPacketId = redPacketId;
    }

    public String getRedPacketId() {
        return redPacketId;
    }

    public void setRedPacketId(String redPacketId) {
        this.redPacketId = redPacketId;
    }
}
