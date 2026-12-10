package com.lqr.wechat.model.request;

/**
 * 发送文字消息的请求体
 */
public class SendMessageRequest {
    private String toId;
    private String type;
    private String content;
    private Double lat;
    private Double lng;
    private String poi;
    private String imgUrl;
    private String redPacketId;

    public SendMessageRequest(String toId, String content) {
        this.toId = toId;
        this.type = "text";
        this.content = content;
    }

    public SendMessageRequest(String toId, double lat, double lng, String poi, String imgUrl) {
        this.toId = toId;
        this.type = "location";
        this.lat = lat;
        this.lng = lng;
        this.poi = poi;
        this.imgUrl = imgUrl;
    }

    public static SendMessageRequest image(String toId, String imgUrl) {
        SendMessageRequest r = new SendMessageRequest(toId, "");
        r.setType("image");
        r.setImgUrl(imgUrl);
        return r;
    }

    public static SendMessageRequest redPacket(String toId, String redPacketId, String message) {
        SendMessageRequest r = new SendMessageRequest(toId, message == null ? "" : message);
        r.setType("redpacket");
        r.setRedPacketId(redPacketId);
        return r;
    }

    public String getToId() {
        return toId;
    }

    public void setToId(String toId) {
        this.toId = toId;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Double getLat() {
        return lat;
    }

    public void setLat(Double lat) {
        this.lat = lat;
    }

    public Double getLng() {
        return lng;
    }

    public void setLng(Double lng) {
        this.lng = lng;
    }

    public String getPoi() {
        return poi;
    }

    public void setPoi(String poi) {
        this.poi = poi;
    }

    public String getImgUrl() {
        return imgUrl;
    }

    public void setImgUrl(String imgUrl) {
        this.imgUrl = imgUrl;
    }

    public String getRedPacketId() {
        return redPacketId;
    }

    public void setRedPacketId(String redPacketId) {
        this.redPacketId = redPacketId;
    }
}
