"""Verify unmodified actual class-browser PNGs and native save/rejoin observations."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import struct

ROLES = {
    'FIGHTER': 'sololeveling:fighter', 'TANKER': 'sololeveling:tanker',
    'MAGE': 'sololeveling:combat_mage', 'ASSASSIN': 'sololeveling:assassin',
    'RANGER': 'sololeveling:ranger', 'HEALER': 'sololeveling:support_mage',
}

ADVANCEMENT_CONTROLS = ('advancement_stale_rejected', 'advancement_draft_preserved',
                        'advancement_explicit_reload', 'advancement_resize_preserved')


def verify_advancement_controls(proof):
    if not isinstance(proof, dict) or any(proof.get(key) is not True for key in ADVANCEMENT_CONTROLS):
        raise ValueError('Actual owner conflict, draft preservation, explicit reload and resize evidence is required')


def verify(directory, source):
    directory = Path(directory)
    raw = (directory / 'result.json').read_bytes()
    report = json.loads(raw)
    if report.get('status') != 'passed' or report.get('verification_scope') != 'focused_hunter_classes' or report.get('source_commit') != source:
        raise ValueError('Expected a passed focused class result from the exact source')
    proof = report.get('native_hunter_classes', {})
    verify_advancement_controls(proof)
    if set(proof.get('roles', {})) != set(ROLES):
        raise ValueError('Missing native class observation')
    for role, native in ROLES.items():
        value = proof['roles'][role]
        if value.get('native_class') != native or value.get('no_independent_family') is not True or value.get('preview_preserved_native_class') is not True:
            raise ValueError('Class preview or acquisition changed the native owner')
    if any(proof.get(key) is not True for key in ('same_world_rejoined', 'original_native_state_restored',
                                               'advancement_creation_rules_applied', 'advancement_world_rules_applied',
                                               'all_saved_class_archives_preserved')):
        raise ValueError('Actual class save/rejoin and native restoration are required')
    if proof.get('saved_class') != ROLES['HEALER'] or proof.get('original_class') != 'sololeveling:none':
        raise ValueError('Unexpected original or saved native class')
    if not re.fullmatch('[0-9a-f-]{36}', proof.get('original_player', '')):
        raise ValueError('Missing real original player identity')
    shots = report.get('screenshots', {})
    expected = ['class_creation', *('class_' + role.lower() for role in ROLES), 'class_after_rejoin']
    if set(shots) != set(expected):
        raise ValueError('Every exact class frame is required, without missing or extra cases')
    frames = []
    previous = -1
    for name in expected:
        shot = shots[name]
        if shot.get('filename') != name + '.png' or shot.get('screen') != 'hunter_classes' or shot.get('widgets_in_bounds') is not True:
            raise ValueError('Missing actual native class screen or viewport bounds')
        png = (directory / (name + '.png')).read_bytes()
        digest = hashlib.sha256(png).hexdigest()
        if digest != shot.get('sha256') or png[:8] != b'\x89PNG\r\n\x1a\n' or png[12:16] != b'IHDR':
            raise ValueError('Actual PNG identity differs from the original capture')
        width, height = struct.unpack('!II', png[16:24])
        if (width, height) != (shot.get('width'), shot.get('height')) or width < 640 or height < 360 or shot.get('sampled_colors', 0) <= 32:
            raise ValueError('The original actual-frame dimensions/colors are not satisfied')
        if shot.get('gui_width', 0) < 320 or shot.get('gui_height', 0) < 240 or shot.get('render_frame', -1) <= previous:
            raise ValueError('Native viewport or chronological frame evidence is invalid')
        previous = shot['render_frame']
        role = 'FIGHTER' if name == 'class_creation' else 'HEALER' if name == 'class_after_rejoin' else name[len('class_'):].upper()
        if shot.get('selected_role') != role or shot.get('creation_draft') is not (name == 'class_creation'):
            raise ValueError('Class card identity differs from the requested actual frame')
        if shot.get('native_class') != ('creation' if name == 'class_creation' else ROLES[role]):
            raise ValueError('Native player class does not match the captured class screen')
        frames.append({'name': name, 'sha256': digest, 'width': width, 'height': height})
    return {'schema': 1, 'status': 'passed', 'source': source, 'qualification': False,
            'scope': 'Focused class UI/save-rejoin component only; full regression and release acceptance remain required',
            'result_sha256': hashlib.sha256(raw).hexdigest(), 'native_roles': ROLES, 'frames': frames}

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--source', required=True)
    parser.add_argument('--evidence', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    args = parser.parse_args()
    if not re.fullmatch('[0-9a-f]{40}', args.source):
        raise ValueError('An exact source commit is required')
    result = verify(args.evidence, args.source)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(json.dumps(result, indent=2) + '\n')
    print(json.dumps(result))

if __name__ == '__main__':
    main()
