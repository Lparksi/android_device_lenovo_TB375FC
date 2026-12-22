# TB375FC 关机充电候选补丁

[20261108 发布记录](https://github.com/etnperlong/DerpFest-Community-OTA/commit/779cef7191dbe0e285c37e0e40994b377fa98053) 指定设备树 cc58c17 和厂商树 38be051。两个 fork 的 base/derpfest-20261108 分支保留这次发布基线。设备树 5481916 只修改文件标签和两项只读访问规则。

关机充电时 init 从 system_ext 启动 kpoc_charger。通用 system_file 标签无法让该服务离开 init 域。复用平台 charger_exec 标签可切换到已有 charger 域，使用其电源键、Health HAL 和重启权限。联发科启动信息和充电状态额外需要只读访问。保留原来的低压检查和 SELinux Enforcing。

## 构建与验证

GitHub Actions 在 fix/kpoc-20261108 分支推送时检查厂商程序、编译文件标签、验证补丁应用并上传源码差异。产物不能直接刷入。若移植到新版本，请同时更新工作流的基线和厂商文件校验值。

在完整 DerpFest 17 编译环境中，按仓库 README 初始化，将同目录 TB375FC-kpoc.xml 作为 .repo/local_manifests/TB375FC.xml 使用。该清单固定修复后的设备树和发布版厂商树。平台和共享硬件库仍是移动分支，未锁定发布者的 Launcher3 9aec1f9 及全部平台仓库，无法保证整包逐字节复现。

    repo sync
    source build/envsetup.sh
    lunch lineage_TB375FC-cp2a-user
    m selinux_policy systemextimage vendorimage

完整构建仍需验证 neverallow、Treble 兼容性、文件标签及 AVB 签名链。发布版 system_ext、vendor 属于不同的 vbmeta 链。禁止将未验证镜像直接用于日用设备。完整 OTA 可能覆盖 Magisk 修改的 init_boot。源码差异不包含安装器、分区镜像、用户数据或密钥。

先用测试机验证电量充足时关机接入充电器，确认进程进入 u:r:charger:s0，检查 AVC、输入事件及电压读取，验证单按电源键可启动。再验证低压保护、充电恢复和拔线行为。保留原版回退镜像并在恢复后核验数据和 Root。
