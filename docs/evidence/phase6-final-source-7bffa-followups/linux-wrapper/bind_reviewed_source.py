import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess

SPEC = json.loads(r'''{"ready":false,"reviewed_observer_sources":null}''')
CANONICAL = json.loads(r'''{".github/workflows/phase6-workshop-preflight.yml":{"git_blob":"b4e9bcbb5c2d70f9cb7c27092adfc56529ff8530","bytes":17435,"sha256":"962b89f1fbaa0417928bf0258f96d1857850eb5b78ca54f9ee53790f1d05f0a4"},"addon/build.gradle":{"git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3","bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29"},"tools/verify_npc_aegis_acquisition.py":{"git_blob":"fe7cf6a43dd9e29648e745dc4b0d015e19034b1c","bytes":24023,"sha256":"3c5622e40c4df6acd510a554e04f32d168eb72d6e8252ea25733685a8dd3fb94"},"tools/verify_god_acquisition.py":{"git_blob":"405dbc355ed605e84317968eeff733f3a09c7e4b","bytes":15558,"sha256":"cf3ca2fe6f66ebb198f3aba72004bfca197e7e70a23ebbb345d53d2de64f247f"},"tools/fetch_addon_dependencies.py":{"git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549","bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf"},"tools/compatibility.py":{"git_blob":"a0b8837c2bd983e88f77b5c51f0abb7febec9206","bytes":7475,"sha256":"b8145f755da03524b0d30846dd9c30f1d89467fad4e2f3b3a972d8d211c9ce9d"}}''')
if SPEC.get('ready') is not True:
    raise RuntimeError('UNLAUNCHED TEMPLATE: passive altar placement observer source review is pending')
reviewed = SPEC.get('reviewed_observer_sources')
if not isinstance(reviewed, dict) or not 1 <= len(reviewed) <= 16:
    raise RuntimeError('Expected one bounded, reviewed test-only source map')
commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip()
tree = subprocess.check_output(['git', 'rev-parse', 'HEAD^{tree}'], text=True).strip()
if not re.fullmatch(r'[0-9a-f]{40}', commit) or commit != os.environ['GITHUB_SHA'] or commit != os.environ['EXACT_SOURCE']:
    raise RuntimeError('Checkout must be the exact triggering diagnostic commit')
if not re.fullmatch(r'[0-9a-f]{40}', tree):
    raise RuntimeError('Missing exact checkout tree')
if subprocess.check_output(['git', 'status', '--porcelain', '--untracked-files=no'], text=True).strip():
    raise RuntimeError('Tracked source must be clean before original preparation')
def check(path, expected, observer=False):
    relative = PurePosixPath(path)
    if relative.is_absolute() or '..' in relative.parts or relative.as_posix() != path:
        raise RuntimeError('Noncanonical source path')
    if observer and not path.startswith(('addon/src/gameTest/', 'addon/src/nativeTestSupport/', 'addon/src/testSupport/')):
        raise RuntimeError('Passive observer must remain in test-only source/resources')
    source = Path(path)
    if not source.is_file() or source.is_symlink():
        raise RuntimeError('Missing or linked reviewed source')
    data = source.read_bytes()
    actual = {'git_blob': hashlib.sha1(b'blob ' + str(len(data)).encode('ascii') + b'\0' + data).hexdigest(),
              'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest()}
    if actual != expected:
        raise RuntimeError('Reviewed source bytes changed: ' + path)
    return actual
verified = {path: check(path, expected) for path, expected in CANONICAL.items()}
observations = {path: check(path, expected, True) for path, expected in reviewed.items()}
output = Path('test-results/phase6-preflight/npc-altar-source-binding.json')
output.parent.mkdir(parents=True, exist_ok=True)
receipt = {'schema': 1, 'status': 'source_binding_verified_before_native_execution',
           'source_commit': commit, 'source_tree': tree,
           'run_id': os.environ['GITHUB_RUN_ID'], 'run_attempt': os.environ['GITHUB_RUN_ATTEMPT'],
           'workflow': os.environ['GITHUB_WORKFLOW'], 'event': os.environ['GITHUB_EVENT_NAME'],
           'ref': os.environ['GITHUB_REF'], 'canonical_sources': verified,
           'reviewed_observer_sources': observations,
           'native_acceptance': False, 'scope': 'Binding only; original native and strict outcomes remain authoritative.'}
output.write_text(json.dumps(receipt, indent=2) + '\n', encoding='utf-8')
print(json.dumps(receipt, separators=(',', ':')))
