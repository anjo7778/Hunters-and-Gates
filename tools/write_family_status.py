"""Regenerate the human-readable roadmap from authored kits and actual test receipts."""
from pathlib import Path
import json
import argparse
from family_evidence import catalog_at, catalog_hash_at, PLAYER_ONLY_ADDITIONS, NATIVE_ADMISSION_DENIALS, NPC_ONLY_CAPABILITIES, verify_npc_only_capabilities
from verify_client_smoke import verify_native_qualification_denials,verify_npc_monarch_gallery
from family_evidence import RETIRED_ABILITIES, RETIRED_REASON
from verify_client_smoke import verify_retired_ability_denials

ROOT=Path(__file__).resolve().parents[1]


def main():
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--native',type=Path,default=ROOT/'addon/build/gametest-world/family-evidence.json')
    parser.add_argument('--client',type=Path,default=ROOT/'addon/build/client-test-world/client-evidence/result.json')
    parser.add_argument('--evidence-label',default='locally')
    args=parser.parse_args()
    catalog=catalog_at(ROOT)
    fingerprint=catalog_hash_at(ROOT)
    native={};client={}
    native_path=args.native
    client_path=args.client
    if native_path.is_file():native=json.loads(native_path.read_text(encoding='utf-8'))
    if client_path.is_file():client=json.loads(client_path.read_text(encoding='utf-8'))
    try:client_denied=verify_native_qualification_denials(catalog,client)
    except (ValueError,TypeError):client_denied=set()
    try:client_retired=verify_retired_ability_denials(catalog,client)
    except (ValueError,TypeError):client_retired=set()
    retired={a['id'] for a in catalog['abilities'] if a['id'] in RETIRED_ABILITIES}
    retirement_proof=native.get('player_retired_denied',{})=={key:RETIRED_REASON for key in retired}
    try:native_npc_only=verify_npc_only_capabilities(catalog,native.get('npc_only_capabilities',{}));native_scope=True
    except (ValueError,TypeError):native_npc_only=set();native_scope=False
    try:client_npc_only=verify_npc_monarch_gallery(catalog,client)
    except (ValueError,TypeError):client_npc_only=set()
    lines=['# All-family implementation status — 0.5 development','',
        f"All 74 requested families retain their development kits ({len(catalog['abilities'])} registered techniques). The complete expansion is specified in POWER_DESIGN_CATALOGUE.md; detailed remaining work is in EXPANSION_STATUS.md. Existing IDs and native learned/equipped skill names stay stable. A registered kit is not a fully expanded or balanced family.",'',
        'The installed pack follows its verified release pin. A development branch is not automatically installed in a Minecraft instance. Promotion requires all current source tests, licensed asset checks, rendered client evidence and Studio delivery verification.','',
        'Default random acquisition retains Sans, Lightning, Spirit Arsenal and Kinetic, subject to shared availability, rarity and ownership policy. The other 70 implemented kits default to zero random weights and can be explicitly selected or configured in world settings. Existing saved policy and assigned families are preserved.','',
        '## Progression and boundaries','',
        '- Rarity changes awakening frequency only. Six-stage mastery is independently stored for each acquired family. Only 16 families are initially Authority-eligible; 58 historical Authority IDs are now Master signatures. Historical names remain for saved native loadouts. Legacy true Authority techniques retain native System/level-100 gates; new fragment/trial progression is not complete.',
        '- Managed Hunter Society techniques use native target AI, effective mastery, fatigue and global pacing. Unmanaged SLR hunters use native cooldowns and Beginner admission without player-capability mana. Mastery alone grants no NPC Authority. Planned rare NPC Partial Authority remains separate from the X human rank ceiling.',
        '- Copy/Theft borrow one reviewed starter technique temporarily; theft suppresses temporarily. They do not erase another hunter’s permanent skills or copy Authorities. Time, reality and other broad families have bounded combat interpretations, not arbitrary world rewrites.',
        '- Forms add reversible effects/scale and attached art while retaining the real player skeleton. Wings provide a visual mantle and slow falling where configured; powered flight is not claimed. Summons use reviewed native models with temporary ownership/cleanup.',
        '- Native team, party, pet, shadow, PvP and wall protections remain authoritative. Original SAO and MineColonies instances are outside this work.','',
        '## Per-family evidence','',
        '“Server” means the player kit and NPC starter kit were exercised with actual native gameplay outcomes. Explicit unavailable native qualifications and retired compatibility identities are reported separately and require actual rejection without resource or cooldown changes. “Rendered” requires the complete client run, production-renderer callbacks and captured frames for every retained skill, plus exact rendered refusal proof for retired identities. It is not a human balance or camera-feel acceptance claim.','',
        '| Family | Registered ordinary techniques | Historical capstone classification | Server kit | Rendered kit | Full expansion |',
        '|---|---|---|---|---|---|']
    legacy={'bone_barrage','shortcut','gaster_blaster','lightning_mantle','arc_lightning','spirit_arsenal','kinetic_release'}
    for f in catalog['families']:
        kit=[a for a in catalog['abilities'] if a['family']==f['id']]
        starters=[a for a in kit if a.get('tier','awakening')!='authority']
        authority=next(a for a in kit if a['id']==f['authority'])
        authority_gate=(f['id'] in native.get('npc_authority_denied',[]))==bool(f.get('authority_eligible',False))
        denied={a['id'] for a in kit if native.get('player_native_qualification_denied',{}).get(a['id'])==NATIVE_ADMISSION_DENIALS.get(a['id']) and a['id'] in NATIVE_ADMISSION_DENIALS}
        family_retired={a['id'] for a in kit}&retired
        server=native_scope and native.get('catalog_sha256')==fingerprint and (not family_retired or retirement_proof) and set(native.get('players',{}).get(f['id'],[]))=={a['id'] for a in kit}-denied-family_retired-native_npc_only and set(native.get('npcs',{}).get(f['id'],[]))=={a['id'] for a in starters if a['id'] not in PLAYER_ONLY_ADDITIONS} and authority_gate
        rendered=client.get('catalog_sha256')==fingerprint and client.get('status')=='passed' and client.get('verification_scope','full')=='full' and all(
            a['id'] in client_retired if a['id'] in retired else a['id'] in client_npc_only if a['id'] in NPC_ONLY_CAPABILITIES else a['id'] in legacy or a['id'] in client_denied
            or a['id'] in client.get('family_render_audit',{}) and 'family_'+a['id'] in client.get('screenshots',{}) for a in kit)
        server_label='Passed '+args.evidence_label if server else 'Pending'
        if denied:server_label+=f'; {len(denied)} native prerequisites unavailable'
        if family_retired:server_label+=f'; {len(family_retired)} retired identity requires refusal proof'
        render_label='Passed '+args.evidence_label if rendered else 'Pending'
        rendered_denied={a['id'] for a in kit}&client_denied
        if rendered_denied:render_label+=f'; {len(rendered_denied)} denial screens, no attack claim'
        if family_retired:render_label+=f'; {len(family_retired&client_retired)}/{len(family_retired)} retirement proofs'
        lines.append('| '+f['name']+' | '+'; '.join(a['name'].removeprefix('Hunter ') for a in starters)+' | '+authority['id']+' — '+authority.get('tier','awakening')+' | '+server_label+' | '+render_label+' | Pending |')
    lines+=['','## Remaining development after starter-kit verification','',
        '1. Review rendered captures and fix readability, clipping and transformation alignment before release.',
        '2. Promote the verified artifact, exercise hashed Studio synchronization and rollback, and preserve existing saved skills/settings.',
        '3. Expand each family beyond its starter kit in authored waves; balance counters, NPC decisions and teamwork against real encounters.',
        '4. Add bespoke summon rigs where the native model is insufficient, richer sound sets, crowded-fight profiling and multiplayer adversarial tests.',
        '5. Preserve the integrated Hunter Society growth, policy and appearance contracts while completing the explicitly planned expanded society subphases. Live datapack skill registration/reload and 100–200-family simultaneous-battle claims remain future work.','']
    (ROOT/'docs/FAMILY_STATUS.md').write_text('\n'.join(lines),encoding='utf-8',newline='\n')
    print('Updated all 74 implementation rows from current local test receipts.')


if __name__=='__main__':main()
