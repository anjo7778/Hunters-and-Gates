"""Scoped offline observations from an unchanged failed normal result.

This never changes or replaces the strict verifier. No final saved fleet or
missing receipt is synthesized; final-save/reopen requirements remain unproved.
"""
import hashlib
import json
from pathlib import Path
import subprocess
import sys

sys.dont_write_bytecode = True
ROOT = Path(__file__).resolve().parent
JOB = ROOT / 'normal-journeys'
REPO = ROOT.parent / 'phase7-dossier-guild-fixture-recovery'
BASE = '7adf219002cff76d2a66c2263a24d47625cc30bc'
SOURCE = '7601a7ccb14a9cfb22bfa9ae116a8c6868fb6660'
sys.path.insert(0, str(JOB / 'frozen-verifier-source/tools'))
import verify_modern_journeys as original
import verify_air_timetable as air

raw = (JOB / 'original-result.json').read_bytes()
r = json.loads(raw)
assert r['source_commit'] == SOURCE and r['status'] == 'failed'
assert r['watchdog']['total_limit_ms'] == 4_500_000
rows = []
tickets = set()

def check_wait(wait, leg=None):
    """Check recorded clock arithmetic, without a substitute saved-fleet input."""
    progress = wait['progress']
    assert len(progress) == wait['schedule_revalidations']
    entry, entry_tick = wait['entry_native_millis'], wait['entry_server_tick']
    quantum = wait['quantum_millis']
    assert quantum == 50 and wait['stall_wall_limit_millis'] == 240000
    assert wait['stop_grace_millis'] == 10000
    assert wait['budget_millis'] == ((wait['rotation_millis'] + wait['residual_millis'] + 49) // 50) * 50
    assert wait['budget_ticks'] * 50 == wait['budget_millis']
    assert wait['deadline_native_millis'] == entry + wait['budget_millis']
    previous_native, previous_tick, previous_wall = entry, entry_tick, 0
    last_advance_wall = 0
    maximum_wall_gap = 0
    for i, p in enumerate(progress):
        native, tick, wall = p['native_millis'], p['server_tick'], p['wall_elapsed_millis']
        assert previous_native <= native <= wait['deadline_native_millis'] and previous_tick <= tick
        assert previous_wall <= wall and (native - entry) % quantum == 0
        assert abs(native - entry - (tick - entry_tick) * quantum) <= quantum
        assert wall - last_advance_wall <= wait['stall_wall_limit_millis']
        if i == 0:
            assert (native, tick, wall) == (entry, entry_tick, 0)
        if native > previous_native:
            last_advance_wall = wall
        maximum_wall_gap = max(maximum_wall_gap, wall - previous_wall)
        if leg is not None:
            assert p['riding_native_vehicle'] == (leg['native_vehicle'] if i == len(progress) - 1 else '')
        else:
            assert p['riding_native_vehicle'] == ''
        previous_native, previous_tick, previous_wall = native, tick, wall
    if leg is not None:
        assert wait['boarded_native_vehicle'] == leg['native_vehicle']
        assert wait['boarded_native_millis'] == previous_native
        assert wait['boarded_server_tick'] == previous_tick
        assert leg['alighting']['native_vehicle'] == leg['native_vehicle']
        assert leg['alighting']['destination_platform'] == leg['destination_platform']
        frozen = [{k: v for k, v in x.items() if k != 'active_at_entry'} for x in wait['schedules']]
        final = [{k: v for k, v in x.items() if k != 'active_at_capture'} for x in wait['final_schedules']]
        assert frozen == final
    result = {'scope': 'Recorded native clock, schedule equality and actual boarding/alighting identity only; saved-fleet/reopen requirements not evaluated.',
              'policy': wait['policy'], 'progress_samples': len(progress), 'entry_server_tick': entry_tick,
              'last_server_tick': previous_tick, 'entry_native_millis': entry, 'last_native_millis': previous_native,
              'elapsed_native_millis': previous_native - entry, 'last_retained_wall_millis': previous_wall,
              'maximum_retained_poll_gap_millis': maximum_wall_gap,
              'budget_millis': wait['budget_millis'],
              'remaining_native_millis_at_last_retained_poll': wait['deadline_native_millis'] - previous_native,
              'clock_arithmetic_consistent': True, 'completion_observed': leg is not None}
    if wait['native_transport_mode'] == 'AIRPLANE':
        assert wait['fixture_total_limit_millis'] == wait['boarding_wall_limit_millis'] == 2700000
        assert wait['budget_millis'] <= 2700000
        args = (wait['origin_platform'], wait['destination_platform'], wait['native_route'])
        frozen, active, rotation = air._schedules(wait['schedules'], 'active_at_entry', *args)
        assert rotation == wait['rotation_millis']
        assert (active[0][1] if active else 0) == wait['residual_millis']
        known = {}
        air._fleet(wait['entry_fleet'], wait['schedules'], 'active_at_entry', known, compact=False)
        for p in progress:
            air._fleet(p['native_fleet'], wait['schedules'], None, known, compact=True)
        if leg is not None:
            final, final_active, _ = air._schedules(wait['final_schedules'], 'active_at_capture', *args)
            assert final == frozen
            fleet = air._fleet(wait['final_fleet'], wait['final_schedules'], 'active_at_capture', known, compact=False)
            body = fleet[leg['native_vehicle']]
            assert body['on_route'] and body['next_platform'] == wait['destination_platform']
            assert wait['native_route'] in (body['current_route'], body['next_route'])
        result.update({'original_air_schedule_and_fleet_subroutines': 'passed',
                       'observed_native_identities': len(known),
                       'boarding_wall_elapsed_millis': wait['boarding_wall_elapsed_millis'],
                       'wall_cap_millis': wait['boarding_wall_limit_millis']})
    return result

for name in ['bus', 'border_taxi', 'international_train', 'return_train', 'metro_transfer', 'passenger_flight']:
    receipt = r['journeys'][name + '_journey']
    ticket = original.uuid(receipt['ticket'], name + ' ticket')
    assert ticket not in tickets
    tickets.add(ticket)
    is_road = name in ('bus', 'border_taxi')
    key = 'fare' if is_road else 'paid'
    original.fare(receipt, key)
    row = {'name': name, 'ticket': ticket, 'fare': receipt[key], 'gold_before': receipt['gold_before'],
           'gold_after': receipt['gold_after'], 'original_fare_subroutine': 'passed', 'legs': []}
    if is_road:
        distance = original.samples(receipt['samples'], receipt['native_entity'], 'entity', 2, name, True)
        row.update({'original_samples_subroutine': 'passed', 'sample_count': len(receipt['samples']),
                    'sampled_distance_metres': distance, 'native_entity': receipt['native_entity'],
                    'native_vehicle': receipt['native_vehicle'], 'native_ticks': receipt['native_ticks'],
                    'route_preload_requests': receipt['route_corridor_preload_requests']})
        assert row['route_preload_requests'] == 0
    else:
        tx = r['ticket_transactions'][name]
        assert tx['new_player_tickets'] == [ticket]
        assert tx['gold_before'] == receipt['gold_before'] and tx['gold_after'] == receipt['gold_after']
        assert tx['origin'] == receipt['origin'] and tx['destination'] == receipt['destination']
        row['exact_transaction_ticket_and_wallet'] = True
        assert receipt['route_preload_requests'] == 0
        previous = receipt['origin']
        for i, leg in enumerate(receipt['legs']):
            assert leg['origin'] == previous
            previous = leg['destination']
            distance = original.samples(leg['samples'], leg['native_vehicle'], 'native_vehicle', 12, name)
            assert leg['samples'][-1]['arrived'] is True
            assert leg['door']['native_platform_validation'] is True
            assert leg['door']['native_model'] == leg['native_model']
            if leg['mode'] == 'FLIGHT':
                assert leg['maximum_altitude'] > 320
            row['legs'].append({'leg': i + 1, 'mode': leg['mode'], 'native_vehicle': leg['native_vehicle'],
                                'native_model': leg['native_model'], 'sample_count': len(leg['samples']),
                                'original_samples_subroutine': 'passed', 'sampled_distance_metres': distance,
                                'reported_travelled_metres': leg['travelled_metres'],
                                'maximum_altitude': leg['maximum_altitude'], 'countries': leg['countries'],
                                'native_door': leg['door'], 'native_alighting': leg['alighting'],
                                'wait_observations': check_wait(leg['native_wait'], leg)})
        assert previous == receipt['destination']
    rows.append(row)

charter = check_wait(r['native_waits']['private_charter'])
assert 'private_charter' not in r['ticket_transactions']
assert 'private_charter_journey' not in r['journeys']
charter.update({'available_offer_observed_in_retained_evidence': False, 'purchase_reached': False, 'boarding_reached': False,
                'scope_note': 'The fixture remained in charterOffer before refresh/buy/boarding. Individual failed offer reasons were not recorded; no cause is inferred.'})
decisions = r['native_journey_observations']['passenger_flight_leg1_boarding_decisions']
source_facts = {}
for name in ['CityFixtureWatchdog', 'RenderedModernTransitJourneys']:
    rel = 'addon/src/clientTest/java/com/huntersandgates/test/client/' + name + '.java'
    data = subprocess.check_output(['git', 'show', BASE + ':' + rel], cwd=REPO)
    source_facts[rel] = {'sha256': hashlib.sha256(data).hexdigest(),
                       'git_blob': subprocess.check_output(['git', 'rev-parse', BASE + ':' + rel], cwd=REPO, text=True).strip()}

out = {'schema_version': 1, 'source_commit': SOURCE, 'source_tree': 'c42c7a3448edbe1c2e4de04b6bac063128dcbfa9',
       'original_result_sha256': hashlib.sha256(raw).hexdigest(), 'full_normal_status': 'failed',
       'full_strict_validation': 'failed at original run status; no gate altered or bypassed',
       'scope': 'Scoped offline checks of existing receipts only; not full journey acceptance. Original fare, samples and AIR schedule/fleet subroutines remain unchanged. No final saved fleet or missing receipt synthesized.',
       'completed_journeys': rows, 'completed_fare_total': sum(x['fare'] for x in rows),
       'private_charter_availability': charter,
       'public_flight_boarding_context': {'total_decision_samples': decisions['observations_total'],
          'retained_decision_samples': len(decisions['history']),
          'all_retained_at_original_platform_pad': all(x['player'] == [-834.5, 75.0, -82.5] and 'mtr:platform' in x['below_player'] for x in decisions['history']),
          'retained_samples_span': [decisions['history'][0]['sample'], decisions['history'][-1]['sample']],
          'scope_note': 'Public boarding succeeded after these bounded recent observations. No charter boarding was reached; the mirrored-entry edge concern from the separate upstream failed run cannot be assigned as this failure cause.'},
       'source_facts': source_facts,
       'watchdog_semantics': 'Deadlines.nativeProgress replaces State.stepStart with observedAt only when the exact native clock advances. expire reports now-stepStart; therefore 547ms is the age since accepted native progress, not elapsed time since original step entry.',
       'unproved_requirements': ['complete charter purchase/boarding/travel', 'personal aircraft acquisitions and controlled flights',
          'final saved-fleet membership and exact same-world reopen', 'full strict normal and visual gallery acceptance'],
       'parser_sha256': hashlib.sha256(Path(__file__).read_bytes()).hexdigest()}
target = JOB / 'completed-receipts-review.json'
assert not target.exists()
target.write_text(json.dumps(out, indent=2) + '\n')
print(json.dumps({'output': str(target), 'completed_journeys': len(rows), 'completed_fare_total': out['completed_fare_total'],
                  'charter_progress_samples': charter['progress_samples'],
                  'charter_remaining_native_millis': charter['remaining_native_millis_at_last_retained_poll']}, indent=2))
