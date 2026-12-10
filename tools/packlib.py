"""Verified, source-only pack definitions and sandbox-scoped synchronization (stdlib)."""
from __future__ import annotations
from contextlib import contextmanager
from pathlib import Path, PurePosixPath
from urllib.parse import urlparse
from urllib.request import Request, build_opener, HTTPRedirectHandler
import hashlib
import io
import json
import os
import re
import shutil
import stat
import tempfile
import time
import tomllib
import uuid
import zipfile
import native_city_profile as native

MAX_FILE = 128 * 1024 * 1024
HEX = re.compile(r'[a-f0-9]{64}\Z')
CURSEFORGE_HOSTS = {'edge.forgecdn.net', 'mediafilez.forgecdn.net', 'media.forgecdn.net'}
MODRINTH_HOSTS = {'cdn.modrinth.com'}
FIRST_PARTY_HOSTS = {'github.com', 'release-assets.githubusercontent.com'}
HOSTS = CURSEFORGE_HOSTS | MODRINTH_HOSTS | FIRST_PARTY_HOSTS | {'maven.neoforged.net', 'codeload.github.com', 'api.github.com'}
FIRST_PARTY_REPOSITORY = 'anjo7778/Hunters-and-Gates'
FIRST_PARTY_MOD_ID = 'huntersgates'
# External runtimes are a reviewed, closed set. Their project IDs identify the
# same optional development dependencies; they are not invented CurseForge file
# IDs and are never emitted into the CurseForge manifest.
RUNTIME_GROUPS = {269024: 'cities', 266707: 'transport', 658286: 'transport', 388908: 'transport', 472521: 'currency'}
REVIEWED_EXTERNAL_RUNTIME = {
    658286: {
        'name': 'Automobility', 'projectID': 658286,
        'filename': 'automobility-0.5.0.b+1.21.1-neoforge-hg1.jar',
        'url': 'https://github.com/FoundationGames/Automobility/releases/download/0.5.0.b%2B1.21.1/automobility-0.5.0.b%2B1.21.1-neoforge.jar',
        'sha256': 'ae7a75534e968067307d3dd8398a0c102777ae967b8c8be5b2b9d418a631404e',
        'size': 1238327, 'side': 'both', 'runtimeGroup': 'transport',
        'source': 'https://github.com/FoundationGames/Automobility/releases/tag/0.5.0.b%2B1.21.1',
        'sourceArtifact': {
            'name': 'Automobility', 'filename': 'automobility-0.5.0.b+1.21.1-neoforge.jar',
            'url': 'https://github.com/FoundationGames/Automobility/releases/download/0.5.0.b%2B1.21.1/automobility-0.5.0.b%2B1.21.1-neoforge.jar',
            'sha256': '06f66575d4451cf003ff44ab52cf0f825d0ced7f0b250bcb037f143115a0a1a5',
            'size': 1238335,
        },
        'compatibilityPatch': 'automobility-client-entity-mixin-v1',
    },
    388908: {
        'name': 'Simple Planes', 'projectID': 388908,
        'filename': 'simpleplanes-1.21.1-5.3.9.jar',
        'url': 'https://cdn.modrinth.com/data/74piZbBF/versions/tGW6Zlf9/simpleplanes-1.21.1-5.3.9.jar',
        'sha256': '7ca65668773f3d3f0a2954691f1ed859cb346c3e1ecad7cd85c6c9244500a8b1',
        'size': 904148, 'side': 'both', 'runtimeGroup': 'transport',
        'source': 'https://modrinth.com/mod/simple-planes/version/tGW6Zlf9',
        'sourceRepository': 'https://github.com/przemykomo/simple-planes',
        'sourceCommit': '3b1617cbdd6a88c645f9af6fb1ebad6714fbc798', 'license': 'LGPL-3.0',
        'modrinthProjectID': '74piZbBF', 'modrinthVersionID': 'tGW6Zlf9',
    },
    472521: {
        'name': "Lightman's Currency", 'projectID': 472521,
        'filename': 'lightmanscurrency-1.21-2.3.0.6.jar',
        'url': 'https://cdn.modrinth.com/data/wvMc8AJt/versions/XMHRtEIk/lightmanscurrency-1.21-2.3.0.6.jar',
        'sha256': 'eab499cef7a837020e16ce61493ff07d15fd5b43e54e18a77bfa6c4ffcea05f4',
        'size': 8073221, 'side': 'both', 'runtimeGroup': 'currency',
        'source': 'https://modrinth.com/mod/lightmans-currency/version/XMHRtEIk',
        'sourceRepository': 'https://github.com/Lightman314/LightmansCurrency',
        'sourceCommit': '4d9579a572d2238004f6be621b68845e730c3c11',
        'license': 'Apache-2.0', 'modrinthProjectID': 'wvMc8AJt',
        'modrinthVersionID': 'XMHRtEIk',
    },
}
# These identities are actual Modrinth project IDs, with no invented CurseForge IDs.
REVIEWED_FOOD_RUNTIME = {'R2OftAxM': {'name': "Farmer's Delight",
              'modId': 'farmersdelight',
              'modVersion': '1.3.4',
              'filename': 'FarmersDelight-1.21.1-1.3.4.jar',
              'url': 'https://cdn.modrinth.com/data/R2OftAxM/versions/XTVZDOol/FarmersDelight-1.21.1-1.3.4.jar',
              'sha256': '139ad7696462c89c03eea463f805abffa552526c5dadaadae221dd9624cb197c',
              'size': 3160490,
              'side': 'both',
              'source': 'https://modrinth.com/mod/farmers-delight/version/XTVZDOol',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'R2OftAxM',
              'modrinthVersionID': 'XTVZDOol',
              'projectSource': 'https://github.com/vectorwing/FarmersDelight',
              'projectLicense': {'id': 'MIT', 'name': 'MIT License', 'url': None},
              'artifactLicense': 'MIT License'},
 '7RX5NJsV': {'name': 'korean-delight',
              'modId': 'korean_food',
              'modVersion': '2.0.0-b1',
              'filename': 'KRdelight-neoforge-2.0.0-b1.jar',
              'url': 'https://cdn.modrinth.com/data/7RX5NJsV/versions/9L2bKSjm/KRdelight-neoforge-2.0.0-b1.jar',
              'sha256': 'a0b1e8532d857b3504badc5022669b5b43eb167bf30146fcf1f2833269eea633',
              'size': 601255,
              'side': 'both',
              'source': 'https://modrinth.com/mod/korean-delight/version/9L2bKSjm',
              'runtimeGroup': 'food',
              'modrinthProjectID': '7RX5NJsV',
              'modrinthVersionID': '9L2bKSjm',
              'projectSource': 'https://github.com/sacomo1357/korean-delight',
              'projectLicense': {'id': 'MIT', 'name': 'MIT License', 'url': 'https://opensource.org/license/mit'},
              'artifactLicense': 'All Rights Reserved'},
 'YttyNOFA': {'name': 'Cultural Delights',
              'modId': 'culturaldelights',
              'modVersion': '0.19.8',
              'filename': 'culturaldelights-1.21.1-0.19.8.jar',
              'url': 'https://cdn.modrinth.com/data/YttyNOFA/versions/LYCtSz7r/culturaldelights-1.21.1-0.19.8.jar',
              'sha256': '3d9a370d90faa6d9e9437f6aefd87158fa8890ef60a16037b565fe3d4f2e77fc',
              'size': 1004043,
              'side': 'both',
              'source': 'https://modrinth.com/mod/cultural-delights/version/LYCtSz7r',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'YttyNOFA',
              'modrinthVersionID': 'LYCtSz7r',
              'projectSource': 'https://github.com/Baisylia/Cultural-Delights-1.19.2',
              'projectLicense': {'id': 'LicenseRef-All-Rights-Reserved', 'name': '', 'url': None},
              'artifactLicense': 'All Rights Reserved'},
 'Ohy0TgO2': {'name': "Gensokyo Delight ~ Youkais' Feasts",
              'modId': 'youkaisfeasts',
              'modVersion': '1.1.3',
              'filename': 'youkaisfeasts-1.1.3.jar',
              'url': 'https://cdn.modrinth.com/data/Ohy0TgO2/versions/wO1Dq6PM/youkaisfeasts-1.1.3.jar',
              'sha256': 'c4fbea8bea0ab8b2f412dc0cf98c1d36f9581e5c25d63d389c4759003ad0c747',
              'size': 3964237,
              'side': 'both',
              'source': 'https://modrinth.com/mod/gensokyo-delight-youkais-feasts/version/wO1Dq6PM',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'Ohy0TgO2',
              'modrinthVersionID': 'wO1Dq6PM',
              'projectSource': 'https://github.com/Minecraft-LightLand/Youkai-Homecoming/tree/1.20/lite',
              'projectLicense': {'id': 'LGPL-2.1-only',
                                 'name': 'GNU Lesser General Public License v2.1 only',
                                 'url': None},
              'artifactLicense': 'LGPL-2.1'},
 'LBa22RMa': {'name': 'Roll Delight',
              'modId': 'roll_delight',
              'modVersion': '1.3.0',
              'filename': '[1.21.1] Roll Delight-1.3.0-neoforge.jar',
              'url': 'https://cdn.modrinth.com/data/LBa22RMa/versions/DvPAwojw/%5B1.21.1%5D%20Roll%20Delight-1.3.0-neoforge.jar',
              'sha256': 'ac3a36ab3d214f6eb2cf1cdab5a656d2ac159b663c65cd1ab9dadcd8fca22f9a',
              'size': 143358,
              'side': 'both',
              'source': 'https://modrinth.com/mod/roll-delight/version/DvPAwojw',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'LBa22RMa',
              'modrinthVersionID': 'DvPAwojw',
              'projectSource': None,
              'projectLicense': {'id': 'LicenseRef-All-Rights-Reserved', 'name': '', 'url': None},
              'artifactLicense': 'All Rights Reserved'},
 'oNB5jhlA': {'name': "[Let's Do] Bakery - Farm&Charm Compat",
              'modId': 'bakery',
              'modVersion': '2.1.12',
              'filename': 'letsdo-bakery-neoforge-2.1.12.jar',
              'url': 'https://cdn.modrinth.com/data/oNB5jhlA/versions/DCBD28KS/letsdo-bakery-neoforge-2.1.12.jar',
              'sha256': 'd7d433ff15b8cd1d721d67d3c51f07b1b6ba9e366db75387573e14b1729b7231',
              'size': 1087926,
              'side': 'both',
              'source': 'https://modrinth.com/mod/lets-do-bakery-farmcharm-compat/version/DCBD28KS',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'oNB5jhlA',
              'modrinthVersionID': 'DCBD28KS',
              'projectSource': 'https://github.com/Let-s-Do-Collection/Bakery',
              'projectLicense': {'id': 'LicenseRef-Custom',
                                 'name': '',
                                 'url': 'https://github.com/satisfyu/Bakery/blob/1.20.1/License'},
              'artifactLicense': 'Custom'},
 'lhGA9TYQ': {'name': 'Architectury API',
              'modId': 'architectury',
              'modVersion': '13.0.12',
              'filename': 'architectury-13.0.12-neoforge.jar',
              'url': 'https://cdn.modrinth.com/data/lhGA9TYQ/versions/xGfBrBzj/architectury-13.0.12-neoforge.jar',
              'sha256': 'aa558d884c9d35399bf5471e042d6be30c32e4a1cf0a5d06a4480ad49dba3ac0',
              'size': 584731,
              'side': 'both',
              'source': 'https://modrinth.com/mod/architectury-api/version/xGfBrBzj',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'lhGA9TYQ',
              'modrinthVersionID': 'xGfBrBzj',
              'projectSource': 'https://github.com/architectury/architectury',
              'projectLicense': {'id': 'LGPL-3.0-only',
                                 'name': 'GNU Lesser General Public License v3.0 only',
                                 'url': None},
              'artifactLicense': 'GNU LGPLv3'},
 'HJetCzWo': {'name': "[Let's Do] Farm & Charm",
              'modId': 'farm_and_charm',
              'modVersion': '1.1.30',
              'filename': 'letsdo-farm_and_charm-neoforge-1.1.30.jar',
              'url': 'https://cdn.modrinth.com/data/HJetCzWo/versions/MHwqmUI6/letsdo-farm_and_charm-neoforge-1.1.30.jar',
              'sha256': '4348494ee4b746952eb2b5d835c3f2e83f84b49eb9033ce2f7645107fe3248cd',
              'size': 2875644,
              'side': 'both',
              'source': 'https://modrinth.com/mod/lets-do-farm-charm/version/MHwqmUI6',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'HJetCzWo',
              'modrinthVersionID': 'MHwqmUI6',
              'projectSource': 'https://github.com/Let-s-Do-Collection/FarmAndCharm',
              'projectLicense': {'id': 'LicenseRef-Custom',
                                 'name': '',
                                 'url': 'https://github.com/satisfyu/FarmAndCharm/blob/main/License'},
              'artifactLicense': 'Custom'},
 'fUmGbGfK': {'name': "[Let's Do] Foundation",
              'modId': 'foundation',
              'modVersion': '1.1.0',
              'filename': 'letsdo-foundation-neoforge-1.1.0.jar',
              'url': 'https://cdn.modrinth.com/data/fUmGbGfK/versions/eJNr3phb/letsdo-foundation-neoforge-1.1.0.jar',
              'sha256': 'd791a82c8dc26e7c9194de82b5fa6d918adbd5cd219e6d962e354df1f0e6ace1',
              'size': 784047,
              'side': 'both',
              'source': 'https://modrinth.com/mod/lets-do-foundation/version/eJNr3phb',
              'runtimeGroup': 'food',
              'modrinthProjectID': 'fUmGbGfK',
              'modrinthVersionID': 'eJNr3phb',
              'projectSource': 'https://github.com/Let-s-Do-Collection/Foundation',
              'projectLicense': {'id': 'LicenseRef-All-Rights-Reserved', 'name': '', 'url': None},
              'artifactLicense': 'Custom'}}
# NeoForge can rewrite these exact loader files on startup. Pack overrides
# supply initial defaults only; do not mistake normal runtime writes for
# tampering or overwrite a user's loader settings during an upgrade.
RUNTIME_CONFIGS = frozenset({
    'config/fml.toml', 'config/neoforge-client.toml',
    'config/neoforge-common.toml', 'config/neoforge-server.toml',
})
NATIVE_TEXT_CONFIG_OVERRIDES = frozenset({
    'overrides/config/lightmanscurrency-common.txt',
    'overrides/config/lightmanscurrency-server.txt',
})
# ConfigFile.reload() in the exact reviewed Lightman source always rewrites its
# .txt files, expanding defaults and using native comments/tabs/line endings.
# These two files are therefore verified by their required economic settings
# after launch. This is not the unrestricted loader-default exemption above.
CURRENCY_TEXT_SETTINGS = {
    'config/lightmanscurrency-common.txt': dict.fromkeys((
        'crafting.coin_mint.canCraftCoinMint', 'crafting.coin_mint.canMint',
        'crafting.coin_mint.canMelt', 'loot.entities.enabled',
        'loot.entities.allowSpawnedDrops', 'loot.entities.allowFakePlayerDrops',
        'loot.chests.enabled', 'events.chocolate', 'events.startingRewards',
        'events.lootReplacements', 'villagers.piglinsBarterCoins',
        'villagers.addCustomWanderingTrades', 'villagers.addBanker',
        'villagers.addCashier', 'villagers.modification.changeVanillaTrades',
        'villagers.modification.changeModdedTrades',
        'villagers.modification.changeWanderingTrades', 'compat.impactorModule',
    ), 'false'),
    'config/lightmanscurrency-server.txt': {
        'bank_accounts.interest': '0.0', 'bank_accounts.forceInterest': 'false',
    },
}
CURRENCY_COIN_CONFIG = 'config/lightmanscurrency/MasterCoinList.json'
CURRENCY_COIN_SHA256 = 'dec543d27e50012b0e3cbfd1640e22922a549b85dd178142c792203ee3a5c598'
# These exact Alpha policy inputs are expanded by their native TOML owners.
# Only their reviewed original hashes and pinned provider pair authorize the
# semantic check below; they are never unrestricted RUNTIME_CONFIGS defaults.
ALPHA1_CONFIG_HASHES = {
    'config/huntersgates-release.toml': '0be6eb5d3f544bbb9b6ab8216a903260d47307e70ac403d1d41892c1ebd6fed5',
    'config/waystones-common.toml': '8c0a7e5cca124cdf81269381ca049191a8e17cee45552754693f4c9d55e71dce',
}
ALPHA1_PROVIDER_FILES = {
    'mods/waystones-neoforge-1.21.1-21.1.48.jar': '55d35d06bc273a97324c0a24728d199dc9e42f43c57f62d3ec61969eb09bae06',
    'mods/balm-neoforge-1.21.1-21.0.68.jar': '41aec12fadabbde86c6cad44b69996d6b23e1b8ac3a64ae64e4affeac82f18c5',
}
ALPHA1_CONFIG_SETTINGS = {
    'config/huntersgates-release.toml': {'profile': 'alpha1-awakening-v1'},
    'config/waystones-common.toml': {
        'general': {'defaultVisibility': 'ACTIVATION'},
        'teleports': {'enableCosts': False, 'transportPets': 'DISABLED', 'transportLeashed': 'DISABLED'},
        'inventoryButton': {'inventoryButton': 'NONE'},
        'worldGen': {'wildWaystonesDimensionAllowList': ['minecraft:overworld']},
    },
}
SEMVER = re.compile(
    r'(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)'
    r'(?:-(?:0|[1-9][0-9]*|[0-9]*[A-Za-z-][0-9A-Za-z-]*)'
    r'(?:\.(?:0|[1-9][0-9]*|[0-9]*[A-Za-z-][0-9A-Za-z-]*))*)?'
    r'(?:\+[0-9A-Za-z-]+(?:\.[0-9A-Za-z-]+)*)?\Z')


class PackError(Exception):
    pass


def digest(data):
    return hashlib.sha256(data).hexdigest()


def file_hash(path):
    with Path(path).open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()


def read_json(path):
    return json.loads(Path(path).read_text(encoding='utf-8'))


def read_native_json(path):
    """Native profile metadata is bounded and has no duplicate/ambiguous keys."""
    path = Path(path)
    if not path.is_file() or path.stat().st_size > 2 * 1024 * 1024:
        raise PackError('Missing or oversized native profile metadata.')
    return _native_call(native.provider._json, path.read_bytes())


def _currency_text_paths(record):
    """Only the exact reviewed installed/runtime pin enables native text writes."""
    reviewed = REVIEWED_EXTERNAL_RUNTIME[472521]
    entries = record.get('external_runtime', [])
    return frozenset(CURRENCY_TEXT_SETTINGS) if isinstance(entries, list) and reviewed in entries else frozenset()


def _currency_receipt_paths(record):
    """A mutable ownership receipt cannot authorize a different coin chain."""
    paths = _currency_text_paths(record)
    files = record.get('files')
    if paths and (not isinstance(files, dict) or files.get(CURRENCY_COIN_CONFIG) != CURRENCY_COIN_SHA256):
        raise PackError('Currency denomination chain receipt must retain its reviewed hash.')
    return paths


def _currency_text_settings(name, data):
    """Accept native formatting/default expansion, while retaining money policy.

    Match the pinned ConfigFile parser's section/option semantics. In particular,
    spaces before '=' are not stripped from the option name: upstream would fail
    to recognize that option and could fall back to an unsafe native default.
    Duplicate assignments are rejected instead of accepting a later override.
    """
    if not isinstance(data, bytes) or not 0 < len(data) <= 2 * 1024 * 1024:
        raise PackError('Missing or oversized native currency configuration: ' + name)
    try:
        text = data.decode('utf-8')
    except UnicodeDecodeError as failure:
        raise PackError('Native currency configuration must be UTF-8: ' + name) from failure
    section, values = '', {}
    for raw in text.replace('\r\n', '\n').replace('\r', '\n').split('\n'):
        line = raw.lstrip(' \t\f')
        if not line or line.startswith('#'):
            continue
        if re.fullmatch(r'\[[A-Za-z0-9_]+(?:\.[A-Za-z0-9_]+)*\][ \t\f]*', line):
            section = line.rstrip(' \t\f')[1:-1]
            continue
        option, separator, value = line.partition('=')
        if not separator or not re.fullmatch(r'[A-Za-z0-9_]+', option):
            raise PackError('Ambiguous native currency option or section: ' + name)
        key = (section + '.' if section else '') + option
        if key in values:
            raise PackError('Duplicate native currency option: ' + key)
        values[key] = value.strip(' \t\f')
    for key, expected in CURRENCY_TEXT_SETTINGS[name].items():
        if values.get(key) != expected:
            raise PackError('Native currency issuance setting must remain ' + expected + ': ' + key)


def _alpha1_receipt_paths(record):
    files = record.get('files', {})
    if not isinstance(files, dict):
        raise PackError('Invalid Alpha configuration ownership record.')
    # A standalone unrelated Waystones config retains ordinary byte checks.
    # Recognize an original Alpha input or the complete named policy/provider
    # composition so changing both policy hashes cannot silently opt it out.
    declares_alpha = any(files.get(name) == sha for name, sha in ALPHA1_CONFIG_HASHES.items())
    paired_names = ALPHA1_CONFIG_HASHES.keys() <= files.keys() and ALPHA1_PROVIDER_FILES.keys() <= files.keys()
    if not declares_alpha and not paired_names:
        return frozenset()
    expected = ALPHA1_CONFIG_HASHES | ALPHA1_PROVIDER_FILES
    if (record.get('minecraft') != '1.21.1' or record.get('neoforge') != '21.1.259'
            or any(files.get(name) != sha for name, sha in expected.items())):
        raise PackError('Alpha 1 native configuration requires its original policy hashes and pinned Waystones/Balm pair.')
    return frozenset(ALPHA1_CONFIG_HASHES)


def _alpha1_definition_paths(lock):
    files = {'mods/' + mod['filename']: mod['sha256'] for mod in all_mods(lock) if mod['side'] != 'server'}
    files.update({name.removeprefix('overrides/'): sha for name, sha in lock.get('overrides', {}).items()})
    return _alpha1_receipt_paths({'minecraft': lock['minecraft'], 'neoforge': lock['neoforge'], 'files': files})


def _alpha1_toml_settings(name, data):
    if not isinstance(data, bytes) or not 0 < len(data) <= 2 * 1024 * 1024:
        raise PackError('Missing or oversized native Alpha configuration: ' + name)
    try:
        actual = tomllib.loads(data.decode('utf-8'))
    except (UnicodeDecodeError, tomllib.TOMLDecodeError) as failure:
        raise PackError('Invalid or ambiguous native Alpha TOML: ' + name) from failure
    def matches(value, expected):
        if isinstance(expected, dict):
            return isinstance(value, dict) and all(key in value and matches(value[key], entry)
                                                  for key, entry in expected.items())
        return type(value) is type(expected) and value == expected
    if not matches(actual, ALPHA1_CONFIG_SETTINGS[name]):
        raise PackError('Reviewed Alpha profile or Waystones policy changed: ' + name)


def _managed_file_matches(name, path, expected, currency_paths, alpha1_paths):
    if name in currency_paths or name in alpha1_paths:
        if not path.is_file() or not 0 < path.stat().st_size <= 2 * 1024 * 1024:
            return False
        if name in currency_paths: _currency_text_settings(name, path.read_bytes())
        else: _alpha1_toml_settings(name, path.read_bytes())
        return True
    return path.is_file() and file_hash(path) == expected


def linked(path):
    if not path.exists() and not path.is_symlink(): return False
    s = path.lstat()
    return stat.S_ISLNK(s.st_mode) or bool(getattr(s, 'st_file_attributes', 0) & 0x400)


def inside(root, path):
    root, path = Path(root).absolute(), Path(path).absolute()
    if root.resolve() != root or linked(root): raise PackError('Redirected sandbox root.')
    try: rel = path.relative_to(root)
    except ValueError: raise PackError('Path outside sandbox.')
    if '..' in rel.parts: raise PackError('Parent path rejected.')
    p = root
    for part in rel.parts:
        p /= part
        if linked(p): raise PackError('Linked sandbox file rejected.')
    return path


def relative(name):
    p = PurePosixPath(name)
    if (not name or '\\' in name or ':' in name or p.is_absolute() or
        any(v in {'', '.', '..'} for v in name.split('/')) or
        any(v.endswith(('.', ' ')) or re.match(r'(?i)^(con|prn|aux|nul|com[1-9]|lpt[1-9])(?:\.|$)', v) for v in p.parts)):
        raise PackError('Unsafe relative file name.')
    return p


def atomic(path, data):
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    tmp = path.with_name('.mts-' + uuid.uuid4().hex)
    try:
        with tmp.open('wb') as f:
            f.write(data); f.flush(); os.fsync(f.fileno())
        os.replace(tmp, path)
    finally:
        tmp.unlink(missing_ok=True)


def write_json(path, data):
    atomic(path, (json.dumps(data, indent=2) + '\n').encode())


def checked_url(url, allowed_hosts=None):
    hosts = HOSTS if allowed_hosts is None else allowed_hosts
    try:
        if not isinstance(url, str) or any(c.isspace() or ord(c) < 32 for c in url):
            raise ValueError('Invalid URL characters.')
        u = urlparse(url)
        safe = u.scheme == 'https' and u.hostname in hosts and not u.username and not u.password and u.port in {None, 443}
    except (ValueError, TypeError):
        safe = False
    if not safe:
        raise PackError('Download host is not allowed.')
    return url


class SafeRedirect(HTTPRedirectHandler):
    def __init__(self, allowed_hosts=None):
        self.allowed_hosts = HOSTS if allowed_hosts is None else allowed_hosts

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        checked_url(newurl, self.allowed_hosts)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def download(url, limit=MAX_FILE):
    checked_url(url)
    host = urlparse(url).hostname
    allowed_hosts = (FIRST_PARTY_HOSTS if host in FIRST_PARTY_HOSTS else
                     MODRINTH_HOSTS if host in MODRINTH_HOSTS else
                     CURSEFORGE_HOSTS if host in CURSEFORGE_HOSTS else HOSTS)
    try:
        with build_opener(SafeRedirect(allowed_hosts)).open(Request(url, headers={'User-Agent': 'Hunters-and-Gates/0.2'}), timeout=90) as r:
            checked_url(r.geturl(), allowed_hosts)
            data = r.read(limit + 1)
        if len(data) > limit: raise PackError('Download exceeds size limit.')
        return data
    except PackError: raise
    except Exception as e: raise PackError('Download failed; check availability and connection.') from e


def all_mods(lock):
    """All managed artifacts, while the CurseForge manifest retains only mods[]."""
    result = list(lock['mods']) + list(lock.get('external_runtime', [])) + list(lock.get('first_party', []))
    if lock.get('schema') == 4:
        result += list(lock['native_runtime']) + [lock['city_provider']]
    return result


def _native_call(function, *args):
    try:
        return function(*args)
    except (ValueError, KeyError, TypeError, AttributeError) as failure:
        raise PackError(str(failure)) from failure


def profile_root(root, profile=native.LEGACY, *, create=False):
    """Bind new profile state without adopting legacy caches or transactions."""
    _native_call(native.select, profile)
    root = Path(root)
    marker = inside(root, root/native.ROOT_MARKER)
    if profile == native.LEGACY:
        if marker.exists():
            raise PackError('Native profile state cannot be used by the legacy profile.')
        return
    if marker.exists():
        if not marker.is_file() or read_native_json(marker) != native.ROOT_IDENTITY:
            raise PackError('Native profile root identity changed.')
    elif create:
        if any((root/name).exists() for name in ('cache', 'backups', 'pending.json', 'prism', 'shared-instance.json', 'native-instance.json')):
            raise PackError('Existing legacy or unbound profile state will not be adopted.')
        write_json(marker, native.ROOT_IDENTITY)
    else:
        raise PackError('Native profile root has not been explicitly initialized.')


def _record_profile(record, profile):
    if profile == native.PROFILE:
        _native_call(native.receipt, record)
    elif (not isinstance(record, dict) or record.get('schema', 1) != 1
          or any(key in record for key in ('profile', 'native_identity', 'city_provider', 'native_runtime', 'definition_path'))):
        raise PackError('Native or invalid ownership record cannot be used by the legacy profile.')


def _journal_profile(journal, profile, pending=None):
    if profile == native.PROFILE:
        _native_call(native.journal, journal, pending)
    elif any(key in value for value in (journal, pending or {})
             for key in ('profile', 'definition_path', 'target_identity', 'pair_sha256')):
        raise PackError('Native transaction cannot be restored into the legacy profile.')


def verify_definition_identity(root, lock, commit):
    """Recheck the exact selectively fetched native definition before using it."""
    root = Path(root)
    path = inside(root, root/'.mts-definition.json')
    if not path.is_file() or path.stat().st_size > 512 * 1024:
        raise PackError('Native definition is missing its immutable source receipt.')
    receipt = read_native_json(path)
    names = {'manifest.json', 'pack.lock.json', *lock['overrides']}
    if (not isinstance(receipt, dict) or set(receipt) != {'schema', 'profile', 'definition_path', 'commit', 'files'}
            or type(receipt['schema']) is not int or receipt['schema'] != 1
            or receipt['profile'] != native.PROFILE or receipt['definition_path'] != native.DEFINITION_PATH
            or receipt['commit'] != commit or not isinstance(receipt['files'], dict)
            or set(receipt['files']) != names):
        raise PackError('Native definition source/profile/path receipt changed.')
    total = 0
    for name, expected in receipt['files'].items():
        relative(name)
        file = inside(root, root/name)
        if (not isinstance(expected, str) or not HEX.fullmatch(expected) or not file.is_file()
                or file.stat().st_size > 2 * 1024 * 1024 or file_hash(file) != expected):
            raise PackError('Native cached definition differs from its exact immutable source.')
        total += file.stat().st_size
    if total > 32 * 1024 * 1024:
        raise PackError('Native definition exceeds its unchanged total size limit.')


def _native_receipt_source(root, record):
    """Bind installed/rollback pins to the independently retained definition."""
    _native_call(native.receipt, record)
    definition = inside(root, Path(root)/'sources'/native.PROFILE/record['commit'])
    manifest, lock = validate(definition, profile=native.PROFILE)
    verify_definition_identity(definition, lock, record['commit'])
    expected = {'mods/'+pin['filename']:pin['sha256'] for pin in all_mods(lock) if pin['side'] != 'server'}
    expected.update({name.removeprefix('overrides/'):sha for name,sha in lock['overrides'].items()})
    if (record['native_identity'] != _native_call(native.identity, lock, record['commit'])
            or record['files'] != expected or record.get('version') != manifest.get('version')
            or record.get('external_runtime') != [pin for pin in lock['external_runtime'] if pin['side'] != 'server']):
        raise PackError('Native ownership receipt differs from its independent immutable definition.')


def _artifact(mod, filenames=None):
    if not isinstance(mod, dict) or not isinstance(mod.get('filename'), str):
        raise PackError('Invalid mod entry.')
    p = relative(mod['filename'])
    if (len(p.parts) != 1 or p.suffix != '.jar'
            or filenames is not None and mod['filename'].lower() in filenames):
        raise PackError('Invalid or duplicate mod filename.')
    if filenames is not None: filenames.add(mod['filename'].lower())
    if (not isinstance(mod.get('sha256'), str) or not HEX.fullmatch(mod['sha256'])
            or type(mod.get('size')) is not int or not 0 < mod['size'] <= MAX_FILE):
        raise PackError('Missing mod hash / size.')
    if not isinstance(mod.get('side'), str) or mod['side'] not in {'both', 'client', 'server'}:
        raise PackError('Unknown mod side.')
    if 'runtimeGroup' in mod and (not isinstance(mod['runtimeGroup'], str) or mod['runtimeGroup'] not in {'cities', 'transport', 'currency', 'food'}):
        raise PackError('Unknown optional runtime group.')


def _curseforge(mod, filenames=None):
    _artifact(mod, filenames)
    if any(key in mod for key in ('repository', 'modId', 'sourceArtifact', 'compatibilityPatch', 'modrinthProjectID', 'modrinthVersionID')):
        raise PackError('Non-CurseForge artifacts must be listed separately.')
    pair = (mod.get('projectID'), mod.get('fileID'))
    if any(type(i) is not int or i <= 0 for i in pair):
        raise PackError('Invalid mod IDs.')
    if pair[0] in RUNTIME_GROUPS and mod.get('runtimeGroup') != RUNTIME_GROUPS[pair[0]]:
        raise PackError('Optional runtime must retain its reviewed group.')
    checked_url(mod.get('url'), CURSEFORGE_HOSTS)
    return pair


def _external_runtime(mod, filenames=None):
    _artifact(mod, filenames)
    identity = mod.get('projectID')
    modrinth = mod.get('modrinthProjectID')
    reviewed = (REVIEWED_EXTERNAL_RUNTIME.get(identity) if type(identity) is int else
                REVIEWED_FOOD_RUNTIME.get(modrinth) if isinstance(modrinth, str) and 'projectID' not in mod else None)
    if reviewed is None or mod != reviewed:
        raise PackError('Unreviewed external runtime identity, artifact, or transformation.')
    source = mod.get('sourceArtifact')
    if source is not None and (not isinstance(source, dict) or type(source.get('size')) is not int
            or not 0 < source['size'] <= MAX_FILE or not isinstance(source.get('sha256'), str)
            or not HEX.fullmatch(source['sha256'])):
        raise PackError('Invalid reviewed upstream source hash / size.')
    checked_url(mod['url'], FIRST_PARTY_HOSTS | MODRINTH_HOSTS)


def dependency_identity(mod):
    """Keep real CurseForge and Modrinth namespaces distinct during merges."""
    if type(mod.get('projectID')) is int:
        return ('curseforge', mod['projectID'])
    if isinstance(mod.get('modrinthProjectID'), str):
        return ('modrinth', mod['modrinthProjectID'])
    raise PackError('A dependency needs its actual project identity.')


def _external_runtime_list(entries, filenames=None, projects=None):
    if not isinstance(entries, list) or len(entries) > len(REVIEWED_EXTERNAL_RUNTIME) + len(REVIEWED_FOOD_RUNTIME):
        raise PackError('Invalid external runtime list.')
    projects = set() if projects is None else {('curseforge', project) for project in projects}
    filenames = set() if filenames is None else filenames
    for mod in entries:
        _external_runtime(mod, filenames)
        identity = dependency_identity(mod)
        if identity in projects:
            raise PackError('Duplicate external runtime project.')
        projects.add(identity)


def _first_party(mod, filenames=None):
    _artifact(mod, filenames)
    version = mod.get('version')
    if (mod.get('repository') != FIRST_PARTY_REPOSITORY or mod.get('modId') != FIRST_PARTY_MOD_ID
            or any(key in mod for key in ('projectID', 'fileID'))):
        raise PackError('Unrecognized first-party mod identity.')
    if not isinstance(version, str) or len(version) > 128 or not SEMVER.fullmatch(version):
        raise PackError('First-party version must be a safe semantic version.')
    tag, filename = 'huntersgates-v' + version, 'huntersgates-' + version + '.jar'
    url = 'https://github.com/' + FIRST_PARTY_REPOSITORY + '/releases/download/' + tag + '/' + filename
    if mod.get('tag') != tag or mod['filename'] != filename or mod.get('url') != url:
        raise PackError('First-party release tag, filename, and URL must match its version.')
    checked_url(mod['url'], FIRST_PARTY_HOSTS)


def validate(root, *, profile=native.LEGACY):
    root = Path(root)
    _native_call(native.select, profile)
    read = read_native_json if profile == native.PROFILE else read_json
    m, lock = read(root/'manifest.json'), read(root/'pack.lock.json')
    if not isinstance(m, dict) or not isinstance(lock, dict):
        raise PackError('Invalid pack definition objects.')
    if profile == native.PROFILE:
        _native_call(native.lock_policy, lock)
    elif any(key in lock for key in ('profile', 'definition_path', 'city_provider', 'native_runtime')):
        raise PackError('Native profile fields require explicit native-city-parking selection.')
    schemas = {4} if profile == native.PROFILE else {1, 2, 3}
    if (type(lock.get('schema')) is not int or lock['schema'] not in schemas
        or m.get('manifestVersion') != 1 or m.get('manifestType') != 'minecraftModpack'
        or m.get('overrides') != 'overrides' or m.get('minecraft', {}).get('version') != '1.21.1'
        or lock.get('minecraft') != '1.21.1' or not re.fullmatch(r'21\.1\.[0-9]+', lock.get('neoforge', ''))
        or m['minecraft'].get('modLoaders') != [{'id': 'neoforge-'+lock['neoforge'], 'primary': True}]):
        raise PackError('Unsupported Minecraft / NeoForge manifest.')
    pairs, filenames = set(), set()
    if not isinstance(lock.get('mods'), list) or not 0 < len(lock['mods']) <= 150: raise PackError('Invalid mod count.')
    for mod in lock['mods']:
        pair = _curseforge(mod, filenames)
        if pair in pairs: raise PackError('Invalid mod IDs.')
        pairs.add(pair)
    first_party = lock.get('first_party', [])
    if (not isinstance(first_party, list) or len(first_party) > 1
            or lock['schema'] == 1 and first_party
            or lock['schema'] >= 2 and 'first_party' not in lock):
        raise PackError('Invalid first-party mod list for this lock schema.')
    for mod in first_party: _first_party(mod, filenames)
    if (lock['schema'] < 3 and 'external_runtime' in lock
            or lock['schema'] >= 3 and 'external_runtime' not in lock):
        raise PackError('External runtimes require an explicit schema 3 list.')
    _external_runtime_list(lock.get('external_runtime', []), filenames, {pair[0] for pair in pairs})
    if profile == native.PROFILE:
        identities = {dependency_identity(mod) for mod in lock['mods'] + lock['external_runtime']}
        for mod in lock['native_runtime']:
            _artifact(mod, filenames)
            identity = dependency_identity(mod)
            if identity in identities:
                raise PackError('Native runtime is duplicated in another dependency category.')
            identities.add(identity)
        _artifact(lock['city_provider'], filenames)
    if pairs != {(f['projectID'], f['fileID']) for f in m['files']} or len(m['files']) != len(pairs):
        raise PackError('Manifest and lock disagree.')
    configs = lock.get('overrides', {})
    if len(configs) > 2000: raise PackError('Too many overrides.')
    for name, sha in configs.items():
        p = relative(name)
        if len(p.parts) < 3 or p.parts[:2] not in {('overrides', 'config'), ('overrides', 'defaultconfigs')} or (p.suffix not in {'.json', '.toml', '.properties', '.cfg', '.snbt'} and name not in NATIVE_TEXT_CONFIG_OVERRIDES):
            raise PackError('Only configuration overrides are allowed.')
        f = inside(root, root.joinpath(*p.parts))
        if not HEX.fullmatch(sha) or not f.is_file() or f.stat().st_size > 2*1024*1024 or file_hash(f) != sha:
            raise PackError('Override hash mismatch.')
    actual = {p.relative_to(root).as_posix() for p in (root/'overrides').rglob('*') if p.is_file()}
    if actual != set(configs): raise PackError('Unlisted configuration file.')
    currency_paths = _currency_text_paths(lock)
    if currency_paths:
        required = currency_paths | {CURRENCY_COIN_CONFIG}
        if not {'overrides/' + name for name in required}.issubset(configs):
            raise PackError('The pinned currency runtime requires every reviewed monetary configuration.')
        for name in currency_paths:
            _currency_text_settings(name, (root/'overrides'/name).read_bytes())
        if configs['overrides/' + CURRENCY_COIN_CONFIG] != CURRENCY_COIN_SHA256:
            raise PackError('The currency denomination chain must retain its reviewed hash.')
    for name in _alpha1_definition_paths(lock):
        _alpha1_toml_settings(name, (root/'overrides'/name).read_bytes())
    return m, lock


def _first_party_metadata(data, mod):
    """Check the released addon itself, including previously cached bytes."""
    descriptor = 'META-INF/neoforge.mods.toml'
    try:
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            entries = [info for info in jar.infolist() if info.filename.lower() == descriptor.lower()]
            if len(entries) != 1 or entries[0].filename != descriptor or entries[0].file_size > 256 * 1024:
                raise PackError('First-party JAR has missing or ambiguous NeoForge metadata.')
            if any(info.filename.lower() in {'meta-inf/mods.toml', 'fabric.mod.json', 'quilt.mod.json'} for info in jar.infolist()):
                raise PackError('First-party JAR has ambiguous additional mod metadata.')
            with jar.open(entries[0]) as metadata:
                raw = metadata.read(256 * 1024 + 1)
            if len(raw) > 256 * 1024: raise PackError('First-party mod metadata exceeds size limit.')
            parsed = tomllib.loads(raw.decode('utf-8'))
        mods = parsed.get('mods')
        if (parsed.get('modLoader') != 'javafml' or not isinstance(mods, list) or len(mods) != 1
                or not isinstance(mods[0], dict) or mods[0].get('modId') != mod['modId']
                or mods[0].get('version') != mod['version']):
            raise PackError('First-party JAR mod ID or version does not match the locked release.')
    except PackError: raise
    except Exception as e:
        raise PackError('First-party JAR has invalid NeoForge metadata.') from e


def mod_bytes(mod, cache, fetch=download, *, profile=native.LEGACY):
    _native_call(native.select, profile)
    city_provider = profile == native.PROFILE and mod.get('modId') == native.provider.MOD_ID
    city_runtime = profile == native.PROFILE and mod.get('modId') in {'cityworld', 'roads', 'tellus'}
    if city_provider: _native_call(native.provider_pin, mod)
    if city_runtime: _native_call(native.dependency, mod)
    first_party = not (city_provider or city_runtime) and ('repository' in mod or 'modId' in mod and 'modrinthProjectID' not in mod)
    if first_party: _first_party(mod)
    if first_party and profile == native.PROFILE: _native_call(native.core_pin, mod)
    external = not (city_provider or city_runtime) and (type(mod.get('projectID')) is int and mod['projectID'] in REVIEWED_EXTERNAL_RUNTIME
                or any(key in mod for key in ('sourceArtifact', 'compatibilityPatch', 'modrinthProjectID', 'modrinthVersionID')))
    if external: _external_runtime(mod)
    food = external and mod.get('runtimeGroup') == 'food'
    if (not isinstance(mod.get('sha256'), str) or not HEX.fullmatch(mod['sha256'])
            or type(mod.get('size')) is not int or not 0 < mod['size'] <= MAX_FILE):
        raise PackError('Missing mod hash / size.')
    checked_url(mod.get('url'))
    cache = Path(cache); cache.mkdir(parents=True, exist_ok=True)
    path = inside(cache, cache/(mod['sha256']+'.jar'))
    if path.is_file() and path.stat().st_size == mod['size'] and file_hash(path) == mod['sha256']:
        data = path.read_bytes()
        if not zipfile.is_zipfile(io.BytesIO(data)):
            raise PackError('Cached mod failed ZIP validation: '+mod.get('name', mod['filename']))
        if first_party: _first_party_metadata(data, mod)
        if city_provider: _native_call(native.provider.inspect_provider, data, mod['provenance'])
        if city_runtime: _first_party_metadata(data, mod)
        if food: _food_runtime_metadata(data, mod)
        return data
    if external and 'compatibilityPatch' in mod:
        # The source and transformed output have separate content-addressed
        # cache entries. Neither a changed source nor a changed transformation
        # can enter the instance merely because the other hash matches.
        try:
            import patch_automobility
        except ImportError as e:
            raise PackError('This installer is missing its reviewed runtime transformation helper. Update the installer before synchronizing.') from e
        source = mod_bytes(mod['sourceArtifact'], cache, fetch)
        try:
            data = patch_automobility.patch(source)
        except (ValueError, KeyError, TypeError, OSError, zipfile.BadZipFile) as e:
            raise PackError('Reviewed compatibility transformation failed.') from e
    else:
        data = fetch(mod['url'])
    if not isinstance(data, bytes) or len(data) != mod['size'] or digest(data) != mod['sha256'] or not zipfile.is_zipfile(io.BytesIO(data)):
        raise PackError('Mod download failed SHA-256 / size / ZIP validation: '+mod.get('name', mod['filename']))
    if first_party: _first_party_metadata(data, mod)
    if city_provider: _native_call(native.provider.inspect_provider, data, mod['provenance'])
    if city_runtime: _first_party_metadata(data, mod)
    if food: _food_runtime_metadata(data, mod)
    atomic(path, data)
    return data


def _food_runtime_metadata(data, mod):
    try:
        _first_party_metadata(data, {'modId': mod['modId'], 'version': mod['modVersion']})
    except PackError as failure:
        raise PackError('Reviewed food runtime has invalid native mod identity/version: ' + mod['name']) from failure


@contextmanager
def exclusive(root):
    root = Path(root); root.mkdir(parents=True, exist_ok=True)
    p = inside(root, root/'operation.lock')
    f = p.open('a+b')
    try:
        if os.name == 'nt':
            import msvcrt
            f.seek(0); f.write(b'0'); f.flush(); f.seek(0)
            try: msvcrt.locking(f.fileno(), msvcrt.LK_NBLCK, 1)
            except OSError: raise PackError('Another pack operation is running.')
        else:
            import fcntl
            try: fcntl.flock(f.fileno(), fcntl.LOCK_EX | fcntl.LOCK_NB)
            except OSError: raise PackError('Another pack operation is running.')
        yield
    finally: f.close()


def game_running(instance):
    """Minecraft keeps latest.log open on Windows; never replace a running pack."""
    p = inside(Path(instance),Path(instance)/'.minecraft/logs/latest.log')
    if os.name != 'nt' or not p.is_file(): return False
    import ctypes
    from ctypes import wintypes
    k = ctypes.WinDLL('kernel32', use_last_error=True)
    k.CreateFileW.argtypes = [wintypes.LPCWSTR,wintypes.DWORD,wintypes.DWORD,ctypes.c_void_p,wintypes.DWORD,wintypes.DWORD,ctypes.c_void_p]
    k.CreateFileW.restype = ctypes.c_void_p
    k.CloseHandle.argtypes = [ctypes.c_void_p]
    handle = k.CreateFileW(str(p), 0x80000000, 0, None, 3, 0, None)
    if handle == ctypes.c_void_p(-1).value: return True
    k.CloseHandle(ctypes.c_void_p(handle)); return False


def managed_instance(root, instance=None, *, profile=native.LEGACY):
    """The caller may select an approved Prism parent, never a different profile."""
    _native_call(native.select, profile)
    identifier = native.INSTANCE if profile == native.PROFILE else 'MTS-Hunters-and-Gates'
    if instance is None:
        return inside(root, Path(root)/'prism/instances'/identifier)
    target = Path(instance).absolute()
    if target.name != identifier:
        raise PackError('Invalid managed Hunters & Gates instance ID.')
    return inside(target.parent, target)


def native_instance_binding(root, instance, *, create=False):
    """One approved absolute native instance per transaction root; no adoption."""
    root = Path(root)
    target = managed_instance(root, instance, profile=native.PROFILE)
    path = inside(root, root/'native-instance.json')
    expected = {'schema':1, 'profile':native.PROFILE, 'definition_path':native.DEFINITION_PATH,
                'path':str(target.absolute())}
    if path.exists():
        if read_native_json(path) != expected:
            raise PackError('Native transaction root belongs to a different approved instance.')
    elif create:
        write_json(path, expected)
    else:
        raise PackError('Native transaction root lacks its original instance binding.')


def sync(root, definition, commit, fetch=download, *, instance=None, profile=native.LEGACY):
    """One fixed profile; caches, transactions and backups remain in root."""
    root = Path(root).absolute()
    if not re.fullmatch(r'[a-f0-9]{40}', commit): raise PackError('A full pinned commit is required.')
    inside(root, root)
    with exclusive(root):
        profile_root(root, profile, create=True)
        return _sync(root, Path(definition), commit, fetch, instance=instance, profile=profile)


def _sync(root, definition, commit, fetch, *, instance=None, profile=native.LEGACY):
    m, lock = validate(definition, profile=profile)
    if profile == native.PROFILE: verify_definition_identity(definition, lock, commit)
    inst = managed_instance(root, instance, profile=profile)
    if profile == native.PROFILE: native_instance_binding(root, inst, create=True)
    if game_running(inst): raise PackError('Hunters & Gates is running; sync will retry after it closes.')
    recover(root, instance=inst, profile=profile)
    game = inst/'.minecraft'
    meta = inside(inst, inst/'.mts-pack.json')
    read = read_native_json if profile == native.PROFILE else read_json
    old = read(meta) if meta.is_file() else {'files': {}, 'commit': None}
    if meta.is_file(): _record_profile(old, profile)
    if meta.is_file() and profile == native.PROFILE: _native_receipt_source(root, old)
    if meta.is_file() and profile == native.PROFILE: _native_call(native.immutable_pair, old, lock)
    if not isinstance(old.get('files'), dict): raise PackError('Invalid pack ownership record.')
    old_currency_paths = _currency_receipt_paths(old)
    currency_paths = _currency_text_paths(lock)
    old_alpha1_paths = _alpha1_receipt_paths(old)
    alpha1_paths = _alpha1_definition_paths(lock)
    if (inst/'instance.cfg').exists() and not meta.exists(): raise PackError('Existing unmanaged instance will not be changed.')
    # Validate ownership and detect manual changes before downloading or overwriting anything.
    for name, sha in old['files'].items():
        p = relative(name)
        if p.parts[0] not in {'mods', 'config', 'defaultconfigs'}: raise PackError('Unsafe ownership record.')
        f = inside(inst, game.joinpath(*p.parts))
        if name not in RUNTIME_CONFIGS and f.exists() and not _managed_file_matches(name, f, sha, old_currency_paths, old_alpha1_paths):
            raise PackError('Local file changed; resolve it before sync: '+name)
    for f in (game/'mods').glob('*.jar'):
        if 'mods/'+f.name not in old['files']: raise PackError('Unmanaged mod in dedicated profile: '+f.name)
    desired = {}
    cache = inside(root, root/'cache')
    native_identity = _native_call(native.identity, lock, commit) if profile == native.PROFILE else None
    if native_identity is not None:
        cache = inside(root, cache/native.PROFILE/native_identity['pair_sha256'])
    for mod in all_mods(lock):
        if mod['side'] != 'server': desired['mods/'+mod['filename']] = mod_bytes(mod, cache, fetch, profile=profile)
    for name in lock['overrides']:
        desired[name.removeprefix('overrides/')] = (definition/name).read_bytes()
    for name in desired:
        f = inside(inst, game/name)
        if name not in RUNTIME_CONFIGS and f.exists() and name not in old['files']: raise PackError('Unmanaged configuration conflict: '+name)
    if game_running(inst): raise PackError('Hunters & Gates started during download; close it before synchronizing.')
    hashes = {name: digest(data) for name, data in desired.items()}
    first_party = [mod.copy() for mod in lock.get('first_party', []) if mod['side'] != 'server']
    external_runtime = [mod.copy() for mod in lock.get('external_runtime', []) if mod['side'] != 'server']
    if (old.get('commit') == commit and old['files'] == hashes
            and old.get('first_party', []) == first_party and old.get('external_runtime', []) == external_runtime
            and (profile != native.PROFILE or old.get('native_identity') == native_identity)
            and all((game/n).is_file() for n in hashes)):
        return old
    tx = inside(root, root/'backups'/uuid.uuid4().hex)
    tx.mkdir(parents=True)
    names = sorted(set(old['files']) | set(desired))
    before = {}
    for name in names:
        f = inside(inst, game/name)
        before[name] = f.read_bytes() if f.is_file() else None
        if before[name] is not None: atomic(tx/name, before[name])
    previous_meta = meta.read_bytes() if meta.is_file() else None
    previous_loader = (inst/'mmc-pack.json').read_bytes() if (inst/'mmc-pack.json').is_file() else None
    if previous_loader is not None:atomic(tx/'mmc-pack.json',previous_loader)
    if previous_meta is not None:atomic(tx/'previous-meta.json',previous_meta)
    backup_hashes = {name:digest(data) for name,data in before.items() if data is not None}
    if previous_meta is not None:backup_hashes['previous-meta.json']=digest(previous_meta)
    if previous_loader is not None:backup_hashes['mmc-pack.json']=digest(previous_loader)
    journal = {'commit': commit, 'previous': old, 'files': {k: v is not None for k,v in before.items()},
                                      'had_meta':previous_meta is not None,'had_config':(inst/'instance.cfg').is_file(),
                                      'had_loader':previous_loader is not None,'backup_hashes':backup_hashes}
    if profile == native.PROFILE: journal.update(_native_call(native.journal_fields, lock, commit))
    write_json(tx/'transaction.json', journal)
    pending = {'backup': tx.name}
    if profile == native.PROFILE: pending.update(native.pending_fields(journal))
    write_json(inside(root,root/'pending.json'), pending)
    try:
        for name in names:
            path = inside(inst, game/name)
            if name in RUNTIME_CONFIGS and (path.exists() or name not in desired):
                continue  # Seed absent runtime configs; never replace or delete them.
            if name in currency_paths and name in old_currency_paths and path.is_file():
                continue  # Keep verified native formatting and non-monetary settings.
            if name in alpha1_paths and name in old_alpha1_paths and path.is_file():
                continue  # Keep native expansion only while the exact reviewed policy remains unchanged.
            if name in desired: atomic(path, desired[name])
            else: path.unlink(missing_ok=True)
        if not (inst/'instance.cfg').exists():
            name = native.NAME if profile == native.PROFILE else 'Hunters & Gates'
            atomic(inside(inst, inst/'instance.cfg'), ('[General]\nConfigVersion=1.2\nInstanceType=OneSix\nname='+name+'\nOverrideMemory=true\nMinMemAlloc=1024\nMaxMemAlloc=6144\n').encode('utf-8'))
        # Loader changes are owned and backed up along with the files.
        loader = inst/'mmc-pack.json'
        write_json(inside(inst, loader), {'formatVersion': 1, 'components': [
            {'uid':'net.minecraft','version':'1.21.1','important':True},
            {'uid':'net.neoforged','version':lock['neoforge'],'important':True}]})
        if instance is None:
            prism = inside(root, root/'prism/prismlauncher.cfg')
            if not prism.exists(): atomic(prism, b'[General]\nConfigVersion=1.3\nInstanceDir=instances\n')
        record = {'schema':1, 'repository':'anjo7778/Hunters-and-Gates', 'commit':commit,
                  'version':m['version'], 'minecraft':'1.21.1','neoforge':lock['neoforge'], 'files':hashes, 'backup':tx.name,
                  'first_party':first_party, 'external_runtime':external_runtime}
        if profile == native.PROFILE: record.update(_native_call(native.record_fields, lock, commit))
        write_json(meta, record)
        write_json(tx/'complete.json', {'ok':True})
        inside(root,root/'pending.json').unlink(missing_ok=True)
        return record
    except BaseException:
        for name, data in before.items():
            f = inside(inst, game/name)
            if data is None: f.unlink(missing_ok=True)
            else: atomic(f, data)
        if previous_meta is None: meta.unlink(missing_ok=True)
        else: atomic(meta, previous_meta)
        if (tx/'mmc-pack.json').exists(): atomic(inst/'mmc-pack.json', (tx/'mmc-pack.json').read_bytes())
        else:(inst/'mmc-pack.json').unlink(missing_ok=True)
        if not read_json(tx/'transaction.json')['had_config']:(inst/'instance.cfg').unlink(missing_ok=True)
        inside(root,root/'pending.json').unlink(missing_ok=True)
        raise


def _backup_contents(root, tx, journal, *, profile=native.LEGACY):
    """Read and verify the entire backup before any restore writes are permitted."""
    try:
        _journal_profile(journal, profile)
        flags = journal['files']
        if not isinstance(flags, dict): raise PackError('Invalid transaction file list.')
        for flag in ('had_meta', 'had_loader', 'had_config'):
            if type(journal.get(flag)) is not bool: raise PackError('Invalid transaction flags.')
        for name, exists in flags.items():
            relative(name)
            if name.split('/')[0] not in {'mods','config','defaultconfigs'} or type(exists) is not bool:
                raise PackError('Unsafe recovery path.')
        names = {name for name, exists in flags.items() if exists}
        if journal['had_meta']: names.add('previous-meta.json')
        if journal['had_loader']: names.add('mmc-pack.json')
        hashes = journal.get('backup_hashes')
        if hashes is not None and (not isinstance(hashes, dict) or set(hashes) != names):
            raise PackError('Invalid backup hash record.')
        contents = {name:inside(root,tx/name).read_bytes() for name in names}
        if hashes is not None:
            for name, data in contents.items():
                if not isinstance(hashes[name], str) or not HEX.fullmatch(hashes[name]) or digest(data) != hashes[name]:
                    raise PackError('Backup file hash mismatch: '+name)
        parse = (lambda data:_native_call(native.provider._json, data)) if profile == native.PROFILE else json.loads
        previous = parse(contents['previous-meta.json']) if journal['had_meta'] else {'files': {}}
        if journal['had_meta']: _record_profile(previous, profile)
        if journal['had_meta'] and profile == native.PROFILE: _native_receipt_source(root, previous)
        if not isinstance(previous.get('files'), dict): raise PackError('Invalid previous ownership record.')
        if journal['had_meta'] and 'previous' in journal and previous != journal['previous']:
            raise PackError('Backup ownership record disagrees with its transaction.')
        previous_currency_paths = _currency_receipt_paths(previous)
        previous_alpha1_paths = _alpha1_receipt_paths(previous)
        # Older schema1 transactions predate backup_hashes; their ownership hashes
        # still authenticate every backed-up managed mod and configuration file.
        for name, exists in flags.items():
            if exists:
                # New journals independently hash the actual before-image of
                # runtime settings, which may differ from the shipped default.
                if name in RUNTIME_CONFIGS and hashes is not None:
                    continue
                if name in previous_currency_paths and hashes is not None:
                    _currency_text_settings(name, contents[name])
                    continue
                if name in previous_alpha1_paths and hashes is not None:
                    _alpha1_toml_settings(name, contents[name])
                    continue
                expected = previous['files'].get(name)
                if not isinstance(expected, str) or not HEX.fullmatch(expected) or digest(contents[name]) != expected:
                    raise PackError('Backup file hash mismatch: '+name)
        if journal['had_loader'] and journal['had_meta']:
            loader = json.loads(contents['mmc-pack.json'])
            versions = {component['uid']:component['version'] for component in loader['components']}
            if (versions.get('net.minecraft') != previous['minecraft']
                    or versions.get('net.neoforged') != previous['neoforge']):
                raise PackError('Backup loader disagrees with its ownership record.')
        return ({name:contents[name] if exists else None for name,exists in flags.items()},
                contents.get('previous-meta.json'), contents.get('mmc-pack.json'))
    except PackError: raise
    except (OSError, ValueError, TypeError, KeyError, AttributeError) as e:
        raise PackError('Backup is missing, damaged, or invalid; no restore files were written.') from e


def recover(root, *, instance=None, profile=native.LEGACY):
    """Recover an interrupted transaction before permitting another synchronization."""
    profile_root(root, profile)
    inst=managed_instance(root, instance, profile=profile)
    if profile == native.PROFILE: native_instance_binding(root, inst)
    pending=inside(root,root/'pending.json')
    if not pending.is_file():return
    if profile == native.PROFILE and game_running(inst):
        raise PackError('Close the native parking game before recovery.')
    read = read_native_json if profile == native.PROFILE else read_json
    pending_record=read(pending)
    name=pending_record.get('backup','')
    if not re.fullmatch(r'[a-f0-9]{32}',name):raise PackError('Invalid interrupted transaction.')
    tx=inside(root,root/'backups'/name);journal=read(tx/'transaction.json')
    _journal_profile(journal, profile, pending_record)
    if not (tx/'complete.json').is_file():
        files, metadata, loader = _backup_contents(root, tx, journal, profile=profile)
        for name,data in files.items():
            f=inside(inst,inst/'.minecraft'/name)
            if data is not None:atomic(f,data)
            else:f.unlink(missing_ok=True)
        for name,data in [('.mts-pack.json',metadata),('mmc-pack.json',loader)]:
            f=inside(inst,inst/name)
            if data is not None:atomic(f,data)
            else:f.unlink(missing_ok=True)
        if not journal['had_config']:inside(inst,inst/'instance.cfg').unlink(missing_ok=True)
    pending.unlink(missing_ok=True)


def rollback(root, *, instance=None, profile=native.LEGACY):
    root = Path(root).absolute()
    with exclusive(root):
        profile_root(root, profile)
        inst = managed_instance(root, instance, profile=profile)
        if profile == native.PROFILE: native_instance_binding(root, inst)
        if game_running(inst): raise PackError('Close Hunters & Gates before rollback.')
        recover(root, instance=inst, profile=profile)
        read = read_native_json if profile == native.PROFILE else read_json
        meta = inside(inst, inst/'.mts-pack.json'); current = read(meta)
        _record_profile(current, profile)
        if profile == native.PROFILE: _native_receipt_source(root, current)
        currency_paths = _currency_receipt_paths(current)
        alpha1_paths = _alpha1_receipt_paths(current)
        for name,sha in current['files'].items():
            relative(name)
            f=inside(inst,inst/'.minecraft'/name)
            if name not in RUNTIME_CONFIGS and f.exists() and not _managed_file_matches(name, f, sha, currency_paths, alpha1_paths):
                raise PackError('Local file changed; resolve it before rollback: '+name)
        backup = current.get('backup', '')
        if not re.fullmatch(r'[a-f0-9]{32}', backup): raise PackError('No valid rollback backup.')
        tx = inside(root, root/'backups'/backup); journal = read(tx/'transaction.json')
        _journal_profile(journal, profile)
        if profile == native.PROFILE and journal['target_identity'] != current['native_identity']:
            raise PackError('Native rollback target differs from the installed paired source identity.')
        if not journal['previous'].get('commit'): raise PackError('No earlier installed pack version.')
        if (journal.get('commit') != current.get('commit')
                or set(journal['files']) != set(current['files']) | set(journal['previous']['files'])):
            raise PackError('Rollback transaction disagrees with the installed pack.')
        target, previous_meta, previous_loader = _backup_contents(root, tx, journal, profile=profile)
        if previous_meta is None: raise PackError('No earlier installed pack ownership record.')
        # A user may have recreated a filename removed by the upgrade. It is not ours to replace.
        for name in journal['files']:
            relative(name)
            if name.split('/')[0] not in {'mods','config','defaultconfigs'}: raise PackError('Unsafe rollback path.')
            f = inside(inst, inst/'.minecraft'/name)
            if name not in RUNTIME_CONFIGS and f.exists() and name not in current['files']:
                raise PackError('Unmanaged file conflicts with rollback: '+name)
        for f in (inst/'.minecraft/mods').glob('*.jar'):
            if 'mods/'+f.name not in current['files']: raise PackError('Unmanaged mod in dedicated profile: '+f.name)
        # Rollback is itself a transaction. A crash restores this current pack,
        # rather than leaving a mixture of old and new addons/dependencies.
        before = {}
        for name in target:
            f = inside(inst, inst/'.minecraft'/name)
            before[name] = f.read_bytes() if f.is_file() else None
        current_meta = meta.read_bytes()
        loader_path = inside(inst, inst/'mmc-pack.json')
        current_loader = loader_path.read_bytes() if loader_path.is_file() else None
        undo = inside(root, root/'backups'/uuid.uuid4().hex)
        undo.mkdir(parents=True)
        backup_hashes = {}
        for name, data in before.items():
            if data is not None:
                atomic(undo/name, data); backup_hashes[name] = digest(data)
        atomic(undo/'previous-meta.json', current_meta)
        backup_hashes['previous-meta.json'] = digest(current_meta)
        if current_loader is not None:
            atomic(undo/'mmc-pack.json', current_loader)
            backup_hashes['mmc-pack.json'] = digest(current_loader)
        undo_journal = {
            'commit':journal['previous']['commit'], 'previous':current,
            'files':{name:data is not None for name,data in before.items()},
            'had_meta':True, 'had_config':(inst/'instance.cfg').is_file(),
            'had_loader':current_loader is not None, 'backup_hashes':backup_hashes}
        if profile == native.PROFILE:
            undo_journal.update(_native_call(native.journal_fields, journal['previous'], journal['previous']['commit']))
        write_json(undo/'transaction.json', undo_journal)
        undo_pending = {'backup': undo.name}
        if profile == native.PROFILE: undo_pending.update(native.pending_fields(undo_journal))
        write_json(inside(root, root/'pending.json'), undo_pending)
        try:
            for name, data in target.items():
                f = inside(inst, inst/'.minecraft'/name)
                if name in RUNTIME_CONFIGS and (f.exists() or data is None):
                    continue
                if data is None: f.unlink(missing_ok=True)
                else: atomic(f, data)
            if previous_loader is None: loader_path.unlink(missing_ok=True)
            else: atomic(loader_path, previous_loader)
            atomic(meta, previous_meta)
            write_json(undo/'complete.json', {'ok':True})
            inside(root, root/'pending.json').unlink(missing_ok=True)
            return journal['previous']
        except BaseException:
            recover(root, instance=inst, profile=profile)
            raise


def verify_installed(root, *, instance=None, profile=native.LEGACY):
    root=Path(root).absolute()
    with exclusive(root):
        profile_root(root, profile)
        inst=managed_instance(root, instance, profile=profile)
        if profile == native.PROFILE: native_instance_binding(root, inst)
        if game_running(inst):raise PackError('Hunters & Gates is already running.')
        recover(root, instance=inst, profile=profile)
        read = read_native_json if profile == native.PROFILE else read_json
        record=read(inside(inst,inst/'.mts-pack.json'))
        _record_profile(record, profile)
        if profile == native.PROFILE: _native_receipt_source(root, record)
        _external_runtime_list(record.get('external_runtime', []))
        currency_paths = _currency_receipt_paths(record)
        alpha1_paths = _alpha1_receipt_paths(record)
        if currency_paths and not (currency_paths | {CURRENCY_COIN_CONFIG}).issubset(record['files']):
            raise PackError('Installed currency configuration receipt is incomplete.')
        for mod in record.get('external_runtime', []):
            if record['files'].get('mods/'+mod['filename']) != mod['sha256']:
                raise PackError('External runtime receipt disagrees with the managed files.')
        for name,sha in record['files'].items():
            relative(name)
            if name.split('/')[0] not in {'mods','config','defaultconfigs'}:raise PackError('Unsafe install record.')
            f=inside(inst,inst/'.minecraft'/name)
            if name not in RUNTIME_CONFIGS and not _managed_file_matches(name, f, sha, currency_paths, alpha1_paths):
                raise PackError('Managed pack file is missing or changed: '+name)
        if profile == native.PROFILE:
            for pin in [*record['first_party'], record['city_provider'], *record['native_runtime']]:
                path = inside(inst, inst/'.minecraft/mods'/pin['filename'])
                if path.stat().st_size != pin['size']:
                    raise PackError('Native profile artifact size changed.')
                data = path.read_bytes()
                if pin['modId'] == native.provider.MOD_ID:
                    _native_call(native.provider.inspect_provider, data, pin['provenance'])
                else:
                    _first_party_metadata(data, pin)
        mods={f.name for f in (inst/'.minecraft/mods').glob('*.jar')}
        if mods!={Path(n).name for n in record['files'] if n.startswith('mods/')}:
            raise PackError('Unmanaged mod found; synchronize or resolve the conflict before launching.')
        components=read_json(inside(inst,inst/'mmc-pack.json'))['components']
        versions={c['uid']:c['version'] for c in components}
        if versions.get('net.minecraft')!=record['minecraft'] or versions.get('net.neoforged')!=record['neoforge']:
            raise PackError('Profile loader differs from the installed pack.')
        return record
