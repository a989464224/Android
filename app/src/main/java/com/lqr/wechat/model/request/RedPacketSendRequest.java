package com.lqr.wechat.model.request;

/**
 * 发红包请求体
 */
public class RedPacketSendRequest {
    private String toId;
    private double amount;
    private int count;
    private String message;

    public RedPacketSendRequest(String toId, double amount, int count, String message) {
        this.toId = toId;
        this.amount = amount;
        this.count = count;
        this.message = message;
    }

    public String getToId() {
        return toId;
    }

    public void setToId(String toId) {
        this.toId = toId;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }

    public int getCount() {
        return count;
    }

    public void setCount(int count) {
        this.count = count;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
