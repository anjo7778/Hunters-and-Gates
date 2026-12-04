import ast, copy, hashlib, json, re
from pathlib import Path

OUT=Path(__file__).resolve().parent
CAND=Path('/dev/shm/phase6-rail-admission-guide-observation')
source=Path('/dev/shm/phase6-ranked-live-separation-independent-review/check_sources.py').read_text()
parsed=ast.parse(source)
helpers=ast.Module(body=[x for x in parsed.body if isinstance(x,ast.FunctionDef) and x.name in ('ident','apply_exact','reverse_exact_patch')],type_ignores=[])
exec(compile(helpers,'retained_exact_patch_helpers','exec'))
manifest=json.loads((CAND/'source-manifest.json').read_bytes())
before={};after={};facts=[]
for f in manifest['files']:
    p=f['path'];before[p]=(CAND/'baseline'/p).read_bytes();after[p]=(CAND/'candidate'/p).read_bytes()
    assert ident(before[p])==f['baseline'] and ident(after[p])==f['candidate']
    facts.append({'path':p,'baseline':ident(before[p]),'candidate':ident(after[p])})
patch=(CAND/'candidate.patch').read_bytes();assert ident(patch)==manifest['patch']
applied,hunks=apply_exact(patch,before);assert applied==after
reversed_,reverse_hunks=apply_exact(reverse_exact_patch(patch),after);assert reversed_==before and hunks==reverse_hunks
journey=next(p for p in before if p.endswith('RenderedModernTransitJourneys.java'))
new=after[journey].decode();old=before[journey].decode()
start=new.index("    /** The observer consumes only this call's already-held path/body/support facts. */")
end=new.index('    private boolean railReleaseMatches',start)
without=new[:start]+new[end:]
sites=re.findall(r'^ +observeRailGuide\(ride,leg,.*\);\n',without,re.M)
without=re.sub(r'^ +observeRailGuide\(ride,leg,.*\);\n','',without,flags=re.M)
old_cond='''        if(!leg.railApproachPath.isEmpty()&&(leg.railApproachPoint>=leg.railApproachPath.size()
                ||!onRailApproachSegment(mc.player.position(),leg.railApproachFrom,leg.railApproachPath.get(leg.railApproachPoint))))
            invalidateRailPath(leg);
'''
new_cond=old_cond.replace('))))\n', ')))){\n')+'        }\n'
assert new_cond in without;without=without.replace(new_cond,old_cond,1)
old_short='            if(!firm||!mc.player.onGround()){invalidateRailPath(leg);setRailWaitingCrouch(true);return false;}\n'
new_short='''            if(!firm||!mc.player.onGround()){
                invalidateRailPath(leg);setRailWaitingCrouch(true);return false;
            }
'''
assert new_short in without;without=without.replace(new_short,old_short,1)
assert without==old
assert len(sites)==11
mix=after[next(p for p in after if p.endswith('RailTicketAdmissionObservationMixin.java'))].decode()
operands=re.findall(r'admissionOperand\("([^"]+)"',mix)
assert len(operands)==len(set(operands))==18
assert mix.count('@WrapOperation(')==18
assert mix.count('require=1,allow=1)')==18
helper=after[next(p for p in after if p.endswith('RailPassengerProtocolObservation.java'))].decode()
assert 'OPERAND_LIMIT=24,GUIDE_CONTEXT_LIMIT=3,GUIDE_FIRST_LIMIT=2,GUIDE_LAST_LIMIT=6,GUIDE_PATH_LIMIT=32' in helper
assert 'CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024' in helper

assert ident(after[journey])['git_blob']=='69ee539cb66487dc453908b208e4a183b89d9d8b'
assert ident(after[next(p for p in after if p.endswith('RailTicketAdmissionObservationMixin.java'))])['git_blob']=='72436487192a08f1359043fcc698c80a9c5258bf'
prior=helper.replace(',latestBody=Map.of()', '')
prior=prior.replace('                if(body!=null)guide.latestBody=snapshot;\n','')
prior=prior.replace('                Map.entry("latest_nonnull_body_observation",guide.latestBody),\n','')
prior=prior.replace('Same-phase/waypoint inputs coalesce. Latest nonnull-body row is retained separately with its own observed time/phase; it is not a new sample at a later bodyless invalidation. No additional support/world/authority query.','Same-phase/waypoint inputs coalesce; latest actual body is retained. No additional support/world/authority query.')
assert ident(prior.encode())['git_blob']=='b191f904ae1cd7cef98085b05b5e98c8ac1cba63'
assert helper.count('guide.latestBody=snapshot;')==1
assert helper.index('if(body!=null)guide.latestBody=snapshot;') < helper.index('if(!key.equals(guide.key))')
states=[{'phase':'path_input','observation_nanos':'1','body':[1,2,3,4,5,6]}, {'phase':'path_input','observation_nanos':'2','body':[2,3,4,5,6,7]}, {'phase':'invalidate_no_current_eligible_door','observation_nanos':'3','body':[]}]
latest_body={}
for state_ in states:
    latest=state_
    if state_['body']: latest_body=state_
assert latest is states[2] and latest_body is states[1]
assert latest_body['observation_nanos']=='2' and latest_body['phase']=='path_input'

original=json.loads(Path('/dev/shm/phase6-ci-rail-protocol-0f659e43/originals/result.json').read_bytes())['native_rail_protocol_observation']
augmented=copy.deepcopy(original)
for event in augmented['first_events']+augmented['last_events']:
    if event['kind']=='allow_packet_return':
        row=event['facts'];row['evaluated_operands']={name:('-9223372036854775808' if 'platform' in name or 'route' in name or 'cycle' in name else 65536.12345678901) for name in operands}
        row['operand_order']=operands;row['operand_capture_available']=True;row['operand_omissions']=0
        row['operand_scope']='Original call returns in original order only. Absent operands were not captured; short-circuited operands remain unknown. No reconstructed re-evaluation.'
body=[65536.12345678901,65536.12345678901,-65536.12345678901,65536.723456789,65538.123456789,-65535.52345678901]
point=body[:3]
state={'observation':999999999999,'observation_nanos':'9223372036854775807','phase':'invalidate_final_point_or_segment_or_support',
    'waypoint_index':255,'path_size':256,'from':point,'waypoint':point,'door_target':point,'body':body,
    'original_center_floor_supported':True,'original_firm_footprint':False}
plan={'observation':999999999999,'path_size':256,'nodes':[point for _ in range(32)],'nodes_truncated':True,'from':point,'door_target':point}
guide={'context':16,'session':16,'observations':999999999999,'state_transitions':999999999999,'states_omitted':999999999999,
    'first_states':[state for _ in range(2)],'last_states':[state for _ in range(6)],'latest_observation':state,'latest_nonnull_body_observation':state,
    'first_returned_plan':plan,'last_returned_plan':plan,
    'invalidation_counts':{str(i)+'_invalidate_final_point_or_segment_or_support':999999999999 for i in range(16)}}
augmented['guide_observations']=[guide for _ in range(3)]
augmented.update(guide_context_limit=3,guide_contexts_dropped=999999999999,guide_first_limit=2,guide_last_limit=6,guide_plan_node_limit=32,
    guide_scope='Original returned path and actual guide branches only; compound branch labels do not identify an unrecorded operand. Same-phase/waypoint inputs coalesce. Latest nonnull-body row is retained separately with its own observed time/phase; it is not a new sample at a later bodyless invalidation. No additional support/world/authority query.',admission_operand_limit=24)
actual_bytes=len(json.dumps({'native_rail_protocol_observation':original},indent=2,ensure_ascii=False).encode())
stress_bytes=len(json.dumps({'native_rail_protocol_observation':augmented},indent=2,ensure_ascii=False).encode())
out={'schema':1,'source_files':facts,'patch':ident(patch),'strict_forward_reverse_hunks':hunks,'helper_only_reversal_to_prior_b191_exact':True,'latest_body_survives_same_phase_coalescence_and_bodyless_invalidation':True,
    'journey_reconstruction':{'observed_call_sites':len(sites),'new_helper_count':1,'format_only_if_blocks':2,
        'all_original_bytes_exact_after_only_those_removals':True,'observation_sites':[x.strip() for x in sites]},
    'admission_wrapper_source':{'operation_wrappers':18,'distinct_operand_labels':operands,'each_require_and_allow_exactly_one':True},
    'bounded_payload_control':{'actual_original_trace_pretty_bytes':actual_bytes,'retained_actual_trace_plus_3_maximum_guide_buffers_and_all_18_operands_on_6_returns_pretty_bytes':stress_bytes,
        'cap':131072,'below_cap':stress_bytes<=131072,
        'limits':'Python JSON sizing/schema control, not actual Gson/Java execution or a proof for every possible16-context/96-event payload. The unchanged cap fallback remains explicit.'},
    'limits':['No compilation, native run, extra original retrieval, source/ref or index mutation.','Operation target ABI/ordinal matching is independently owned by CI/native author; this source review verifies forwarding and order.']}
(OUT/'latest-body-checks.json').write_text(json.dumps(out,indent=2)+'\n')
print(json.dumps(out,indent=2))
