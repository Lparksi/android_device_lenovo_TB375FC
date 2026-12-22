"""Sign the two chained images and prove descriptor and key continuity."""
import hashlib
from pathlib import Path
import subprocess
import sys
import avb14 as avb

stock, images = Path('stock'), Path('images')
def parse(path):
    image=avb.ImageHandler(str(path),read_only=True)
    _,header,desc,_=avb.Avb()._parse_image(image)
    blob=avb.Avb()._load_vbmeta_blob(image)
    assert header.flags==0 and header.rollback_index==0
    if path.name.startswith('vbmeta'):
        assert header.algorithm_type==1 and avb.verify_vbmeta_signature(header,blob)
        pos=256+header.authentication_data_block_size+header.public_key_offset
        pub=blob[pos:pos+header.public_key_size]
        assert hashlib.sha256(pub).hexdigest()=='22de3994532196f61c039e90260d78a93a4c57362c7e789be928036e80b77c8c'
    return desc

def update(parent,part,out):
    subprocess.run([sys.executable,avb.__file__,'update_partition_descriptor',
        '--image',str(parent),'--partition_image',str(part),'--algorithm','SHA256_RSA2048',
        '--key','avb-test.pem','--output',str(out)],check=True)
    assert out.stat().st_size<=4096
    with out.open('ab') as f:
        f.truncate(4096)

def tree(desc,name):
    d,=[x for x in desc if isinstance(x,avb.AvbHashtreeDescriptor) and x.partition_name==name]
    assert d.flags==0 and d.fec_num_roots==2 and d.fec_size>0
    return d

chains={x.partition_name:x for x in parse(stock/'vbmeta.img') if isinstance(x,avb.AvbChainPartitionDescriptor)}
verify_only='--verify-only' in sys.argv
for idx,p in [(1,'system_ext'),(1,'system'),(2,'vendor')]:
    v='vbmeta_'+p.removesuffix('_ext')
    assert chains[v].rollback_index_location==idx
    assert hashlib.sha256(chains[v].public_key).hexdigest()=='22de3994532196f61c039e90260d78a93a4c57362c7e789be928036e80b77c8c'
    parent=stock/(v+'.img')
    orig=stock/(p+'.img')
    child=images/orig.name
    result=images/parent.name
    if p=='system' and not verify_only:
        parent=images/'intermediate.img'
        result.rename(parent)
        parent.write_bytes(parent.read_bytes()[:4096])
    before=parse(parent)
    if not verify_only:
        update(parent,orig,result)
        assert parent.read_bytes()==result.read_bytes()
        update(parent,child,result)
        with result.open('ab') as f:
            f.truncate(8388608)
    assert result.stat().st_size==8388608 and child.stat().st_size==orig.stat().st_size
    if p=='system' and not verify_only:
        parent.unlink()
    old,new=tree(before,p),tree(parse(child),p)
    assert new.root_digest!=old.root_digest
    for k in ['salt','hash_algorithm','data_block_size','hash_block_size','dm_verity_version']:
        assert getattr(new,k)==getattr(old,k)
    if verify_only and p=='system_ext':
        continue
    if verify_only and p=='system':
        before[before.index(tree(before,'system_ext'))]=tree(parse(images/'system_ext.img'),'system_ext')
    after=parse(result)
    assert [x.encode() for x in after]==[new.encode() if x is old else x.encode() for x in before]
    print(v,'verified signature, original key and sibling descriptors;',p,'FEC roots:',new.fec_num_roots)
