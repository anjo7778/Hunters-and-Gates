"""Sans-only CI components; never a full gameplay or trial acceptance claim."""
from pathlib import Path
import argparse,hashlib,json,os,re,subprocess,xml.etree.ElementTree as ET

from run_alpha2_native_components import gradle_launcher

# Keep the original 46-case manifest byte-identical for Last Judgment.
FOCUS_CASES = ['renewedsubsetkeepsoriginalpressurebutcannotborrowfocusvisibilityorrights', 'renewalhintsuseobjectidentityandcannotexpandoriginalbounds', 'focusedactioncannotborrowvisibilityrangeorencounteradmission']
BLASTER_CASES = ['preparedgastercannotactivateafteritsactualskullhullbecomesstone',
                 'automaticgasterrepricesonlyitsownsmallerbatchthroughactualnativegeometry']
EYE_CASES = ['passiveclosewarningusesoriginalnativeeyesfacingandsilence']
BONE_CASES = [
    'centerederuptionkeepstheactualnativefloorrodandtelegraphguards',
    'smallerautobarragemustproveitswholerodfitstherealoneblockopening',
    'repeatedboneorigincannotborrowclearancefromanotheraim',
    'clearboneorigincannotadmitarodthroughactualnativestone',
    'blockedbarrageandcleareruptionremaindifferentloadedproposals',
    'overlappingnativeemitterreadsuseonestoragequerywithoutgrantinghostility',
    'emitterreadboundsandfreshnativebodiescannotbereplacedbycachedcandidates',
]
MOTION_CASES = ['nativeembeddedhitvectorisnotanairbornethreatandfallingisfresh', 'airborneneedsactualfeetclearanceandfreshsafenativelanding', 'auditedairenvelopecontainseightactualoriginalnativephysicsticks', 'containedforecastcannotborrowalowerenvelopefloor', 'nestedforecastsretainnativeclearancewithlessactualworkandfreshterrain', 'proposeddiagonalstillrequirestheentireoriginalloadedroute']

def main():
    parser=argparse.ArgumentParser();parser.add_argument('mode',choices=['unit','native']);args=parser.parse_args()
    repo=Path(__file__).resolve().parents[1];evidence=repo/'addon/build/sans-ranged-evidence';evidence.mkdir(parents=True,exist_ok=True)
    required=set();sources={}
    if args.mode=='native':
        for source in sorted((repo/'addon/src/gameTest/java/com/huntersandgates/test').rglob('Ranged*.java')):
            text=source.read_text(encoding='utf8');names=re.findall(r'@GameTest\([^)]*\)\s+public\s+static\s+void\s+(\w+)\s*\(',text)
            for name in names:
                assert name.lower() not in required,'Duplicated native Sans component name'
                required.add(name.lower())
            if names:sources[source.relative_to(repo).as_posix()]=hashlib.sha256(source.read_bytes()).hexdigest()
        inventory_path=repo/'docs/alpha2/sans-native-inventory.json'
        inventory=json.loads(inventory_path.read_text(encoding='utf8'))
        assert inventory['schema']==1 and inventory['original_source']=='af2f6ca6f898b97c5daee42a0d31050cc422ebbf','Original native inventory identity changed'
        expected=inventory['required_cases']+inventory['additional_cases']+MOTION_CASES+BONE_CASES+EYE_CASES+BLASTER_CASES+FOCUS_CASES
        assert len(expected)==len(set(expected)) and required==set(expected),'Every original native component and declared addition is required'
    command=[*gradle_launcher('./gradlew' if os.name!='nt' else 'gradlew.bat'),'--no-daemon','--max-workers=2','-Dorg.gradle.jvmargs=-Xmx1536m','-Dorg.gradle.parallel=false','-PfullPackRuntime=true']
    if args.mode=='native':command+=['-PgameTestFilter=^(?:'+'|'.join(sorted(required))+')$',':runGameTestServer']
    else:command+=[':test','--tests','com.huntersandgates.families.sans.*',
                   '--tests','com.huntersandgates.families.sans.client.music.*',
                   '--tests','com.huntersandgates.policy.Ranged*',
                   '--tests','com.huntersandgates.monarch.input.*','--tests','*SansEye*']
    result=subprocess.run(command,cwd=repo/'addon')
    record={'source':os.environ['GITHUB_SHA'],'mode':args.mode,'native_process_exit':result.returncode,'prepared_native_sources':sources,
            'scope':'Sans player-first component checks only. No city/transport/Waystones tests or NPC availability runs. Controlled native fixtures do not earn redesigned trials or prove a complete playable redesign.'}
    if args.mode=='native':
        record['inventory_sha256']=hashlib.sha256(inventory_path.read_bytes()).hexdigest()
        record['native_owner_adaptations']=inventory.get('native_owner_adaptations',{})
        report=repo/'addon/build/gametest-world/gametest-results.xml'
        if report.exists():
            data=report.read_bytes();assert len(data)<8*1024*1024 and b'<!DOCTYPE' not in data.upper() and b'<!ENTITY' not in data.upper()
            root=ET.fromstring(data);cases=list(root.iter('testcase'));names=[c.get('name') for c in cases]
            record.update(required_native_cases=sorted(required),actual_native_cases=names,native_xml_sha256=hashlib.sha256(data).hexdigest())
            passed=result.returncode==0 and len(names)==len(required) and set(names)==required and not any(list(root.iter(k)) for k in ['failure','error','skipped'])
        else:passed=False;record['missing_native_xml']=True
    else:
        reports=list((repo/'addon/build/test-results/test').glob('TEST-*.xml'));totals={key:0 for key in ['tests','failures','errors','skipped']}
        for report in reports:
            root=ET.parse(report).getroot()
            assert int(root.get('tests','0'))==len(list(root.iter('testcase')))
            for key in totals:totals[key]+=int(root.get(key,'0'))
        record.update(jvm=totals,suites=len(reports));passed=result.returncode==0 and totals['tests']>0 and not any(totals[k] for k in ['failures','errors','skipped'])
    record['status']='passed' if passed else 'failed'
    (evidence/(args.mode+'-components.json')).write_text(json.dumps(record,indent=2)+'\n',encoding='utf8')
    print(json.dumps({k:v for k,v in record.items() if k not in ['prepared_native_sources','required_native_cases','actual_native_cases']},indent=2))
    return 0 if passed else 1

if __name__=='__main__':raise SystemExit(main())
