"""Verify an explicitly selected Monarch render diagnostic without claiming full client acceptance."""
from copy import deepcopy
from pathlib import Path
import argparse
import hashlib
import json
import math
import struct

from family_evidence import (MONARCH_QUALIFICATION_ROOTS, NPC_ONLY_CAPABILITIES, verify_npc_only_capabilities,
                             verify_lineage_fixtures, verify_material_fixtures, verify_route_fixtures)
from verify_client_smoke import (CATALOG, CATALOG_SHA, verify_qualification_fixtures,
                                 verify_npc_monarch_gallery, verify_family_probes,verify_monarch_field_outcomes,
                                 verify_monarch_manifestation_frames)
from monarch_development_evidence import verify_monarch_development_frames

MONARCH_IDS=set(MONARCH_QUALIFICATION_ROOTS)|set(NPC_ONLY_CAPABILITIES)


def _verify_frame_image(evidence, name, frame):
    if frame.get('filename') != name + '.png':
        raise ValueError('Unexpected focused Monarch screenshot path: ' + name)
    raw = (evidence / frame['filename']).read_bytes()
    if (not 1000 <= len(raw) <= 4_000_000 or raw[:8] != b'\x89PNG\r\n\x1a\n'
            or hashlib.sha256(raw).hexdigest() != frame.get('sha256')):
        raise ValueError('Focused Monarch framebuffer must match its actual recorded PNG hash: ' + name)
    width, height = struct.unpack('>II', raw[16:24])
    if ((width, height) != (frame.get('width'), frame.get('height')) or width < 640 or height < 360
            or type(frame.get('sampled_colors')) is not int or frame['sampled_colors'] < 33
            or type(frame.get('world_frame')) is not int or frame['world_frame'] < 1):
        raise ValueError('Focused Monarch framebuffer is blank, too small or lacks an actual world frame: ' + name)


def verify(evidence: Path, expected='local', abilities=None):
    requested=set(MONARCH_IDS if abilities is None else abilities)
    if not requested or not requested<=MONARCH_IDS or abilities is not None and len(requested)!=len(abilities):
        raise ValueError('Focused Monarch verification requires explicit supported Monarch IDs.')
    result=json.loads((evidence/'result.json').read_text(encoding='utf-8'))
    selection=result.get('gallery_selection')
    if (result.get('schema')!=1 or result.get('status')!='focused_passed'
            or result.get('verification_scope')!='focused_gallery' or result.get('source_commit')!=expected
            or result.get('catalog_sha256')!=CATALOG_SHA
            or type(selection) is not list or set(selection)!=requested or len(selection)!=len(requested)):
        raise ValueError('Focused Monarch evidence must match the exact requested selection, source and catalog.')
    catalog={'abilities':[a for a in CATALOG['abilities'] if a['id'] in requested]}
    if len(catalog['abilities'])!=len(requested):raise ValueError('Requested Monarch technique is not in the actual catalog.')
    npc_only=verify_npc_only_capabilities(CATALOG,result.get('npc_only_capabilities',{})) & requested
    players=requested-npc_only
    casts=result.get('family_native_casts',[])
    if (type(casts) is not list or set(casts)!=players or len(casts)!=len(players)
            or type(result.get('family_gameplay')) is not dict or set(result['family_gameplay'])!=players
            or result.get('family_native_qualification_denied',{})!={}):
        raise ValueError('Every requested player Monarch must have a positive paid native cast; NPC adapters remain separate.')
    verify_qualification_fixtures(catalog,result)
    verify_lineage_fixtures(catalog,result.get('family_lineage_fixtures',{}),advanced=True)
    verify_material_fixtures(catalog,result.get('family_material_fixtures',{}))
    verify_route_fixtures(catalog,result.get('family_route_fixtures',{}))
    verify_family_probes(catalog,result)
    verify_monarch_field_outcomes(catalog,result)
    verify_monarch_manifestation_frames(catalog,result)
    development_frames = verify_monarch_development_frames(catalog,result,focused=True)
    scoped=deepcopy(result)
    scoped['npc_only_capabilities']={key:value for key,value in result['npc_only_capabilities'].items() if key in requested}
    verify_npc_monarch_gallery(catalog,scoped)
    screenshots=result.get('screenshots',{});audit=result.get('family_render_audit',{})
    for ability in catalog['abilities']:
        key=ability['id'];name=('npc_family_' if key in npc_only else 'family_')+key
        frame=screenshots.get(name,{})
        if frame.get('gui_hidden') is not True:
            raise ValueError('Focused Monarch world shots must hide the ordinary GUI for form assessment: '+key)
        if key in npc_only:
            dot=frame.get('native_actor_center_dot')
            if (frame.get('camera_focus_uuid')!=frame.get('caster_entity_uuid')
                    or frame.get('focused_camera_type')!='FIRST_PERSON'
                    or type(dot) not in (int,float) or not math.isfinite(dot) or not .98<=dot<=1.0001):
                raise ValueError('Focused NPC Monarch shots must center the actual native caster without the observer body: '+key)
        if not audit.get(key) or not any(type(part) is str and part.startswith(ability['family']+':') for part in audit[key]):
            raise ValueError('The actual production renderer must observe every requested Monarch source: '+key)
        if key in players:
            gameplay=result['family_gameplay'][key]
            if type(gameplay) is not dict:raise ValueError('Malformed actual player Monarch cast receipt: '+key)
            before=gameplay.get('mana_before');after=gameplay.get('mana_after')
            if (any(type(v) not in (int,float) or not math.isfinite(v) for v in (before,after))
                    or not 0<=after<before or gameplay.get('evolution_eligible') is not True):
                raise ValueError('Player Monarch capture requires its actual paid native mana and eligibility: '+key)
            for step in ability['operators']:
                if step['type']=='transformation' and 'scale' in step:
                    actual=frame.get('client_actor_scale');baseline=gameplay.get('base_scale')
                    if (any(type(v) not in (int,float) or not math.isfinite(v) or v<=0 for v in (actual,baseline))
                            or abs(actual-baseline*step['scale'])>.01):
                        raise ValueError('Monarch manifestation must render its actual synchronized body scale: '+key)
                if step['type']=='summon' and step.get('entity') not in result.get('family_native_models',{}).get(key,[]):
                    raise ValueError('Monarch summon must show its actual native body: '+key)
        _verify_frame_image(evidence,name,frame)
    for name in development_frames:
        _verify_frame_image(evidence,name,screenshots[name])
    return {'status':'pass','scope':'focused_monarch_gallery','selected_abilities':len(requested),
            'player_native_casts':len(players),'npc_native_casts':len(npc_only),'verified_ability_frames':len(requested),
            'verified_development_frames':len(development_frames),
            'complete_client_acceptance':False,'progression_playthrough':False,'human_visual_acceptance':False}


if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--evidence',type=Path,required=True)
    parser.add_argument('--source',default='local')
    parser.add_argument('--abilities',help='Comma-separated exact subset; default requires all 21 authored Monarch techniques.')
    args=parser.parse_args()
    print(json.dumps(verify(args.evidence,args.source,None if args.abilities is None else args.abilities.split(',')),indent=2))
