"""Read-only diagnostic of the preserved failed native acceptance world."""
from pathlib import Path
import gzip
import zlib
import sys
sys.path.insert(0, '/workspace/scratch/9d34ff152c3f/regional-native-acceptance/tools')
from verify_native_parking_commission import read_nbt, tag

WORLD = Path('/workspace/scratch/9d34ff152c3f/regional-native-acceptance/addon/build/city-regional-food-native-regional-02/world')
CACHE = {}

def chunk(cx, cz):
    key = (cx, cz)
    if key in CACHE:
        return CACHE[key]
    path = WORLD/'region'/f'r.{cx//32}.{cz//32}.mca'
    if not path.is_file():
        return None
    with path.open('rb') as stream:
        stream.seek(((cx & 31)+(cz & 31)*32)*4)
        offset = int.from_bytes(stream.read(4)[:3], 'big')
        if not offset:
            return None
        stream.seek(offset*4096)
        size = int.from_bytes(stream.read(4), 'big')
        kind = stream.read(1)[0]
        payload = stream.read(size-1)
    if kind == 2:
        raw = zlib.decompress(payload)
    elif kind == 1:
        raw = gzip.decompress(payload)
    elif kind == 3:
        raw = payload
    else:
        raise ValueError(f'Unknown original compression: {kind}')
    # The original bounded owner parser accepts compressed NBT; only this
    # disposable diagnostic copy is written. The original world stays closed.
    temporary = Path(__file__).with_name('diagnostic-chunk.nbt')
    temporary.write_bytes(gzip.compress(raw))
    root = read_nbt(temporary)
    sections = {section.value['Y'].value: tag(section.value, 'block_states', 10)
                for section in tag(root, 'sections', 9) if 'block_states' in section.value}
    CACHE[key] = sections
    return sections

def block(x, y, z):
    sections = chunk(x//16, z//16)
    if sections is None:
        return '<unsaved>'
    section = sections.get(y//16)
    if section is None:
        return 'minecraft:air'
    palette = tag(section, 'palette', 9)
    if len(palette) == 1:
        return tag(palette[0].value, 'Name', 8)
    bits = max(4, (len(palette)-1).bit_length())
    per = 64//bits
    index = ((y & 15) << 8)|((z & 15) << 4)|(x & 15)
    data = tag(section, 'data', 12)
    slot = ((data[index//per] & ((1 << 64)-1)) >> ((index % per)*bits)) & ((1 << bits)-1)
    return tag(palette[slot].value, 'Name', 8)

def top(x, z, maximum=180, minimum=59):
    if block(x, 70, z) == '<unsaved>':
        return None
    return next(((y, block(x, y, z)) for y in range(maximum, minimum, -1)
                 if block(x, y, z) not in {'minecraft:air', 'minecraft:cave_air', 'minecraft:void_air'}), None)

if __name__ == '__main__':
    for pos in [(-561,71,750),(-558,72,754),(-558,71,754),(-585,70,769),(-563,71,748)]:
        x,y,z = pos
        print({'at': pos, 'blocks': [(yy,block(x,yy,z)) for yy in range(y-3,y+8)]})
    xs = list(range(-640,-475,16))
    print({'xs': xs})
    for z in range(720,897,16):
        print(z, [top(x,z) for x in xs])
