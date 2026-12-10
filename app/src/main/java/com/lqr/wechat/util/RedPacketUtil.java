package com.lqr.wechat.util;

import android.app.Activity;
import android.text.TextUtils;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;

import com.lqr.wechat.R;
import com.lqr.wechat.api.ApiRetrofit;
import com.lqr.wechat.model.response.RedPacketInfoResponse;
import com.lqr.wechat.widget.CustomDialog;

import io.rong.imlib.model.Conversation;
import rx.android.schedulers.AndroidSchedulers;
import rx.schedulers.Schedulers;

/**
 * 红包相关（自建，不依赖已失效的云账户 SDK）
 */
public class RedPacketUtil {

    /**
     * 发红包对话框
     */
    public static void showSendRedPacketDialog(Activity activity, Conversation.ConversationType type, String targetId, Runnable onSent) {
        View view = View.inflate(activity, R.layout.dialog_send_redpacket, null);
        TextView tvBalance = view.findViewById(R.id.tvBalance);
        EditText etAmount = view.findViewById(R.id.etAmount);
        EditText etCount = view.findViewById(R.id.etCount);
        EditText etMessage = view.findViewById(R.id.etMessage);

        CustomDialog dialog = new CustomDialog(activity, view, R.style.MyDialog);
        dialog.setCancelable(true);

        // 单聊只发一个，隐藏"个数"
        if (type == Conversation.ConversationType.PRIVATE) {
            etCount.setVisibility(View.GONE);
            etCount.setText("1");
        }

        loadBalance(tvBalance);

        // 充值
        view.findViewById(R.id.btnRecharge).setOnClickListener(v ->
                ApiRetrofit.getInstance().recharge(500)
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(resp -> {
                            if (resp.getCode() == 200 && resp.getResult() != null) {
                                tvBalance.setText(balanceText(resp.getResult().getBalance()));
                                UIUtils.showToast("充值成功");
                            }
                        }, throwable -> UIUtils.showToast("充值失败")));

        // 塞钱进红包
        view.findViewById(R.id.btnSend).setOnClickListener(v -> {
            String amountStr = etAmount.getText().toString().trim();
            String countStr = etCount.getText().toString().trim();
            String message = etMessage.getText().toString().trim();
            double amount;
            int count;
            try {
                amount = TextUtils.isEmpty(amountStr) ? 0 : Double.parseDouble(amountStr);
                count = TextUtils.isEmpty(countStr) ? 1 : Integer.parseInt(countStr);
            } catch (NumberFormatException e) {
                UIUtils.showToast("金额或个数格式不对");
                return;
            }
            if (amount <= 0) {
                UIUtils.showToast("请输入金额");
                return;
            }
            if (count < 1) count = 1;
            if (TextUtils.isEmpty(message)) message = "恭喜发财，大吉大利";

            // 拷贝成 final 局部变量，供内部 lambda 使用
            final double finalAmount = amount;
            final int finalCount = count;
            final String finalMessage = message;

            dialog.dismiss();
            ApiRetrofit.getInstance().sendRedPacket(targetId, finalAmount, finalCount, finalMessage)
                    .subscribeOn(Schedulers.io())
                    .observeOn(AndroidSchedulers.mainThread())
                    .subscribe(sendResp -> {
                        if (sendResp.getCode() == 200 && sendResp.getResult() != null) {
                            String redPacketId = sendResp.getResult().getId();
                            ApiRetrofit.getInstance().sendRedPacketMessage(targetId, redPacketId, finalMessage)
                                    .subscribeOn(Schedulers.io())
                                    .observeOn(AndroidSchedulers.mainThread())
                                    .subscribe(msgResp -> {
                                        if (msgResp.getCode() == 200 && onSent != null) onSent.run();
                                        else UIUtils.showToast("红包发送失败");
                                    }, throwable -> UIUtils.showToast("红包发送失败"));
                        } else if (sendResp.getCode() == 1007) {
                            UIUtils.showToast("余额不足，请先充值");
                        } else {
                            UIUtils.showToast("红包发送失败");
                        }
                    }, throwable -> UIUtils.showToast("红包发送失败"));
        });

        dialog.show();
    }

    /**
     * 拆红包对话框
     */
    public static void showOpenRedPacketDialog(Activity activity, String redPacketId) {
        View view = View.inflate(activity, R.layout.dialog_open_redpacket, null);
        TextView tvMsg = view.findViewById(R.id.tvMsg);
        TextView tvAmount = view.findViewById(R.id.tvAmount);
        View btnOpen = view.findViewById(R.id.btnOpen);

        CustomDialog dialog = new CustomDialog(activity, view, R.style.MyDialog);
        dialog.setCancelable(true);
        dialog.show();

        // 先查红包状态
        ApiRetrofit.getInstance().getRedPacketInfo(redPacketId)
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(infoResp -> {
                    if (infoResp.getCode() != 200 || infoResp.getResult() == null) {
                        UIUtils.showToast("红包不存在");
                        dialog.dismiss();
                        return;
                    }
                    RedPacketInfoResponse.ResultEntity info = infoResp.getResult();
                    if (!TextUtils.isEmpty(info.getMessage())) {
                        tvMsg.setText(info.getMessage());
                    }
                    if (info.isOpened()) {
                        btnOpen.setVisibility(View.GONE);
                        tvAmount.setVisibility(View.VISIBLE);
                        tvAmount.setText(String.format("%.2f 元", info.getMyAmount() == null ? 0 : info.getMyAmount()));
                    } else if (info.getRemainingCount() <= 0) {
                        btnOpen.setVisibility(View.GONE);
                        tvAmount.setVisibility(View.VISIBLE);
                        tvAmount.setText("手慢了，红包派完了");
                    } else {
                        btnOpen.setVisibility(View.VISIBLE);
                    }
                }, throwable -> {
                    UIUtils.showToast("红包不存在");
                    dialog.dismiss();
                });

        btnOpen.setOnClickListener(v ->
                ApiRetrofit.getInstance().openRedPacket(redPacketId)
                        .subscribeOn(Schedulers.io())
                        .observeOn(AndroidSchedulers.mainThread())
                        .subscribe(openResp -> {
                            if (openResp.getCode() == 200 && openResp.getResult() != null) {
                                btnOpen.setVisibility(View.GONE);
                                tvAmount.setVisibility(View.VISIBLE);
                                tvAmount.setText(String.format("%.2f 元", openResp.getResult().getAmount()));
                            } else if (openResp.getCode() == 1009) {
                                btnOpen.setVisibility(View.GONE);
                                tvAmount.setVisibility(View.VISIBLE);
                                tvAmount.setText("手慢了，红包派完了");
                            } else if (openResp.getCode() == 1008) {
                                UIUtils.showToast("你已经抢过了");
                            } else {
                                UIUtils.showToast("拆红包失败");
                            }
                        }, throwable -> UIUtils.showToast("拆红包失败")));
    }

    private static void loadBalance(TextView tvBalance) {
        ApiRetrofit.getInstance().getWalletBalance()
                .subscribeOn(Schedulers.io())
                .observeOn(AndroidSchedulers.mainThread())
                .subscribe(resp -> {
                    if (resp.getCode() == 200 && resp.getResult() != null) {
                        tvBalance.setText(balanceText(resp.getResult().getBalance()));
                    }
                }, throwable -> {});
    }

    private static String balanceText(double balance) {
        return "余额：" + String.format("%.2f", balance);
    }
}
