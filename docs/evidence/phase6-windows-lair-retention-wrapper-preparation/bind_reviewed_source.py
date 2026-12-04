import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import subprocess

SPEC = json.loads(r'''{"ready":false,"reviewed_correction_sources":null}''')
CANONICAL = json.loads(r'''{".github/workflows/phase6-workshop-preflight.yml":{"git_blob":"b4e9bcbb5c2d70f9cb7c27092adfc56529ff8530","bytes":17435,"sha256":"962b89f1fbaa0417928bf0258f96d1857850eb5b78ca54f9ee53790f1d05f0a4"},"addon/build.gradle":{"git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3","bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29"},"tools/verify_npc_aegis_acquisition.py":{"git_blob":"fe7cf6a43dd9e29648e745dc4b0d015e19034b1c","bytes":24023,"sha256":"3c5622e40c4df6acd510a554e04f32d168eb72d6e8252ea25733685a8dd3fb94"},"tools/verify_god_acquisition.py":{"git_blob":"405dbc355ed605e84317968eeff733f3a09c7e4b","bytes":15558,"sha256":"cf3ca2fe6f66ebb198f3aba72004bfca197e7e70a23ebbb345d53d2de64f247f"},"tools/fetch_addon_dependencies.py":{"git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549","bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf"},"tools/compatibility.py":{"git_blob":"a0b8837c2bd983e88f77b5c51f0abb7febec9206","bytes":7475,"sha256":"b8145f755da03524b0d30846dd9c30f1d89467fad4e2f3b3a972d8d211c9ce9d"}}''')
CORRECTION = json.loads(r'''{"addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyGodAcquisitionGameTests.java":{"git_blob":"c548a97404511d5f1ecc28c6c00846fc81d63260","bytes":75821,"sha256":"ba74e0115289ee561689b89168afc6efd343941388ddd9e13dbd79ce9bcb66cd"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeSocietyOriginalLairRetentionGameTests.java":{"git_blob":"a344e73f26b99f8367581d9a7eb521d31655a6ab","bytes":2015,"sha256":"c7dd9993475c2af7ad9ffbf00b285cf55fd5cfe609a65e2b86e3763581b2b490"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeOriginalLairRetentionPlugin.java":{"git_blob":"130ab77e03ce8ee01c3c63b49cba9c43ec54f1bd","bytes":1038,"sha256":"503f9ce46a06b9290c1463f943f8d539869e6453393e348029a5652b9fc43ba0"},"addon/src/gameTest/resources/huntersgates.game_test.original_lair_retention.mixins.json":{"git_blob":"f296cc31dd381707500a6f7abd2eaefb2ab124ca","bytes":323,"sha256":"85f701bb0841356d82ac49aef82253e7a9cbd7483caff0f3a93691adfe0dded2"},"addon/src/gameTest/resources/META-INF/neoforge.mods.toml":{"git_blob":"d77935f0d686ff0f1598fc3884906e591ee06212","bytes":1035,"sha256":"a9a6b98df657c56184c74fcd3beee18ba7207cf939acfe5b04cd27d2a5d0c4b0"}}''')
if SPEC.get('ready') is not True:
    raise RuntimeError('UNLAUNCHED TEMPLATE: final changed-source binding is pending')
reviewed = SPEC.get('reviewed_correction_sources')
if not isinstance(reviewed, dict) or len(reviewed) != 5 or reviewed != CORRECTION:
    raise RuntimeError('Exactly the five reviewed original-lair correction sources are required')
commit = subprocess.check_output(['git', 'rev-parse', 'HEAD'], text=True).strip()
tree = subprocess.check_output(['git', 'rev-parse', 'HEAD^{tree}'], text=True).strip()
if not re.fullmatch(r'[0-9a-f]{40}', commit) or commit != os.environ['GITHUB_SHA'] or commit != os.environ['EXACT_SOURCE']:
    raise RuntimeError('Checkout must be the exact triggering Windows diagnostic commit')
if not re.fullmatch(r'[0-9a-f]{40}', tree):
    raise RuntimeError('Missing exact checkout tree')
if subprocess.check_output(['git', 'status', '--porcelain', '--untracked-files=no'], text=True).strip():
    raise RuntimeError('Tracked source must be clean before original preparation')
def check(path, expected, correction=False):
    relative = PurePosixPath(path)
    if relative.is_absolute() or '..' in relative.parts or relative.as_posix() != path:
        raise RuntimeError('Noncanonical source path')
    if correction and not path.startswith('addon/src/gameTest/'):
        raise RuntimeError('The reviewed lair correction is GameTest-only')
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
changed = {path: check(path, expected, True) for path, expected in reviewed.items()}
output = Path('test-results/phase6-windows/npc-lair-source-binding.json')
output.parent.mkdir(parents=True, exist_ok=True)
receipt = {'schema': 1, 'status': 'source_binding_verified_before_native_execution',
           'source_commit': commit, 'source_tree': tree,
           'run_id': os.environ['GITHUB_RUN_ID'], 'run_attempt': os.environ['GITHUB_RUN_ATTEMPT'],
           'workflow': os.environ['GITHUB_WORKFLOW'], 'event': os.environ['GITHUB_EVENT_NAME'],
           'ref': os.environ['GITHUB_REF'], 'canonical_sources': verified,
           'reviewed_correction_sources': changed, 'native_acceptance': False,
           'scope': 'Binding only; one changed-source original Windows NPC task. No full qualification or prior-failure repair is inferred.'}
output.write_text(json.dumps(receipt, indent=2) + '\n', encoding='utf-8')
print(json.dumps(receipt, separators=(',', ':')))
