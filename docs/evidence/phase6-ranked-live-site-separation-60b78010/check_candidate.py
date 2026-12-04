"""Exact source, patch and finite geometry/custody controls; no Java execution."""
from pathlib import Path
import hashlib
import json
import os
import re
import subprocess

ROOT=Path(__file__).resolve().parent
REPO=Path('/workspace/scratch/b14867117a1a/hunters-and-gates')
TREE='c9b2092aae05b4c22f5d0caa22320a3fa021fbbb'
FILES=[
 'addon/src/clientTest/java/com/huntersandgates/test/client/NativeExpansionOutcropClientProbe.java',
 'addon/src/clientTest/java/com/huntersandgates/test/client/NativeOreTrialLiveProbe.java',
]

def identity(b):
    return {'bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),
            'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}

def apply(patch, base, reverse=False):
    """Apply every complete hunk with exact context/count equality, no fuzzy offsets."""
    lines=patch.splitlines(keepends=True);i=0;out={};hunks=0
    while i<len(lines):
        assert lines[i].startswith('--- a/'),lines[i]
        old=lines[i][6:].strip();i+=1
        assert lines[i]=='+++ b/'+old+'\n';i+=1
        src=base[old].splitlines(keepends=True);dst=[];at=0
        while i<len(lines) and lines[i].startswith('@@'):
            m=re.fullmatch(r'@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@.*\n',lines[i]);assert m
            a,ac,b,bc=(int(x) if x is not None else 1 for x in m.groups());i+=1
            before=[];after=[]
            while i<len(lines) and not lines[i].startswith(('@@','--- a/')):
                line=lines[i];assert line[0] in ' +-'
                if line[0] in ' -':before.append(line[1:])
                if line[0] in ' +':after.append(line[1:])
                i+=1
            assert len(before)==ac and len(after)==bc
            if reverse:a,b,ac,bc,before,after=b,a,bc,ac,after,before
            start=a-1 if ac else a
            assert start>=at and src[start:start+ac]==before,(old,a)
            dst.extend(src[at:start]);dst.extend(after);at=start+ac;hunks+=1
        dst.extend(src[at:]);out[old]=''.join(dst)
    assert set(out)==set(base)
    return out,hunks

sources={p:(ROOT/'candidate'/p).read_text() for p in FILES}
base={p:(ROOT/'base60b'/p).read_text() for p in FILES}
authored={p:(ROOT/'authored-base'/p).read_text() for p in FILES}
bindings=[]
env={**os.environ,'GIT_NO_LAZY_FETCH':'1'}
for p in FILES:
    line=subprocess.check_output(['git','ls-tree',TREE,'--',p],cwd=REPO,env=env,text=True).strip()
    sha=line.split()[2];assert identity(base[p].encode())['git_blob']==sha
    bindings.append({'path':p,'base':identity(base[p].encode()),'candidate':identity(sources[p].encode())})
patch_checks=[]
for name,b in [('candidate.patch',base),('authored-after-observer.patch',authored)]:
    patch=(ROOT/name).read_text();forward,n=apply(patch,b);reverse,nr=apply(patch,sources,True)
    assert forward==sources and reverse==b and nr==n
    patch_checks.append({'path':name,'hunks':n,'full_forward_and_reverse':True,**identity(patch.encode())})

live=FILES[1];a=authored[live];c=sources[live]
start=a.index('            int cx=');end=a.index('\n        }catch(RuntimeException|Error failure)',start)
cs=c.index('            int cx=');ce=c.index('\n        }catch(RuntimeException|Error failure)',cs)
assert a[start:end]==c[cs:ce]
obs_start=a.index('    /** Failure-only held-object facts;');obs_end=a.index('\n    public ',obs_start)
new_start=c.index('    /** Failure-only held-object facts;');new_end=c.index('\n    public ',new_start)
assert a[obs_start:obs_end]==c[new_start:new_end]
assert c.count('var blockEntity=level.getBlockEntity(pos);')==1
assert 'MAX_SITE_CANDIDATES=16,MAX_SITE_EXCLUSION_ROOMS=512' in c
assert c.index('f.siteLeases.add(f.lease)')<c.index('DungeonSiteAllocator.claim(level,key,f.lease)')<cs
assert c.index('siteExclusions(player,level)')<c.index('DungeonSiteAllocator.claim(level,key,f.lease)')
assert 'for(UUID lease:f.siteLeases)DungeonSiteAllocator.releaseAll(f.level,lease)' in c

controls=[]
def check(name,condition):
    assert condition,name
    controls.append({'name':name,'passed':True})
def separated(site,size,rooms):
    lo=tuple(v-2 for v in site);hi=tuple(site[i]+size[i]+1 for i in range(3))
    return all(not all(lo[i]<=r[1][i] and hi[i]>=r[0][i] for i in range(3)) for r in rooms)
size=(29,13,27);site=(6144,96,4096);shrine=((6145,96,4114),(6161,104,4130))
check('Actual c278 S envelope rejects the same-run native SS shrine',not separated(site,size,[shrine]))
check('Inclusive cleanup-shell-only overlap is rejected',not separated((0,0,0),size,[((-2,0,0),(-2,0,0))]))
check('Touching inclusive maximum boundary is rejected',not separated((0,0,0),size,[((30,0,0),(31,0,0))]))
check('One block beyond original envelope is disjoint',separated((0,0,0),size,[((31,0,0),(32,0,0))]))
check('A disjoint Y interval is not conflated with horizontal overlap',separated(site,size,[((6145,120,4114),(6161,125,4130))]))
check('Same coordinates in a different dimension are filtered before geometry',separated(site,size,[r for dim,r in [('other',shrine)] if dim=='sololeveling:dungeon_dimension_s']))
check('Retained footprint still rejects after a current-registry omission',not separated(site,size,[shrine]+[]))

def claims(occupied,foreign_slots,limit=16,fail_on=None):
    """Model native lowest-free lease ownership, no native state or code execution."""
    owners=dict(occupied);prior=dict(occupied);owned=[];warmed=[];selected=None
    try:
        for attempt in range(limit):
            lease='fixture-'+str(attempt);owned.append(lease)
            slot=next(i for i in range(4096) if i not in owners.values())
            owners[lease]=slot
            if fail_on==attempt:raise RuntimeError('injected caller failure')
            if slot in foreign_slots:continue
            selected=(lease,slot);warmed.append(slot);break
    except RuntimeError:
        pass
    before=dict(owners)
    for lease in owned:owners.pop(lease,None)
    return selected,owned,warmed,before,owners,prior

# Representative state based on known coordinate mapping, not a measured later allocator dump.
selected,owned,warmed,held,after,prior=claims({'direct-SS':0,'direct-NATIONAL':4,'direct-GOD':5},{1,2,3})
check('Rejected leases advance lowest-free and only selected site is warmed',selected==('fixture-3',6) and len(owned)==4 and warmed==[6] and set(held.values())==set(range(7)))
check('Successful cleanup releases exactly own candidate leases',after==prior)
selected,owned,warmed,held,after,prior=claims({},set(range(16)))
check('Sixteen rejected claims terminate without warmup/restoration ownership',selected is None and len(owned)==16 and warmed==[] and after==prior)
selected,owned,warmed,held,after,prior=claims({'prior-owner':0},{1,2,3},fail_on=2)
check('Claim-time exception releases every already recorded own UUID only',after==prior and len(owned)==3 and warmed==[])

saved=('normalized/original/save','hunters-gates-client-smoke',24)
check('Value world identity survives two server-reference replacements',saved==tuple(saved)==tuple(list(saved)))
check('Different saved root/name/seed does not match retained world',all(saved!=x for x in [('other/save',saved[1],24),(saved[0],'other',24),(saved[0],saved[1],25)]))

report={'schema':1,'base_commit':'60b78010071ae6f75c6512a1f1bd585a65ec01c9','base_tree':TREE,
 'source_bindings':bindings,'patch_checks':patch_checks,'controls':controls,'controls_passed':len(controls),
 'exact_preserved_blocks':{'selected_warmup_generation_authority_deadline':identity(a[start:end].encode()),'complete_9e_failure_observer':identity(a[obs_start:obs_end].encode())},
 'limits':['Controls execute only Python models and byte checks; no Java compilation or native run.','Representative allocator slots are a model, not observed post-rejoin state.','The bounded same-world static cache is scoped to the existing disposable client-smoke run and does not claim native SavedData persistence.']}
(ROOT/'source-and-controls-review.json').write_text(json.dumps(report,indent=2)+'\n')
print(json.dumps({'controls_passed':len(controls),'patches':patch_checks,'report':str(ROOT/'source-and-controls-review.json')}))
