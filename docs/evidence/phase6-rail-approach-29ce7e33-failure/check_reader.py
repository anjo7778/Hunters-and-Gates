#!/usr/bin/env python3
"""Typed analysis-reader controls only; synthetic operands confer no runtime result."""
import copy
import hashlib
import json
from pathlib import Path

import inspect_admission_guide as reader

ROOT = Path(__file__).resolve().parent
ORIGINAL = Path('/dev/shm/phase6-ci-rail-protocol-0f659e43/originals/result.json')


def main():
    raw = ORIGINAL.read_bytes()
    assert hashlib.sha256(raw).hexdigest() == 'c763bca6df9b1b263f702e08561d81e88753a9f93516e6bbfdf551e663e5f40c'
    # Actual retained call identities/order are reused, while every new field below
    # is explicitly synthetic and lives only in this owned in-memory control.
    trace = copy.deepcopy(json.loads(raw)['native_rail_protocol_observation'])
    for event in trace['first_events'] + trace['last_events']:
        if event['kind'] == 'allow_packet_return':
            event['facts'].update(operand_capture_available=False, operand_omissions=-1,
                                  evaluated_operands={}, operand_order=[])
    selected = next(x for x in trace['last_events'] if x['call'] == 26 and x['kind'] == 'allow_packet_return')
    operands = {'server_cycle': '100', 'origin_stop_present': True, 'origin_platform_present': True,
                'destination_stop_present': True, 'destination_platform_present': True,
                'route_available': True, 'departure_cycle': '100', 'origin_ready': True,
                'distance_squared': 5000.0}
    selected['facts'].update(operand_capture_available=True, operand_omissions=0,
                             evaluated_operands=operands, operand_order=list(operands))
    trace.update(guide_context_limit=3, guide_contexts_dropped=0, guide_first_limit=2,
                 guide_last_limit=6, guide_plan_node_limit=32, admission_operand_limit=24)
    held = {'observation': 3, 'observation_nanos': '1003', 'phase': 'path_input',
            'waypoint_index': 0, 'path_size': 1, 'from': [1.0, 85.0, 1.0],
            'waypoint': [2.0, 85.0, 1.0], 'door_target': [2.5, 85.05, 1.0],
            'body': [.7, 85.0, .7, 1.3, 86.8, 1.3],
            'original_center_floor_supported': True, 'original_firm_footprint': True}
    empty = {**held, 'observation': 4, 'observation_nanos': '1004',
             'phase': 'invalidate_no_current_eligible_door', 'body': []}
    plan = {'observation': 1, 'path_size': 1, 'nodes_truncated': False,
            'nodes': [[2.0, 85.0, 1.0]], 'from': held['from'], 'door_target': held['door_target']}
    trace['guide_observations'] = [{'context': 3, 'session': 1, 'observations': 4,
        'state_transitions': 3, 'states_omitted': 0, 'first_states': [held], 'last_states': [empty],
        'latest_observation': empty, 'latest_nonnull_body_observation': held,
        'first_returned_plan': plan, 'last_returned_plan': plan,
        'invalidation_counts': {'invalidate_no_current_eligible_door': 1}}]
    controls = []
    details = reader.admission_details(trace)
    record = next(x for x in details if x['call'] == 26)
    assert record['captured_original_return_values'] == operands
    assert record['actual_operand_return_order'] == list(operands)
    controls.append('partial_original-return_values_and_order_preserved')
    assert 'door_multiplier' in record['keys_not_captured']
    assert 'first_false_operand' not in record and 'predicate_results' not in record
    controls.append('absent_later_operands_not_reconstructed_as_false')
    assert any(x['packet_scope'] == 'dismount' and x['original_boolean_result'] is True for x in details)
    controls.append('true_negative-car_result_remains_dismount_scope')
    guides = reader.guide_details(trace)
    assert guides[0]['latest_body_is_older_than_latest_row'] is True
    assert guides[0]['retained_original_guide']['latest_nonnull_body_observation']['observation'] == 3
    controls.append('bodyless_later_row_keeps_explicit_older_body_time')

    def refused(name, function):
        try:
            function()
        except ValueError:
            controls.append(name)
        else:
            raise AssertionError('Reader accepted invalid control: ' + name)

    bad = copy.deepcopy(trace)
    row = next(x for x in bad['last_events'] if x['call'] == 26 and x['kind'] == 'allow_packet_return')
    row['facts']['evaluated_operands']['distance_squared'] = True
    refused('boolean_is_not_a_distance_number', lambda: reader.admission_details(bad))
    bad = copy.deepcopy(trace)
    row = next(x for x in bad['last_events'] if x['call'] == 26 and x['kind'] == 'allow_packet_return')
    row['facts']['evaluated_operands']['server_cycle'] = 100
    refused('native_long_requires_exact_original_decimal_string', lambda: reader.admission_details(bad))
    bad = copy.deepcopy(trace)
    row = next(x for x in bad['last_events'] if x['call'] == 26 and x['kind'] == 'allow_packet_return')
    row['facts']['operand_order'].append('server_cycle')
    refused('duplicate_operand_order_rejected', lambda: reader.admission_details(bad))
    bad = copy.deepcopy(trace)
    bad['guide_observations'][0]['latest_nonnull_body_observation']['observation'] = 5
    refused('newer_invented_cached-body_ordinal_rejected', lambda: reader.guide_details(bad))
    bad = copy.deepcopy(trace)
    bad['guide_observations'] *= 4
    refused('over-cap_guide_contexts_rejected', lambda: reader.guide_details(bad))
    refused('original0f_report_cannot_be_promoted_to29ce', lambda: reader.inspect(ORIGINAL))
    assert ORIGINAL.read_bytes() == raw
    assert len(controls) == 10
    result = {'schema': 1, 'kind': 'analysis_reader_synthetic_controls', 'controls_passed': len(controls),
              'controls': controls, 'actual_original_report_untouched': reader.identity(raw),
              'reader': reader.identity((ROOT / 'inspect_admission_guide.py').read_bytes()),
              'baseline_reader': reader.identity((ROOT / 'inspect_original_protocol.py').read_bytes()),
              'scope': 'Pure Python analysis-reader controls only. New operands/guide rows are synthetic in-memory values. No actual29ce trace, JVM, native execution, strict gameplay acceptance or original mutation.'}
    (ROOT / 'reader-controls.json').write_text(json.dumps(result, indent=2) + '\n')
    print(json.dumps({'controls_passed': len(controls), 'scope': result['scope']}))


if __name__ == '__main__':
    main()
