# TB375FC · DerpFest 17 · 关机充电候选修复 RC2

仅适用于 20261108 Community Stable 的 TB375FC（DERPFEST_V17_261108_PRC）。**单台实机验证通过，电量 78%**。目标是恢复关机充电时长按电源键进入系统，仍保留电压检查。不会增加接电自动启动。

RC1 单键测试失败。RC2 继续修正充电程序打开输入设备时的访问方式，改为只读。测试机在 USB 连接下关机，出现电池图标后，用户确认只按电源键即可启动，ADB 确认进入 Android。未实测耗尽电量后首次充电，不保证低于安全电压时可开机。未包含手写笔和 OTA 源变更。

- KPOC-rc2.zip 含候选分区。rollback.zip 含原版回退分区。两份包都需要独立解压，均不可用作 OTA、Recovery ZIP 或 fastboot update 包。
- 本次只重建 system_ext 和 vendor，并同步两份链式 vbmeta。使用原版匹配的公开 AOSP 测试密钥，保持 AVB flags=0、原回滚索引及 FEC。测试密钥不证明来源，请核对仓库、提交和资产校验值。
- 不包含 boot、init_boot、vendor_boot、顶层 vbmeta、super、userdata 或自动写入脚本。不会主动改写 Magisk 所在的 init_boot。测试机已正常解锁用户数据，Magisk 31.1 和 su 可用，init_boot 哈希未变。
- 检查基线分区、槽位、备份、恢复环境和 Virtual A/B 快照状态。仅在同一个已确认的槽位成套处理 system_ext、vendor、vbmeta_system、vbmeta_vendor。逻辑分区需要支持动态分区的恢复环境。禁止混用两个包或只替换某个镜像。
- 若写入中断或未能正常启动，先在恢复环境恢复同槽的原版四个镜像，回读并核对全部哈希后再启动。不要清数据、切槽或关闭启动校验。已升级其他 ROM 或版本后不适用。
- 构建校验覆盖原始 OTA、文件属性与内容、AVB 链和纠错数据。基于原版 OTA 的完整链验证使用原版 init_boot，未涵盖个人 Root 修改。回退包已校验，本次未执行回刷。

[原始发布记录](https://github.com/etnperlong/DerpFest-Community-OTA/commit/779cef7191dbe0e285c37e0e40994b377fa98053) · [候选镜像构建](https://github.com/Lparksi/android_device_lenovo_TB375FC/actions/runs/51005229791)
