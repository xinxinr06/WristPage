# 腕上翻页 1.0.0
独立 Android 应用。蓝牙模块来自 zuyan9/Open-Kindle-Click-Android v0.1.1，见 app/assets 中的许可文件。安卓 9 或更新版本。应用不请求互联网、通知读取或无障碍服务权限。

默认开启中间播放键翻下一页。它对所有来源的媒体播放和暂停请求生效，耳机等设备也可能触发。两次中键请求间隔不到 280 毫秒时只处理第一次。取消勾选可恢复原功能。

先暂停其他播放器，开启手环控制。用手环音乐页切歌，检查两项计数。若未显示本应用，可点静音音轨，再返回手环音乐页。关闭其他蓝牙遥控器后再连接 Kindle。手机需要处于解锁状态。黑屏阅读保持屏幕点亮，双击返回，正常锁屏或离开应用会停止控制。按钮计数反映手机收到的指令，不能证明 Kindle 已经翻页。

## 从源码构建
Linux，Java 21，Python 3，zip。把 Android SDK Build Tools 35.0.0 目录放在构建目录下命名为 android-15，把 Android SDK Platform 35 放在 android-35，把 Eclipse ECJ 3.39.0 编译器放在 ecj.jar。构建脚本使用独立本地测试签名，原签名私钥不在压缩包中。新建空目录解压后执行以下命令，新签名构建不能覆盖不同签名的安装包。

```sh
umask 077
openssl rand -hex 24 > pass.txt
keytool -genkeypair -alias wristpage -keystore key.p12 -keyalg RSA -keysize 3072 -validity 8600 -dname 'CN=Wrist Page Test Build' -storepass:file pass.txt
bash build.sh
python3 check.py && java -jar ecj.jar -proc:none -nowarn -1.8 Test.java && java -ea Test
```

生成 out/WristPage-1.0.0.apk。逻辑测试使用模拟接收端，无法验证手环、手机系统及 Kindle 的实际兼容性。
