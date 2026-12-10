"""Require the additional normally generated shop observation and real reopen.

The original construction verifier remains an independent mandatory gate. This
reader adds reservation/service exclusion; it does not certify a built project.
"""
from __future__ import annotations
import argparse
import hashlib
import json
from pathlib import Path
import re

FIELDS = {
    'schema', 'facility', 'template', 'society_present', 'deferred', 'land_ready',
    'service_ready', 'property_registered', 'business_registered', 'initial_cells',
    'superstructure_cells', 'native_chunks', 'block_sha256', 'plan_sha256',
}


def reservation(data: dict, society: bool) -> dict:
    row = data.get('development_reservation')
    if not isinstance(row, dict) or set(row) != FIELDS or type(row.get('schema')) is not int or row['schema'] != 1:
        raise ValueError('Missing exact native development reservation observation')
    if not re.fullmatch(r'f/[0-9]+/[0-9]+/shop/[0-9]+', row.get('facility', '')):
        raise ValueError('Observation must identify the original enrolled shop')
    flags = ['society_present', 'deferred', 'land_ready', 'service_ready', 'property_registered', 'business_registered']
    if any(type(row.get(key)) is not bool for key in flags):
        raise ValueError('Missing explicit native owner/admission observations')
    if row['society_present'] is not society or row['deferred'] is not society or row['service_ready'] is society:
        raise ValueError('Fresh shop policy or readiness disagrees with its actual optional owner')
    # InfrastructurePlan.Facility.municipalDevelopmentLot() admits both the
    # original development shop and its housing-infill successor. Frozen plans
    # retain their exact policy across reopen; neither policy grants a service.
    expected = ('modern_furnished_v4_development', 'modern_furnished_v5_housing_infill') if society else (
        'modern_furnished_v4_structural_repair',)
    if row['template'] not in expected:
        raise ValueError('Native shop template does not match its supported owner policy')
    if not row['land_ready'] or row['property_registered'] or row['business_registered']:
        raise ValueError('Native reservation cannot grant unfunded property or retail')
    if type(row['initial_cells']) is not int or not 1 <= row['initial_cells'] <= 8192:
        raise ValueError('Missing finite native foundation and access blocks')
    count = row['superstructure_cells']
    if type(count) is not int or (count != 0 if society else not 1 <= count <= 4096):
        raise ValueError('Deferred/complete geometry does not match the actual capability')
    chunks = row['native_chunks']
    if (not isinstance(chunks, list) or not 1 <= len(chunks) <= 4
            or any(not isinstance(c, list) or len(c) != 2 or any(type(v) is not int or abs(v) > 125000 for v in c) for c in chunks)
            or len({tuple(c) for c in chunks}) != len(chunks)):
        raise ValueError('Missing exact finite original shop chunks')
    for key in ['block_sha256', 'plan_sha256']:
        if not re.fullmatch('[0-9a-f]{64}', row.get(key, '')):
            raise ValueError('Missing native block or saved-plan identity')
    owners = [c for c in data.get('checks', []) if c.get('name') == 'existing_owners_and_final_native_grades_active']
    if len(owners) != 1 or owners[0].get('infrastructure') != row['plan_sha256']:
        raise ValueError('Shop does not belong to the original active infrastructure owner')
    return row


def verify(result: Path, source: str, society: bool = True, reopen: bool = False, original: Path | None = None):
    data = json.loads(result.read_text(encoding='utf-8'))
    if (data.get('source') != source or data.get('status') != 'passed'
            or data.get('native_stop_completed') is not True
            or data.get('mode') != ('reopen' if reopen else 'fresh')):
        raise ValueError('Missing source-matched successfully stopped native construction world')
    observed = reservation(data, society)
    if reopen:
        if original is None:
            raise ValueError('A real reopen needs its immutable original native observation')
        raw = original.read_bytes()
        before = json.loads(raw)
        if (before.get('source') != source or before.get('status') != 'passed'
                or before.get('native_stop_completed') is not True or before.get('mode') != 'fresh'
                or data.get('previous_result_sha256') != hashlib.sha256(raw).hexdigest()):
            raise ValueError('Reopen is not bound to the exact original successful fresh world')
        if reservation(before, society) != observed:
            raise ValueError('Shop geometry, policy or service admission changed across the real reopen')
    return observed


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('result', type=Path)
    parser.add_argument('--source', required=True)
    parser.add_argument('--without-society', action='store_true')
    parser.add_argument('--reopen', action='store_true')
    parser.add_argument('--original', type=Path)
    args = parser.parse_args()
    record = verify(args.result, args.source, not args.without_society, args.reopen, args.original)
    print('Verified normally generated shop reservation:', record['facility'], '; full construction journey remains separate')


if __name__ == '__main__':
    main()
