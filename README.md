# 腕上翻页 · WristPage

在手环的音乐控制页切歌，就能给 Kindle 翻页。安卓手机负责蓝牙中转，手环和 Kindle 都沿用原有系统。

**当前源码为 0.3.1 实验版**，加入后台翻页和亮灭屏自动重连。锁屏后能否持续翻页取决于手机、系统和 Kindle 的组合。

[查看可下载的 APK](https://github.com/xinxinr06/WristPage/releases) · [更新记录](CHANGELOG.md) · [用 AI 自行构建](PROMPT.md) · [本地构建说明](wristpage/assets/WristPage/BUILD.md)

## 安装

- **直接安装**。打开 Releases，在 0.3.1 的 Assets 里找 `WristPage-Lab-0.3.1.apk`。如果页面还没有这个版本，可以先自行构建。旧版 [0.1.1](https://github.com/xinxinr06/WristPage/releases/tag/v0.1.1) 需要手机保持解锁。
- **用 AI 生成**。在仓库首页选择 Code → Download ZIP。把整个 ZIP 上传给能运行 Linux 命令的 AI，发送 [PROMPT.md](PROMPT.md) 里的文字。支持 Agent Skills 的工具也可以使用完整的 [wristpage](wristpage/) 目录，保留其 assets 子目录。
- **自己编译**。准备 Linux x86_64 或相应的 WSL、Java 21 等依赖，先读 [BUILD.md](wristpage/assets/WristPage/BUILD.md)。接受适用的 Android SDK 条款后，在仓库根目录运行以下命令。

```bash
cd wristpage/assets/WristPage
bash self-build.sh
```

实验版名称为「腕上翻页 · 实验版」，包名为 `ink.wrist.page.lab`，可与原版 `ink.wrist.page` 并存。先在原版点「停止并退出」，避免两个应用同时接管媒体按键和蓝牙。自行构建默认使用一次性签名，同包名但签名不同的 APK 无法直接覆盖安装。卸载会丢失本地设置。

## 第一次翻页

需要 Android 9 或更高版本、支持 BLE 外设广播的手机、能控制手机音乐的手环和支持 Kindle Click 的 Kindle。

1. 让手环连上手机，暂停其他播放器。打开实验版，点「开始后台翻页」，允许附近设备权限。推荐允许通知，方便结束翻页。
2. 在 Kindle 蓝牙设置中选择 **Kindle Click**。首次配对时核对两端的配对码。打开一本书，先点手机上的「下一页」。
3. 打开手环音乐页，用下表中的按键试翻。确认能翻后再锁屏。刚锁屏或亮屏时请等几秒，恢复期间的按键会被忽略。
4. 阅读结束后，点通知里的「停止翻页」或应用内的「停止并退出」。

| 手环音乐键 | 默认动作 |
| --- | --- |
| 上一首 | 上一页 |
| 播放或暂停 | 下一页，可在手机关闭此映射 |
| 下一首 | 下一页 |

## 锁屏与排查

- **切换屏幕后失效**。默认开启「亮灭屏兼容模式」。熄屏时立即尝试恢复，亮屏后等 2 秒再尝试。Kindle 回连还需要时间。能稳定保持连接的手机可关闭该模式。「黑屏阅读」仅调暗画面，手机仍解锁，双击返回。
- **手环按了没反应**。看「手环音乐键」计数。没有增加时检查配套应用的音乐控制，并暂停其他播放器。「仅测试手环按键」可单独检查输入。后台模式默认开启静音音轨，按钮显示「关闭静音音轨」时表示已开启。它可能增加耗电或影响其他音频应用。
- **手机收到了按键，书没翻**。先看最近 24 条记录。「发送完成」仅代表手机蓝牙发送完毕。若长时间等待订阅或仍不翻页，在 Kindle 端断开 Kindle Click 再连接。
- **反馈问题**。请附 App 版本、手环和手机型号、系统版本、Kindle 型号、屏幕状态、按键时机及实际翻页结果。如附日志截图，请先遮住个人信息。

## 验证范围与隐私

小米手环 8 NFC 版、荣耀 400 和 Kindle 原生阅读的组合上，0.3.0 已完成两轮锁屏和解锁翻页，并通过锁屏 5 分钟测试。0.3.1 已观察到熄屏和亮屏回连记录。其他设备、长时间运行和耗电仍待验证。

应用不申请互联网权限。最近 24 条事件、设置和最后一次订阅的蓝牙设备地址保存在手机本地。耳机和锁屏媒体键也可能触发翻页。

## 开源说明

独立社区项目，与小米、亚马逊无隶属关系。采用 [Apache 2.0](LICENSE)。蓝牙部分基于 [Open-Kindle-Click-Android](https://github.com/zuyan9/Open-Kindle-Click-Android) 和 [BLE-HID-Peripheral-for-Android](https://github.com/kshoji/BLE-HID-Peripheral-for-Android)。请保留 [作者及修改说明](NOTICE)。
