高仿微信6.5.7（融云版）
============

## 目录
* [一、项目简介](#一项目简介)
* [二、功能](#二功能)
* [三、效果图](#三效果图)
* [四、技术栈与依赖](#四技术栈与依赖)
* [五、构建与配置](#五构建与配置)

# 一、项目简介

本项目是一个仿微信 6.5.7 的 Android 客户端，基于融云 SDK 实现即时通讯能力，采用 RxJava 1.x + Retrofit 2.0 + MVP + Glide 架构开发。相比早期版本，增加了位置消息、红包消息等功能。

- 项目源码：[GitHub: https://github.com/GitLqr/LQRWeChat](https://github.com/GitLqr/LQRWeChat)
- Demo 下载：[app-debug.apk](https://github.com/GitLqr/LQRWeChat/releases/latest/download/app-debug.apk)（[所有版本](https://github.com/GitLqr/LQRWeChat/releases)）
- 早期版本：[NimVersion 分支](https://github.com/GitLqr/LQRWeChat/tree/NimVersion)

# 二、功能

## 1、好友

1. 查询好友
1. 发起添加好友请求
1. 查看好友个人信息
1. 设置备注
1. 删除好友
1. 扫码加好友
1. 查看新加朋友

## 2、群组

1. 拉人进群
1. 踢人去群
1. 修改群昵称
1. 查看群二维码
1. 扫码加入群组
1. 解散群（群主）
1. 退出群（群成员）

## 3、个人

1. 查看头像
1. 上传更新头像
1. 修改个人昵称
1. 查看个人二维码

## 4、会话

1. 会话置顶
1. 取消置顶
1. 删除会话
1. 撤回消息
1. 发送文本消息
1. 发送图片消息
1. 发送视频消息
1. 发送语音消息
1. 发送贴图消息
1. 发送位置消息
1. 发送红包消息

## 5、系统

1. 登录
1. 注册
1. 退出当前账号
1. 退出APP

## 6、尚未完成

1. 消息通知
1. @功能
1. 对方输入状态提示

# 三、效果图

> 演示截图已移除，暂不随仓库提供。功能列表见上文「二、功能」。

# 四、技术栈与依赖

## 1、技术栈

1. RxJava 1.x
1. Retrofit 2.0
1. MVP
1. Glide
1. lambda

# 五、构建与配置

## 1、构建环境

当前工具链为 AGP 2.3 + Gradle 3.3，需要使用 JDK 8 构建。部分依赖（AutoLayout、LitePal 1.5 等）已随 jcenter 下线，目前无法直接构建，正在迁移。

## 2、子模块

lqr 系列库以 git submodule 放在 `libraries/` 下，克隆时需要带上子模块：

```
git submodule update --init
```

## 3、运行前配置

运行前需要替换为自己的配置：

1. 融云 AppKey：`AndroidManifest.xml` 中的 `RONG_CLOUD_APP_KEY`
1. 腾讯地图 Key：`AndroidManifest.xml` 中的 `TencentMapSDK`
1. ShareSDK 各平台 Key：`app/src/main/assets/ShareSDK.xml`
1. 服务端地址：`MyApi.java` 中的 `BASE_URL`。原来的 `api.sealtalk.im` 已停用，需要自行部署 [sealtalk-server](https://github.com/rongcloud/sealtalk-server)
1. 红包签名服务：`MyApp.java` 中的 `initRedPacket()`

## 4、服务端

本项目后端依赖融云官方的 [sealtalk-server](https://github.com/rongcloud/sealtalk-server)（Node.js）。项目不提供测试账号，需使用自己的手机号注册后登录。红包模块未使用融云官方实现。
