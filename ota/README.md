# TB375FC 系统更新通道

此分支面向后续整机编译。UpdaterDeviceOverlay 随 vendor 安装。设备树选择 ota-tb375fc 分支，配套厂商树基线为 38be051。编译可用 m UpdaterDeviceOverlay 检查，正式集成还需要重新构建并验证签名分区。已安装的 20261108 和 KPOC RC1 均保留原更新源。

更新器用设备代号替换 {device}，通过 HTTPS 直接读取 [GitHub Pages 更新列表](https://lparksi.github.io/android_device_lenovo_TB375FC/TB375FC.json)。实际发布文件在本仓库 [gh-pages 分支](https://github.com/Lparksi/android_device_lenovo_TB375FC/tree/gh-pages)，这里的 JSON 和日志只作初始模板。更新列表初始为空。新版本应先验证完整签名 A/B OTA、设备端信任的 OTA 证书和 payload 签名、公钥兼容性、直链下载及保留数据升级，再更新 JSON。AVB 测试密钥和 OTA 签名密钥用途不同。不要将分区包、回退包或源码归档填入更新列表。完整 OTA 可能替换 init_boot，需单独验证 Magisk 保留流程。

在系统中可用 adb shell cmd overlay lookup org.lineageos.updater org.lineageos.updater:string/updater_server_url 读取当前实际地址。
