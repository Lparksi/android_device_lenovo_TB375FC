# TB375FC · DerpFest 17 · 原装笔双击 RC3

仅供已安装 [关机充电 RC2](https://github.com/Lparksi/android_device_lenovo_TB375FC/releases/tag/tb375fc-20261108-kpoc-rc2) 的 20261108 Community Stable 使用。保留 RC2 充电修复，未修改 OTA 更新源。

Lenovo Tab Pen Plus（17ef:617f）双击键向当前应用报告联想键码 601，保留实体笔身份。应用负责选择工具。系统没有模拟点击、提示层、后台转发服务或全局 F24 重映射。其他应用和单击、长按功能未验证。

## 使用和回退

- PEN-rc3.zip 包含 system、system_ext 和 vbmeta_system 三个分区镜像。rollback-rc2.zip 将这三个分区恢复至 RC2。两包需分别解压，不能直接作为 OTA、Recovery 或 fastboot update 包安装。
- 操作前备份数据并准备好回退包。核对两个 ZIP 的 SHA256SUMS 及包内每个镜像。确认型号、当前槽、解锁状态、分区大小、无待合并快照。当前三个分区必须匹配回退包，vendor 和 vbmeta_vendor 必须匹配 RC2。
- 在支持动态分区的恢复环境卸载目标分区，向同一活动槽成套写入 system、system_ext、vbmeta_system，逐个回读比对 SHA-256。中断、校验失败或启动异常时，回到恢复环境成套恢复同槽 RC2 三个分区并回读。不要切槽、清数据或关闭启动校验。
- 不含 boot、init_boot、userdata、顶层 vbmeta 或个人 Root 镜像。沿用原版公开 AOSP 测试密钥，保留 AVB 校验和 FEC。测试密钥本身无法证明发布来源。此包不可跨版本使用。

[构建记录](https://github.com/Lparksi/android_device_lenovo_TB375FC/actions/runs/51021256413) · [源码移植补丁](https://github.com/Lparksi/android_device_lenovo_TB375FC/tree/images/pen-rc3/patches/frameworks_native)

## 单台实机验证

在一笔记 v1.3.166.0 中将联想二代双击设为切换橡皮。重启后实体笔加载专用布局，用户确认离屏双击立即选中橡皮，可连续擦除，再双击立即切回原笔。三个分区回读一致，用户数据已解锁，Magisk 31.1 和 su 正常，init_boot 哈希未变。回退镜像与刷入前分区逐一比对通过，未执行回刷。RC2 在 78% 电量时通过关机充电单键开机测试。RC3 保留同一充电程序，未复测关机充电。两版均未测试彻底耗尽电量后的首次充电。
