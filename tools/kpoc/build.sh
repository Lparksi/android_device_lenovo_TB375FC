#!/usr/bin/env bash
set -euo pipefail
curl -fsSL --retry 3 https://codeload.github.com/erofs/erofs-utils/tar.gz/refs/tags/v1.8.10 -o erofs.tar.gz
echo '05eb4edebe11decce6ecb34e98d2f80c8cd283c2f2967d8ba7efd58418570514  erofs.tar.gz' | sha256sum -c -
tar xzf erofs.tar.gz
(cd erofs-utils-1.8.10; ./autogen.sh; ./configure --disable-fuse; make -j4) > erofs-build.log
mkdir -p check images
clang --target=aarch64-linux-android35 -c tools/kpoc/pen.S -o pen.o
llvm-objcopy -O binary --only-section=.text pen.o pen.bin
head -c 750776320 stock/system.img > system.raw
python3 tools/kpoc/pen.py
sudo mount -t erofs -o loop,ro,nosuid,nodev,noexec system.raw check
echo 'cd800abe53e5adbc284249f34550a17f8fd0e3d5b7633e363dc001bf0062f08f  check/system/lib64/libinput.so' | sha256sum -c -
sudo umount check
avbroot avb pack --input-info system.toml --input-raw system.raw -o images/system.img --output-info system.new.toml
for p in system_ext vendor; do
  uuid=$(dump.erofs -s stock/$p.img | awk '/Filesystem UUID/ {print $NF}')
  sudo python3 tools/kpoc/filesystem.py "$p" pack |
    erofs-utils-1.8.10/mkfs/mkfs.erofs --quiet --tar -U "$uuid" -T 1230768000 -zlz4hc,12 "$p.raw"
  ls -l "$p.raw"
  sudo mount -t erofs -o loop,ro,nosuid,nodev,noexec "$p.raw" check
  sudo python3 tools/kpoc/filesystem.py "$p" verify
  sudo umount check
  avbroot avb pack --input-info "$p.toml" --input-raw "$p.raw" -o "images/$p.img" --output-info "$p.new.toml"
  avbroot avb unpack -i "images/$p.img" --no-output-raw --output-info "$p.check.toml"
  head -40 "$p.new.toml" | cut -c1-120
done
src=https://raw.githubusercontent.com/LineageOS/android_external_avb/01ecfc9c3df4fbe3e785185742f3313252e70a18
curl -fsSL --retry 3 "$src/avbtool.py" -o avb14.py
curl -fsSL --retry 3 "$src/test/data/testkey_rsa2048.pem" -o avb-test.pem
echo 'aa080bb3dd613cbbcaea410a8cff62225811fc79a4af05613a63ec3acec7ab92  avb14.py' | sha256sum -c -
echo 'f1d5765a2bdfb92fb08aee021107c7ac1a7a3f590dafd853771c85375ef0fbd7  avb-test.pem' | sha256sum -c -
PYTHONPATH=. python3 tools/kpoc/sign.py
PYTHONPATH=. python3 tools/kpoc/sign.py --verify-only
(cd images; sha256sum *.img | tee SHA256SUMS)
