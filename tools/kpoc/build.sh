#!/usr/bin/env bash
set -euo pipefail
curl -fsSL --retry 3 https://codeload.github.com/erofs/erofs-utils/tar.gz/refs/tags/v1.8.10 -o erofs.tar.gz
echo '05eb4edebe11decce6ecb34e98d2f80c8cd283c2f2967d8ba7efd58418570514  erofs.tar.gz' | sha256sum -c -
tar xzf erofs.tar.gz
(cd erofs-utils-1.8.10; ./autogen.sh; ./configure --disable-fuse; make -j4) > erofs-build.log
mkdir -p check images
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
