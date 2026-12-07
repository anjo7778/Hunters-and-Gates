"""Strict final XML checks for isolated Citylife supplier components.

A pass is scoped component evidence only, not whole-city or release acceptance.
The workflow separately requires a fresh exact-source checkout, a successful
native process, original runtime profile, and a saved disposable world.
"""
import argparse
import hashlib
import json
import math
from pathlib import Path
import re
import xml.etree.ElementTree as ET


GROUPS = {
    'raw': (
        'developmentEngineerMinesSmeltsCraftsAndCollectsFiniteInputs',
        'onlyCurrentOwnedSupportedDemandCanRequestFiniteRawWork',
        'missingPaidCellNeedsItsExistingReplacementLaborGoldBeforeRawWork',
    ),
    'water': (
        'originalWaterDemandMinesItsMissingIronAndWaitsForNativeCooking',
    ),
    'workshop': (
        'benchRepairRequiresExactStockAttendanceAndFundingAcrossOriginalSave',
        'furnaceRepairDoesNotReplayDestroyedInventoryFuelOrCooking',
        'finishedHardwareIntakePaysItsActualSellerWithoutSupplierSelfSales',
        'nativeCallbackPopulatedFurnaceKeepsConsumedInputWithoutWorkCredit',
        'nonzeroNativeIntegerProcessStateCannotMasqueradeAsPristine',
        'survivingFurnaceAndForeignContainerAreNeverRewrittenOrCharged',
        'onlyOriginalPublicHardwareCanBeRecordedByTheFreshPolicy',
        'olderSupplierKeepsItsOriginalRepairContract',
        'destroyedSourceLockerHasNoHardwareBootstrapOrInventoryReplay',
        'missingTerminalAllowsOnlyInPersonFundedStockRecovery',
        'donatedStockBarrelUsesNativePlacementWithoutReplayingLostContents',
        'missingMiningToolRequiresCurrentReachableFiniteOreDemand',
    ),
}
MAX_XML = 1_048_576
SCOPE = 'citylife_supplier_components_only'


def selection(group):
    return '(?i)^(' + '|'.join(re.escape(name) for name in GROUPS[group]) + ')$'


def verify(path, group, source):
    if not re.fullmatch('[0-9a-f]{40}', source):
        raise ValueError('An exact Git commit SHA is required')
    if not path.is_file() or not 0 < path.stat().st_size <= MAX_XML:
        raise ValueError('Final native XML missing or oversized')
    raw = path.read_bytes()
    if not 0 < len(raw) <= MAX_XML or b'<!DOCTYPE' in raw.upper() or b'<!ENTITY' in raw.upper():
        raise ValueError('Invalid native report')
    root = ET.fromstring(raw)
    if root.tag != 'testsuite':
        raise ValueError('Unexpected native reporter root')
    suite = root[0] if len(root) == 1 and root[0].tag == 'testsuite' else root
    expected = {name.lower() for name in GROUPS[group]}
    cases = list(suite)
    if len(cases) != len(expected) or any(case.tag != 'testcase' for case in cases):
        raise ValueError('Missing, extra or malformed native test cases')
    if {case.get('name') for case in cases} != expected:
        raise ValueError('Wrong native selection or duplicate native case')
    for summary in (root,) if root is suite else (root, suite):
        for key, value in (('tests', len(expected)), ('failures', 0), ('errors', 0), ('skipped', 0)):
            if key in summary.attrib and summary.get(key) != str(value):
                raise ValueError('Native suite reports failed, skipped or missing cases')
    for case in cases:
        if case.get('classname') != 'huntersgates:empty' or len(case):
            raise ValueError('A native component failed, errored, skipped or used another template')
        elapsed = float(case.attrib.get('time', 'nan'))
        if not math.isfinite(elapsed) or elapsed < 0:
            raise ValueError('Invalid elapsed case time')
    return {'scope': SCOPE, 'source': source, 'group': group,
            'xml_sha256': hashlib.sha256(raw).hexdigest(), 'cases': sorted(expected)}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('group', choices=GROUPS)
    parser.add_argument('--filter', action='store_true')
    parser.add_argument('--xml', type=Path)
    parser.add_argument('--source')
    parser.add_argument('--receipt', type=Path)
    args = parser.parse_args()
    if args.filter:
        print(selection(args.group))
        return
    if args.xml is None or args.source is None or args.receipt is None:
        parser.error('Require final XML, exact source and receipt path')
    result = verify(args.xml, args.group, args.source)
    args.receipt.parent.mkdir(parents=True, exist_ok=True)
    args.receipt.write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(result))


if __name__ == '__main__':
    main()
