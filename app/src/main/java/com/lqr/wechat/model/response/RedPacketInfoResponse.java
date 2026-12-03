package com.lqr.wechat.model.response;

/**
 * 红包状态响应
 */
public class RedPacketInfoResponse {
    private int code;
    private ResultEntity result;

    public int getCode() {
        return code;
    }

    public void setCode(int code) {
        this.code = code;
    }

    public ResultEntity getResult() {
        return result;
    }

    public void setResult(ResultEntity result) {
        this.result = result;
    }

    public static class ResultEntity {
        private String id;
        private String senderPhone;
        private String message;
        private double perAmount;
        private int remainingCount;
        private boolean opened;
        private Double myAmount;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public String getSenderPhone() {
            return senderPhone;
        }

        public void setSenderPhone(String senderPhone) {
            this.senderPhone = senderPhone;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }

        public double getPerAmount() {
            return perAmount;
        }

        public void setPerAmount(double perAmount) {
            this.perAmount = perAmount;
        }

        public int getRemainingCount() {
            return remainingCount;
        }

        public void setRemainingCount(int remainingCount) {
            this.remainingCount = remainingCount;
        }

        public boolean isOpened() {
            return opened;
        }

        public void setOpened(boolean opened) {
            this.opened = opened;
        }

        public Double getMyAmount() {
            return myAmount;
        }

        public void setMyAmount(Double myAmount) {
            this.myAmount = myAmount;
        }
    }
}
