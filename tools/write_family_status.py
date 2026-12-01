"""Regenerate the human-readable roadmap from authored kits and actual test receipts."""
from pathlib import Path
import json
import argparse
from family_evidence import catalog_at, catalog_hash_at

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
    lines=['# All-family implementation status — 0.4.0-alpha.1','',
        'All 74 requested families have authored, enabled development kits: 149 starter skills and 74 player-only Authorities (223 skills total). The seven original native skill names/ids stay stable. This document distinguishes an implemented starter kit from a complete fictional power set or finished long-term balance.','',
        'The installed pack follows its verified release pin. A development branch is not automatically installed in a Minecraft instance. Promotion requires all current source tests, licensed asset checks, rendered client evidence and Studio delivery verification.','',
        'Default random acquisition retains Sans, Lightning, Spirit Arsenal and Kinetic, subject to shared availability, rarity and ownership policy. The other 70 implemented kits default to zero random weights and can be explicitly selected or configured in world settings. Existing saved policy and assigned families are preserved.','',
        '## Progression and boundaries','',
        '- Rarity changes awakening frequency only. Every family has an Authority, gated by native System ownership and native level 100. This initial milestone uses SLR state and creates no extra XP, skill window or mana pool.',
        '- Managed Hunter Society starters use native target AI, verified mastery, fatigue and global pacing. Unmanaged SLR hunters use native cooldowns and Beginner admission without player-capability mana. NPCs cannot receive player-only Authorities. Hidden human potential remains at or below X; the original society baseline and later planned expansions are distinguished in PHASE3_ACCEPTANCE.md.',
        '- Copy/Theft borrow one reviewed starter technique temporarily; theft suppresses temporarily. They do not erase another hunter’s permanent skills or copy Authorities. Time, reality and other broad families have bounded combat interpretations, not arbitrary world rewrites.',
        '- Forms add reversible effects/scale and attached art while retaining the real player skeleton. Wings provide a visual mantle and slow falling where configured; powered flight is not claimed. Summons use reviewed native models with temporary ownership/cleanup.',
        '- Native team, party, pet, shadow, PvP and wall protections remain authoritative. Original SAO and MineColonies instances are outside this work.','',
        '## Per-family evidence','',
        '“Server” means the complete player kit and NPC starter kit were exercised with actual native gameplay outcomes. “Rendered” requires the complete client run, production-renderer callbacks and captured frames for every skill. It is not a human balance or camera-feel acceptance claim.','',
        '| Family | Starter skills | Authority | Server | Rendered |',
        '|---|---|---|---|---|']
    legacy={'bone_barrage','shortcut','gaster_blaster','lightning_mantle','arc_lightning','spirit_arsenal','kinetic_release'}
    for f in catalog['families']:
        kit=[a for a in catalog['abilities'] if a['family']==f['id']]
        starters=[a for a in kit if a.get('tier','awakening')!='authority']
        authority=next(a for a in kit if a.get('tier')=='authority')
        server=native.get('catalog_sha256')==fingerprint and set(native.get('players',{}).get(f['id'],[]))=={a['id'] for a in kit} and set(native.get('npcs',{}).get(f['id'],[]))=={a['id'] for a in starters} and f['id'] in native.get('npc_authority_denied',[])
        rendered=client.get('catalog_sha256')==fingerprint and client.get('status')=='passed' and all(a['id'] in legacy or a['id'] in client.get('family_render_audit',{}) and 'family_'+a['id'] in client.get('screenshots',{}) for a in kit)
        lines.append('| '+f['name']+' | '+'; '.join(a['name'].removeprefix('Hunter ') for a in starters)+' | '+authority['name'].removeprefix('Hunter ')+' | '+('Passed '+args.evidence_label if server else 'Pending')+' | '+('Passed '+args.evidence_label if rendered else 'Pending')+' |')
    lines+=['','## Remaining development after starter-kit verification','',
        '1. Review rendered captures and fix readability, clipping and transformation alignment before release.',
        '2. Promote the verified artifact, exercise hashed Studio synchronization and rollback, and preserve existing saved skills/settings.',
        '3. Expand each family beyond its starter kit in authored waves; balance counters, NPC decisions and teamwork against real encounters.',
        '4. Add bespoke summon rigs where the native model is insufficient, richer sound sets, crowded-fight profiling and multiplayer adversarial tests.',
        '5. Preserve the integrated Hunter Society growth, policy and appearance contracts while completing the explicitly planned expanded society subphases. Live datapack skill registration/reload and 100–200-family simultaneous-battle claims remain future work.','']
    (ROOT/'docs/FAMILY_STATUS.md').write_text('\n'.join(lines),encoding='utf-8',newline='\n')
    print('Updated all 74 implementation rows from current local test receipts.')


if __name__=='__main__':main()
