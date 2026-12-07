"""Closed schema-4 policy for a separate, explicitly selected parking pilot.

Release provenance is an input from the verified release/definition publisher.
It must be independent of the candidate JAR; this backend does not infer it from
a version or an archive's self-report and does not qualify native gameplay.
"""
from __future__ import annotations

from copy import deepcopy
import city_provider_inspector as provider

LEGACY = 'legacy'
PROFILE = 'native-city-parking'
DEFINITION_PATH = 'profiles/native-city-parking'
INSTANCE = 'MTS-Hunters-and-Gates-Native-City-Parking'
NAME = 'Hunters & Gates — Native City Parking'
ROOT_NAME = 'hunters-and-gates-native-city-parking'
REPOSITORY = 'anjo7778/Hunters-and-Gates'
CORE_VERSION = '0.6.0-alpha.5'
CORE_MAX_FILE = 20 * 1024 * 1024
ROOT_MARKER = 'native-profile.json'
ROOT_IDENTITY = {'schema': 1, 'profile': PROFILE, 'definition_path': DEFINITION_PATH,
                 'instance': INSTANCE}

# Original bytes from addon/modern-city-dependencies.lock.json. Project IDs are
# their real distributor namespaces. Tellus has no invented CurseForge ID.
REVIEWED_NATIVE_RUNTIME = [
    {'name': 'CityWorld', 'modId': 'cityworld', 'version': '7.3.1',
     'filename': 'cityworld-7.3.1-mc1.21.1.jar',
     'url': 'https://mediafilez.forgecdn.net/files/9787/798/cityworld-7.3.1-mc1.21.1.jar',
     'size': 2853534, 'sha256': '7997840cd9cd786730a665059cc59397d0f5a5d82aa486881d05fd5320cf2ada',
     'side': 'both', 'runtimeGroup': 'cities', 'projectID': 1648913, 'fileID': 9787798,
     'license': 'GPL-3.0-only', 'source': 'https://github.com/Sablednah/CityWorld-ReForged',
     'sourceRevision': '96353dc12247ed15cefcc4385f59e9b03e29149c'},
    {'name': 'Tellus', 'modId': 'tellus', 'version': '0.8.4',
     'filename': 'Tellus-neoforge-1.21.1-0.8.4.jar',
     'url': 'https://cdn.modrinth.com/data/tTcL5uOD/versions/RW0TPkvS/Tellus-neoforge-1.21.1-0.8.4.jar',
     'size': 21570241, 'sha256': '40ca366795e689f481e39a27cdab1aa4fef4e47de50585ee0cc0bd21b98adc3f',
     'side': 'both', 'runtimeGroup': 'cities', 'modrinthProjectID': 'tTcL5uOD', 'modrinthVersionID': 'RW0TPkvS',
     'license': 'LGPL-3.0-only', 'source': 'https://github.com/Yucareux/Tellus',
     'sourceRevision': 'c38a4d2f4d732056cdde79578920c8c66e4e189b'},
    {'name': 'Roads', 'modId': 'roads', 'version': '2.0.0',
     'filename': 'roads-neoforge-1.21.1-2.0.0.jar',
     'url': 'https://mediafilez.forgecdn.net/files/9238/373/roads-neoforge-1.21.1-2.0.0.jar',
     'size': 324573, 'sha256': '5c3d888244103ce70bc40331d18560b30f36a61df9a4265320d525e4e3eba48b',
     'side': 'both', 'runtimeGroup': 'cities', 'projectID': 1722866, 'fileID': 9238373,
     'license': 'All Rights Reserved',
     'distribution': 'Original CurseForge dependency only; creator welcomes modpacks through dependencies. No bundled/copied implementation or artwork.'},
]


def select(value):
    if value not in (LEGACY, PROFILE):
        raise ValueError('Unknown managed pack profile; select a reviewed profile explicitly.')
    return value


def _sha(value):
    return isinstance(value, str) and provider.SHA.fullmatch(value)


def _revision(value):
    return isinstance(value, str) and provider.REVISION.fullmatch(value)


def release_provenance(pin):
    """Match the separately locked release receipt, never the candidate metadata."""
    if not _revision(pin.get('sourceCommit')) or not _revision(pin.get('sourceTree')):
        raise ValueError('Native paired releases require exact independent source commit and tree.')
    expected = {'schema': 1, 'repository': REPOSITORY, 'tag': pin['tag'],
                'sourceCommit': pin['sourceCommit'], 'sourceTree': pin['sourceTree'],
                'asset': {'filename': pin['filename'], 'sha256': pin['sha256'], 'size': pin['size']}}
    actual = pin.get('releaseProvenance')
    if not isinstance(actual, dict) or provider.canonical(actual) != provider.canonical(expected):
        raise ValueError('Native artifact does not match its independently pinned release provenance.')


def _artifact(pin, *, mod_id, version, prefix, maximum, extra=()):
    keys = {'name', 'repository', 'modId', 'version', 'tag', 'filename', 'url',
            'sha256', 'size', 'side', 'sourceCommit', 'sourceTree', 'releaseProvenance'} | set(extra)
    tag, filename = prefix + '-v' + version, prefix + '-' + version + '.jar'
    if (not isinstance(pin, dict) or set(pin) != keys or pin.get('repository') != REPOSITORY
            or pin.get('modId') != mod_id or pin.get('version') != version
            or pin.get('tag') != tag or pin.get('filename') != filename
            or pin.get('url') != f'https://github.com/{REPOSITORY}/releases/download/{tag}/{filename}'
            or pin.get('side') != 'both' or not _sha(pin.get('sha256'))
            or type(pin.get('size')) is not int or not 0 < pin['size'] <= maximum
            or not isinstance(pin.get('name'), str) or not 0 < len(pin['name']) <= 128):
        raise ValueError('Unreviewed native paired artifact identity, release, or size.')
    release_provenance(pin)


def core_pin(pin):
    _artifact(pin, mod_id='huntersgates', version=CORE_VERSION, prefix='huntersgates', maximum=CORE_MAX_FILE)


def provider_pin(pin):
    _artifact(pin, mod_id=provider.MOD_ID, version=provider.VERSION,
              prefix='huntersgates-city-provider', maximum=provider.MAX_JAR, extra=('provenance',))
    expected = pin['provenance']
    provider._provenance_contract(expected)
    if (expected['source']['revision'] != pin['sourceCommit']
            or expected['source']['tree'] != pin['sourceTree']):
        raise ValueError('Provider source does not match its independent release provenance.')


def dependency(pin):
    if not isinstance(pin, dict) or not any(pin == accepted for accepted in REVIEWED_NATIVE_RUNTIME):
        raise ValueError('Unreviewed native city runtime; the exact original three dependencies are required.')


def validate_pair(record):
    core = record.get('first_party')
    if not isinstance(core, list) or len(core) != 1:
        raise ValueError('The native parking profile requires exactly one pinned core addon.')
    core_pin(core[0])
    extension = record.get('city_provider')
    provider_pin(extension)
    if (core[0]['sourceCommit'], core[0]['sourceTree']) != (extension['sourceCommit'], extension['sourceTree']):
        raise ValueError('Core and provider must be a verified pair from the same exact source commit and tree.')
    runtimes = record.get('native_runtime')
    if (not isinstance(runtimes, list) or len(runtimes) != 3
            or {entry.get('modId') for entry in runtimes if isinstance(entry, dict)} != {'cityworld', 'roads', 'tellus'}):
        raise ValueError('The initial native parking composition requires CityWorld, Roads and Tellus.')
    for pin in runtimes:
        dependency(pin)


def lock_policy(lock):
    if (lock.get('schema') != 4 or type(lock.get('schema')) is not int
            or lock.get('profile') != PROFILE or lock.get('definition_path') != DEFINITION_PATH
            or lock.get('minecraft') != '1.21.1' or lock.get('neoforge') != '21.1.259'):
        raise ValueError('Schema 4 is only the explicitly selected native-city-parking definition.')
    validate_pair(lock)


def identity(record, definition_commit):
    validate_pair(record)
    if not _revision(definition_commit):
        raise ValueError('Native profile requires a full immutable definition commit.')
    core, extension = record['first_party'][0], record['city_provider']
    return {'profile': PROFILE, 'definition_path': DEFINITION_PATH, 'definition_commit': definition_commit,
            'source_commit': core['sourceCommit'], 'source_tree': core['sourceTree'],
            'pair_sha256': provider.digest(provider.canonical({'core': core, 'provider': extension})),
            'native_runtime_sha256': provider.digest(provider.canonical(sorted(record['native_runtime'], key=lambda pin: pin['modId'])))}


def receipt(record):
    if (not isinstance(record, dict) or record.get('schema') != 2 or type(record.get('schema')) is not int
            or record.get('repository') != REPOSITORY or record.get('profile') != PROFILE
            or record.get('definition_path') != DEFINITION_PATH or not isinstance(record.get('files'), dict)
            or record.get('minecraft') != '1.21.1' or record.get('neoforge') != '21.1.259'
            or record.get('native_identity') != identity(record, record.get('commit'))):
        raise ValueError('Invalid native profile ownership or paired release identity.')
    for pin in [*record['first_party'], record['city_provider'], *record['native_runtime']]:
        if record['files'].get('mods/' + pin['filename']) != pin['sha256']:
            raise ValueError('Native profile ownership is missing an exact paired artifact or runtime.')


def journal_fields(record, commit):
    return {'profile': PROFILE, 'definition_path': DEFINITION_PATH,
            'target_identity': identity(record, commit)}


def pending_fields(journal):
    return {'profile': PROFILE, 'definition_path': DEFINITION_PATH,
            'pair_sha256': journal['target_identity']['pair_sha256']}


def journal(journal, pending=None):
    target = journal.get('target_identity')
    if (journal.get('profile') != PROFILE or journal.get('definition_path') != DEFINITION_PATH
            or not isinstance(target, dict) or set(target) != {'profile', 'definition_path', 'definition_commit',
                    'source_commit', 'source_tree', 'pair_sha256', 'native_runtime_sha256'}
            or target['profile'] != PROFILE or target['definition_path'] != DEFINITION_PATH
            or target['definition_commit'] != journal.get('commit')
            or not all(_revision(target[key]) for key in ('definition_commit', 'source_commit', 'source_tree'))
            or not all(_sha(target[key]) for key in ('pair_sha256', 'native_runtime_sha256'))):
        raise ValueError('Native recovery transaction has the wrong profile or paired source identity.')
    if pending is not None and any(pending.get(key) != value for key, value in pending_fields(journal).items()):
        raise ValueError('Native pending transaction does not match its paired source identity.')
    if journal.get('had_meta'):
        receipt(journal.get('previous'))


def record_fields(lock, commit):
    return {'schema': 2, 'profile': PROFILE, 'definition_path': DEFINITION_PATH,
            'native_identity': identity(lock, commit), 'city_provider': deepcopy(lock['city_provider']),
            'native_runtime': deepcopy(lock['native_runtime'])}


def immutable_pair(previous, desired):
    """A fixed release URL may not silently acquire different bytes/provenance."""
    for old, new in ((previous['first_party'][0], desired['first_party'][0]),
                     (previous['city_provider'], desired['city_provider'])):
        if old['url'] == new['url'] and provider.canonical(old) != provider.canonical(new):
            raise ValueError('An immutable native paired release changed without a new reviewed version.')
