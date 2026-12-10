"""Verify an explicit partial diagnostic; never grant modern/regional acceptance."""
from pathlib import Path
import argparse,json,re
import verify_modern_journeys as full
from verify_city_smoke import _capture,_read_file,_unique_object,_invalid_constant,mapping,require,integer

def validate(result,source):
    require(type(source) is str and re.fullmatch('[a-f0-9]{40}',source),"Exact original diagnostic source required")
    require(result.get('status')=='diagnostic_passed' and result.get('source_commit')==source
            and result.get('fixture')=='modern_taxi_after_bus_diagnostic',"Require original successful explicitly partial bus/taxi diagnostic")
    require(result.get('fixture_total_limit_millis')==1800000 and result.get('world',{}).get('seed')==24
            and result.get('world',{}).get('country_size')==1024,"Original scene/clock budget changed")
    require(result.get('checks',[]).count('diagnostic native shutdown completed')==1,"Missing normal native diagnostic stop")
    journeys=mapping(result.get('journeys'),'Original road diagnostic receipts');require(len(journeys)<=64,'Unbounded diagnostic receipts');seen=set();road={}
    for name,mode in [('bus','BUS'),('border_taxi','TAXI')]:
        row=mapping(journeys.get(name+'_journey'),name);road[name]=row
        require(row.get('mode')==mode,'Original physical mode changed')
        ticket=full.uuid(row.get('ticket'),'Original paid ticket');entity=full.uuid(row.get('native_entity'),'Original body');vehicle=full.uuid(row.get('native_vehicle'),'Original registration')
        require(not seen.intersection((ticket,entity,vehicle)) and len({ticket,entity,vehicle})==3,'Road identities reused');seen.update((ticket,entity,vehicle))
        origin,destination=full.facility(row.get('origin')),full.facility(row.get('destination'))
        require(row['origin']!=row['destination'] and (origin!=destination)==(mode=='TAXI'),'Original local bus/cross-border taxi changed')
        countries=row.get('countries_observed');require(type(countries) is list and len(countries)==len(set(countries)) and set(countries)<={0,1} and origin in countries and destination in countries,'Missing actual endpoint countries')
        full.fare(row,'fare');distance=full.number(row.get('road_distance'),32,16384,'Original road distance')
        observed=full.number(row.get('observed_distance'),max(32,distance*.7),distance*4+1024,'Actual native distance')
        integer(row.get('native_ticks'),1,72000,'Actual road ticks');full.number(row.get('maximum_observed_step'),0,observed,'Native step')
        integer(row.get('explicit_endpoint_chunk_requests'),0,1024,'Endpoint requests');require(row.get('route_corridor_preload_requests')==0,'No corridor preload permitted')
        full.samples(row.get('samples'),entity,'entity',2,name,True)
    require(road['border_taxi']['gold_before']==road['bus']['gold_after'],'Original wallet continuity changed between journeys')
    return {'status':'diagnostic_verified','source':source,'scope':'PARTIAL_BUS_THEN_TAXI_DIAGNOSIS_ONLY_NO_MODERN_OR_REGIONAL_ACCEPTANCE','paid_road_legs':2,'normal_stop':True}

def verify(evidence,source):
    evidence=Path(evidence);result=json.loads(_read_file(evidence/'result.json',64,2000000),object_pairs_hook=_unique_object,parse_constant=_invalid_constant)
    facts=validate(result,source);shots=mapping(result.get('screenshots'),'Original rendered diagnostic frames')
    for mode in ('bus','border_taxi'):
        for state in ('paid_ticket','boarded','moving'):
            name=mode+'_'+state;frame=_capture(evidence,shots.get(name),name)
            require(frame['width']>=960 and frame['height']>=540 and frame.get('view')==('CityTerminalScreen' if state=='paid_ticket' else 'native gameplay') and result['checks'].count(name+' screenshot captured')==1,'Original road capture missing')
    return facts

if __name__=='__main__':
    p=argparse.ArgumentParser(description=__doc__);p.add_argument('--evidence',type=Path,default=full.foundation.EVIDENCE);p.add_argument('--expected-source',required=True);a=p.parse_args()
    print(json.dumps(verify(a.evidence,a.expected_source),sort_keys=True))
