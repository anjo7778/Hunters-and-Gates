"""Read compiled class bytes only; never load/execute Java or alter a repository."""
from pathlib import Path
import hashlib
import importlib.util
import json
import re

ROOT=Path(__file__).resolve().parent
READER=ROOT/'pure_class_reader.py'
spec=importlib.util.spec_from_file_location('class_reader',READER)
reader=importlib.util.module_from_spec(spec)
spec.loader.exec_module(reader)

def calls(data):
    owner,methods,symbol=reader.parse(data)
    result={}
    one={0x10,0x12,*range(0x15,0x1a),*range(0x36,0x3b),0xa9,0xbc}
    two={0x11,0x13,0x14,0x84,*range(0x99,0xa9),*range(0xb2,0xb9),0xbb,0xbd,0xc0,0xc1,0xc6,0xc7}
    for (name,descriptor),code in methods.items():
        at=0;references=[]
        while at<len(code):
            offset=at;op=code[at];at+=1
            if op in (0xaa,0xab):
                at+=(4-at%4)%4
                if op==0xaa:
                    low=int.from_bytes(code[at+4:at+8],'big',signed=True)
                    high=int.from_bytes(code[at+8:at+12],'big',signed=True)
                    assert high>=low
                    at+=12+4*(high-low+1)
                else:
                    count=int.from_bytes(code[at+4:at+8],'big',signed=True)
                    assert count>=0
                    at+=8+8*count
            elif op==0xc4:
                at+=5 if code[at]==0x84 else 3
            else:
                size=1 if op in one else 2 if op in two else 4 if op in (0xb9,0xba,0xc8,0xc9) else 3 if op==0xc5 else 0
                if op in (0xb6,0xb7,0xb8,0xb9):
                    references.append({'offset':offset,'reference':symbol(int.from_bytes(code[at:at+2],'big'))})
                at+=size
            assert at<=len(code),(owner,name,offset,at)
        result.setdefault(name,[]).append({'descriptor':descriptor,'references':references,'code_sha256':hashlib.sha256(code).hexdigest()})
    return owner,result

inventory={}
for name in ('NpcAegisEscrow','NativeAegisDiscovery'):
    data=(ROOT/(name+'.class')).read_bytes()
    owner,methods=calls(data)
    inventory[name]={'owner':owner,'class_bytes':len(data),'class_sha256':hashlib.sha256(data).hexdigest(),'methods':methods}

rows=[]
for filename,owner in (('NativeCoreEscrowObservationMixin.java','NpcAegisEscrow'),('NativeCoreAuthorityObservationMixin.java','NativeAegisDiscovery')):
    text=(ROOT/'candidate/addon/src/gameTest/java/com/huntersandgates/test/mixin'/filename).read_text()
    for match in re.finditer(r'@WrapOperation\(method=(.*?),at=@At\(value="INVOKE",\s*target="([^"]+)"(?:,ordinal=(\d+))?\),require=(\d+)\)',text,re.S):
        names=re.findall(r'"([^"]+)"',match[1]);target=match[2]
        target_owner,target_tail=target[1:].split(';',1)
        target_name,descriptor=target_tail.split('(',1)
        expected=target_owner+'.'+target_name+':('+descriptor
        observed=[]
        for name in names:
            for method in inventory[owner]['methods'].get(name,[]):
                hits=[row for row in method['references'] if row['reference']==expected]
                if match[3] is not None:hits=hits[int(match[3]):int(match[3])+1]
                observed.extend({'method':name,**row} for row in hits)
        assert len(observed)>=int(match[4]),(filename,names,target,len(observed),match[4])
        rows.append({'mixin':filename,'methods':names,'target':target,'ordinal':None if match[3] is None else int(match[3]),'require':int(match[4]),'observed_count':len(observed),'observed':observed})
    for name in re.findall(r'@WrapMethod\(method="([^"]+)",require=1\)',text):
        assert len(inventory[owner]['methods'].get(name,[]))==1,(filename,name)
        rows.append({'mixin':filename,'wrap_method':name,'descriptor':inventory[owner]['methods'][name][0]['descriptor']})

report={'scope':'Static exact compiled target/call-count verification only; no Mixin application, compilation or native execution',
    'artifact':15814447059,'compiled_source':'cb7bf5cd543d3da0e149a0a61858338d87b807ba',
    'classes':[{k:v for k,v in value.items() if k!='methods'} for value in inventory.values()],
    'wrappers':rows,'operation_wrappers':sum('target' in row for row in rows),'method_wrappers':sum('wrap_method' in row for row in rows)}
(ROOT/'injection-target-review.json').write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps({'operation_wrappers':report['operation_wrappers'],'method_wrappers':report['method_wrappers'],'all_declared_targets_and_minimum_counts_present':True}))
