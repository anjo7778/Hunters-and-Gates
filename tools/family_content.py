"""Lead-owned deterministic family authoring and contribution boundary.

migrate splits the current reviewed aggregates once without changing their bytes.
generate assembles the existing runtime schemas; it does not replace a runtime loader.
Workers regenerate aggregates locally for tests and commit only their owned sources.
"""
from __future__ import annotations
from pathlib import Path, PurePosixPath
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
from family_research import assemble as assemble_research, initial_record, canonical_refs, encode as encode_research, ResearchError
import tempfile

ROOT=Path(__file__).resolve().parents[1]
ID=re.compile(r'[a-z][a-z0-9_]{0,79}\Z')
SHA=re.compile(r'[a-f0-9]{64}\Z')
SOURCE_SHA=re.compile(r'[a-f0-9]{40}\Z')
OUTPUTS={
    'catalogue':'addon/src/main/resources/data/huntersgates/powers/catalog.json',
    'mastery':'addon/src/main/resources/data/huntersgates/powers/mastery_challenges.json',
    'visuals':'addon/src/main/resources/data/huntersgates/powers/visuals.json',
    'design':'docs/power-designs/catalogue.json',
    'assets':'asset-library/manifest.json',
}
PROVIDERS={
    'module_provider':('addon/src/main/java/com/huntersandgates/platform/extensions/GeneratedFamilyModules.java','com.huntersandgates.platform.extensions','GeneratedFamilyModules','FamilyModule'),
    'client_module_provider':('addon/src/main/java/com/huntersandgates/client/extensions/GeneratedFamilyClientModules.java','com.huntersandgates.client.extensions','GeneratedFamilyClientModules','FamilyClientModule'),
    'client_test_provider':('addon/src/clientTest/java/com/huntersandgates/test/client/extensions/GeneratedFamilyClientProbes.java','com.huntersandgates.test.client.extensions','GeneratedFamilyClientProbes','FamilyClientProbe'),
    'game_test_provider':('addon/src/gameTest/java/com/huntersandgates/test/extensions/GeneratedFamilyGameTestProbes.java','com.huntersandgates.test.extensions','GeneratedFamilyGameTestProbes','FamilyGameTestProbe'),
}
SOURCE_SETS={'module_provider':'main','client_module_provider':'main','client_test_provider':'clientTest','game_test_provider':'gameTest'}
LANES={
    'lead':('feature/complete-power-families',['sans']),
    'elemental':('power/elemental',['lightning','crystal','earth','fire','ice','lava','nature','water','weather','wind','darkness','light','plasma']),
    'physical-energy':('power/physical-energy',['kinetic','adaptation','bloodcraft','poison','predator','super_speed','super_strength','ultra_instinct','absorption','chakra','ki','nen']),
    'spatial-field':('power/spatial-field',['dimensional_manipulation','gravity','limitless','magnetism','portals','probability','reality','telekinesis','teleportation','time','vector_manipulation','intangibility']),
    'summons-weapons':('power/summons-weapons',['spirit_arsenal','beast_summoning','gate_of_babylon','puppet_master','spirit_contract','ten_shadows','weapon_morphing','weapon_projection','necromancy']),
    'forms-support':('power/forms-support',['angel','beast_transformation','devil','dragon','elemental_body','phoenix','saiyan','titan','barriers','healing','purification','reflection','reinforcement','sealing','regeneration']),
    'soul-conceptual':('power/soul-conceptual',['ability_theft','copy','cursed_energy','illusions','mind_manipulation','shrine','soul_manipulation','telepathy','creation','destruction','divine_energy','nullification']),
}
SOURCE_FILES=('family','abilities','mastery','visuals','design','assets')
STAGES={'beginner','intermediate','advanced','expert','master','transcendent'}

class ContentError(ValueError):pass

def fail(message):raise ContentError(message)

def identifier(value,label='identifier'):
    if not isinstance(value,str)or not ID.fullmatch(value):fail('Invalid '+label)
    return value

def unique_object(pairs):
    result={}
    for key,value in pairs:
        if key in result:fail('Duplicate JSON key: '+key)
        result[key]=value
    return result

def load(path):
    if not path.is_file()or path.stat().st_size>16_000_000:fail('Missing or oversized family input: '+str(path))
    try:return json.loads(path.read_text(encoding='utf-8'),object_pairs_hook=unique_object)
    except(json.JSONDecodeError,UnicodeError)as error:raise ContentError('Invalid JSON in '+str(path))from error

def encode(value):return(json.dumps(value,indent=2,ensure_ascii=True,allow_nan=False)+'\n').encode('utf-8')
def digest(data):return hashlib.sha256(data).hexdigest()
def asset_key(section,record):return section+':'+record.get('id',record.get('path',''))

def safe_path(root,path):
    if not isinstance(path,str)or '\\'in path or ':'in path:fail('Invalid repository-relative path')
    relative=PurePosixPath(path)
    if relative.is_absolute()or any(part in {'','.','..'}for part in relative.parts):fail('Invalid repository-relative path')
    target=root.joinpath(*relative.parts)
    if not target.resolve().is_relative_to(root.resolve()):fail('Path escapes the repository: '+path)
    return target

def envelope(family,**content):return {'schema':1,'family':family,**content}
def source(root,family,name):return load(safe_path(root,'powers/families/'+family+'/'+name+'.json'))

def lane_inventory(families,lanes):
    if len(families)!=74 or len(families)!=len(set(families)):fail('The reviewed baseline requires 74 distinct family IDs')
    if lanes.get('schema')!=1 or set(lanes.get('lanes',{}))!=set(LANES):fail('The lead and all six lane assignments are required')
    assigned=[]
    for lane,(_,expected)in LANES.items():
        value=lanes['lanes'][lane]
        if value.get('branch')!=LANES[lane][0]or value.get('families')!=expected:fail('Lane assignment differs from the reviewed handoff: '+lane)
        assigned.extend(value['families'])
    if len(assigned)!=len(set(assigned))or set(assigned)!=set(families):fail('Every family must have exactly one owner; expected 74 reviewed IDs')
    return {family:lane for lane,value in lanes['lanes'].items()for family in value['families']}

def owner_of_asset(record):
    path=record.get('path','')
    if '/sans/'in path or path.endswith('/appearance/sans.json'):return 'sans'
    if path.endswith(('/meshes/creatures/wolf.json','/meshes/creatures/stag.json')):return 'ten_shadows'
    return None

def migrate(root,source_sha):
    if not SOURCE_SHA.fullmatch(source_sha):fail('Migration requires the exact reviewed 40-character source commit')
    if(root/'powers/families').exists():fail('Family authoring sources already exist; migration never overwrites them')
    values={key:load(root/path)for key,path in OUTPUTS.items()}
    raw={key:(root/path).read_bytes()for key,path in OUTPUTS.items()}
    if(root/'.git').exists():
        for key,path in OUTPUTS.items():
            try:reviewed=subprocess.check_output(['git','show',source_sha+':'+path],cwd=root,stderr=subprocess.DEVNULL)
            except subprocess.CalledProcessError as error:raise ContentError('Migration source commit does not contain '+path)from error
            if reviewed!=raw[key]:fail('Migration input differs from the reviewed source commit: '+path)
    for key in values:
        if encode(values[key])!=raw[key]:fail('Migration must preserve canonical input bytes; unexpected format in '+OUTPUTS[key])
    catalogue=values['catalogue'];families=[value['id']for value in catalogue['families']]
    lanes={'schema':1,'handoff_source':'9ab3f7dbba1090a400a56d0d80407572e4952a74','lanes':{key:{'branch':branch,'families':ids}for key,(branch,ids)in LANES.items()}}
    lane_inventory(families,lanes)
    baseline={'schema':1,'source_sha':source_sha,'families':families,
        'abilities':[{'id':ability['id'],'family':ability['family'],'native_name':ability['name']}for ability in catalogue['abilities']],
        'mastery':[{'id':challenge['id'],'family':family,'unlocks':challenge['unlocks']}for family,challenges in values['mastery']['families'].items()for challenge in challenges],
        'orders':{'visuals':[value['family']for value in values['visuals']['families']],
                  'design':[value['id']for value in values['design']['families']],
                  'mastery':list(values['mastery']['families'])},
        'outputs':{key:{'path':OUTPUTS[key],'sha256':digest(raw[key])}for key in OUTPUTS},
        'asset_order':{section:[asset_key(section,r)for r in values['assets'].get(section,[])]for section in('assets','first_party_assets')},
        'legacy_asset_paths':{family:[]for family in families},
        'authority_candidates':[value['id']for value in catalogue['families']if value.get('authority_eligible',False)]}
    baseline['policy_defaults']={value['id']:{key:item for key,item in value.items()if key not in {'id','name','category'}}for value in catalogue['families']}
    shared={key:json.loads(json.dumps(value))for key,value in values.items()}
    shared['catalogue']['families']=[];shared['catalogue']['abilities']=[];shared['mastery']['families']={}
    shared['visuals']['families']=[];shared['design']['families']=[]
    asset_records={family:{'assets':[],'first_party_assets':[]}for family in families}
    for section in('assets','first_party_assets'):
        shared['assets'][section]=[]
        for record in values['assets'].get(section,[]):
            owner=owner_of_asset(record)
            if owner:
                asset_records[owner][section].append(record);baseline['legacy_asset_paths'][owner].append(record['path'])
            else:shared['assets'][section].append(record)
    shared_refs=[asset_key(section,record)for section in('assets','first_party_assets')for record in shared['assets'][section]]
    plan={root/'powers/lanes.json':encode(lanes),root/'powers/baseline.json':encode(baseline)}
    for key,value in shared.items():plan[root/'powers/shared'/(key+'.json')]=encode(value)
    original_status=(root/'docs/FAMILY_STATUS.md').read_text(encoding='utf-8')if(root/'docs/FAMILY_STATUS.md').is_file()else''
    for family in catalogue['families']:
        family_id=family['id'];directory=root/'powers/families'/family_id
        design=next(value for value in values['design']['families']if value['id']==family_id)
        records={'family':envelope(family_id,definition=family),
            'abilities':envelope(family_id,abilities=[value for value in catalogue['abilities']if value['family']==family_id]),
            'mastery':envelope(family_id,challenges=values['mastery']['families'][family_id]),
            'visuals':envelope(family_id,definition=next(value for value in values['visuals']['families']if value['family']==family_id)),
            'design':envelope(family_id,definition=design),
            'assets':envelope(family_id,records=asset_records[family_id],shared_refs=shared_refs)}
        for name,value in records.items():plan[directory/(name+'.json')]=encode(value)
        plan[directory/'research.json']=encode_research(initial_record(family_id,canonical_refs(records['assets'])))
        row=next((line for line in original_status.splitlines()if line.startswith('| '+family['name']+' |')),'No current aggregate verification row was present.')
        status=f"# {family['name']} — implementation status\n\nOwner: `{lane_inventory(families,lanes)[family_id]}`. Stable family ID: `{family_id}`.\n\nFull-family acceptance: **pending**. Preserved registration, starter or component\nevidence does not establish complete moveset, mastery, Transcendence, Authority,\nfusion, balance or performance acceptance. Keep unverified content explicit.\n\n## Preserved checkpoint row\n\n{row}\n\n## Lane evidence\n\nRecord source SHA, commands, native outcomes, rendered artifact links, counters,\ncleanup/save checks and remaining shared-interface requests here. Do not commit\nruntime worlds, private logs, credentials or third-party mod JARs.\n"
        plan[directory/'status.md']=status.encode('utf-8')
    for path,data in plan.items():path.parent.mkdir(parents=True,exist_ok=True);path.write_bytes(data)
    generated=assemble(root)
    for key,path in OUTPUTS.items():
        if generated[path]!=raw[key]:fail('Migration changed runtime bytes: '+path)
    return {'families':len(families),'abilities':len(catalogue['abilities']),'source_sha':source_sha,'byte_identical':list(OUTPUTS.values())}

def records_by_id(records,key,label):
    result={}
    for record in records:
        value=identifier(record.get(key),label)
        if value in result:fail('Duplicate '+label+': '+value)
        result[value]=record
    return result

def validate_assets(root,manifest,owned_records,baseline):
    all_keys=set();all_paths=set()
    for section in('assets','first_party_assets'):
        for record in manifest.get(section,[]):
            key=asset_key(section,record);path=record.get('path');destination=safe_path(root,path)
            if key in all_keys or path in all_paths:fail('Duplicate asset provenance/path: '+str(path))
            all_keys.add(key);all_paths.add(path)
            if not SHA.fullmatch(record.get('sha256',''))or not destination.is_file()or digest(destination.read_bytes())!=record['sha256']:fail('Asset provenance hash mismatch: '+str(path))
            if section=='assets':
                # Reviewed civic/locale resources and the three exact licensed
                # typefaces retain their provenance when entering family authoring.
                from verify_asset_library import original_asset_allowed, font_asset_allowed
                original=original_asset_allowed(record,path)
                font=font_asset_allowed(record,path)
                if (not original and not font and record.get('license')not in {'MIT','CC0-1.0'})or record.get('license_verified')is not True:fail('Unverified asset permission: '+key)
                if not original:
                    for field in('source_url','license_evidence'):
                        if not isinstance(record.get(field),str)or not record[field].startswith('https://'):fail('Asset needs permanent source/license evidence: '+key)
                if not record.get('author')or not record.get('attribution'):fail('Asset author/attribution is missing: '+key)
            elif not SOURCE_SHA.fullmatch(record.get('source_commit',''))or not record.get('provenance'):fail('First-party asset provenance is missing: '+str(path))
    for family,document in owned_records.items():
        refs=document.get('shared_refs');record_sets=document.get('records')
        if not isinstance(refs,list)or len(refs)!=len(set(refs))or not set(refs)<=all_keys:fail('Missing or duplicate shared asset reference: '+family)
        if set(record_sets)!={'assets','first_party_assets'}:fail('Unknown family provenance section: '+family)
        for section in record_sets:
            for record in record_sets[section]:
                path=record['path']
                if path not in baseline['legacy_asset_paths'][family]and not any(path.startswith(prefix)for prefix in(
                    'addon/src/main/resources/assets/huntersgates/families/'+family+'/', 'asset-library/families/'+family+'/')):
                    fail('A family cannot take ownership of a shared asset path: '+path)
    return all_keys

def provider_source(kind,providers):
    _,package,class_name,interface=PROVIDERS[kind]
    lines=['// Generated by tools/family_content.py; lead-owned output.','package '+package+';','',
        'public final class '+class_name+' {','    private '+class_name+'() {}',
        '    public static java.util.List<'+interface+'> create() {']
    if providers:
        lines+=['        return java.util.List.of(']+['                scoped("'+value.split('.')[3]+'", new '+value+'())'+(','if i<len(providers)-1 else '')for i,value in enumerate(providers)]+['        );']
    else:lines+=['        return java.util.List.of();']
    lines+=['    }',
        '    private static <T extends '+interface+'> T scoped(String family,T provider) {',
        '        if (!family.equals(provider.familyId())) throw new IllegalArgumentException("Provider family differs from its authored namespace");',
        '        return provider;', '    }','}',''];return '\n'.join(lines).encode('utf-8')

def assemble(root):
    baseline=load(root/'powers/baseline.json');lanes=load(root/'powers/lanes.json')
    if baseline.get('schema')!=1 or not SOURCE_SHA.fullmatch(baseline.get('source_sha','')):fail('Missing reviewed family migration baseline')
    families=baseline['families'];owners=lane_inventory(families,lanes)
    actual={p.name for p in(root/'powers/families').iterdir()if p.is_dir()}
    if actual!=set(families):fail('Missing or unexpected family authoring directory')
    sources={};abilities={};native_names={};mastery_ids={};asset_sources={};providers={key:[]for key in PROVIDERS}
    for family in families:
        sources[family]={name:source(root,family,name)for name in SOURCE_FILES}
        for name,value in sources[family].items():
            if value.get('schema')!=1 or value.get('family')!=family:fail('Cross-family or future source schema: '+family+'/'+name)
            payload={'family':'definition','abilities':'abilities','mastery':'challenges','visuals':'definition','design':'definition','assets':'records'}[name]
            expected={'schema','family',payload}|({'shared_refs'}if name=='assets'else set())
            if name=='family':expected|={key for key in PROVIDERS if key in value}
            if set(value)!=expected:fail('Unknown or missing source fields: '+family+'/'+name)
        status=safe_path(root,'powers/families/'+family+'/status.md')
        if not status.is_file()or not status.read_text(encoding='utf-8').strip():fail('Family implementation status is missing: '+family)
        definition=sources[family]['family']['definition']
        if definition.get('id')!=family:fail('Family source ID does not match its path: '+family)
        if any(definition.get(key)!=value for key,value in baseline['policy_defaults'][family].items()):fail('Default acquisition/eligibility policy requires lead review: '+family)
        if bool(definition.get('authority_eligible',False))!=(family in baseline['authority_candidates']):fail('True Authority eligibility requires a lead-reviewed route: '+family)
        for kind in PROVIDERS:
            value=sources[family]['family'].get(kind)
            if value is not None:
                suffix={'module_provider':'.','client_module_provider':'.client.','game_test_provider':'.gametest.','client_test_provider':'.clienttest.'}[kind]
                prefix='com.huntersandgates.families.'+family+suffix
                if not isinstance(value,str)or not value.startswith(prefix)or not re.fullmatch(r'[a-zA-Z_$][\w$]*(?:\.[a-zA-Z_$][\w$]*)+',value):fail('Provider must stay in its family implementation package: '+family)
                if kind=='module_provider'and any(part in value for part in('.client.','.clienttest.','.gametest.')):fail('A server provider cannot load a client/test module: '+family)
                class_path='addon/src/'+SOURCE_SETS[kind]+'/java/'+value.replace('.','/')+'.java'
                if not safe_path(root,class_path).is_file():fail('Declared family module provider is missing: '+value)
                providers[kind].append((family,value))
        # NeoForge loads each source set as a separate Java module. Sharing a
        # package between the production and test mods prevents native boot.
        for source_set,suffix in(('gameTest','gametest'),('clientTest','clienttest')):
            expected='com.huntersandgates.families.'+family+'.'+suffix
            directory=root/('addon/src/'+source_set+'/java/com/huntersandgates/families/'+family)
            for path in directory.rglob('*.java'):
                package=re.search(r'^\s*package\s+([\w.]+)\s*;',path.read_text(encoding='utf-8'),re.M)
                if package is None or not(package[1]==expected or package[1].startswith(expected+'.')):
                    fail('Family test package must avoid production module collisions: '+str(path))
        for ability in sources[family]['abilities']['abilities']:
            key=identifier(ability.get('id'),'ability ID');name=ability.get('name')
            if key in abilities:fail('Duplicate ability ID: '+key)
            if ability.get('family')!=family:fail('Ability belongs to a different family: '+key)
            if not isinstance(name,str)or not name.strip()or name.casefold()in native_names:fail('Duplicate or invalid native skill name: '+str(name))
            abilities[key]=ability;native_names[name.casefold()]=key
        for challenge in sources[family]['mastery']['challenges']:
            key=identifier(challenge.get('id'),'mastery ID')
            if key in mastery_ids:fail('Duplicate mastery challenge ID: '+key)
            mastery_ids[key]=(family,challenge.get('unlocks'))
            if challenge.get('unlocks')not in STAGES:fail('Unknown mastery stage: '+key)
        if sources[family]['visuals']['definition'].get('family')!=family or sources[family]['design']['definition'].get('id')!=family:fail('Cross-family visual/design identity: '+family)
        asset_sources[family]=sources[family]['assets']
    old=baseline['abilities'];old_ids=[item['id']for item in old]
    if len(old_ids)!=len(set(old_ids)):fail('Duplicate reviewed baseline ability ID')
    for item in old:
        ability=abilities.get(item['id'])
        if ability is None or ability['family']!=item['family']or ability['name']!=item['native_name']:fail('A preserved native ability ID/name changed or disappeared: '+item['id'])
    for challenge in baseline['mastery']:
        if mastery_ids.get(challenge['id'])!=(challenge['family'],challenge['unlocks']):fail('A preserved mastery ID/stage changed or disappeared: '+challenge['id'])
    for family in families:
        for challenge in sources[family]['mastery']['challenges']:
            refs=challenge.get('abilities',[])
            if not isinstance(refs,list)or not refs or len(refs)!=len(set(refs)):fail('Invalid mastery ability references: '+challenge['id'])
            for key in refs:
                if key not in abilities or abilities[key]['family']!=family:fail('Missing/cross-family mastery reference: '+str(key))
        design=sources[family]['design']['definition']
        refs=list(design.get('registered_ids',[]))+[value['registered_id']for value in design.get('additional_techniques',[])if'registered_id'in value]
        if'registered_id'in design.get('transcendence',{}):refs.append(design['transcendence']['registered_id'])
        if'legacy_id'in design.get('authority',{}):refs.append(design['authority']['legacy_id'])
        for key in refs:
            if key not in abilities or abilities[key]['family']!=family:fail('Missing/cross-family design reference: '+str(key))
        authority=sources[family]['family']['definition'].get('authority')
        if authority not in abilities or abilities[authority]['family']!=family:fail('Missing preserved capstone reference: '+family)
    shared={key:load(root/'powers/shared'/(key+'.json'))for key in OUTPUTS}
    if shared['catalogue'].get('families')!=[]or shared['catalogue'].get('abilities')!=[]or shared['mastery'].get('families')!={}or shared['visuals'].get('families')!=[]or shared['design'].get('families')!=[]:
        fail('Family definitions belong in family sources, not shared aggregate envelopes')
    for fusion in shared['design'].get('fusions',{}).values():
        if not set(fusion.get('families',[]))<=set(families)or len(set(fusion.get('families',[])))<2:fail('Fusion references missing family content')
    catalogue=shared['catalogue'];catalogue['families']=[sources[family]['family']['definition']for family in families]
    catalogue['abilities']=[abilities[key]for key in old_ids]+[abilities[key]for key in sorted(set(abilities)-set(old_ids),key=lambda key:(abilities[key]['family'],key))]
    shared['mastery']['families']={family:sources[family]['mastery']['challenges']for family in baseline['orders']['mastery']}
    shared['visuals']['families']=[sources[family]['visuals']['definition']for family in baseline['orders']['visuals']]
    shared['design']['families']=[sources[family]['design']['definition']for family in baseline['orders']['design']]
    for section in('assets','first_party_assets'):
        records=shared['assets'].get(section,[])+[record for family in families for record in asset_sources[family]['records'][section]]
        by_key={};
        for record in records:
            key=asset_key(section,record)
            if key in by_key:fail('Duplicate asset record: '+key)
            by_key[key]=record
        order=baseline['asset_order'][section]
        if not set(order)<=set(by_key):fail('A preserved asset provenance record disappeared')
        shared['assets'][section]=[by_key[key]for key in order]+[by_key[key]for key in sorted(set(by_key)-set(order))]
    validate_assets(root,shared['assets'],asset_sources,baseline)
    generated={OUTPUTS[key]:encode(value)for key,value in shared.items()}
    for kind,spec in PROVIDERS.items():generated[spec[0]]=provider_source(kind,[value for _,value in sorted(providers[kind])])
    try:generated['asset-library/research.json']=encode_research(assemble_research(root,shared['assets']))
    except ResearchError as error:raise ContentError('Family research validation failed: '+str(error))from error
    return generated

def generate(root,check=False,write=False,family=None):
    if family is not None:
        identifier(family,'selected family')
        if not(root/'powers/families'/family).is_dir():fail('Selected family is not in the reviewed authoring tree')
    generated=assemble(root);drift=[path for path,data in generated.items()if not(root/path).is_file()or(root/path).read_bytes()!=data]
    if check and drift:fail('Derived family output drift: '+', '.join(drift))
    if write:
        for path,data in generated.items():target=safe_path(root,path);target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
    return {'status':'passed','families':len(load(root/'powers/baseline.json')['families']),'abilities':len(json.loads(generated[OUTPUTS['catalogue']])['abilities']),
            'selected_family':family,'outputs':list(generated),'changed':drift,'commit_policy':'Derived aggregates/provider indexes are lead-owned; workers do not stage them.'}

def ownership_paths(root,base=None,head='HEAD',staged=False):
    """Select source-branch changes, optionally independent of a CI merge checkout."""
    if staged:
        if base is not None or head!='HEAD':fail('Staged ownership cannot select base/head commits')
        revisions=['--cached']
    else:
        if not base:fail('Ownership requires a base commit or staged changes')
        revisions=[base+'...'+head]
    command=['git','diff','--name-only','-z','--no-renames',*revisions,'--']
    return [path for path in subprocess.check_output(command,cwd=root).decode('utf-8').split('\0')if path]

def allowed_paths(root,lane,paths):
    manifest=load(root/'powers/lanes.json');baseline=load(root/'powers/baseline.json');owners=lane_inventory(baseline['families'],manifest)
    if lane not in manifest['lanes']:fail('Unknown contribution lane')
    families=manifest['lanes'][lane]['families'];rejected=[]
    for path in paths:
        relative=PurePosixPath(path)
        if relative.is_absolute()or'\\'in path or'..'in relative.parts or any(part.lower()in {'saves','world','worlds','.git','accounts.json'}for part in relative.parts)or relative.suffix.lower()in{'.jar','.zip'}:
            rejected.append(path);continue
        valid=False
        for family in families:
            prefixes=('powers/families/'+family+'/', 'addon/src/main/java/com/huntersandgates/families/'+family+'/',
                'addon/src/test/java/com/huntersandgates/families/'+family+'/', 'addon/src/gameTest/java/com/huntersandgates/families/'+family+'/',
                'addon/src/clientTest/java/com/huntersandgates/families/'+family+'/', 'addon/src/main/resources/assets/huntersgates/families/'+family+'/',
                'asset-library/families/'+family+'/')
            if path.startswith(prefixes)or path in baseline['legacy_asset_paths'][family]:valid=True;break
        if not valid:rejected.append(path)
    if rejected:fail('Files outside '+lane+' family ownership: '+', '.join(rejected))
    return {'status':'passed','lane':lane,'families':families,'paths':len(paths)}

def smoke_contributions(root):
    """Commit six independent source-only branches, merge them, then assemble the exact union.

    All Git repositories, worktrees and modified source are disposable. No remote, runtime
    world, dependency JAR, credential store or existing checkout is mutated.
    """
    generated=assemble(root);baseline=load(root/'powers/baseline.json')
    expected_old=[a['id']for a in json.loads(generated[OUTPUTS['catalogue']])['abilities']]
    preserved=[a['id']for a in baseline['abilities']]
    if expected_old[:len(preserved)]!=preserved:fail('Current contribution input changed its preserved baseline prefix')
    selected={'elemental':'fire','physical-energy':'kinetic','spatial-field':'gravity',
              'summons-weapons':'spirit_arsenal','forms-support':'regeneration','soul-conceptual':'copy'}
    with tempfile.TemporaryDirectory(prefix='hg-family-merge-')as temporary:
        directory=Path(temporary);seed=directory/'integration';seed.mkdir();empty_hooks=directory/'empty-hooks';empty_hooks.mkdir()
        paths=set(OUTPUTS.values())|{'powers/baseline.json','powers/lanes.json','tools/family_content.py','tools/family_research.py'}
        paths.update('powers/shared/'+key+'.json'for key in OUTPUTS)
        for family in baseline['families']:
            paths.update('powers/families/'+family+'/'+name+'.json'for name in SOURCE_FILES);paths.add('powers/families/'+family+'/status.md')
            paths.add('powers/families/'+family+'/research.json')
            document=source(root,family,'family')
            for kind in PROVIDERS:
                if document.get(kind):paths.add('addon/src/'+SOURCE_SETS[kind]+'/java/'+document[kind].replace('.','/')+'.java')
        assets=json.loads(generated[OUTPUTS['assets']]);paths.update(asset['path']for section in('assets','first_party_assets')for asset in assets[section])
        for path in paths:
            target=seed/path;target.parent.mkdir(parents=True,exist_ok=True);shutil.copy2(root/path,target)
        for path,data in generated.items():target=seed/path;target.parent.mkdir(parents=True,exist_ok=True);target.write_bytes(data)
        environment=dict(os.environ,GIT_CONFIG_NOSYSTEM='1',GIT_CONFIG_GLOBAL=os.devnull)
        def git(where,*arguments):
            command=['git','-c','user.name=Family contribution smoke','-c','user.email=family-smoke@example.invalid',
                     '-c','commit.gpgsign=false','-c','core.autocrlf=false','-c','core.longpaths=true',
                     '-c','core.hooksPath='+str(empty_hooks),*arguments]
            result=subprocess.run(command,cwd=where,env=environment,capture_output=True,text=True)
            if result.returncode:raise ContentError('Disposable Git smoke failed: '+result.stderr[-1200:])
            return result.stdout.strip()
        git(seed,'init','--initial-branch=integration','--template='+str(empty_hooks));git(seed,'add','--all');git(seed,'commit','-m','Reviewed family-content smoke baseline');base=git(seed,'rev-parse','HEAD')
        branches=[];expected_new=[]
        for lane,family in selected.items():
            branch=LANES[lane][0];worker=directory/lane;git(seed,'worktree','add','-b',branch,str(worker),base)
            if git(worker,'status','--porcelain'):fail('A disposable contribution worktree did not start clean')
            path=worker/'powers/families'/family/'abilities.json';value=load(path);ability=json.loads(json.dumps(value['abilities'][0]));ability_id=family+'_contribution_smoke'
            ability.update(id=ability_id,name='Hunter '+family.replace('_',' ').title()+' Contribution Smoke');value['abilities'].append(ability);path.write_bytes(encode(value));expected_new.append(ability_id)
            status=worker/'powers/families'/family/'status.md';status.write_text(status.read_text(encoding='utf-8')+'\nTemporary isolated source-contribution smoke; no gameplay completion claim.\n',encoding='utf-8',newline='\n')
            generate(worker,write=True,family=family);generate(worker,check=True,family=family)
            owned=['powers/families/'+family+'/abilities.json','powers/families/'+family+'/status.md'];allowed_paths(worker,lane,owned);git(worker,'add','--',*owned)
            staged=[path for path in git(worker,'diff','--cached','--name-only').splitlines()if path];allowed_paths(worker,lane,staged)
            git(worker,'commit','-m','Isolated '+lane+' family source contribution');tip=git(worker,'rev-parse','HEAD')
            branches.append({'lane':lane,'branch':branch,'family':family,'commit':tip,'source_paths':staged})
        for branch in branches:git(seed,'merge','--no-ff','--no-edit',branch['branch'])
        if git(seed,'status','--porcelain'):fail('Source-only branch merges dirtied shared outputs before lead generation')
        # No worker committed an aggregate or took a shared numeric ordering slot.
        self_generated=assemble(seed);catalogue=json.loads(self_generated[OUTPUTS['catalogue']]);ids=[ability['id']for ability in catalogue['abilities']]
        if ids[:len(preserved)]!=preserved or set(ids)!=set(expected_old)|set(expected_new)or len(ids)!=len(expected_old)+6:fail('Six-branch merge did not preserve the exact ability union')
        for branch in branches:git(seed,'merge-base','--is-ancestor',branch['commit'],'HEAD')
        generate(seed,write=True);generate(seed,check=True)
        return {'status':'passed','source_baseline':baseline['source_sha'],'input_catalog_sha256':digest(generated[OUTPUTS['catalogue']]),'families':74,'preserved_abilities':len(expected_old),
                'added_smoke_abilities':len(expected_new),'total_smoke_abilities':len(ids),'source_only_commits':branches,
                'merge_commit':git(seed,'rev-parse','HEAD'),'clean_worker_checkouts':True,'source_only_merges_clean':True,'remote_access':False,'runtime_worlds_used':False}

def main():
    parser=argparse.ArgumentParser(description=__doc__);parser.add_argument('--root',type=Path,default=ROOT);sub=parser.add_subparsers(dest='command',required=True)
    migration=sub.add_parser('migrate');migration.add_argument('--source-sha',required=True)
    generation=sub.add_parser('generate');mode=generation.add_mutually_exclusive_group();mode.add_argument('--check',action='store_true');mode.add_argument('--write',action='store_true');generation.add_argument('--family')
    ownership=sub.add_parser('owners');ownership.add_argument('--lane',required=True);diff=ownership.add_mutually_exclusive_group(required=True);diff.add_argument('--staged',action='store_true');diff.add_argument('--base');diff.add_argument('--paths-file',type=Path)
    ownership.add_argument('--head',default='HEAD',help='Source commit to compare with --base; defaults to the checkout HEAD')
    smoke=sub.add_parser('smoke');smoke.add_argument('--report',type=Path)
    args=parser.parse_args();root=args.root.resolve()
    if args.command=='migrate':result=migrate(root,args.source_sha)
    elif args.command=='generate':result=generate(root,args.check,args.write,args.family)
    elif args.command=='smoke':
        result=smoke_contributions(root)
        if args.report:args.report.parent.mkdir(parents=True,exist_ok=True);args.report.write_bytes(encode(result))
    else:
        if args.head!='HEAD'and not args.base:parser.error('--head requires --base')
        if args.paths_file:paths=args.paths_file.read_text(encoding='utf-8').splitlines()
        else:paths=ownership_paths(root,base=args.base,head=args.head,staged=args.staged)
        result=allowed_paths(root,args.lane,paths)
    print(json.dumps(result,indent=2))

if __name__=='__main__':
    try:main()
    except(ContentError,OSError,KeyError,TypeError)as error:print('Family content check failed: '+str(error),file=sys.stderr);sys.exit(1)
