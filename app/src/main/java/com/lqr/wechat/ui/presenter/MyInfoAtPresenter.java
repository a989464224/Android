package com.lqr.wechat.ui.presenter;

import android.app.AlertDialog;
import android.text.TextUtils;
import android.util.Base64;
import android.widget.EditText;

import com.bumptech.glide.Glide;
import com.lqr.imagepicker.bean.ImageItem;
import com.lqr.wechat.R;
import com.lqr.wechat.api.ApiRetrofit;
import com.lqr.wechat.app.AppConst;
import com.lqr.wechat.db.DBManager;
import com.lqr.wechat.db.model.Friend;
import com.lqr.wechat.manager.BroadcastManager;
import com.lqr.wechat.model.cache.UserCache;
import com.lqr.wechat.model.response.GetUserInfoByIdResponse;
import com.lqr.wechat.ui.base.BaseActivity;
import com.lqr.wechat.ui.base.BasePresenter;
import com.lqr.wechat.ui.view.IMyInfoAtView;
import com.lqr.wechat.util.LogUtils;
import com.lqr.wechat.util.UIUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

import io.rong.imlib.model.UserInfo;
import rx.Observable;
import rx.android.schedulers.AndroidSchedulers;
import rx.schedulers.Schedulers;

public class MyInfoAtPresenter extends BasePresenter<IMyInfoAtView> {

    public UserInfo mUserInfo;
    private String mSignature = "";
    private String mGender = "保密";
    private String mRegion = "中国";

    public MyInfoAtPresenter(BaseActivity context) {
        super(context);
    }

    public void loadUserInfo() {
        mUserInfo = DBManager.getInstance().getUserInfo(UserCache.getId());
        if (mUserInfo != null) {
            Glide.with(mContext).load(mUserInfo.getPortraitUri()).centerCrop().into(getView().getIvHeader());
            getView().getOivName().setRightText(mUserInfo.getName());
            getView().getOivAccount().setRightText(mUserInfo.getUserId());
        }
        // 从 mock 加载签名/性别/地区
        ApiRetrofit.getInstance().getUserInfoById(UserCache.getId())
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(resp -> {
                    if (resp.getCode() == 200 && resp.getResult() != null) {
                        GetUserInfoByIdResponse.ResultEntity r = resp.getResult();
                        mSignature = r.getSignature() == null ? "" : r.getSignature();
                        mGender = r.getGender() == null ? "保密" : r.getGender();
                        mRegion = r.getRegion() == null ? "中国" : r.getRegion();
                        refreshProfileViews();
                    }
                }, this::loadError);
    }

    private void refreshProfileViews() {
        getView().getOivSignature().setRightText(TextUtils.isEmpty(mSignature) ? UIUtils.getString(R.string.not_fill) : mSignature);
        getView().getOivGender().setRightText(mGender);
        getView().getOivArea().setRightText(mRegion);
    }

    public void changeGender() {
        String[] genders = {"男", "女", "保密"};
        new AlertDialog.Builder(mContext)
                .setTitle(UIUtils.getString(R.string.gender))
                .setItems(genders, (dialog, which) -> {
                    mGender = genders[which];
                    updateProfile();
                })
                .show();
    }

    public void changeSignature() {
        showEditDialog(UIUtils.getString(R.string.signature), mSignature, value -> {
            mSignature = value;
            updateProfile();
        });
    }

    public void changeRegion() {
        showEditDialog(UIUtils.getString(R.string.area), mRegion, value -> {
            mRegion = value;
            updateProfile();
        });
    }

    private void showEditDialog(String title, String initial, OnTextSetListener listener) {
        EditText et = new EditText(mContext);
        et.setText(initial);
        et.setSelection(et.getText().length());
        new AlertDialog.Builder(mContext)
                .setTitle(title)
                .setView(et)
                .setPositiveButton(UIUtils.getString(R.string.complete), (dialog, which) -> listener.onTextSet(et.getText().toString().trim()))
                .setNegativeButton(UIUtils.getString(R.string.cancel), null)
                .show();
    }

    private void updateProfile() {
        ApiRetrofit.getInstance().updateProfile(mSignature, mGender, mRegion)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(resp -> {
                    if (resp.getCode() == 200) {
                        refreshProfileViews();
                        BroadcastManager.getInstance(mContext).sendBroadcast(AppConst.CHANGE_INFO_FOR_ME);
                        UIUtils.showToast(UIUtils.getString(R.string.set_success));
                    } else {
                        UIUtils.showToast(UIUtils.getString(R.string.set_fail));
                    }
                }, this::loadError);
    }

    private interface OnTextSetListener {
        void onTextSet(String text);
    }

    private void loadError(Throwable throwable) {
        if (throwable != null) {
            LogUtils.sf(throwable.getLocalizedMessage());
        }
    }

    public void setPortrait(ImageItem imageItem) {
        mContext.showWaitingDialog(UIUtils.getString(R.string.please_wait));
        // 读取图片 -> base64 -> 上传到 mock -> 设置头像
        Observable.fromCallable(() -> pathToBase64(imageItem.path))
                .subscribeOn(Schedulers.io())
                .flatMap(base64 -> ApiRetrofit.getInstance().uploadImage(base64).subscribeOn(Schedulers.io()))
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(uploadResp -> {
                    if (uploadResp.getCode() == 200 && uploadResp.getResult() != null) {
                        setPortraitUri(uploadResp.getResult().getUrl());
                    } else {
                        uploadError(null);
                    }
                }, this::uploadError);
    }

    private void setPortraitUri(String imageUrl) {
        ApiRetrofit.getInstance().setPortrait(imageUrl)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(setPortraitResponse -> {
                    if (setPortraitResponse != null && setPortraitResponse.getCode() == 200) {
                        Friend friend = DBManager.getInstance().getFriendById(UserCache.getId());
                        if (friend != null) {
                            friend.setPortraitUri(imageUrl);
                            DBManager.getInstance().saveOrUpdateFriend(friend);
                            DBManager.getInstance().updateGroupMemberPortraitUri(UserCache.getId(), imageUrl);
                            Glide.with(mContext).load(friend.getPortraitUri()).centerCrop().into(getView().getIvHeader());
                            BroadcastManager.getInstance(mContext).sendBroadcast(AppConst.CHANGE_INFO_FOR_ME);
                            BroadcastManager.getInstance(mContext).sendBroadcast(AppConst.UPDATE_CONVERSATIONS);
                            BroadcastManager.getInstance(mContext).sendBroadcast(AppConst.UPDATE_GROUP);
                            UIUtils.showToast(UIUtils.getString(R.string.set_success));
                        }
                        mContext.hideWaitingDialog();
                    } else {
                        uploadError(null);
                    }
                }, this::uploadError);
    }

    private String pathToBase64(String path) throws IOException {
        FileInputStream is = new FileInputStream(new File(path));
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) != -1) {
            baos.write(buf, 0, n);
        }
        is.close();
        return Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP);
    }

    private void uploadError(Throwable throwable) {
        if (throwable != null)
            LogUtils.sf(throwable.getLocalizedMessage());
        mContext.hideWaitingDialog();
        UIUtils.showToast(UIUtils.getString(R.string.set_fail));
    }
}
