package com.lqr.wechat.model.request;

/**
 * 更新个人信息请求体
 */
public class UpdateProfileRequest {
    private String signature;
    private String gender;
    private String region;

    public UpdateProfileRequest(String signature, String gender, String region) {
        this.signature = signature;
        this.gender = gender;
        this.region = region;
    }

    public String getSignature() {
        return signature;
    }

    public void setSignature(String signature) {
        this.signature = signature;
    }

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }
}
