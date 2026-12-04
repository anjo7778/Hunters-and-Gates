import json, os, uuid
from pathlib import Path
p=Path(os.environ['DIAGNOSTIC_OUTPUT'])/'first-trial-arsenal-observation.json'
if not p.is_file() or p.is_symlink() or not 0<p.stat().st_size<=64*1024:
    raise SystemExit('Missing bounded original FirstTrial Arsenal observation.')
r=json.loads(p.read_bytes())
assert r['schema']==1 and r['kind']=='native_first_trial_arsenal_observation'
assert r['source_commit']==os.environ['EXACT_SOURCE']
assert r['test']=='firstTrialArsenalAcceptsTwelveNativeMeleeHitsAndThreeActualGuards'
assert r['native_run_directory']=='gametest-food-world' and r['profile']=='other'
assert r['room']==1 and r['advanced'] is False and r['full_acceptance'] is False
assert r['original_game_test_timeout']==1000 and r['original_scheduled_failure_delay']==990
assert r['native_full_dependency_chunks']==42 and r['observer_errors']==0
uuid.UUID(r['player'])
originals=r['original_duelists']
assert r['original_duelist_count']==len(originals)>0 and len(set(originals))==len(originals)
for identity in originals: uuid.UUID(identity)
assert r['first_row_limit']==16 and r['last_row_limit']==48
assert r['events_seen']>=r['retained_events']>0 and r['retained_events']==len(r['events'])<=64
assert r['dropped_events']==r['events_seen']-r['retained_events']
keys=('readiness_callbacks','ready_callbacks','owner_wait_callbacks','zero_tick_mob_wait_callbacks',
      'switch_window_calls','switch_window_ready','combo_requests','combo_accepted',
      'duelist_incoming_events','duelist_cancelled_incoming','duelist_post_events')
assert all(type(r[key]) is int and r[key]>=0 for key in keys)
assert r['readiness_callbacks']>0
assert r['readiness_callbacks']==r['ready_callbacks']+r['owner_wait_callbacks']+r['zero_tick_mob_wait_callbacks']
assert r['switch_window_calls']>=r['switch_window_ready']>=r['combo_requests']>=r['combo_accepted']
assert r['duelist_incoming_events']>=r['duelist_cancelled_incoming']
counts=r['event_counts']
expected={'original_readiness':'readiness_callbacks','original_switch_window_return':'switch_window_calls',
          'original_combo_request_return':'combo_requests','original_duelist_incoming':'duelist_incoming_events',
          'original_duelist_post':'duelist_post_events'}
assert set(counts)<=set(expected) and all(type(v) is int and v>0 for v in counts.values())
assert sum(counts.values())==r['events_seen']
assert all(counts.get(point,0)==r[key] for point,key in expected.items())
sequences=[row['sequence'] for row in r['events']]
assert sequences==sorted(set(sequences)) and all(0<n<=r['events_seen'] for n in sequences)
def actual_row(row):
    assert row['point'] in expected and row['player']['uuid']==r['player']
    assert all(body['uuid'] in originals for body in row['duelists'])
    if row['point']=='original_readiness':
        assert type(row['actual_owner_ticking']) is bool
        assert row['original_mob_stream_evaluated'] is row['actual_owner_ticking']
        if row['original_mob_stream_evaluated']:
            assert type(row['actual_any_zero_tick_mob']) is bool
        else:
            assert row.get('actual_any_zero_tick_mob') is None
        assert row['original_ready'] is (row['actual_owner_ticking'] and row.get('actual_any_zero_tick_mob') is False)
    elif row['point'] in ('original_switch_window_return','original_combo_request_return'):
        assert type(row['actual_result']) is bool and row['passed_target_is_original'] is True
        assert row['passed_target'] in originals
    else:
        assert row['damaged_original_body'] in originals
for row in r['events']: actual_row(row)
first=r['first_readiness_callback'];actual_row(first)
assert first['point']=='original_readiness' and first['callback']==1
ready=r.get('first_ready_callback')
if r['ready_callbacks']:
    actual_row(ready);assert ready['original_ready'] is True and 1<=ready['callback']<=r['readiness_callbacks']
else:
    assert ready is None
for key in ('first_duelist_post','last_duelist_post'):
    row=r.get(key)
    if r['duelist_post_events']:
        actual_row(row);assert row['point']=='original_duelist_post'
    else:
        assert row is None
assert r['final_player']['uuid']==r['player']
assert all(body['uuid'] in originals for body in r['final_original_duelists'])
print('Bounded original FirstTrial readiness, native combo returns and actual duelist damage retained; original XML and objectives remain authoritative.')
