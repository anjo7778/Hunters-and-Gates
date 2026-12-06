from pathlib import Path
import gzip, hashlib, io, json, struct

ROOT = Path(__file__).resolve().parent
raw = (ROOT / 'formation_arena.nbt').read_bytes()
def identity(b):
    return {'size_bytes': len(b), 'sha256': hashlib.sha256(b).hexdigest(),
            'git_blob': hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}
assert identity(raw)['git_blob'] == '81fb312678bac757e7593419905fa0c4538bb135'
with gzip.GzipFile(fileobj=io.BytesIO(raw)) as stream:
    data = stream.read(20*1024*1024+1)
assert len(data) <= 20*1024*1024
at = 0
nodes = 0
def take(n):
    global at
    assert n >= 0 and at+n <= len(data)
    value = data[at:at+n]
    at += n
    return value
def number(fmt):
    return struct.unpack('>'+fmt, take(struct.calcsize('>'+fmt)))[0]
def string():
    return take(number('H')).decode('utf-8', errors='strict')
def value(kind, depth=0):
    global nodes
    nodes += 1
    assert depth <= 64 and nodes <= 2_000_000
    if kind in (1,2,3,4,5,6): return number({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[kind])
    if kind == 7:
        n=number('i'); assert 0 <= n <= 2_000_000
        return list(take(n))
    if kind == 8: return string()
    if kind == 9:
        inner=number('B'); n=number('i'); assert 0 <= n <= 2_000_000
        return [value(inner,depth+1) for _ in range(n)]
    if kind == 10:
        result={}
        while True:
            inner=number('B')
            if inner == 0: return result
            name=string(); assert name not in result
            result[name]=value(inner,depth+1)
    if kind in (11,12):
        n=number('i'); assert 0 <= n <= 2_000_000
        return [number('i' if kind==11 else 'q') for _ in range(n)]
    raise AssertionError(('unknown tag',kind))
kind=number('B'); name=string(); assert kind==10
root=value(kind)
assert at==len(data)
assert isinstance(root['size'],list) and len(root['size'])==3
palette=root['palette']
cells={}
for row in root['blocks']:
    pos=tuple(row['pos']); state=row['state']
    assert pos not in cells and 0 <= state < len(palette)
    assert all(0 <= p < n for p,n in zip(pos,root['size']))
    cells[pos]=state
counts={}
layers={}
for (x,y,z),state in cells.items():
    key=palette[state]['Name']; counts[key]=counts.get(key,0)+1
    layer=layers.setdefault(str(y),{})
    layer[key]=layer.get(key,0)+1
summary={'schema':1,'kind':'exact_static_formation_arena_template_decode',
    'compressed_identity':identity(raw),'uncompressed_identity':identity(data),
    'root_name':name,'root_keys':list(root),'data_version':root.get('DataVersion'),
    'size':root['size'],'block_count':len(cells),'entity_count':len(root.get('entities',[])),
    'palette':palette,'counts':counts,'layers':layers,'full_nbt_consumed':True}
(ROOT/'template-decoded.json').write_text(json.dumps(root,separators=(',',':'))+'\n',encoding='utf-8')
(ROOT/'template-summary.json').write_text(json.dumps(summary,indent=2)+'\n',encoding='utf-8')
print(json.dumps(summary,indent=2))
