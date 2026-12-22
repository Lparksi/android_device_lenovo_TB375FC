"""Change one LZ4 cluster of the pinned 20261108 EROFS system, before AVB packing."""
import hashlib
from pathlib import Path
import lz4.block

def sha(data):
    return hashlib.sha256(data).hexdigest()

def patched(original, code):
    assert sha(original) == '70779a512045acffaf06335ca31210a638cf094140e0461727daa4df2b1b8142'
    assert len(code) == 76
    result = original[:0x231dbc] + code + original[0x231e08:]
    assert sha(result) == 'cd800abe53e5adbc284249f34550a17f8fd0e3d5b7633e363dc001bf0062f08f'
    return result

def patch_image(image, original, code):
    offset = 663113728
    before = image[offset:offset+4096]
    assert lz4.block.decompress(before, uncompressed_size=5270) == original[2300289:2305559]
    after = patched(original,code)[2300289:2305559]
    block = lz4.block.compress(after,mode='high_compression',compression=12,store_size=False)
    assert len(block) == 4094 and sha(block) == 'b6d45da065535b580008424f826d14c3148a468a0520aeedc49c508f92cd567d'
    image[offset:offset+4096] = block.rjust(4096,b'\0')

if __name__ == '__main__':
    import mmap
    with open('system.raw','r+b') as f, mmap.mmap(f.fileno(),0) as img:
        assert len(img) == 750776320
        patch_image(img,Path('system/system/lib64/libinput.so').read_bytes(),Path('pen.bin').read_bytes()[:76])
