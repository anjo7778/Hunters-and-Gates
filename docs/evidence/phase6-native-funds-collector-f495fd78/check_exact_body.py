"""Execute the exact workflow collector against focused retention boundaries.

This is a disposable Python-only evidence check, not a native acceptance gate.
"""
from pathlib import Path
import hashlib
import json
import os
import tempfile
import textwrap
import time

ROOT = Path('/home/agent/phase6-next-candidate')
OUT = Path('/home/agent/phase6-funds-collector-review')
WORKFLOW = ROOT / '.github/workflows/modern-world.yml'
ORIGINALS = Path('/home/agent/phase6-runtime-originals/funds-36cd006/original')
raw = WORKFLOW.read_bytes()
blob = hashlib.sha1(b'blob ' + str(len(raw)).encode() + b'\0' + raw).hexdigest()
assert blob == 'f495fd783966d49ecf7370ae989bd74f3d716033', blob
text = raw.decode()
marker = "          python - <<'PY'\n"
start = text.index(marker, text.index('mkdir -p addon/build/modern-native-evidence')) + len(marker)
end = text.index('          PY\n', start)
body = textwrap.dedent(text[start:end])
assert 'def retain_weapon_funds(' in body
code = compile(body, str(WORKFLOW) + ':embedded-funds-collector', 'exec')
expected = (ORIGINALS / 'funds-observations.log').read_bytes()
original_log = (ORIGINALS / 'native-command.log').read_bytes()
token = b'HG_NATIVE_WEAPON_FUNDS '
small = token + b'{"synthetic":true}\n'
results = []


def exact_line(length):
    assert length >= len(token) + 1
    return token + b'x' * (length - len(token) - 1) + b'\n'


def run(name, payload, expected_bytes, check, *, sparse_size=None):
    started = time.monotonic()
    with tempfile.TemporaryDirectory(prefix='case-', dir=OUT) as folder:
        work = Path(folder)
        destination = work / 'addon/build/modern-native-evidence'
        destination.mkdir(parents=True)
        source = work / 'addon/build/gametest-world/logs/latest.log'
        if payload is not None:
            source.parent.mkdir(parents=True)
            source.write_bytes(payload)
            if sparse_size is not None:
                with source.open('r+b') as stream:
                    stream.truncate(sparse_size)
        previous = Path.cwd()
        try:
            os.chdir(work)
            exec(code, {'__name__': '__main__'})
        finally:
            os.chdir(previous)
        report = json.loads((destination / 'weapon-funds-retention.json').read_text())
        profile = report['profiles']['full']
        absent = report['profiles']['without-society']
        output = destination / 'full-weapon-funds-observations.log'
        actual = output.read_bytes() if output.is_file() else b''
        assert actual == expected_bytes, (name, len(actual), len(expected_bytes))
        assert not absent['source_present'] and absent['scanned_bytes'] == 0
        assert not (destination / 'without-society-weapon-funds-observations.log').exists()
        assert profile['scanned_bytes'] <= 128 * 1024 * 1024
        assert profile['retained_bytes'] <= 256 * 1024 and profile['retained_lines'] <= 64
        check(profile)
        results.append({'case': name, 'status': 'passed', 'elapsed_seconds': round(time.monotonic() - started, 6),
                        'report': profile, 'retained_sha256': hashlib.sha256(actual).hexdigest()})


def require(**values):
    def check(report):
        for key, value in values.items():
            assert report[key] == value, (key, report[key], value)
    return check


run('actual-native-command-log', original_log, expected,
    require(source_present=True, matched_lines=21, retained_lines=21, retained_bytes=64412,
            oversized_matches_dropped=0, capacity_matches_dropped=0, scan_limit_reached=False))
run('source-absent', None, b'', require(source_present=False, scanned_bytes=0, retained_lines=0))
run('explicit-unavailable-kept-unchanged', b'HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE synthetic\n',
    b'HG_NATIVE_WEAPON_FUNDS_UNAVAILABLE synthetic\n', require(matched_lines=1, retained_lines=1))
run('exact-32768-byte-line', exact_line(32768), exact_line(32768),
    require(retained_lines=1, retained_bytes=32768, oversized_matches_dropped=0))
run('overlong-line-drained-next-line-preserved', exact_line(32769) + small, small,
    require(matched_lines=2, retained_lines=1, oversized_matches_dropped=1, partial_line_dropped=False))
run('line-count-cap', small * 65, small * 64,
    require(matched_lines=65, retained_lines=64, capacity_matches_dropped=1))
run('retained-byte-cap', exact_line(8192) * 33, exact_line(8192) * 32,
    require(matched_lines=33, retained_lines=32, retained_bytes=262144, capacity_matches_dropped=1))
run('complete-eof-without-lf', small[:-1], small[:-1],
    require(matched_lines=1, retained_lines=1, partial_line_dropped=False))
run('early-original-survives-long-suffix-and-scan-cap', expected, expected,
    require(matched_lines=21, retained_lines=21, retained_bytes=64412,
            scanned_bytes=134217728, partial_line_dropped=True, scan_limit_reached=True),
    sparse_size=134217728 + 128)

receipt = {
    'schema': 1,
    'scope': 'Focused execution of the actual canonical embedded funds collector; synthetic boundaries and original replay bytes, no native runtime or acceptance claim',
    'workflow': {'path': str(WORKFLOW), 'bytes': len(raw), 'git_blob': blob,
                 'sha256': hashlib.sha256(raw).hexdigest()},
    'embedded_body_sha256': hashlib.sha256(body.encode()).hexdigest(),
    'original_observations': {'bytes': len(expected), 'lines': len(expected.splitlines()),
                              'sha256': hashlib.sha256(expected).hexdigest()},
    'cases': results,
    'passed': len(results),
    'native_acceptance': False,
}
(OUT / 'review-receipt.json').write_text(json.dumps(receipt, indent=2) + '\n')
(OUT / 'exact-embedded-body.py').write_text(body)
print(json.dumps({'status': 'passed', 'cases': len(results), 'workflow_blob': blob,
                  'body_sha256': receipt['embedded_body_sha256'],
                  'receipt': str(OUT / 'review-receipt.json')}))
