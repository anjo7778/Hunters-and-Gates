#!/usr/bin/env python3
"""Inspect retained original call returns; this reader grants no native acceptance."""
import argparse
import json
import math
from pathlib import Path
import re

from inspect_original_protocol import inspect as inspect_protocol, identity

SOURCE = '29ce7e33090949240800878d9f37411b203d1fcd'
TREE = 'c05fbe87ce2569eb10ac395782152b58cf8ad447'
BOOL_KEYS = {'origin_stop_present', 'origin_platform_present', 'destination_stop_present',
             'destination_platform_present', 'route_available', 'origin_ready'}
LONG_KEYS = {'server_cycle', 'departure_cycle', 'this_platform', 'required_origin_platform',
             'next_platform', 'required_destination_platform', 'this_route',
             'expected_this_route', 'next_route', 'expected_next_route'}
OPERANDS = BOOL_KEYS | LONG_KEYS | {'distance_squared', 'door_multiplier'}
PHASES = {'invalidate_no_current_eligible_door', 'invalidate_actor_or_door_changed',
          'invalidate_native_pad_release_guard', 'invalidate_path_exhausted_or_segment_drift',
          'invalidate_support_recovery', 'plan_return', 'invalidate_waypoint_or_goal_support',
          'invalidate_release_support_or_ground', 'waypoint_consumed',
          'invalidate_final_point_or_segment_or_support', 'path_input'}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, low, high, label):
    require(type(value) is int and low <= value <= high, label + ' is not an in-range integer')
    return value


def boolean(value, label):
    require(type(value) is bool, label + ' is not a boolean')
    return value


def signed_long(value, label):
    require(type(value) is str and re.fullmatch(r'-?(?:0|[1-9][0-9]*)', value), label + ' is not an exact decimal string')
    require(-(1 << 63) <= int(value) < (1 << 63), label + ' exceeds a signed Java long')
    return value


def scalar(value, label):
    require(value == 'nonfinite' or type(value) in (int, float) and math.isfinite(value),
            label + ' is not an original finite number/nonfinite marker')
    return value


def vector(value, size, label, empty=False):
    require(type(value) is list and (len(value) == size or empty and not value), label + ' has an invalid shape')
    for item in value:
        scalar(item, label)
    return value


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, 'Duplicate original JSON object key: ' + key)
        result[key] = value
    return result


def invalid_constant(value):
    raise ValueError('Non-JSON numeric constant in original bytes: ' + value)


def admission_details(trace):
    contexts = {row['id']: row for row in trace['contexts']}
    events = trace['first_events'] + trace['last_events']
    begins = {row['call']: row for row in events if row['kind'] == 'allow_packet_begin'}
    result = []
    for row in events:
        if row['kind'] != 'allow_packet_return':
            continue
        facts = row['facts']
        boolean(facts.get('returned_normally'), 'Admission returned_normally')
        if facts['returned_normally']:
            boolean(facts.get('original_boolean_result'), 'Admission original result')
        else:
            require('original_boolean_result' not in facts, 'Thrown admission must not invent a boolean return')
        available = boolean(facts.get('operand_capture_available'), 'Operand capture availability')
        omissions = integer(facts.get('operand_omissions'), -1, (1 << 31) - 1, 'Operand omissions')
        operands, order = facts.get('evaluated_operands'), facts.get('operand_order')
        require(type(operands) is dict and len(operands) <= 24, 'Operand object exceeds the frozen cap')
        require(type(order) is list and all(type(key) is str for key in order), 'Operand return order is missing')
        require(len(order) == len(set(order)) == len(operands) and set(order) == set(operands),
                'Operand order does not identify exactly the captured keys')
        require(set(operands) <= OPERANDS, 'Unrecognized operand in the frozen source schema')
        require((available and omissions >= 0) or (not available and omissions == -1 and not operands),
                'Operand availability/omission metadata is inconsistent')
        for name, value in operands.items():
            if name in BOOL_KEYS:
                boolean(value, name)
            elif name in LONG_KEYS:
                signed_long(value, name)
            elif name == 'door_multiplier':
                integer(value, -(1 << 31), (1 << 31) - 1, name)
            else:
                scalar(value, name)
        begin = begins.get(row['call'])
        if begin is not None:
            require(begin['context'] == row['context'] and begin['session'] == row['session'],
                    'Retained admission begin/return has different original scope')
        context = contexts.get(row['context'])
        car = begin['facts'].get('packet_car') if begin else None
        if car is not None:
            integer(car, -(1 << 31), (1 << 31) - 1, 'Original packet car')
        result.append({
            'call': row['call'], 'return_sequence': row['sequence'],
            'context': row['context'], 'session': row['session'],
            'context_retained': context is not None,
            'journey': context.get('journey') if context else None,
            'leg': context.get('leg') if context else None,
            'packet_scope': 'dismount' if car is not None and car < 0 else 'on_vehicle' if car is not None else 'begin_not_retained_or_payload_not_summarized',
            'original_returned_normally': facts['returned_normally'],
            'original_boolean_result': facts.get('original_boolean_result'),
            'operand_capture_available': available, 'operand_omissions': omissions,
            'actual_operand_return_order': order, 'captured_original_return_values': operands,
            'keys_not_captured': sorted(OPERANDS - set(operands)),
            'meaning': 'Exact captured returns only. Missing values remain unobserved. No authority requery, fabricated predicate result, or wire-packet association is performed.'
        })
    return result


def validate_guide_row(row, observations, label, needs_body=False):
    require(type(row) is dict, label + ' is not an object')
    if not row:
        return
    integer(row.get('observation'), 1, observations, label + ' observation')
    signed_long(row.get('observation_nanos'), label + ' passive nanos')
    require(row.get('phase') in PHASES, label + ' has an unknown original phase')
    size = integer(row.get('path_size'), 0, (1 << 31) - 1, label + ' path size')
    integer(row.get('waypoint_index'), 0, (1 << 31) - 1, label + ' waypoint index')
    for key in ('from', 'waypoint', 'door_target'):
        vector(row.get(key), 3, label + ' ' + key, empty=True)
    body = vector(row.get('body'), 6, label + ' body', empty=not needs_body)
    if needs_body:
        require(len(body) == 6, label + ' does not retain a nonnull body')
    for key in ('original_center_floor_supported', 'original_firm_footprint'):
        if key in row:
            boolean(row[key], label + ' ' + key)


def validate_plan(plan, observations, label):
    require(type(plan) is dict, label + ' is not an object')
    if not plan:
        return
    integer(plan.get('observation'), 1, observations, label + ' observation')
    size = integer(plan.get('path_size'), 0, (1 << 31) - 1, label + ' path size')
    require(type(plan.get('nodes')) is list and len(plan['nodes']) == min(size, 32), label + ' node count is inconsistent')
    require(type(plan.get('nodes_truncated')) is bool and plan['nodes_truncated'] == (size > 32), label + ' truncation flag is inconsistent')
    for node in plan['nodes']:
        vector(node, 3, label + ' node')
    for key in ('from', 'door_target'):
        vector(plan.get(key), 3, label + ' ' + key, empty=True)


def guide_details(trace):
    for key, value in [('guide_context_limit', 3), ('guide_first_limit', 2),
                       ('guide_last_limit', 6), ('guide_plan_node_limit', 32), ('admission_operand_limit', 24)]:
        require(type(trace.get(key)) is int and trace[key] == value, 'Unexpected frozen producer bound: ' + key)
    integer(trace.get('guide_contexts_dropped'), 0, (1 << 63) - 1, 'Dropped guide contexts')
    guides = trace.get('guide_observations')
    require(type(guides) is list and len(guides) <= 3, 'Guide contexts exceed the frozen cap')
    contexts = {row['id']: row for row in trace['contexts']}
    seen, results = set(), []
    for guide in guides:
        require(type(guide) is dict, 'Guide is not an object')
        context_id = integer(guide.get('context'), 1, (1 << 63) - 1, 'Guide context')
        integer(guide.get('session'), 1, (1 << 63) - 1, 'Guide session')
        require(context_id not in seen, 'Duplicate retained guide context')
        seen.add(context_id)
        count = integer(guide.get('observations'), 1, (1 << 63) - 1, 'Guide observations')
        integer(guide.get('state_transitions'), 0, count, 'Guide state transitions')
        integer(guide.get('states_omitted'), 0, (1 << 63) - 1, 'Guide states omitted')
        for name, bound in [('first_states', 2), ('last_states', 6)]:
            rows = guide.get(name)
            require(type(rows) is list and len(rows) <= bound, 'Guide row window exceeds bound: ' + name)
            for row in rows:
                validate_guide_row(row, count, name)
        latest, body = guide.get('latest_observation'), guide.get('latest_nonnull_body_observation')
        validate_guide_row(latest, count, 'latest_observation')
        validate_guide_row(body, count, 'latest_nonnull_body_observation', needs_body=True)
        if latest and body:
            require(body['observation'] <= latest['observation'], 'Cached body is newer than the latest original guide row')
        for key in ('first_returned_plan', 'last_returned_plan'):
            validate_plan(guide.get(key), count, key)
        counts = guide.get('invalidation_counts')
        require(type(counts) is dict and len(counts) <= 16, 'Invalidation counter object exceeds bound')
        for phase, value in counts.items():
            require(phase in PHASES and phase.startswith('invalidate_'), 'Unknown invalidation branch')
            integer(value, 1, count, 'Invalidation count')
        context = contexts.get(context_id)
        if context:
            require(context['session'] == guide['session'], 'Guide and retained original context sessions differ')
        results.append({'context': context_id, 'context_retained': context is not None,
                        'journey': context.get('journey') if context else None,
                        'leg': context.get('leg') if context else None,
                        'retained_original_guide': guide,
                        'latest_body_is_older_than_latest_row': bool(latest and body and body['observation'] < latest['observation']),
                        'meaning': 'Cached original guide facts only. Older body time/phase are retained explicitly; compound invalidation labels do not identify an unrecorded constituent.'})
    return results


def inspect(path):
    raw = path.read_bytes()
    require(len(raw) <= 16 * 1024 * 1024, 'Original report exceeds explicit16MiB analysis bound')
    original = json.loads(raw, object_pairs_hook=unique_object, parse_constant=invalid_constant)
    require(original.get('source_commit') == SOURCE, 'Original source is not exact29ce')
    summary = inspect_protocol(path, SOURCE)
    summary['kind'] = 'derived_original_rail_admission_and_guide_analysis'
    summary['tested_tree'] = TREE
    trace = original.get('native_rail_protocol_observation')
    if not isinstance(trace, dict) or trace.get('output_cap_exceeded') or trace.get('observer_snapshot_unavailable'):
        summary['admission_and_guide_scope'] = 'No complete retained observer snapshot; no absent-call/operand inference.'
        return summary
    summary['protocol']['producer_metadata'].pop('guide_observations', None)
    summary['actual_admission_returns'] = admission_details(trace)
    summary['actual_guide_snapshots'] = guide_details(trace)
    summary['analysis_limits'] = [
        'The original report identity/status and unchanged strict verifier remain authoritative. This analysis never grants gameplay acceptance.',
        'Operand return order is original captured order, not JSON object iteration order or a reconstructed authority evaluation.',
        'Skipped, omitted, errored or unretained values are not false predicates. No individual prior-run cause is inferred.',
        'A true original car-negative result permits dismount and does not prove boarding; car-zero admission does not itself prove later simulator registration.',
        'Guide counters/first-tail windows and32-node plans are finite. The last nonnull body retains its own earlier time/phase and is not a terminal physical sample.',
        'Passive nanoseconds do not change, widen or substitute for the original native or fixture limits.'
    ]
    return summary


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('result', type=Path)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    args.output.write_text(json.dumps(inspect(args.result), indent=2) + '\n')
