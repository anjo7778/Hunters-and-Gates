from pathlib import Path
import hashlib,json,sys
r=Path(__file__).resolve().parent.parent
folder=r/'work'/sys.argv[1]
launch=json.loads((folder/'launch.json').read_text(encoding='utf-8'))
out=folder/'actual-native-save';out.mkdir(exist_ok=True)
records=[]
for name in ('huntersgates_world_powers.dat','huntersgates_monarch_solo_trials.dat','sololeveling_dungeon_instances.dat'):
    source=r/'addon/build/gametest-world/world/data'/name
    data=source.read_bytes();(out/name).write_bytes(data)
    records.append(dict(name=name,bytes=len(data),sha256=hashlib.sha256(data).hexdigest(),mtime_ns=source.stat().st_mtime_ns))
(out/'capture.json').write_text(json.dumps(dict(source=launch['source'],completed_native_exit=launch.get('exit_code'),
    fresh_xml=launch.get('fresh_native_outputs'),scope='actual disposable native save after this completed run; no restart claim',files=records),indent=2)+'\n',encoding='utf-8')
print(json.dumps(records))
