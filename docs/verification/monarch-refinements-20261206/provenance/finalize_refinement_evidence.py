"""Package terminal refinement gates and document their original, distinct execution scopes."""
from pathlib import Path
import argparse, datetime, gzip, hashlib, json, shutil, subprocess, sys

parser=argparse.ArgumentParser(description=__doc__)
parser.add_argument('--gallery',type=Path,required=True)
parser.add_argument('--build',type=Path,required=True)
parser.add_argument('--visual-review',type=Path,required=True)
args=parser.parse_args()
cache=Path(__file__).resolve().parent
repo=cache.parent/'hunters-monarchs'
runs=Path('/tmp/hunters-monarchs-verification-20261206')
target=repo/'docs/verification/monarch-refinements-20261206'
qualification=subprocess.check_output(['git','rev-parse','HEAD'],cwd=repo,text=True).strip()
tree=subprocess.check_output(['git','rev-parse','HEAD^{tree}'],cwd=repo,text=True).strip()
read=lambda p:json.loads(p.read_text())
sha=lambda raw:hashlib.sha256(raw).hexdigest()
def write(path,value):
    path.parent.mkdir(parents=True,exist_ok=True)
    path.write_text(json.dumps(value,indent=2)+'\n')
gallery=read(args.gallery/'summary.json');build=read(args.build/'summary.json')
for value in (gallery,build):
    assert value['passed'] is True and value['exit']==0 and value['actual_head']==qualification
    assert value['source_stable'] and value['validation_stable']
assert gallery['source_digest']==build['source_digest'] and gallery['validation_digest']==build['validation_digest']
python=runs/'final-client-python-6fede8a7-20261207T010426'
py=read(python/'summary.json')
assert py['passed'] is True and py['source_commit']==qualification and py['tests_run']==134 and py['source_stable']
visual=read(args.visual_review)
assert visual['source_commit']==qualification and visual['gallery_archive']==str(args.gallery)
assert visual['gallery_status']=='focused_passed' and visual['all_screenshot_hashes_verified']==gallery['screenshots']
expected_frames={'probe_monarch_frost_domain_constructs','probe_monarch_frost_manifestation_constructs','probe_monarch_iron_rebuke_counter'}
assert {row['frame'] for row in visual['inspected_frames']}==expected_frames and len(visual['inspected_frames'])==3
for row in visual['inspected_frames']:
    assert row['filename']==row['frame']+'.png' and row['observation'].strip()
    assert sha((args.gallery/'client-evidence'/row['filename']).read_bytes())==row['sha256']
assert visual['human_visual_acceptance'] is False and visual['complete_client_acceptance'] is False
gates={
    'compile':runs/'frost-iron-compile-49-20261207T000415',
    'native':runs/'frost-iron-qualified-native-56-20261207T003336',
    'absence':runs/'frost-iron-absence-57-20261207T003625',
    'gallery':args.gallery,'build':args.build}
attempts={
    'compile47':cache/'frost-iron-compile-47-20261206T235759',
    'compile48':cache/'frost-iron-compile-48-20261206T235828',
    'native50':runs/'frost-iron-native-50-20261207T000610',
    'native51':runs/'frost-iron-native-51-20261207T001042',
    'diagnostic52':runs/'frost-iron-diagnostic-52-20261207T001547',
    'focused53':runs/'frost-iron-focused-53-20261207T002340',
    'breach54':runs/'frost-iron-breach-54-20261207T002750',
    'gallery58':runs/'frost-iron-gallery-58-20261207T003829',
    'preflight59':runs/'frost-iron-gallery-59-20261207T004815',
    'gallery60':runs/'frost-iron-gallery-60-20261207T005119',
    'gallery61':runs/'frost-iron-gallery-61-20261207T005605',
    'gallery62':runs/'frost-iron-gallery-62-20261207T010539'}
command=[sys.executable,'-B',str(cache/'package_refinement_evidence.py'),'--qualification',qualification]
for label,path in gates.items():command+=['--gate',label+'='+str(path)]
for label,path in attempts.items():
    assert path.is_dir(),path
    command+=['--attempt',label+'='+str(path)]
subprocess.run(command,check=True)
shutil.copytree(python,target/'python',ignore=shutil.ignore_patterns('temporary'))
shutil.copytree(runs/'final-client-python-0479184f-20261207T005229',target/'python-prior',ignore=shutil.ignore_patterns('temporary'))
shutil.copy2(args.visual_review,target/'visual-review.json')

provenance=[]
names=['source-binding-1c26771c-to-3930a211.json','source-binding-3930a211-to-516c33a8.json',
       'source-binding-516c33a8-via-8c612a37-to-0479184f.json',
       'source-binding-516c33a8-via-8c612a37-0479184f-to-a1545a97.json',
       'source-binding-a1545a97-to-8f25f7de.json','source-binding-8f25f7de-to-6fede8a7.json',
       'source-binding-refinement-gates-to-6fede8a7.json',
       'refinements-source-publication-plan.json','refinements-source-publication-receipt.json',
       'neoform-assets-tmpfs-relocation.json','gradle-input-tmpfs-relocation-index.json',
       'gradle-input-tmpfs-relocation-index-resume-20261206T235822.json',
       'gradle-input-neoform-intermediate-relocation.json','gradle-input-module-files-relocation.json',
       'jdk-tmpfs-relocation.json','disabled-build-cache-tmpfs-relocation.json',
       'final-runtime-log-compression-20261207T011116.json',
       'runtime-log-compression-20261207T011054.json',
       'gradle-input-gradle-distribution-relocation.json','frost-iron-validator-python-summary.json',
       'frost-iron-validator-expiry-followup.json','run_gradle.py','run_development_checkpoint.py',
       'run_native_cases.py','run_rendered_gallery.py','local_output_paths.py','source_checkpoint.py',
       'canonical-runtime-paths.gradle.template','package_refinement_evidence.py','run_refinement_python.py',
       'finalize_refinement_evidence.py','record_refinement_build_execution.py']
resume=read(cache/'gradle-input-tmpfs-relocation-index-resume-20261206T235822.json')
for row in resume.get('records',[]):
    name=Path(row['receipt']).name
    if name not in names:names.append(name)
for name in names:
    original=cache/name
    assert original.is_file(),original
    raw=original.read_bytes();relative=Path('provenance')/name;packed=raw
    if len(raw)>100_000:
        packed=gzip.compress(raw,mtime=0);assert gzip.decompress(packed)==raw
        relative=Path(str(relative)+'.gz')
    (target/relative).parent.mkdir(parents=True,exist_ok=True)
    (target/relative).write_bytes(packed)
    provenance.append({'original_path':str(original),'path':str(relative),'original_bytes':len(raw),
                       'original_sha256':sha(raw),'bytes':len(packed),'sha256':sha(packed),
                       'encoding':'original' if packed==raw else 'lossless-gzip'})
write(target/'provenance/index.json',{'files':provenance,'scope':'Original receipts retain their identities. Helper scripts are their final local versions, not claims about earlier helper contents.'})

bundle=target/'qualification-source-history.bundle'
subprocess.run(['git','bundle','create',str(bundle),'928a78eb4b53cda1276be7ddc49513866f6a32a5..HEAD'],cwd=repo,check=True)
verified=subprocess.run(['git','bundle','verify',str(bundle)],cwd=repo,check=True,capture_output=True,text=True)
write(target/'source-history.json',{'qualification_commit':qualification,'qualification_tree':tree,
      'bundle':bundle.name,'bytes':bundle.stat().st_size,'sha256':sha(bundle.read_bytes()),
      'prerequisite_commit':'928a78eb4b53cda1276be7ddc49513866f6a32a5','verify_stdout':verified.stdout,'verify_stderr':verified.stderr})

pack=read(target/'completed-gates.json')
build_record=next(row for row in pack['records'] if row['label']=='build')
jar=next(item for item in build['artifacts'] if item['name'].startswith('huntersgates-') and not item['name'].endswith(('-sources.jar','-javadoc.jar')))
jar_path=args.build/'artifacts'/jar['name'];assert sha(jar_path.read_bytes())==jar['sha256'] and jar_path.stat().st_size==jar['size']
fresh_jvm=build_record['case_execution']['jvm']['executed_case_count']
origin=build_record['case_execution']['jvm']['report_origin']['relation']
assert fresh_jvm in (0,1116)
if fresh_jvm==0:
    assert origin=='byte_identical_to_compile49'
    build_test_note='`:test` was up to date: its 1,116 reports are byte-identical to Compile49, with **zero additional JVM executions**.'
    overview_build_note='JVM reports reused unchanged from Compile49, no duplicate test total'
else:
    assert origin=='fresh_this_invocation'
    build_test_note='The same **1,116 JVM cases executed afresh and passed** at the final qualification source. The earlier Compile49 result remains separately identified; this is not 2,232 distinct tests.'
    overview_build_note='the same 1,116 JVM cases executed afresh and passed; earlier Compile49 remains separate'
validation=gallery['gallery_validation']
assert validation['status']=='pass' and validation['selected_abilities']==4 and validation['verified_development_frames']==3
write(target/'receipt.json',{'schema_version':1,'qualification_commit':qualification,'qualification_tree':tree,
      'source_digest':gallery['source_digest'],'validation_digest':gallery['validation_digest'],
      'jvm':{'passed':1116,'execution_commit':'1c26771c1cd15d53c4a00db965dcaa070d2452ca'},
      'native':{'passed':18,'execution_commit':'3930a211ebf9c0f65e55527bb9be069bbf4e43b1','scope':'11 refinement cases,4 family matrices,3 existing Monarch cases'},
      'without_society':{'passed':9,'execution_commit':'516c33a8c1bc7f99fef1a8b323cacfd5d872cdf9','scope':'7 player refinement cases and2 player matrices'},
      'python':{'passed':134,'execution_commit':py['source_commit'],'module_counts':py['passed_by_module']},
      'gallery':{'execution_commit':qualification,'checks':gallery['checks'],'screenshots':gallery['screenshots'],
                 'rendered_frames':gallery['rendered_frames'],'world_frames':gallery['world_frames'],**validation},
      'build':{'execution_commit':qualification,'fresh_jvm_cases':fresh_jvm,'jvm_report_origin':build_record['case_execution']['jvm']['report_origin'],
               'artifact':jar,'local_artifact':str(jar_path)},
      'catalogue':{'preserved_families':74,'abilities':343,'authored_monarch_techniques':21,'new_ability_ids_in_refinement':0},
      'full_client_acceptance':False,'human_visual_acceptance':False,'complete_progression_playthrough':False,
      'measured_shadow_parity':False,'release_approved':False,'installed_pack_changed':False})

readme=f'''# Frost and Iron Body refinement verification

This package records the completed local refinement gates for code qualification
`{qualification}` (tree `{tree}`). Every execution keeps its original commit.
The final publication adds documentation and archived evidence; it does not turn
earlier runs into tests executed at the publication commit.

## Implemented scope

Four existing casts gain five earned specializations. Frost earns one temporary,
attackable guardian through paid Winter combat, then three breakable ice pillars
through actual guardian assistance. Pillars protect only hostile lines crossing
their native hitboxes and spend actual health. Iron earns a same-aggressor
counter, positioned ally protection, and a bounded secondary Breach. Those
responses derive from the original finite 36-point Rebuke reserve.

Authentic Monarch ownership, earned/effective Master, native payment, original
cooldowns, saved family evidence, targeting and construct budgets remain active.
The catalogue remains **74 preserved families / 343 abilities / 21 Monarch
techniques**. These refinements add no ability IDs or separate XP/resource store.

## Passing gates and exact execution scopes

| Gate | Actual source | Result |
| --- | --- | --- |
| [JVM and compilation](gates/compile/summary.json) | `1c26771c` | **1,116 JVM cases**, zero failures/errors/skips; main, native-test and client-test compilation passed. |
| [Selected native gameplay](gates/native/summary.json) | `3930a211` | **18/18**: 11 refinement cases, four Ice/Strength player/NPC matrices and three existing Monarch cases. |
| [Society absent](gates/absence/summary.json) | `516c33a8` | **9/9**: seven player refinement cases and two player matrices; no NPC-cast claim. |
| [Targeted Python](python/summary.json) | `{qualification[:8]}` | **134/134**: 13 family-probe, 113 client-evidence and eight Monarch-gallery cases. |
| [Focused rendered gallery](gates/gallery/summary.json) | `{qualification[:8]}` | **{gallery['checks']} checks, {gallery['screenshots']} PNGs**, four actual paid player casts and three verified development frames; {gallery['rendered_frames']} rendered / {gallery['world_frames']} world frames. |
| [Final build](gates/build/summary.json) | `{qualification[:8]}` | Build and client compilation passed. {build_test_note} |

The [native family receipt](gates/native/selected-family-validation.json) records
five positive player and five NPC casts for each of Ice and Super Strength.
These matrices do not seed advanced certificates and cover only the two selected
families. The absence profile records ten actual player casts. This is not a
fresh full 74-family gate or rerun of the historical 1,049-case core suite.

Python verifies catalogue/evidence contracts, not live Java behavior. The earlier
[133-case run](python-prior/summary.json) remains attached to `0479184f`; it is not
added to the final 134-case total. Three validator/fixture files were subsequently
changed to require exact native forward-input evidence and reject malformed
records. The final 134-case execution verifies that stricter contract.

## Earned progression and controlled fixtures

The first Guardian journey starts with explicit native Monarch/Master
prerequisites and no Frost development certificate. Three genuinely paid Winter
casts across three real encounter windows yield nine accepted outcomes against
three eligible opponents. The original portfolio survives its save codec, and
a later paid manifestation deploys the newly earned guardian.

The Tempered Counter journey starts without its certificate and earns it through
six real paid guard outcomes across genuine encounters. Original cooldowns,
payments and native immunity remain active. These are refinement journeys after
explicit qualification, not new-character awakening/job-quest playthroughs.

Later benefit and rendered scenarios explicitly supply completed certificates.
They exercise actual paid bodies, protection, native damage, bounded Breach,
save behavior and cleanup. They do not establish natural completion of every
later certificate. The successful advanced NPC Breach scenario charges through
confirmed ally protection; it does not prove the earlier failing NPC self-hit
charging route.

The Iron capture uses a controlled hostile with native physics and zero initial
approach speed. After genuine guard/reflection, the connected player uses normal
forward KeyMapping input, releases it, and must regain actual native melee reach.
Both readiness and attack recheck the original five-block/60-tick boundary,
visibility, immunity, attack strength and action-lock conditions. The actual
native attack must deal positive damage, change velocity and emit exactly one
owned production counter burst. No post-guard position, velocity, time, immunity
or resource reset supplies that result. This is automated input, not human
playtesting. The [visual review](visual-review.json) records only the inspected
screenshots' specific readability; full human-visual acceptance remains false.

## Artifact

`{jar['name']}` — **{jar['size']:,} bytes**.

```text
SHA-256 {jar['sha256']}
```

The production JAR is a separate development artifact. Its inspection receipt
under `gates/build/` verifies the new production classes/catalogue and excludes
the explicit test fixtures. No runtime worlds or third-party dependency JARs are
stored in this evidence package. No release pin or installed pack was changed.

## Preserved unsuccessful attempts

| Attempt | Actual finding and disposition |
| --- | --- |
| 47 / 59 | Disk-reserve preflights did not start gameplay. |
| 48 | Three catalogue descriptions exceeded the existing 600-character bound and one negative fixture used the wrong temporary-target flag. Text/test inputs were fixed; the limits were retained. |
| 50 | Native startup stopped before discovery on duplicate `fml_loader` module identities. Canonical equivalent dependency paths fixed startup without changing pinned bytes or guards. The precise alias reinsertion remains an inference where the failed log lacks both layer paths. |
| 51–53, Frost | Initial second-cast pacing lacked readiness detail. Later observation proved denial at age 35 and actual payment at age 97. An intermediate 300-tick observer violated the existing 200-tick cap and was corrected. |
| 52–54, Iron | The embedded player lacked normal native maintenance and struck at 0.1 strength for 0.31809974 damage, below the unchanged 0.5 research floor. A floating aggressor also escaped counter range. Grounded fixtures and normal player ticking corrected those observations; a later fixture floor height was corrected. Attempt54's zero self-hit prevention still has an unestablished native cancellation/admission cause. The separate ally-protection route passed. |
| 58 | Iron timed out before payment because NoAI also disabled the travel needed for real ground contact. Frost's camera showed guardian/player overlap. Controlled native physics and a bounded camera-only angle addressed those issues. Static review also removed a circular screenshot wait before the next run. |
| 60 / 61 | With no follow-up movement, genuine recoil exceeded the five-block counter boundary at seven and 17 ticks respectively, before native immunity expired. Both are failed runs despite Gradle exit zero. The later scene uses real forward input and native melee reach; it does not weaken the production boundary. |
| 62 | The client exited 137 during world settings, before any Monarch cast. The result remained running; no Java heap OOME appeared, and the termination cause remains unproven. Its incomplete result and process/GC observations are retained separately. |

Original failed logs, partial captures and source identities remain under
`attempts/`. None of their partial successes are added to passing totals. XML
report presence and fresh execution are recorded separately in
[completed-gates.json](completed-gates.json). Build XML keeps its verified
{'Compile49 origin when reused' if fresh_jvm==0 else 'final-source identity for the fresh execution'}. Logs/source maps are losslessly compressed and JUnit files are
packed with verified original byte hashes.

## Source and environment provenance

Production Java/resources, JVM tests and catalogue inputs are unchanged after
Compile49's source. Later corrections affect three native GameTest fixtures,
four client-test files, and the three explicitly recorded Python validator/test
files. The individual transition receipts under `provenance/` give exact Git
blobs, SHA-256 hashes and patches. The incremental Git bundle preserves the local
execution commits, with published `928a78eb` as its prerequisite.

Local invocations used a **2 GiB native/client heap**, 512 MiB Gradle heap, two
reported native processors and one worker. New builds/worlds/receipts used owned
`/tmp` output paths with a 1.5 GiB output reserve and 512 MiB workspace metadata
reserve; build caching was disabled. Byte-verified immutable cache moves and
canonical classpath substitutions have separate receipts. The older helper's
workspace-floor field retains its original meaning and is not substituted for
the routed preflight. These scoped runs do not prove that the historical full
core workload fits a 2 GiB heap.

Later Authorities, larger army development, world wars/succession, measured
Shadow parity, full client/reconnect, audio audition, performance, every optional
combination and installed-pack acceptance remain outside this qualification.
The earlier nine-Monarch checkpoint retains its own evidence and source IDs.
'''
(target/'README.md').write_text(readme)

overview=repo/'docs/MONARCH_NPC_OVERHAUL.md'
text=overview.read_text()
anchor='### Verified nine-Monarch core implementation\n'
assert text.count(anchor)==1
section=f'''### Verified Frost and Iron Body refinements

The continuation's [verification bundle](verification/monarch-refinements-20261206/README.md)
and [receipt](verification/monarch-refinements-20261206/receipt.json) record the
completed scoped gates. Code qualification is `{qualification}`. Each earlier
execution retains its actual source; the final documentation/evidence commit
does not relabel those runs.

| Gate | Result | Actual execution |
| --- | --- | --- |
| JVM and native/client compilation | **1,116 JVM cases passed** | `1c26771c` |
| Focused native gameplay | **18/18 passed** | `3930a211`; 11 refinement cases, four Ice/Strength player/NPC matrices and three existing cases |
| Society absent | **9/9 passed** | `516c33a8`; player-only refinement cases and two player matrices |
| Targeted Python contracts | **134/134 passed** | `{qualification[:8]}`; includes strict native follow-up evidence rejection |
| Focused rendered gallery | **{gallery['checks']} checks / {gallery['screenshots']} PNGs** | `{qualification[:8]}`; four paid player casts, three development frames |
| Final development build | **Passed** | `{qualification[:8]}`; {overview_build_note} |

The actual first Guardian and Tempered Counter journeys begin with explicit
Master/job prerequisites and earn their first certificate through paid outcomes
and real encounter breaks. Later benefits and gallery scenes explicitly supply
completed certificates. Iron's captured follow-up uses native forward input and
actual melee reach; it retains the original counter time/range and damage guards.
The complete natural later-certificate journeys, full client/reconnect and
measured Shadow parity remain open. The two-family checks do not constitute a
fresh full-catalogue regression run.

The current addon is `{jar['name']}`, **{jar['size']:,} bytes**, SHA-256
`{jar['sha256']}`. This is a development candidate; release pins and the installed
pack retain their existing state. Original failed attempts, source transitions,
screenshots and invocation-only environment adjustments are preserved alongside
the passing results.

'''
overview.write_text(text.replace(anchor,section+anchor))
ice=repo/'powers/families/ice/status.md'
old='Native gameplay, rendering and regression acceptance for this new construction\nbranch remains pending until the dedicated current-source gates are recorded.'
assert old in ice.read_text()
ice.write_text(ice.read_text().replace(old,
'''The dedicated refinement gates now pass within their recorded scope: the first
Guardian is earned through real paid encounter outcomes; paid body/protection,
save/cleanup and selected player/NPC cases pass; actual guardian/pillar render
frames are verified. The exact source identities and explicit certificate
fixtures are recorded in [the continuation evidence](../../../docs/verification/monarch-refinements-20261206/README.md).
This does not certify the full family, every natural later research journey,
human visual acceptance or measured endgame balance.'''))
iron=repo/'powers/families/super_strength/status.md'
old='Implementation is written; this follow-up\'s native and rendered acceptance is\npending. The new earning cases supply only explicit Master/job prerequisites\nand then observe actual paid outcomes. Separate benefit cases explicitly seed\nthe three saved certificates and are not progression playthrough evidence. The\nfamily-wide planned techniques, Transcendence and Authority status above remain\npending.'
assert old in iron.read_text()
iron.write_text(iron.read_text().replace(old,
'''The dedicated refinement gates now pass within their recorded scope. The first
Tempered Counter is earned through actual paid guards across real encounters;
native ally protection, bounded Breach and cleanup are covered by separate
benefit cases. The rendered counter uses normal forward input and actual native
melee reach after genuine guard/reflection, with original range/lifetime and
damage checks retained. [The continuation evidence](../../../docs/verification/monarch-refinements-20261206/README.md)
keeps exact execution identities and explicit Master/job or completed-certificate
setup distinct. Later benefit cases and rendered scenes are not complete natural
progression playthroughs. The family-wide planned techniques, Transcendence,
Authority, full client acceptance and measured endgame balance remain pending.'''))
roadmap=repo/'docs/ROADMAP.md'
needle='in the continuation. The linked acceptance record separates that work from later Authorities, larger armies,'
assert needle in roadmap.read_text()
roadmap.write_text(roadmap.read_text().replace(needle,
'''in the continuation. Its [scoped native/rendered/build qualification](verification/monarch-refinements-20261206/README.md)
is now recorded with exact execution identities. The linked acceptance record
separates that work from later Authorities, larger armies,'''))
delta=subprocess.check_output(['git','diff','--name-only',qualification],cwd=repo,text=True).splitlines()
assert set(delta)=={'docs/MONARCH_NPC_OVERHAUL.md','docs/ROADMAP.md','powers/families/ice/status.md','powers/families/super_strength/status.md'},delta
write(target/'documentation-delta.json',{'qualification_commit':qualification,'tracked_changed_files':delta,
      'scope':'Only documentation changes follow qualification. New files are evidence under this directory; production, native/client/JVM tests, catalogue data and validators remain byte-identical to qualification.'})
write(target/'artifact-index.json',{'schema_version':1,'qualification_commit':qualification,
      'scope':'Every package file except this self-excluded index; exact stored bytes. Per-run indexes additionally preserve original uncompressed hashes.',
      'files':[{'path':str(p.relative_to(target)),'bytes':p.stat().st_size,'sha256':sha(p.read_bytes())}
               for p in sorted(target.rglob('*')) if p.is_file() and p!=target/'artifact-index.json']})
print(json.dumps({'evidence':str(target),'qualification':qualification,'artifact':str(jar_path),'jar':jar,
                  'fresh_build_jvm_cases':fresh_jvm,'files':sum(p.is_file() for p in target.rglob('*'))},indent=2))
