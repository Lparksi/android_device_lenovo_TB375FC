"""Stream the original mounted tree into mkfs.erofs and check the resulting tree."""
import hashlib
import io
import os
from pathlib import Path
import stat
import sys
import tarfile

part, mode = sys.argv[1:]
root = Path(part)
cil = 'etc/selinux/vendor_sepolicy.cil'
fc = 'etc/selinux/system_ext_file_contexts'
exe = 'bin/kpoc_charger'

kl='usr/keylayout/Vendor_17ef_Product_617f.kl'
def patched(name, data):
    if (part,name)==('system_ext',kl):
        assert data==b'\n'
        return Path('configs/keylayout/Vendor_17ef_Product_617f.kl').read_bytes()
    if (part, name) == ('system_ext', exe):
        # Input event devices are polled and read. The charger domain has no
        # write permission, so the vendor's O_RDWR open fails before polling.
        # AArch64 mov w1,#2 -> mov w1,#0 (O_RDONLY) at the input-only open site.
        assert data[0xa380:0xa38c].hex() == '41008052c81640f9f30300aa'
        result = data[:0xa380] + bytes.fromhex('01008052') + data[0xa384:]
        assert hashlib.sha256(result).hexdigest() == '1af12085f8f65ac94a418ff49cf3fabfeedf80715c0c1df9728f819678bb6e7c'
        return result
    if (part, name) == ('system_ext', fc):
        assert b'kpoc_charger' not in data
        line = next(x for x in Path('sepolicy/private/file_contexts').read_bytes().splitlines()
                    if b'/bin/kpoc_charger ' in x)
        return data + b'\n' + line + b'\n'
    if (part, name) == ('vendor', cil):
        assert b'charger_202604' in data
        rules = Path('sepolicy/vendor/tb375fc_kpoc.te').read_text()
        assert 'allow charger { sysfs_boot_info sysfs_pump_express }:file { getattr open read };' in rules
        return data + b'\n' + b''.join(
            f'(allow charger_202604 {t} (file (getattr open read)))\n'.encode()
            for t in ('sysfs_boot_info', 'sysfs_pump_express'))
    return data

def attrs(path):
    return {k: os.getxattr(path,k,follow_symlinks=False)
            for k in os.listxattr(path,follow_symlinks=False)}

def entries(base):
    return ['.'] + sorted(str(p.relative_to(base)) for p in base.rglob('*'))

def digest(path):
    with path.open('rb') as src:
        return hashlib.file_digest(src,'sha256').digest()

names = entries(root)
if part == 'system_ext':
    assert {fc,exe,kl} <= set(names)
    assert digest(root/exe).hex() == '9d93abfd0f5efa756678a280fc4e88e686fa58b35042f09f1167c9ca17cec25c'
else:
    assert part == 'vendor' and cil in names

def expected(name):
    x = attrs(root/name)
    if part == 'system_ext' and name == exe:
        label = x['security.selinux']
        assert label.rstrip(b'\0') == b'u:object_r:system_file:s0'
        x['security.selinux'] = label.replace(b'system_file',b'charger_exec')
    return x

if mode == 'pack':
    with tarfile.open(fileobj=sys.stdout.buffer,mode='w|',format=tarfile.PAX_FORMAT) as tar:
        for name in names:
            p = root/name
            info = tar.gettarinfo(str(p), arcname=name)
            info.uname = info.gname = ''
            info.mtime = int(info.mtime)
            info.pax_headers = {'SCHILY.xattr.'+k:v.decode('utf-8','surrogateescape')
                                for k,v in expected(name).items()}
            if not info.isfile():
                tar.addfile(info)
            elif name in (cil,fc,exe,kl):
                content = patched(name,p.read_bytes())
                info.size = len(content)
                tar.addfile(info,io.BytesIO(content))
            else:
                with p.open('rb') as src:
                    tar.addfile(info,src)
else:
    assert mode == 'verify'
    other = Path('check')
    assert entries(other) == names, set(names)^set(entries(other))
    for name in names:
        a,b = root/name, other/name
        s,t = a.lstat(), b.lstat()
        for field in ('st_mode','st_uid','st_gid','st_mtime','st_rdev'):
            assert getattr(s,field)==getattr(t,field),(name,field,s,t)
        if not a.is_dir() or a.is_symlink():
            assert s.st_nlink==t.st_nlink,(name,s.st_nlink,t.st_nlink)
        assert expected(name)==attrs(b),(name,expected(name),attrs(b))
        if stat.S_ISLNK(s.st_mode):
            assert os.readlink(a)==os.readlink(b),name
        elif stat.S_ISREG(s.st_mode):
            if name in (cil,fc,exe,kl):
                assert patched(name,a.read_bytes())==b.read_bytes(),name
            else:
                assert digest(a)==digest(b),name
    print(part,len(names),'entries verified')
