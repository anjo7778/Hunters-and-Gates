"""Read-only physical bench/barrel/tree qualification after an actual native run.

The executed driver owns per-frame income, recipe and movement assertions.
The authored fixture restores its original service owners on cleanup; this
reader claims physical stopped-world verification, not persisted city restart.
"""
from pathlib import Path
import argparse, copy, hashlib, json, re, uuid, xml.etree.ElementTree as ET
from verify_confirmed_cargo_restart import region_chunk, Nbt
from verify_native_casualty_four_process import block_at
from verify_native_forestry_component import coords


def require(ok,message):
    if not ok:raise ValueError(message)


def validate(life,entry,block,barrel,natural):
    require(life.get('passed') is True and life['error']=='' and life['natural_growth'] is natural
            and entry.get('passed') is True and entry['error']=='' and entry['native_harvest_problem']=='','Actual native lifecycle failed')
    require(life['work_limit']==8000 and 0<=life['work_started']<life['input_tick']<=life['finished_tick']
            and life['input_tick']-life['work_started']<2400 and life['finished_tick']-life['work_started']<8000,
            'Original input/full work budget changed')
    require(life['actual_firm_with_wages_stock']==life['baseline_firm_with_wages_stock']+1
            and life['actual_sales']==life['baseline_sales'] and life.get('market_problem') is None,'Original fee/market boundary changed')
    require(life['state']==entry['state'] and life['source']==entry['source']
            and life['original_demand']==entry['original_demand'],'Original input and lifecycle owners differ')
    job=next(j for j in life['state']['repairs']if j['id']==life['original_demand'])
    require(job['work']=='RESTORE_BLOCK' and job['cursor']==job['restored']==1 and len(job['blocks'])==1,
            'Original single repair claim was replaced')
    bench=job['blocks'][0];p=bench['position'];actual=block(p['x'],p['y'],p['z'])
    require(bench['block']=='minecraft:crafting_table' and actual['Name']==bench['block']
            and actual.get('Properties',{})==bench['properties'],'Actual original bench was not restored')
    grown=json.loads(entry['grown_owner']);forest=grown['districts'][0]['forestry'];final=entry['state']['districts'][0]['forestry']
    require(forest['phase']=='STANDING' and forest['generation']==final['generation']==1
            and final['phase']=='CLEARING' and not final['pending'] and not final['published']
            and all(forest[k]==final[k]for k in ['infrastructure','supplier','bed']), 'Original observed tree custody changed')
    require(entry['denied_log_joins']==entry['accepted_log_joins']==1
            and str(uuid.UUID(entry['accepted_log_uuid']))==entry['accepted_log_uuid'],'Original denied/accepted native item boundary changed')
    known={(b['position']['x'],b['position']['y'],b['position']['z']):b['block']for b in forest['standing']}
    seen=set();harvests=entry['all_actual_native_harvests']
    require(sum(h['block']=='minecraft:oak_log'for h in harvests)==1,'Exactly one original native log must fund this repair')
    for h in harvests:
        p=h['position'];key=p['x'],p['y'],p['z']
        require(key not in seen and known.get(key)==h['block'] and h['block']in ['minecraft:oak_log','minecraft:oak_leaves'], 'Foreign/repeated native tree cell')
        seen.add(key);require(block(*key)['Name']=='minecraft:air','Actual harvested tree cell was not removed')
    require(coords(life['source'])==(barrel['x'],barrel['y'],barrel['z']),'Original barrel moved')
    tools=[i for i in barrel.get('Items',[])if i.get('id')=='minecraft:iron_pickaxe']
    require(len(tools)==1 and tools[0]['count']==1 and tools[0].get('components',{})=={'minecraft:damage':len(harvests)},'Actual source tool wear differs')
    require(not any(i.get('id')in ['minecraft:oak_log','minecraft:oak_planks','minecraft:crafting_table']for i in barrel.get('Items',[])), 'Actual recipe/bench input remains duplicated in stock')
    desc=entry['description'];walk=float(re.search(r'walked=([\d.Ee+-]+)',desc).group(1));step=float(re.search(r'largest=([\d.Ee+-]+)',desc).group(1))
    require(walk>0 and 0<step<=1.5, 'Native ordinary movement boundary changed')
    return {'natural_growth':natural,'actual_harvests':len(harvests),'same_native_tool_wear':len(harvests),
            'work_ticks':life['finished_tick']-life['work_started'],'original_limit':8000,
            'original_fee':1,'self_sales':0,'walked':walk,'largest_ordinary_step':step,'actual_bench':bench['position']}


def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--folder',type=Path,required=True);parser.add_argument('--output',type=Path,required=True)
    args=parser.parse_args();folder=args.folder.resolve();require(not args.output.exists(),'Never overwrite an independent receipt')
    process=json.loads((folder/'process.json').read_text());require(process['exit_code']==0 and process['source_unchanged'] is True and process['native_acceptance'] is True,'No actual unchanged-source native acceptance')
    game=folder/'game'if (folder/'game').is_dir()else folder
    natural=(game/'natural-forestry-result.json').exists()
    if natural:
        native=json.loads((game/'natural-forestry-result.json').read_text())
        pid=json.loads((folder/'resource-guard.json').read_text())['command_pid']if (folder/'resource-guard.json').exists()else process['pid']
        require(native['status']=='passed' and native['pid']==pid and native['native_stop_returned'] is True
                and native['natural_native_test_passed'] is True and native['tick_rate']==20 and native['random_tick_speed']==3
                and native['daylight_cycle'] is True and native['weather_cycle'] is True,'Actual ordinary native growth/stop/rules absent')
    else:
        cases=list(ET.parse(game/'gametest-results.xml').getroot().iter('testcase'))
        require(len(cases)==1 and all(not list(case)for case in cases),'Native failure/skip or wrong case count')
    suffix='natural-forestry'if natural else'forestry';evidence=game/'road-custody-evidence'
    lp=evidence/('native-'+suffix+'-bench.json');ep=evidence/(('natural-'if natural else'')+'forestry-lifecycle-input.json')
    life=json.loads(lp.read_text());entry=json.loads(ep.read_text());world=game/('world'if (game/'world').is_dir()else'native-world');chunks={};owners=set()
    Nbt.string=lambda self:self.take(self.number('H')).replace(b'\xc0\x80',b'\0').decode('utf8','surrogatepass')
    def chunk(x,z):
        key=x//16,z//16
        if key not in chunks:
            p=world/f'region/r.{key[0]>>5}.{key[1]>>5}.mca';owners.add(p);chunks[key]=region_chunk(p,*key)
        return chunks[key]
    def block(x,y,z):return block_at(chunk(x,z),x,y,z)
    x,y,z=coords(life['source']);barrels=[b for b in chunk(x,z).get('block_entities',[])if (b.get('x'),b.get('y'),b.get('z'))==(x,y,z)and b.get('id')=='minecraft:barrel']
    require(len(barrels)==1,'Original native source absent/ambiguous');observed=validate(life,entry,block,barrels[0],natural)
    mutations=[lambda l,e:l.update(passed=False),lambda l,e:e.update(passed=False),lambda l,e:l.update(natural_growth=not natural),
               lambda l,e:l.update(work_limit=8001),lambda l,e:l.update(finished_tick=l['work_started']+8000),
               lambda l,e:l.update(actual_firm_with_wages_stock=l['baseline_firm_with_wages_stock']+2),
               lambda l,e:l.update(actual_sales=l['baseline_sales']+1),lambda l,e:l.update(market_problem='unknown credit'),
               lambda l,e:e.update(denied_log_joins=0),lambda l,e:e.update(accepted_log_joins=2),
               lambda l,e:e['all_actual_native_harvests'].append(copy.deepcopy(e['all_actual_native_harvests'][-1])),
               lambda l,e:e['all_actual_native_harvests'][0].update(block='minecraft:diamond_block')]
    for change in mutations:
        l,e=copy.deepcopy(life),copy.deepcopy(entry);change(l,e)
        try:validate(l,e,block,barrels[0],natural)
        except ValueError:pass
        else:raise ValueError('Hostile native lifecycle receipt accepted')
    paths=[folder/'process.json',lp,ep,*sorted(owners)]
    if natural:paths.append(game/'natural-forestry-result.json')
    result={'passed':True,'scope':__doc__,'observed':observed,'hostile_receipts_rejected':len(mutations),
            'sha256':{str(p):hashlib.sha256(p.read_bytes()).hexdigest()for p in paths}}
    args.output.write_text(json.dumps(result,indent=2)+'\n');print(json.dumps({k:v for k,v in result.items()if k!='sha256'},indent=2))


if __name__=='__main__':main()
