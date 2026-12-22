# TB375FC 原装笔双击

完整 ROM 源码构建时，在 frameworks/native 仓库用 git apply --check 检查同目录的补丁，再应用补丁。设备树同时需要 configs/keylayout/Vendor_17ef_Product_617f.kl 安装到 system_ext/usr/keylayout。需确认目标分支有 AKEYCODE_F24，且键码 601 仍为联想双击保留。请检查该版本的键码分配后再移植。

系统按设备 VID/PID 选择布局。布局将 HID Consumer 0x0c0601 标记为 F24，KeyLayoutMap::mapKey 仅在 usage 和标记同时匹配时返回 601。普通键盘 F24 的 HID usage 不匹配。整个流程保留按键设备、按下和抬起时间，由前台应用处理双击。

RC3 仅适配 20261108 原包。Actions 用 tools/kpoc/pen.S 汇编等价的 ARM64 逻辑并由 pen.py 校验原库、目标库和压缩块摘要，更新 EROFS 和 AVB。它不从完整 Android 源码重编译。切勿把偏移量和二进制补丁沿用到其他版本。

tools/kpoc/test-pen.c 用于在原系统上比较两份库。用 Android NDK 的 aarch64-linux-android35-clang 链接 -ldl，候选库放到 /data/local/tmp/tbp-test/libinput-pen.so。测试仅适用于这版 64 位 ABI。刷入后仍须用实体笔检查离屏双击、连续擦除和恢复上一支笔。
