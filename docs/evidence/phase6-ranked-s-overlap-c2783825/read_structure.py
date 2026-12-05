"""Bounded pure-Python NBT inspection of the pinned shrine resource."""
from pathlib import Path
import gzip, hashlib, json, struct
p=Path(__file__).resolve().parent
raw=(p/'demon_kingdom_shrine.original.nbt').read_bytes()
data=gzip.decompress(raw) if raw[:2]==b'\x1f\x8b' else raw
assert len(data)<=4*1024*1024
at=0
def take(n):
 global at
 assert n>=0 and at+n<=len(data)
 out=data[at:at+n];at+=n;return out
def num(fmt):return struct.unpack('>'+fmt,take(struct.calcsize('>'+fmt)))[0]
def string():return take(num('H')).decode('utf8')
def value(kind,depth=0):
 assert depth<32
 if kind in (1,2,3,4,5,6):return num({1:'b',2:'h',3:'i',4:'q',5:'f',6:'d'}[kind])
 if kind==7:
  n=num('i');assert 0<=n<=len(data);return list(take(n))
 if kind==8:return string()
 if kind==9:
  subtype=num('B');n=num('i');assert 0<=n<=1000000
  return [value(subtype,depth+1) for _ in range(n)]
 if kind==10:
  out={}
  while True:
   subtype=num('B')
   if subtype==0:return out
   name=string();assert name not in out;out[name]=value(subtype,depth+1)
 if kind in (11,12):
  n=num('i');assert 0<=n<=1000000
  return [num('i' if kind==11 else 'q') for _ in range(n)]
 raise ValueError(kind)
kind=num('B');name=string();root=value(kind);assert at==len(data)
palette=root['palette'];rows=[]
for block in root['blocks']:
 state=palette[block['state']]
 if state.get('Name')=='minecraft:chest':
  rows.append({'position':block['pos'],'state':state,'nbt':block.get('nbt')})
report={'member':'data/slrdungeons/structure/demon_kingdom_shrine.nbt','original_bytes':len(raw),
 'original_sha256':hashlib.sha256(raw).hexdigest(),'decoded_bytes':len(data),'decoded_sha256':hashlib.sha256(data).hexdigest(),
 'size':root['size'],'chests':rows,'observed_room_min':[6145,96,4114],'observed_refusal_position':[6153,97,4122],
 'relative_refusal_position':[8,1,8],
 'limitation':'The exact template resource and recorded placed room match the chest center, type, single and non-waterlogged properties. The source facing is south and observed facing is east, compatible with native rotation but the actual room rotation was not recorded. No individual block-placement callback or current allocator SavedData dump was recorded.'}
(p/'shrine-resource-review.json').write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps(report,indent=2))
