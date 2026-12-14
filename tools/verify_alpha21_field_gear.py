"""Recheck the isolated preparation GameTests against a pinned original Actions archive."""
import gzip
import hashlib
import io
from pathlib import Path
import struct
import sys
import uuid
import xml.etree.ElementTree as et
import zipfile

from verify_native_parking_commission import decode_nbt, tag

WORLD = 'build/alpha2-monarch-admission-world/'


def verify(archive, digest):
    if not __debug__:
        raise RuntimeError("Evidence verification requires Python assertions")
    with Path(archive).open('rb') as stream:
        assert hashlib.file_digest(stream, 'sha256').hexdigest() == digest
        with zipfile.ZipFile(stream) as z:
            return verify_results(z)


def verify_results(z):
    def read(path):
        assert z.namelist().count(path) == 1
        assert z.getinfo(path).file_size <= 64 * 1024 * 1024
        return z.read(path)

    def player_data(owner):
        assert str(uuid.UUID(owner)) == owner
        with gzip.GzipFile(fileobj=io.BytesIO(read(WORLD + 'world/playerdata/' + owner + '.dat'))) as f:
            return decode_nbt(f.read(4194305), 4194304, False)

    lines = read('field-food.log').decode('utf-8', 'replace').splitlines()
    cases = list(et.fromstring(read('build/alpha2-monarch-admission-world/gametest-results.xml')).iter('testcase'))
    required = ['alpha21_field_provisions_17','alpha21_field_provisions_18','alpha21_field_restock','alpha21_field_repair','allNativeWeaponsAndArmorRepairWithTheirOwnIngot']
    assert len(cases)==5 and all(sum(c.get('name','').lower().endswith(k.lower()) for c in cases)==1 for k in required)
    assert all(not any(c.find(t) is not None for t in ('failure','error','skipped')) for c in cases)
    rows=[dict(x.split('=',1) for x in r.split('HG_FIELD_FOOD ')[1].split()) for r in lines if 'HG_FIELD_FOOD ' in r]
    assert len(rows)==2 and {r['initial'] for r in rows}=={'17','18'} and len({uuid.UUID(r['owner']) for r in rows})==2
    for r in rows:
        hungry=r['initial']=='17'
        assert r['medicine']=='1' and r['restored']=='true' and (30<=int(r['ticks'])<=40 if hungry else r['ticks']=='0')
        assert r['final']==('20' if hungry else '18') and r['bread']==('1' if hungry else '2')
        player=player_data(r['owner'])
        assert str(uuid.UUID(bytes=struct.pack('>4i',*tag(player,'UUID',11))))==r['owner']
        assert tag(player,'playerGameType',3)==0 and tag(player,'Health',5)>0 and tag(player,'foodLevel',3)==int(r['final'])
        bag=tag(player,'Inventory',9)
        for item,qty in [('minecraft:bread',int(r['bread'])),('minecraft:potion',1)]:
            assert sum(tag(i.value,'count',3) for i in bag if tag(i.value,'id',8)==item)==qty
    restock=[r.split("HG_RESTOCK ")[-1] for r in lines if 'HG_RESTOCK ' in r]
    assert len(restock)==1
    uid,sales,earned,payment,wallet,ticks,food,restored,credits,gold=restock[0].split()
    assert uid.startswith('owner=') and str(uuid.UUID(uid[6:]))==uid[6:] and uid[6:] not in {r['owner'] for r in rows}
    assert sales=='sales=4' and earned=='earned=20' and payment.startswith('paid:minecraft:bread:')
    cost=int(payment.split(':')[-1])
    assert 0<cost<=16 and wallet=='wallet='+str(20-cost) and 30<=int(ticks.removeprefix('ticks='))<=40
    assert food=='food=20' and restored=='restored=true'
    assert credits=='credits=false' and gold.startswith('gold=')
    assert float(gold[5:])==20-cost
    buyer=player_data(uid[6:])
    assert str(uuid.UUID(bytes=struct.pack('>4i',*tag(buyer,'UUID',11))))==uid[6:]
    native = tag(tag(buyer,'neoforge:attachments',10),'sololeveling:player_variables',10)
    assert tag(native,'golds',6)==float(gold[5:])
    assert tag(buyer,'foodLevel',3)==20 and tag(buyer,'playerGameType',3)==0 and tag(buyer,'Health',5)>0
    bag=tag(buyer,'Inventory',9)
    assert all(tag(i.value,'id',8)!='minecraft:bread' for i in bag)
    assert [(tag(i.value,'Slot',1),tag(i.value,'count',3)) for i in bag if tag(i.value,'id',8)=='minecraft:beef']==[(tag(buyer,'SelectedItemSlot',3),1)]
    gear,=[dict(t.split('=',1) for t in line.split("HG_FIELD_REPAIR ")[1].split()) for line in lines if "HG_FIELD_REPAIR " in line]
    assert gear['owner'] not in {uid[6:]}|{r['owner'] for r in rows}
    assert gear['max']=='240' and gear['cost']=='1'
    assert gear['before']=='1' and int(gear['after'])==1+int(gear['max'])//4 and int(gear['cost'])>0
    assert gear['denied']=='true' and gear['reequipped']=='true'
    saved=player_data(gear['owner'])
    assert str(uuid.UUID(bytes=struct.pack('>4i',*tag(saved,'UUID',11))))==gear['owner']
    assert tag(saved,'XpLevel',3)==0 and tag(saved,'playerGameType',3)==0 and tag(saved,'Health',5)>0
    bag=tag(saved,'Inventory',9)
    assert not any(tag(i.value,'id',8)=='minecraft:iron_ingot' for i in bag)
    coat,=[i.value for i in bag if tag(i.value,'id',8)=='minecraft:iron_chestplate']
    assert tag(coat,'Slot',1)==102 and tag(coat,'count',3)==1
    parts=tag(coat,'components',10)
    assert tag(parts,'minecraft:damage',3)==int(gear['max'])-int(gear['after']) and 'Field coat' in tag(parts,'minecraft:custom_name',8)
    return gear, restock[0]


if __name__ == '__main__':
    print(verify(*sys.argv[1:]))
