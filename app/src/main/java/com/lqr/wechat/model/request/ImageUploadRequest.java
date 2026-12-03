package com.lqr.wechat.model.request;

/**
 * 图片上传请求体
 */
public class ImageUploadRequest {
    private String base64;

    public ImageUploadRequest(String base64) {
        this.base64 = base64;
    }

    public String getBase64() {
        return base64;
    }

    public void setBase64(String base64) {
        this.base64 = base64;
    }
}
