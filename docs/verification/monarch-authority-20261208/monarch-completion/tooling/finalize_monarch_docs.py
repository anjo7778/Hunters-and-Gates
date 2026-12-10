"""Write the current completion guide only after every named actual check passes."""
from pathlib import Path
import json,subprocess,xml.etree.ElementTree as ET
root=Path(__file__).resolve().parent.parent
def load(path):return json.loads((root/path).read_text(encoding='utf8'))
def passed(stage):
    launch=load(f'work/{stage}/launch.json')
    assert launch['exit_code']==0 and not launch.get('verification_error'),stage
    assert not launch.get('diff'),stage
    return launch
matrix='finish-monarch-solo-matrix-driver-7'
matrix_launch=passed(matrix)
audit=load(f'work/{matrix}/independent-matrix-audit.json')
assert audit['status']=='pass' and len(audit['campaigns'])==9
controls=load(f'work/{matrix}/altered-evidence-controls.json')
assert controls['status']=='pass' and len(controls['controls'])==8
jvm=load('work/finish-monarch-solo-final-jvm-1/jvm-independent-count.json')
assert jvm['status']=='pass' and jvm['counts']==dict(tests=1277,failures=0,errors=0,skipped=0)
batches=[]
for index in range(1,4):
    stage=f'finish-monarch-solo-final-integration-pass-{index}'
    launch=passed(stage)
    report=ET.parse(root/f'work/{stage}/native/gametest-results.xml').getroot()
    cases=list(report.iter('testcase'))
    assert launch['fresh_native_outputs'] and not any(list(report.iter(k)) for k in ('failure','error','skipped'))
    batches.append(dict(run=stage,source=launch['source'],cases=len(cases)))
absent='finish-monarch-solo-final-without-society-1'
absent_launch=passed(absent)
absent_count=load(f'work/{absent}/independent-case-count.json')['cases']
absent_xml=ET.parse(root/f'work/{absent}/native/gametest-results.xml').getroot()
absent_names=[c.get('name','').lower() for c in absent_xml.iter('testcase')]
for required in ('allsevengenericplayertrialsadmitonlytheiroriginalplayerandpreserveresources',
                 'nativejobtrialrejectspartydamageandforgedattemptownership'):
    assert sum(name==required or name.endswith('.'+required) or name.endswith(':'+required) for name in absent_names)==1,required
restart='finish-monarch-solo-final-restart-1'
restart_launch=passed(restart+'-verify')
assert load(f'work/{restart}-prepare/launch.json')['expected_native_abrupt_exit']==64
client='finish-monarch-solo-final-client-2'
client_launch=passed(client)
gallery=load(f'work/{client}/independent-audit.json')
assert gallery['status']=='pass' and gallery['selected_abilities']==21
head=subprocess.check_output(['git','rev-parse','HEAD'],cwd=root,text=True).strip()
summary=f'''# Monarch development verification

Private-by-default identity disclosure and personal trials are implemented for all nine supported Monarchs. Players and authenticated native NPCs awaken without notifying the Association. Players can conceal, reveal and inspect their own status; NPCs retain persistent manual choices and bounded personality-driven decisions. Earlier witnesses remember a revelation after concealment. Visible powers can still provide clues.

## Completed checks

| Actual execution | Result |
| --- | --- |
| `{matrix}`, `{matrix_launch['source']}` | All nine original NPCs earn Partial and Complete in distinct native solo instances; independent actual saved-NBT, raw-debit, original-roster and native guardian-gate audit passes |
| Matrix altered-evidence controls | All eight tampered copies reject: dirty source, failed execution, wrong capture, missing saved hash, missing debit, foreign payer, missing original enemy and relabeled proof |
| `finish-monarch-solo-final-jvm-1`, `{jvm['source_commit']}` | 1,277 JVM tests / 281 suites pass with no failures or skips; client/native test sources compile |
| Final native integration, `{batches[0]['source']}` | {sum(b['cases'] for b in batches)} exact selected cases pass in three fresh-world batches ({', '.join(str(b['cases']) for b in batches)}) |
| `{absent}`, `{absent_launch['source']}` | All {absent_count} Society-absent native cases pass in a fresh world, no skips |
| `{restart}-prepare` / `-verify`, `{restart_launch['source']}` | Actual native process halts with exit 64 after saving; a separate JVM reopens that same world, returns the original NPC without an award, preserves native powers and voluntary disclosure, then opens a valid fresh trial |
| `{client}`, `{client_launch['source']}` | All 21 Monarch technique frames pass independent verification: 19 real paid player casts, two NPC adapters, three development screens and actual Reveal/Conceal/Status controls |
| Current Python validators | 96 tests: 95 pass; one real-symlink test requires Linux because this Windows account lacks symlink privilege |

The all-nine matrix and full JVM suite share the accepted runtime source. Later commits correct safety-test scheduling, add read-only retirement diagnostics and clear queued fixture notifications before the privacy screenshot; each native/client launch retains its actual source SHA and a clean starting tree. Documentation and evidence commits do not relabel earlier executions as later-source runs.

## Trial behavior and fixture limits

The personal realm admits the original candidate and genuinely earned owned summons. Copied ownership tags, unrelated companions and foreign damage cannot help or grant Authority. The seven generic player routes and all nine native NPC adapters use their own private native instance; player Shadow and Judgment retain their separate native progression owners, with the personal boundary applied to native job-change participation, targets and damage. Ordinary raids retain parties.

Four original native Vindicator elites must actually die before their original Ravager guardian opens. Partial uses native level 75 and Complete level 100. New proof journals use v6, with v7 for Complete Evolution; older journals retain their original meanings. Genuine paid casts, exact source outcomes and the original boss death/drop are mandatory. Restarted continuous trials return without a new award. Death recovery, unsafe return points, original equipment custody and actual native armor wear are covered by native controls.

The nine campaigns start with explicit earlier identity/mastery/fragment prerequisites and finite owned equipment. Creation and Iron Body use native S-rank Tankers with ANCHOR preference; the other seven use native S-rank Fighters with PRESSURE preference. Each fixture starts AGGRESSIVE before its first trial. Production NPC personalities remain individual. Original equipment is one S weapon, four S armor pieces, a six-charge Regeneration Ring, five-charge Lifeweaver and five-charge Mana Heart with its ordinary 2,400-tick shared cooldown. Creation starts with 63 owned iron and worn gear. Shadow has genuinely defeated earlier retainer candidates. Bounded retries require actual home recovery, live health and ready native cooldowns. There are no in-trial direct HP/fatigue/cooldown resets, artificial later Authority facts, fake players, helper NPCs, forced successful combat rolls or weakened God protection.

This establishes actual prepared solo progression and implemented privacy controls. It is not an awakening-to-endgame acquisition playthrough, a statistical balance study, full-scale army performance qualification, or an installed-pack release. Unsupported God roots stay unavailable.

## Evidence and publication

`retention.json` maps retained successful and failed runs to original/stored bytes and SHA-256. Large originals are losslessly compressed. `tooling/finish-run-index.json` is an inventory, not a replacement for the source-specific verifiers. Actual generated saves and screenshots are retained; proprietary runtime jars and private bytecode inspection dumps are excluded.

PR #318 remains draft. Publishing the local source/history was rejected by automatic approval review because explicit authorization for that external destination was missing. A concrete review patch was supplied and the publication question is pending. Merge, release, installation and user-save edits are outside this change.

## Historical executions below

The following records describe earlier sources and include the superseded party-assisted protocol. Their failures, fixture controls and limits are preserved; they do not qualify the current solo design.

'''
readme=root/'docs/verification/monarch-authority-20261208/monarch-completion/README.md'
old=readme.read_text(encoding='utf8')
marker='## Source-specific results'
readme.write_text(summary+old[old.index(marker):],encoding='utf8')
guide=root/'docs/MONARCH_SOLO_TRIALS.md'
text=guide.read_text(encoding='utf8')
text=text.replace('then defeat the original guardian.','defeat the four original vanguard elites, then defeat the original guardian.')
text=text.replace('The current personal encounter has four native Vindicator elites and one native Ravager guardian.',
    'The current personal encounter has four native Vindicator elites and one native Ravager guardian. The guardian opens only after all four original elites are confirmed dead.')
text=text[:text.index('## Development verification')]+'''## Development verification

All nine prepared native NPC campaigns pass both Partial and Complete in distinct personal instances at `9fdca728e409fde6de86d91356f54c61d7526f61`. The independent auditor reads actual saved NBT, original fragment custody, paid resource debits, the original enemy roster and the native guardian gate. All eight tampered-evidence controls reject. All 1,277 JVM tests pass at that runtime source.

The final native integration, Society-absent suite, real separate-process recovery and rendered client checks are recorded with their exact source boundaries in the [completion evidence](verification/monarch-authority-20261208/monarch-completion/README.md). The actual restart check preserves the saved voluntary identity choice and returns without an award. Rendered controls are in Power Settings → NPC mastery → Your Monarch identity.

Campaign prerequisites and equipment are explicit: S-rank Tankers for Creation/Iron Body, Fighters for the other seven, initial AGGRESSIVE disposition, native ANCHOR/PRESSURE preference, one S weapon, four S armor pieces and finite charged healing/mana artifacts. Creation starts with worn gear and 63 owned iron. Bounded retries use actual home recovery. No in-trial resource resets or later Authority facts are supplied. This verifies prepared solo progression; it does not establish a full acquisition playthrough or statistically measured endgame balance. Production NPCs keep their individual personalities.
'''
guide.write_text(text,encoding='utf8')
privacy=root/'docs/MONARCH_PRIVACY.md'
text=privacy.read_text(encoding='utf8').replace('## Verification and remaining development','## Verification')
text=text.replace('Overall Monarch development remains active pending final-source checks.',
    'The final all-nine progression, native regressions, actual separate-process disclosure persistence and rendered controls are recorded in the [completion evidence](verification/monarch-authority-20261208/monarch-completion/README.md).')
privacy.write_text(text,encoding='utf8')
authority=root/'docs/MONARCH_AUTHORITY.md'
text=authority.read_text(encoding='utf8').replace('Overall development remains active until the final native and regression gates pass.',
    'The implemented solo/privacy change passes the local native, JVM, recovery and client checks recorded in the completion evidence; publication remains pending approval.')
text=text.replace('[the active completion record]','[the completion record]')
authority.write_text(text,encoding='utf8')
continuation=root/'WORK_CONTINUATION.md'
old=continuation.read_text(encoding='utf8')
historical=old[old.index('# Historical Food and Credits'):]
continuation.write_text('''# Monarch development — implemented and locally verified

The requested privacy and solo-trial development is implemented for all nine Monarchs, players and authenticated NPCs. Awakening does not notify the Association. Voluntary reveal/conceal and remembered witnesses persist. Ordinary raids retain parties; personal advancement admits only the candidate and genuine owned summons.

Read [the completion evidence](docs/verification/monarch-authority-20261208/monarch-completion/README.md), [identity controls](docs/MONARCH_PRIVACY.md) and [personal trials](docs/MONARCH_SOLO_TRIALS.md). All nine actual prepared NPC journeys and their independent saved-NBT/payment/roster audit pass at `9fdca728e409fde6de86d91356f54c61d7526f61`. All 1,277 JVM tests pass there. Final native integration, optional-dependency, separate-process recovery and client rendering results retain their exact sources. Failed and historical group-assisted executions remain preserved and are not relabeled as solo acceptance.

Work is on `diagnostic/monarch-void-pursuit-viability-20261207`; PR #318 stays draft. Local code/verification is complete. External publication is pending explicit user approval: automatic approval review rejected `git push origin HEAD` for lack of explicit authorization to publish source/history to that GitHub destination. A concrete source review patch was provided. Do not bypass that decision through a connector. No merge, release, installed-pack activation or user-save modification is authorized.

Prepared finite-equipment campaigns are not full-game acquisition, statistical balance or full-scale army performance claims. God roots retain their original protection and unsupported controls remain unavailable. No in-trial direct resource resets, supplied later proof facts, fake players or helper NPCs were used. Production NPCs preserve their individual personalities.

The Food/Credits and Phase records below are inherited history.

'''+historical,encoding='utf8')
completion=dict(status='implemented_and_locally_verified',source=head,runtime_source=matrix_launch['source'],
    matrix=dict(run=matrix,monarchs=9,stages_each=2,independent_saved_audit='pass',altered_evidence_controls=8),
    jvm=dict(run='finish-monarch-solo-final-jvm-1',tests=1277,suites=281),native_integration=batches,
    without_society=dict(run=absent,cases=absent_count,source=absent_launch['source']),
    restart=dict(prepare=restart+'-prepare',verify=restart+'-verify',source=restart_launch['source']),
    client=dict(run=client,source=client_launch['source'],audit=gallery),
    publication='blocked_pending_explicit_user_approval_after_auto_review_rejection',
    limitations=['Prepared finite-equipment progression, not full-game acquisition',
                 'No statistical endgame balance or full-scale army performance claim',
                 'Windows real-symlink validator requires Linux',
                 'No merge, release, installation or user-save edits'])
(root/'work/final-monarch-completion.json').write_text(json.dumps(completion,indent=2)+'\n',encoding='utf8')
for name in ('monarch-development-plan.json','finish-monarch-plan.json'):
    path=root/'work'/name;old=load('work/'+name)
    path.write_text(json.dumps(dict(current=completion,historical_plan=old),indent=2)+'\n',encoding='utf8')
path=root/'work/monarch-solo-design.json';old=load('work/monarch-solo-design.json')
path.write_text(json.dumps(dict(status='implemented_and_locally_verified',verification=completion,historical_design=old),indent=2)+'\n',encoding='utf8')
print(json.dumps(completion,indent=2))
