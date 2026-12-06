"""Static, saved-source verification only; no Java, network or original-data call."""
from pathlib import Path
import json,hashlib,difflib,re,sys
P=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else Path(__file__).resolve().parent
def identity(s):
 b=s.encode();return {'size_bytes':len(b),'sha256':hashlib.sha256(b).hexdigest(),'git_blob':hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()}
before=(P/'Transit.before.java').read_text();after=(P/'RenderedModernTransitJourneys.java').read_text()
draw=(P/'edits.json').read_text();d=json.loads(draw);patch=(P/'candidate.patch').read_text();checks=[]
def check(label,ok):
 assert ok,label
 checks.append(label)
def offset(s,n):
 return len(s.encode('utf-16-le')[:n*2].decode('utf-16-le'))
check('exact baseline',identity(before)['git_blob']=='09240dc4eed5e9c862ffe8adacd934ecbe4aa81b')
check('candidate identity',identity(after)==d['candidate'])
check('five sequential spans',len(d['edits'])==5 and d['sequential_utf16_indices'] is True)
value=before
for n,e in enumerate(d['edits']):
 a=offset(value,e['at']);check('forward '+str(n),value[a:a+len(e['before'])]==e['before']);value=value[:a]+e['after']+value[a+len(e['before']):]
check('complete forward equality',value==after)
for n,e in reversed(list(enumerate(d['edits']))):
 a=offset(value,e['at']);check('inverse '+str(n),value[a:a+len(e['after'])]==e['after']);value=value[:a]+e['before']+value[a+len(e['after']):]
check('complete inverse equality',value==before)
check('complete unified patch',patch==''.join(difflib.unified_diff(before.splitlines(True),after.splitlines(True),fromfile='a/'+d['file'],tofile='b/'+d['file'])))
def between(s,start,end):
 a=s.index(start);return s[a:s.index(end,a)]
protected=[
 ('native local/authority entry','        long controllerRequested=0;','        if(ferry&&leg.ferryPreparation!=null'),
 ('original open and closed scan','        try{\n        for(VehicleExtension vehicle:','        Door selected=doors.stream()'),
 ('same-door selection','        Door selected=doors.stream()','        if(diagnostic){'),
 ('selected-null guard','        if(selected==null){','        if(rail){\n            var prepared=leg.railPreparedWindow;'),
 ('same-door release and actual input','        if(rail){\n            var prepared=leg.railPreparedWindow;','    private void recordBoardingDecision'),
 ('closed scan and no extra geometry','    private boolean railClosedContextMatches','    private void resetClosedRailApproach'),
 ('unchanged owner reset','    private void resetClosedRailApproach','    private void reconcileClosedRailVisit'),
 ('unchanged closed guide','    private boolean guideClosedRailApproach','    /** Crouched recovery'),
 ('support hold/closure/history','    private void holdRailPreparedWindow','    /** The observer consumes'),
 ('door identity and path invalidation','    private static boolean sameRailDoor','    /** Drift invalidates'),
 ('failure cleanup','    void abandonEndpointExploration','    /** Inspect immutable native resources'),
 ('native wait/timetable implementation','    private boolean nativeWait','    private boolean railMode')]
for label,start,end in protected:
 if end not in before[before.index(start):]:
  # Whole next top-level declaration is the exact definition boundary.
  a=before.index(start);m=re.search(r'\n    (?:private|public|void|boolean) ',before[a+len(start):]);assert m,label
  end=before[a+len(start)+m.start():].split('\n',2)[1]
 check(label+' bytes unchanged',between(before,start,end)==between(after,start,end))
new_ctor='new RailPreparedWindow(++leg.railPreparationSequence,ride,leg,door,mc.player,mc.level,goal,support)'
old_ctor='new RailPreparedWindow(++leg.railPreparationSequence,door,mc.player,goal,support)'
gb=between(before,'    private boolean guideRailApproach(Ride ride,Leg leg,Door door){','    /** Only the actual current body')
ga=between(after,'    private boolean guideRailApproach(Ride ride,Leg leg,Door door){','    /** Only the actual current body')
check('entire ordinary guide except context capture',ga.replace(new_ctor,old_ctor)==gb)
for token in ['System.nanoTime(','System.currentTimeMillis(','VehicleRidingMovement.isRiding(','getDoorMultiplier(','checkCanOpenDoors(','getThisPlatformId(','getNextPlatformId(','getVehicleCarsAndPositions(','RenderVehicleHelper.canOpenDoors(','mc.options.keyUp.setDown(','mc.options.keyJump.setDown(','setRailWaitingCrouch(','holdRailPreparedWindow(','observePreparedRailClosure(','startRiding(']:
 check('unchanged existing operation count '+token,before.count(token)==after.count(token))
check('prepared context pins',all(x in d['edits'][0]['after'] for x in ['final int sequence,leg;','final UUID ticket;','final String journey;','ClientLevel level;','this.ticket=ride.ticket','this.journey=ride.name','this.leg=ride.legs.indexOf(leg)+1','this.level=level']))
entry=d['edits'][1]['after'];check('ownerless screen/context invalidation','!railPreparedContextMatches(ride,leg,leg.railPreparedWindow)||mc.screen!=null' in entry and 'leg.railPreparedWindow=null;resetClosedRailApproach(leg);' in entry)
rc=d['edits'][3]['after'];check('context gates before loss',rc.index('!railClosedContextMatches')<rc.index('if(scan.current==null'))
check('exact-object held closed carry',all(x in rc for x in ['prepared!=null&&prepared==leg.railPreparedWindow&&prepared.held&&prepared.closed','&&railPreparedContextMatches(ride,leg,prepared))owner.prepared=null;','resetClosedRailApproach(leg);return;']))
walk=between(after,'    private boolean walkIntoVehicle','    private void recordBoardingDecision') if '    private void recordBoardingDecision' in after else after[after.index('    private boolean walkIntoVehicle'):after.index('    private boolean railPreparedContextMatches')]
check('current hold before scan and reconcile',walk.index('holdRailPreparedWindow(ride,leg)')<walk.index('for(VehicleExtension vehicle:')<walk.index('reconcileClosedRailVisit(ride,leg,doors,railScan)'))
check('legacy window blocks new owner','if(leg.railPreparedWindow!=null)return false;\n            owner=new RailClosedApproach' in after)
check('fresh release guard exact','if(!prepared.held||!prepared.closed||!sameRailDoor(prepared.door,selected))return false;' in after)
proof={'schema':1,'kind':'CA3_held_closed_window_static_source_proof','status':'PASS','baseline':identity(before),'candidate':identity(after),'derivation':identity(draw),'patch':identity(patch),'check_count':len(checks),'checks':checks,'scope':'Static reversible source and preserved operation boundaries only; no Java compilation, original endpoint, native run or qualification claim.'}
raw=json.dumps(proof,indent=2)+'\n';(P/'source-proof.json').write_text(raw)
print(json.dumps({'proof':identity(raw),'checks':len(checks)},indent=2))
