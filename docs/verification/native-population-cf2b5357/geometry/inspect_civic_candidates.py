"""Read-only block evidence for already-declared original population05 lots."""
from pathlib import Path
import importlib.util,json,hashlib
BASE=Path('/workspace/scratch/9d34ff152c3f')
OUT=Path(__file__).resolve().parent
SPEC=importlib.util.spec_from_file_location('saved_geometry',BASE/'native-runtime/evidence/read_saved_regional_geometry.py')
g=importlib.util.module_from_spec(SPEC);SPEC.loader.exec_module(g)
g.WORLD=BASE/'native-population-runtime-02/addon/build/city-population-native-native-population-05/world';g.CACHE={};g.__file__=str(OUT/'civic_read.py')
def state(x,y,z):
    sections=g.chunk(x//16,z//16)
    if sections is None:return {'Name':'<unsaved>'}
    section=sections.get(y//16)
    if section is None:return {'Name':'minecraft:air'}
    palette=g.tag(section,'palette',9);i=0
    if len(palette)>1:
        bits=max(4,(len(palette)-1).bit_length());per=64//bits;index=((y&15)<<8)|((z&15)<<4)|(x&15);data=g.tag(section,'data',12)
        i=((data[index//per]&((1<<64)-1))>>((index%per)*bits))&((1<<bits)-1)
    item=palette[i].value
    return {'Name':g.tag(item,'Name',8),'Properties':{k:v.value for k,v in item['Properties'].value.items()} if 'Properties' in item else {}}
def column(x,y,z):
    return [{'y':yy,'state':state(x,yy,z)} for yy in range(y-4,y+9)]
def inspect(lot,home):
    cx,cz=lot['chunk'];base=lot['street_level']+1;doors=[]
    for y in range(base,base+8):
      for z in range(cz*16,cz*16+16):
       for x in range(cx*16,cx*16+16):
        s=state(x,y,z)
        if not s['Name'].endswith('_door') or s.get('Properties',{}).get('half')!='lower':continue
        d={'position':[x,y,z],'home_distance_squared':sum((a-b)**2 for a,b in zip([x,y,z],home)),
           'lower':s,'upper':state(x,y+1,z),'floor':state(x,y-1,z),'lintel':state(x,y+2,z),'sides':[]}
        for name,dx,dz in [('north',0,-1),('east',1,0),('south',0,1),('west',-1,0)]:
            d['sides'].append({'direction':name,'position':[x+dx,y,z+dz],'column':column(x+dx,y,z+dz)})
        doors.append(d)
    return {'lot':lot,'doors':doors}
if __name__=='__main__':
    report=json.loads((g.WORLD.parent/'population-fresh.json').read_text());scene={tuple(c) for c in report['chunks']};home=report['observed_native_doors'][0]['position']
    lots=[l for l in report['native_metadata'] if l['type']=='GovernmentBuildingLot' and l['interior'] in ['City hall','Courthouse']]
    assert all(tuple(l['chunk']) in scene for l in lots)
    result={'source':report['source'],'world':str(g.WORLD),'home_door':home,'government_candidates':[inspect(l,home) for l in lots],
            'scope':'All nine already-declared eligible original government lots. Original saved block states, not a substitute collision/provider/readiness execution; no world changes or chunk requests.'}
    (OUT/'all-civic-candidates.json').write_text(json.dumps(result,indent=2)+'\n')
    for r in result['government_candidates']:
        print(json.dumps({'chunk':r['lot']['chunk'],'interior':r['lot']['interior'],'doors':[{'position':d['position'],'home_distance_squared':d['home_distance_squared'],'facing':d['lower']['Properties']['facing'],'floor':d['floor'],'facing_axis_supports':[{'direction':s['direction'],'support':s['column'][3]['state'],'feet':s['column'][4]['state']} for s in d['sides'] if (s['direction'] in ['east','west'])==(d['lower']['Properties']['facing'] in ['east','west'])]} for d in r['doors']]}))
