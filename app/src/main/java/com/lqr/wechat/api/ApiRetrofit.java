package com.lqr.wechat.api;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.lqr.wechat.api.base.BaseApiRetrofit;
import com.lqr.wechat.model.request.AddGroupMemberRequest;
import com.lqr.wechat.model.request.AddToBlackListRequest;
import com.lqr.wechat.model.request.AgreeFriendsRequest;
import com.lqr.wechat.model.request.ChangePasswordRequest;
import com.lqr.wechat.model.request.CheckPhoneRequest;
import com.lqr.wechat.model.request.CreateGroupRequest;
import com.lqr.wechat.model.request.DeleteFriendRequest;
import com.lqr.wechat.model.request.DeleteGroupMemberRequest;
import com.lqr.wechat.model.request.DismissGroupRequest;
import com.lqr.wechat.model.request.FriendInvitationRequest;
import com.lqr.wechat.model.request.JoinGroupRequest;
import com.lqr.wechat.model.request.LoginRequest;
import com.lqr.wechat.model.request.QuitGroupRequest;
import com.lqr.wechat.model.request.RegisterRequest;
import com.lqr.wechat.model.request.RemoveFromBlacklistRequest;
import com.lqr.wechat.model.request.RestPasswordRequest;
import com.lqr.wechat.model.request.SendCodeRequest;
import com.lqr.wechat.model.request.ImageUploadRequest;
import com.lqr.wechat.model.request.RechargeRequest;
import com.lqr.wechat.model.request.RedPacketOpenRequest;
import com.lqr.wechat.model.request.RedPacketSendRequest;
import com.lqr.wechat.model.request.SendMessageRequest;
import com.lqr.wechat.model.request.UpdateProfileRequest;
import com.lqr.wechat.model.request.SetFriendDisplayNameRequest;
import com.lqr.wechat.model.request.SetGroupDisplayNameRequest;
import com.lqr.wechat.model.request.SetGroupNameRequest;
import com.lqr.wechat.model.request.SetGroupPortraitRequest;
import com.lqr.wechat.model.request.SetNameRequest;
import com.lqr.wechat.model.request.SetPortraitRequest;
import com.lqr.wechat.model.request.VerifyCodeRequest;
import com.lqr.wechat.model.response.AddGroupMemberResponse;
import com.lqr.wechat.model.response.AddToBlackListResponse;
import com.lqr.wechat.model.response.AgreeFriendsResponse;
import com.lqr.wechat.model.response.ChangePasswordResponse;
import com.lqr.wechat.model.response.CheckPhoneResponse;
import com.lqr.wechat.model.response.CreateGroupResponse;
import com.lqr.wechat.model.response.DefaultConversationResponse;
import com.lqr.wechat.model.response.DeleteFriendResponse;
import com.lqr.wechat.model.response.DeleteGroupMemberResponse;
import com.lqr.wechat.model.response.FriendInvitationResponse;
import com.lqr.wechat.model.response.GetBlackListResponse;
import com.lqr.wechat.model.response.GetFriendInfoByIDResponse;
import com.lqr.wechat.model.response.GetGroupInfoResponse;
import com.lqr.wechat.model.response.GetGroupMemberResponse;
import com.lqr.wechat.model.response.GetGroupResponse;
import com.lqr.wechat.model.response.GetTokenResponse;
import com.lqr.wechat.model.response.GetUserInfoByIdResponse;
import com.lqr.wechat.model.response.GetUserInfoByPhoneResponse;
import com.lqr.wechat.model.response.GetUserInfosResponse;
import com.lqr.wechat.model.response.JoinGroupResponse;
import com.lqr.wechat.model.response.LoginResponse;
import com.lqr.wechat.model.response.QiNiuTokenResponse;
import com.lqr.wechat.model.response.QuitGroupResponse;
import com.lqr.wechat.model.response.RegisterResponse;
import com.lqr.wechat.model.response.RemoveFromBlackListResponse;
import com.lqr.wechat.model.response.RestPasswordResponse;
import com.lqr.wechat.model.response.ConversationListResponse;
import com.lqr.wechat.model.response.MarkReadResponse;
import com.lqr.wechat.model.response.MessageHistoryResponse;
import com.lqr.wechat.model.response.ImageUploadResponse;
import com.lqr.wechat.model.response.MessageSendResponse;
import com.lqr.wechat.model.response.RedPacketInfoResponse;
import com.lqr.wechat.model.response.RedPacketOpenResponse;
import com.lqr.wechat.model.response.RedPacketSendResponse;
import com.lqr.wechat.model.response.UpdateProfileResponse;
import com.lqr.wechat.model.response.WalletBalanceResponse;
import com.lqr.wechat.model.response.SendCodeResponse;
import com.lqr.wechat.model.response.SetFriendDisplayNameResponse;
import com.lqr.wechat.model.response.SetGroupDisplayNameResponse;
import com.lqr.wechat.model.response.SetGroupNameResponse;
import com.lqr.wechat.model.response.SetGroupPortraitResponse;
import com.lqr.wechat.model.response.SetNameResponse;
import com.lqr.wechat.model.response.SetPortraitResponse;
import com.lqr.wechat.model.response.SyncTotalDataResponse;
import com.lqr.wechat.model.response.UserRelationshipResponse;
import com.lqr.wechat.model.response.VerifyCodeResponse;
import com.lqr.wechat.model.response.VersionResponse;

import java.util.List;

import okhttp3.RequestBody;
import retrofit2.Retrofit;
import retrofit2.adapter.rxjava.RxJavaCallAdapterFactory;
import retrofit2.converter.gson.GsonConverterFactory;
import rx.Observable;

/**
 * @创建者 GitLqr
 * @描述 使用Retrofit对网络请求进行配置
 */
public class ApiRetrofit extends BaseApiRetrofit {

    public MyApi mApi;
    public static ApiRetrofit mInstance;

    private ApiRetrofit() {
        super();
        Gson gson = new GsonBuilder()
                .setLenient()
                .create();

        //在构造方法中完成对Retrofit接口的初始化
        mApi = new Retrofit.Builder()
                .baseUrl(MyApi.BASE_URL)
                .client(getClient())
                .addConverterFactory(GsonConverterFactory.create(gson))
                .addCallAdapterFactory(RxJavaCallAdapterFactory.create())
                .build()
                .create(MyApi.class);
    }

    public static ApiRetrofit getInstance() {
        if (mInstance == null) {
            synchronized (ApiRetrofit.class) {
                if (mInstance == null) {
                    mInstance = new ApiRetrofit();
                }
            }
        }
        return mInstance;
    }

    private RequestBody getRequestBody(Object obj) {
        String route = new Gson().toJson(obj);
        RequestBody body=RequestBody.create(okhttp3.MediaType.parse("application/json; charset=utf-8"),route);
//        RequestBody body = RequestBody.create(okhttp3.MediaType.parse("application/json; charset=utf-8"), route);
        return body;
    }

    //登录
    public Observable<LoginResponse> login(String region, String phone, String password) {
        return mApi.login(getRequestBody(new LoginRequest(region, phone, password)));
    }

    //注册
    public Observable<CheckPhoneResponse> checkPhoneAvailable(String region, String phone) {
        return mApi.checkPhoneAvailable(getRequestBody(new CheckPhoneRequest(phone, region)));
    }

    public Observable<SendCodeResponse> sendCode(String region, String phone) {
        return mApi.sendCode(getRequestBody(new SendCodeRequest(region, phone)));
    }

    public Observable<VerifyCodeResponse> verifyCode(String region, String phone, String code) {
        return mApi.verifyCode(getRequestBody(new VerifyCodeRequest(region, phone, code)));
    }

    public Observable<RegisterResponse> register(String nickname, String password, String verification_token) {
        return mApi.register(getRequestBody(new RegisterRequest(nickname, password, verification_token)));
    }

    public Observable<GetTokenResponse> getToken() {
        return mApi.getToken();
    }

    //个人信息
    public Observable<SetNameResponse> setName(String nickName) {
        return mApi.setName(getRequestBody(new SetNameRequest(nickName)));
    }

    public Observable<SetPortraitResponse> setPortrait(String portraitUri) {
        return mApi.setPortrait(getRequestBody(new SetPortraitRequest(portraitUri)));
    }

    public Observable<ChangePasswordResponse> changePassword(String oldPassword, String newPassword) {
        return mApi.changePassword(getRequestBody(new ChangePasswordRequest(oldPassword, newPassword)));
    }

    /**
     * @param password           密码，6 到 20 个字节，不能包含空格
     * @param verification_token 调用 /user/verify_code 成功后返回的 activation_token
     */
    public Observable<RestPasswordResponse> restPassword(String password, String verification_token) {
        return mApi.restPassword(getRequestBody(new RestPasswordRequest(password, verification_token)));
    }

    //查询
    public Observable<GetUserInfoByIdResponse> getUserInfoById(String userid) {
        return mApi.getUserInfoById(userid);
    }

    public Observable<GetUserInfoByPhoneResponse> getUserInfoFromPhone(String region, String phone) {
        return mApi.getUserInfoFromPhone(region, phone);
    }

    //好友
    public Observable<FriendInvitationResponse> sendFriendInvitation(String userid, String addFriendMessage) {
        return mApi.sendFriendInvitation(getRequestBody(new FriendInvitationRequest(userid, addFriendMessage)));
    }

    public Observable<UserRelationshipResponse> getAllUserRelationship() {
        return mApi.getAllUserRelationship();
    }

    public Observable<GetFriendInfoByIDResponse> getFriendInfoByID(String userid) {
        return mApi.getFriendInfoByID(userid);
    }

    public Observable<AgreeFriendsResponse> agreeFriends(String friendId) {
        return mApi.agreeFriends(getRequestBody(new AgreeFriendsRequest(friendId)));
    }

    public Observable<DeleteFriendResponse> deleteFriend(String friendId) {
        return mApi.deleteFriend(getRequestBody(new DeleteFriendRequest(friendId)));
    }

    public Observable<SetFriendDisplayNameResponse> setFriendDisplayName(String friendId, String displayName) {
        return mApi.setFriendDisplayName(getRequestBody(new SetFriendDisplayNameRequest(friendId, displayName)));
    }

    public Observable<GetBlackListResponse> getBlackList() {
        return mApi.getBlackList();
    }

    public Observable<AddToBlackListResponse> addToBlackList(String friendId) {
        return mApi.addToBlackList(getRequestBody(new AddToBlackListRequest(friendId)));
    }

    public Observable<RemoveFromBlackListResponse> removeFromBlackList(String friendId) {
        return mApi.removeFromBlackList(getRequestBody(new RemoveFromBlacklistRequest(friendId)));
    }


    //群组
    public Observable<CreateGroupResponse> createGroup(String name, List<String> memberIds) {
        return mApi.createGroup(getRequestBody(new CreateGroupRequest(name, memberIds)));
    }

    public Observable<SetGroupPortraitResponse> setGroupPortrait(String groupId, String portraitUri) {
        return mApi.setGroupPortrait(getRequestBody(new SetGroupPortraitRequest(groupId, portraitUri)));
    }

    public Observable<GetGroupResponse> getGroups() {
        return mApi.getGroups();
    }

    public Observable<GetGroupInfoResponse> getGroupInfo(String groupId) {
        return mApi.getGroupInfo(groupId);
    }

    public Observable<GetGroupMemberResponse> getGroupMember(String groupId) {
        return mApi.getGroupMember(groupId);
    }

    public Observable<AddGroupMemberResponse> addGroupMember(String groupId, List<String> memberIds) {
        return mApi.addGroupMember(getRequestBody(new AddGroupMemberRequest(groupId, memberIds)));
    }

    public Observable<DeleteGroupMemberResponse> deleGroupMember(String groupId, List<String> memberIds) {
        return mApi.deleGroupMember(getRequestBody(new DeleteGroupMemberRequest(groupId, memberIds)));
    }

    public Observable<SetGroupNameResponse> setGroupName(String groupId, String name) {
        return mApi.setGroupName(getRequestBody(new SetGroupNameRequest(groupId, name)));
    }

    public Observable<QuitGroupResponse> quitGroup(String groupId) {
        return mApi.quitGroup(getRequestBody(new QuitGroupRequest(groupId)));
    }

    public Observable<QuitGroupResponse> dissmissGroup(String groupId) {
        return mApi.dissmissGroup(getRequestBody(new DismissGroupRequest(groupId)));
    }
//    public Observable<DismissGroupResponse> dissmissGroup(String groupId) {
//        return mApi.dissmissGroup(getRequestBody(new DismissGroupRequest(groupId)));
//    }

    public Observable<SetGroupDisplayNameResponse> setGroupDisplayName(String groupId, String displayName) {
        return mApi.setGroupDisplayName(getRequestBody(new SetGroupDisplayNameRequest(groupId, displayName)));
    }

    public Observable<JoinGroupResponse> JoinGroup(String groupId) {
        return mApi.JoinGroup(getRequestBody(new JoinGroupRequest(groupId)));
    }

    public Observable<DefaultConversationResponse> getDefaultConversation() {
        return mApi.getDefaultConversation();
    }

    public Observable<GetUserInfosResponse> getUserInfos(List<String> ids) {
        return mApi.getUserInfos(ids);
    }

    //其他
    public Observable<QiNiuTokenResponse> getQiNiuToken() {
        return mApi.getQiNiuToken();
    }

    public Observable<VersionResponse> getClientVersion() {
        return mApi.getClientVersion();
    }

    public Observable<SyncTotalDataResponse> syncTotalData(String version) {
        return mApi.syncTotalData(version);
    }

    //发送文字消息
    public Observable<MessageSendResponse> sendMessage(String toId, String content) {
        return mApi.sendMessage(getRequestBody(new SendMessageRequest(toId, content)));
    }

    //发送位置消息
    public Observable<MessageSendResponse> sendLocationMessage(String toId, double lat, double lng, String poi, String imgUrl) {
        return mApi.sendMessage(getRequestBody(new SendMessageRequest(toId, lat, lng, poi, imgUrl)));
    }

    //上传图片（base64）
    public Observable<ImageUploadResponse> uploadImage(String base64) {
        return mApi.uploadImage(getRequestBody(new ImageUploadRequest(base64)));
    }

    //发送图片消息
    public Observable<MessageSendResponse> sendImageMessage(String toId, String imgUrl) {
        return mApi.sendMessage(getRequestBody(SendMessageRequest.image(toId, imgUrl)));
    }

    //发送红包消息
    public Observable<MessageSendResponse> sendRedPacketMessage(String toId, String redPacketId, String message) {
        return mApi.sendMessage(getRequestBody(SendMessageRequest.redPacket(toId, redPacketId, message)));
    }

    //余额
    public Observable<WalletBalanceResponse> getWalletBalance() {
        return mApi.getWalletBalance();
    }

    //充值
    public Observable<WalletBalanceResponse> recharge(double amount) {
        return mApi.recharge(getRequestBody(new RechargeRequest(amount)));
    }

    //发红包
    public Observable<RedPacketSendResponse> sendRedPacket(String toId, double amount, int count, String message) {
        return mApi.sendRedPacket(getRequestBody(new RedPacketSendRequest(toId, amount, count, message)));
    }

    //拆红包
    public Observable<RedPacketOpenResponse> openRedPacket(String redPacketId) {
        return mApi.openRedPacket(getRequestBody(new RedPacketOpenRequest(redPacketId)));
    }

    //红包状态
    public Observable<RedPacketInfoResponse> getRedPacketInfo(String redPacketId) {
        return mApi.getRedPacketInfo(redPacketId);
    }

    //更新个人信息（签名/性别/地区）
    public Observable<UpdateProfileResponse> updateProfile(String signature, String gender, String region) {
        return mApi.updateProfile(getRequestBody(new UpdateProfileRequest(signature, gender, region)));
    }

    //拉取历史消息
    public Observable<MessageHistoryResponse> getMessageHistory(String toId) {
        return mApi.getMessageHistory(toId);
    }

    //会话列表
    public Observable<ConversationListResponse> getConversationList() {
        return mApi.getConversationList();
    }

    //标记会话已读
    public Observable<MarkReadResponse> markRead(String toId) {
        return mApi.markRead(getRequestBody(new com.lqr.wechat.model.request.SendMessageRequest(toId, "")));
    }

    //撤回消息
    public Observable<MarkReadResponse> recallMessage(int messageId) {
        return mApi.recallMessage(getRequestBody(new com.lqr.wechat.model.request.MessageIdRequest(messageId)));
    }

    //删除消息（仅自己不可见）
    public Observable<MarkReadResponse> deleteMessage(int messageId) {
        return mApi.deleteMessage(getRequestBody(new com.lqr.wechat.model.request.MessageIdRequest(messageId)));
    }

}
