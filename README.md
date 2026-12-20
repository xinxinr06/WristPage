# 腕上翻页 · WristPage

用手环音乐键控制 Kindle 翻页。安卓手机负责中转，阅读时手机需要保持解锁。独立社区项目，与小米、亚马逊无隶属关系。

| 手环音乐键 | 默认动作 |
| --- | --- |
| 上一曲 | 上一页 |
| 播放或暂停 | 下一页，可在手机关闭此映射 |
| 下一曲 | 下一页 |

## 用 AI 生成自己的 APK

下载本仓库的 ZIP，把整个 ZIP 交给支持文件和 Linux 终端的 AI，复制 [中文提示词](PROMPT.md) 发给它。只复制提示词会缺少源码。支持 Agent Skills 的工具也可以直接加载完整的 [wristpage](wristpage/SKILL.md) 文件夹，保留其 assets 子目录。

## 本地构建

在全新目录解压。使用 Linux x86_64 或相应的 WSL，准备 Java 21（含 keytool）、Python 3、Bash、curl、zip、unzip、sha256sum 和 openssl。阅读并接受适用的 [Android SDK 条款](https://developer.android.com/studio/terms) 后运行以下命令。

```bash
cd wristpage/assets/WristPage
bash self-build.sh
```

首次下载 Android SDK 35 工具、平台和 ECJ，校验 SHA-256，依赖缓存在 ~/.cache/wristpage。成功后在当前目录的 out 中取 APK。默认每次生成临时签名并清除临时密钥。不同签名无法直接覆盖旧版，卸载可能丢失设置。需要持续更新时请在本地保管同一把私钥，参考 [手动构建](wristpage/assets/WristPage/BUILD.md)。切勿上传密钥。

## 使用范围

- 旧版 0.1.1 已在小米手环 8 标准版、安卓手机和 Kindle Paperwhite 第 12 代组合上实测。1.0.0 保留相同按键逻辑，改了图标和版本标识，尚未实机复测。
- 安卓 9 起，需要蓝牙外设广播能力及支持 Kindle Click 的 Kindle。其他手环、手机和阅读软件兼容性待测。APK 不申请互联网权限。
- 开启手环控制后先看手机按键计数，再点连接 Kindle，在 Kindle 蓝牙设置中配对 Kindle Click。打开书测试。无需电脑常驻。
- 黑屏阅读会保持手机解锁，双击返回。请勿无人看管。锁屏或离开应用会中断控制。结束时点停止并退出。

## 开源说明

项目采用 [Apache 2.0](LICENSE)。蓝牙部分基于 [Open-Kindle-Click-Android](https://github.com/zuyan9/Open-Kindle-Click-Android) 与 [BLE-HID-Peripheral-for-Android](https://github.com/kshoji/BLE-HID-Peripheral-for-Android)。请保留 [作者及修改说明](NOTICE)。
