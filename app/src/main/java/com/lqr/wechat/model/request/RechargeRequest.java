package com.lqr.wechat.model.request;

/**
 * 充值请求体
 */
public class RechargeRequest {
    private double amount;

    public RechargeRequest(double amount) {
        this.amount = amount;
    }

    public double getAmount() {
        return amount;
    }

    public void setAmount(double amount) {
        this.amount = amount;
    }
}
