from pathlib import Path
import copy,hashlib,json,re,sys,xml.etree.ElementTree as ET

def require(ok,message):
 if not ok:raise ValueError(message)

def coords(s):
 result=[]
 for name in ['x','y','z']:
  m=re.search(r'(?:^|,)'+name+r':(-?\d+)(?:,|})',s);require(m is not None,'Actual original source coordinate missing');result.append(int(m.group(1)))
 return tuple(result)

def validate(report,block,barrel):
 require(report['passed'] is True and report['error']=='' and report['native_harvest_problem']=='','Native component failed')
 d=report['description'];tick=int(re.search(r'ticks=(\d+)',d).group(1));walk=float(re.search(r'walked=([\d.Ee+-]+)',d).group(1));largest=float(re.search(r'largest=([\d.Ee+-]+)',d).group(1))
 require(0<tick<2400 and walk>0 and 0<largest<=1.5 and 'denied=1,accepted=1' in d,'Original native tick/movement/publication qualification changed')
 grown=json.loads(report['grown_owner']);original=grown['districts'][0]['forestry'];f=report['state']['districts'][0]['forestry']
 require(f['phase']=='UNCERTAIN' and f['generation']==1 and original['generation']==1 and original['phase']=='STANDING','No original observed generation/cold-edit refusal')
 require(all(f[k]==original[k]for k in ['infrastructure','supplier','bed']) and not f['pending'] and not f['published'],'Changed source/generation or unresolved/duplicated native output')
 known={(b['position']['x'],b['position']['y'],b['position']['z']):b['block']for b in original['standing']}
 harvests=report['all_actual_native_harvests'];seen=set()
 require(harvests and sum(h['block']=='minecraft:oak_log'for h in harvests)==1,'Exactly one real original native log must be harvested')
 for h in harvests:
  p=h['position'];key=p['x'],p['y'],p['z'];require(key not in seen and known.get(key)==h['block'] and h['block']in ['minecraft:oak_log','minecraft:oak_leaves'],'Foreign or repeated native tree cell');seen.add(key)
  require(block(*key)['Name']=='minecraft:air','Actual stopped native harvested cell was not removed')
 require(coords(report['source'])==(barrel['x'],barrel['y'],barrel['z']),'Source receipt moved to another native inventory')
 tools=[i for i in barrel.get('Items',[])if i.get('id')=='minecraft:iron_pickaxe'];logs=[i for i in barrel.get('Items',[])if i.get('id')=='minecraft:oak_log']
 require(len(tools)==1 and tools[0]['count']==1 and tools[0].get('components',{})=={'minecraft:damage':len(harvests)},'Actual original native source tool wear differs from all actual harvests')
 require(len(logs)==1 and logs[0]['count']==1 and not logs[0].get('components'),'Actual original source does not hold exactly one ordinary native harvested log')
 return {'native_ticks':tick,'limit':2400,'actual_native_harvests':len(harvests),'actual_log':1,'actual_leaf_cells':len(harvests)-1,'actual_source_tool_wear':len(harvests),'walked':walk,'largest_ordinary_step':largest,'original_source':f['supplier'],'original_observed_cells':len(known),'cold_identical_cell_refused':True}

def main():
 folder=Path(sys.argv[1]).resolve();repo=Path(sys.argv[2]).resolve();output=Path(sys.argv[3]).resolve();require(not output.exists(),'Never replace an earlier independent receipt')
 process=json.loads((folder/'process.json').read_text());require(process['exit_code']==0 and process['source_unchanged'] is True and process['native_acceptance'] is True,'No normal unchanged-source native completion')
 cases=list(ET.parse(folder/'game/gametest-results.xml').getroot().iter('testcase'));require(len(cases)==1 and all(not list(c)for c in cases),'Actual native failure or skip exists')
 rp=folder/'game/road-custody-evidence/native-forestry-component.json';report=json.loads(rp.read_text());storage=folder/'game/world';require(storage.is_dir(),'Original stopped native world missing')
 sys.path.insert(0,str(repo/'tools'));from verify_confirmed_cargo_restart import region_chunk,Nbt
 Nbt.string=lambda self:self.take(self.number('H')).replace(b'\xc0\x80',b'\0').decode('utf8','surrogatepass')
 chunks={};owners=set()
 def chunk(x,z):
  key=x//16,z//16
  if key not in chunks:
   path=storage/f'region/r.{key[0]>>5}.{key[1]>>5}.mca';require(path.is_file(),'Actual native region missing');owners.add(path);chunks[key]=region_chunk(path,*key)
  return chunks[key]
 def block(x,y,z):
  section=next(s for s in chunk(x,z)['sections']if s['Y']==y//16);states=section['block_states'];palette=states['palette']
  if len(palette)==1:return palette[0]
  bits=max(4,(len(palette)-1).bit_length());per=64//bits;index=((y&15)*16+(z&15))*16+(x&15);word=states['data'][index//per]&((1<<64)-1)
  return palette[(word>>((index%per)*bits))&((1<<bits)-1)]
 x,y,z=coords(report['source']);barrels=[b for b in chunk(x,z).get('block_entities',[])if (b.get('x'),b.get('y'),b.get('z'))==(x,y,z) and b.get('id')=='minecraft:barrel'];require(len(barrels)==1,'Original actual source barrel absent/ambiguous')
 observed=validate(report,block,barrels[0]);rejected=0
 mutations=[lambda r:r.update(passed=False),lambda r:r.update(description=r['description'].replace('ticks='+str(observed['native_ticks']),'ticks=2400')),
  lambda r:r.update(description=re.sub(r'largest=[\d.Ee+-]+','largest=2.0',r['description'])),lambda r:r.update(description=r['description'].replace('denied=1','denied=0')),
  lambda r:r['all_actual_native_harvests'].append(copy.deepcopy(r['all_actual_native_harvests'][-1])),lambda r:r['all_actual_native_harvests'][0].update(block='minecraft:diamond_block'),
  lambda r:r['state']['districts'][0]['forestry'].update(phase='STANDING'),lambda r:r['state']['districts'][0]['forestry'].update(generation=2),
  lambda r:r['state']['districts'][0]['forestry']['pending'].append({'item':'minecraft:oak_log','count':1}),
  lambda r:r.update(source=r['source'].replace('x:'+str(x),'x:'+str(x+1)))]
 for mutate in mutations:
  candidate=copy.deepcopy(report);mutate(candidate)
  try:validate(candidate,block,barrels[0])
  except ValueError:rejected+=1
  else:raise ValueError('Hostile native forestry receipt was accepted')
 paths=[folder/'process.json',folder/'prepared-diagnostic.json',folder/'game/gametest-results.xml',rp,*sorted(owners)]
 result={'passed':True,'scope':'Read-only actual stopped native growth-call/harvest/denied-join/source-barrel/tool/cold-cell component. Runtime case owns original per-frame duty/UUID assertions. No naturally elapsed growth, full downstream repair, process restart, full Gradle/CI, or package acceptance.','observed':observed,'hostile_receipts_rejected':rejected,'sha256':{str(p):hashlib.sha256(p.read_bytes()).hexdigest()for p in paths}}
 output.write_text(json.dumps(result,indent=2)+'\n');print(json.dumps({k:v for k,v in result.items()if k!='sha256'},indent=2))
if __name__=='__main__':main()
