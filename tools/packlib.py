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

MAX_FILE = 128 * 1024 * 1024
HEX = re.compile(r'[a-f0-9]{64}\Z')
CURSEFORGE_HOSTS = {'edge.forgecdn.net', 'mediafilez.forgecdn.net', 'media.forgecdn.net'}
FIRST_PARTY_HOSTS = {'github.com', 'release-assets.githubusercontent.com'}
HOSTS = CURSEFORGE_HOSTS | FIRST_PARTY_HOSTS | {'maven.neoforged.net', 'codeload.github.com', 'api.github.com'}
FIRST_PARTY_REPOSITORY = 'anjo7778/Hunters-and-Gates'
FIRST_PARTY_MOD_ID = 'huntersgates'
# Exact reviewed cosmetic pack names and namespaces, not arbitrary ZIPs.
VISUAL_PACKS = {
    'HG-Visual-Starter.zip': {'huntersgates'},
    'HG-City-Architecture.zip': {'minecraft'},
    'HG-City-Roads.zip': {'minecraft', 'huntersgates_city'},
    'HG-Dungeon-Environments.zip': {'minecraft'},
    'HG-SLR-Skill-Art.zip': {'sololeveling'},
    'HG-Forgeworks-Materials.zip': {'slrforge'},
    'HG-EpicFight-Skill-Art.zip': {'epicfight'},
    'HG-WoM-Skill-Art.zip': {'wom'},
    'HG-HunterSociety-Office-Materials.zip': {'hunter_society'},
}
MAX_VISUAL_ZIP = 32 * 1024 * 1024
MAX_VISUAL_RESOURCE = 8 * 1024 * 1024
MAX_VISUAL_EXPANDED = 64 * 1024 * 1024
# NeoForge can rewrite these exact loader files on startup. Pack overrides
# supply initial defaults only; do not mistake normal runtime writes for
# tampering or overwrite a user's loader settings during an upgrade.
RUNTIME_CONFIGS = frozenset({
    'config/fml.toml', 'config/neoforge-client.toml',
    'config/neoforge-common.toml', 'config/neoforge-server.toml',
})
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
    return list(lock['mods']) + list(lock.get('first_party', []))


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


def owned_path(name):
    path = relative(name)
    if path.parts[0] in {'mods', 'config', 'defaultconfigs'}:
        return path
    if len(path.parts) == 2 and path.parts[0] == 'resourcepacks' and path.name in VISUAL_PACKS:
        return path
    raise PackError('Unsafe managed file path.')


def visual_pins(lock):
    pins = lock.get('resource_packs', [])
    if (not isinstance(pins, list) or len(pins) > len(VISUAL_PACKS)
            or (lock['schema'] < 3 and 'resource_packs' in lock)
            or (lock['schema'] == 3 and 'resource_packs' not in lock)):
        raise PackError('Invalid resource pack list for this lock schema.')
    seen = set()
    versions = set()
    for pin in pins:
        if not isinstance(pin, dict):
            raise PackError('Invalid resource pack entry.')
        name, version = pin.get('filename'), pin.get('version')
        if (not isinstance(name, str) or name not in VISUAL_PACKS or name in seen
                or not isinstance(version, str) or len(version) > 100 or not SEMVER.fullmatch(version)
                or pin.get('repository') != FIRST_PARTY_REPOSITORY
                or type(pin.get('pack_format')) is not int or pin['pack_format'] != 34
                or pin.get('default_enabled') is not False
                or type(pin.get('size')) is not int or not 0 < pin['size'] <= MAX_VISUAL_ZIP
                or not isinstance(pin.get('sha256'), str) or not HEX.fullmatch(pin['sha256'])):
            raise PackError('Invalid or duplicate resource pack pin.')
        tag = 'huntersgates-visuals-v' + version
        url = 'https://github.com/' + FIRST_PARTY_REPOSITORY + '/releases/download/' + tag + '/' + name
        if pin.get('tag') != tag or pin.get('url') != url:
            raise PackError('Resource pack release URL does not match its pin.')
        checked_url(url, FIRST_PARTY_HOSTS)
        seen.add(name)
        versions.add(version)
    if len(versions) > 1:
        raise PackError('Resource packs must belong to one reviewed visual release.')
    return pins


def inspect_visual_zip(data, pin):
    if len(data) != pin['size'] or digest(data) != pin['sha256']:
        raise PackError('Resource pack hash / size mismatch: ' + pin['filename'])
    resources, folded = set(), set()
    metadata = None
    try:
        with zipfile.ZipFile(io.BytesIO(data)) as archive:
            entries = archive.infolist()
            if not 0 < len(entries) <= 4096:
                raise PackError('Invalid resource pack entry count.')
            expanded = 0
            for entry in entries:
                name = entry.filename
                path = relative(name)
                mode = (entry.external_attr >> 16) & 0o170000
                if (entry.orig_filename != name or entry.is_dir()
                        or name.casefold() in folded or mode not in (0, stat.S_IFREG)
                        or entry.flag_bits & 1 or not 0 < entry.file_size <= MAX_VISUAL_RESOURCE):
                    raise PackError('Unsafe resource pack ZIP member: ' + name)
                folded.add(name.casefold())
                expanded += entry.file_size
                if expanded > MAX_VISUAL_EXPANDED:
                    raise PackError('Resource pack expanded size exceeds limit.')
                if name == 'pack.mcmeta':
                    if entry.file_size > 65536:
                        raise PackError('Oversized resource pack metadata.')
                    metadata = json.loads(archive.read(entry))
                elif name == 'pack.png':
                    if archive.read(entry)[:8] != b'\x89PNG\r\n\x1a\n':
                        raise PackError('Invalid pack icon.')
                else:
                    if (len(path.parts) < 4 or path.parts[0] != 'assets'
                            or path.parts[1] not in VISUAL_PACKS[pin['filename']]
                            or not re.fullmatch(r'assets/[a-z0-9_.-]+/[a-z0-9_./-]+', name)
                            or path.suffix not in {'.png', '.json', '.mcmeta'}):
                        raise PackError('Unapproved cosmetic asset: ' + name)
                    resources.add(name)
                    # Validate CRC/content length without extracting.
                    if len(archive.read(entry)) != entry.file_size:
                        raise PackError('Invalid resource pack member length.')
            if ('pack.png' not in folded or not isinstance(metadata, dict)
                    or set(metadata) != {'pack'} or not isinstance(metadata['pack'], dict)
                    or set(metadata['pack']) != {'pack_format', 'description'}
                    or type(metadata['pack']['pack_format']) is not int
                    or metadata['pack']['pack_format'] != 34
                    or not isinstance(metadata['pack']['description'], str) or not resources):
                raise PackError('Unsupported or incomplete resource pack metadata.')
            for name in resources:
                if name.endswith('.mcmeta') and name.removesuffix('.mcmeta') not in resources:
                    raise PackError('Detached resource pack asset metadata.')
    except PackError:
        raise
    except (ValueError, OSError, RuntimeError, zipfile.BadZipFile, TypeError, KeyError) as exc:
        raise PackError('Invalid resource pack ZIP: ' + pin['filename']) from exc
    return resources


def visual_bytes(pin, cache, fetch=download):
    cache = Path(cache)
    cache.mkdir(parents=True, exist_ok=True)
    path = inside(cache, cache/(pin['sha256']+'.zip'))
    if path.is_file() and path.stat().st_size == pin['size'] and file_hash(path) == pin['sha256']:
        data = path.read_bytes()
        return data, inspect_visual_zip(data, pin)
    data = fetch(pin['url'], MAX_VISUAL_ZIP)
    if not isinstance(data, bytes):
        raise PackError('Resource pack download did not return bytes.')
    resources = inspect_visual_zip(data, pin)
    atomic(path, data)
    return data, resources


def validate(root):
    root = Path(root)
    m, lock = read_json(root/'manifest.json'), read_json(root/'pack.lock.json')
    if (type(lock.get('schema')) is not int or lock['schema'] not in {1, 2, 3}
        or m.get('manifestVersion') != 1 or m.get('manifestType') != 'minecraftModpack'
        or m.get('overrides') != 'overrides' or m.get('minecraft', {}).get('version') != '1.21.1'
        or lock.get('minecraft') != '1.21.1' or not re.fullmatch(r'21\.1\.[0-9]+', lock.get('neoforge', ''))
        or m['minecraft'].get('modLoaders') != [{'id': 'neoforge-'+lock['neoforge'], 'primary': True}]):
        raise PackError('Unsupported Minecraft / NeoForge manifest.')
    pairs, filenames = set(), set()
    if not isinstance(lock.get('mods'), list) or not 0 < len(lock['mods']) <= 150: raise PackError('Invalid mod count.')
    for mod in lock['mods']:
        _artifact(mod, filenames)
        if any(key in mod for key in ('repository', 'modId')):
            raise PackError('First-party mods must be listed separately.')
        pair = (mod.get('projectID'), mod.get('fileID'))
        if any(type(i) is not int or i <= 0 for i in pair) or pair in pairs: raise PackError('Invalid mod IDs.')
        pairs.add(pair)
        checked_url(mod.get('url'), CURSEFORGE_HOSTS)
    first_party = lock.get('first_party', [])
    if (not isinstance(first_party, list) or len(first_party) > 1
            or lock['schema'] == 1 and first_party
            or lock['schema'] >= 2 and 'first_party' not in lock):
        raise PackError('Invalid first-party mod list for this lock schema.')
    for mod in first_party: _first_party(mod, filenames)
    visual_pins(lock)
    if pairs != {(f['projectID'], f['fileID']) for f in m['files']} or len(m['files']) != len(pairs):
        raise PackError('Manifest and lock disagree.')
    configs = lock.get('overrides', {})
    if len(configs) > 2000: raise PackError('Too many overrides.')
    for name, sha in configs.items():
        p = relative(name)
        if len(p.parts) < 3 or p.parts[:2] not in {('overrides', 'config'), ('overrides', 'defaultconfigs')} or p.suffix not in {'.json', '.toml', '.properties', '.cfg', '.snbt'}:
            raise PackError('Only configuration overrides are allowed.')
        f = inside(root, root.joinpath(*p.parts))
        if not HEX.fullmatch(sha) or not f.is_file() or f.stat().st_size > 2*1024*1024 or file_hash(f) != sha:
            raise PackError('Override hash mismatch.')
    actual = {p.relative_to(root).as_posix() for p in (root/'overrides').rglob('*') if p.is_file()}
    if actual != set(configs): raise PackError('Unlisted configuration file.')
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


def mod_bytes(mod, cache, fetch=download):
    first_party = 'repository' in mod or 'modId' in mod
    if first_party: _first_party(mod)
    cache = Path(cache); cache.mkdir(parents=True, exist_ok=True)
    path = inside(cache, cache/(mod['sha256']+'.jar'))
    if path.is_file() and file_hash(path) == mod['sha256'] and path.stat().st_size == mod['size']:
        data = path.read_bytes()
        if first_party: _first_party_metadata(data, mod)
        return data
    data = fetch(mod['url'])
    if not isinstance(data, bytes) or len(data) != mod['size'] or digest(data) != mod['sha256'] or not zipfile.is_zipfile(io.BytesIO(data)):
        raise PackError('Mod download failed SHA-256 / size / ZIP validation: '+mod.get('name', mod['filename']))
    if first_party: _first_party_metadata(data, mod)
    atomic(path, data)
    return data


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


def managed_instance(root, instance=None):
    """The caller may select an approved Prism parent, never a different profile."""
    if instance is None:
        return inside(root, Path(root)/'prism/instances/MTS-Hunters-and-Gates')
    target = Path(instance).absolute()
    if target.name != 'MTS-Hunters-and-Gates':
        raise PackError('Invalid managed Hunters & Gates instance ID.')
    return inside(target.parent, target)


def sync(root, definition, commit, fetch=download, *, instance=None):
    """One fixed profile; caches, transactions and backups remain in root."""
    root = Path(root).absolute()
    if not re.fullmatch(r'[a-f0-9]{40}', commit): raise PackError('A full pinned commit is required.')
    inside(root, root)
    with exclusive(root):
        return _sync(root, Path(definition), commit, fetch, instance=instance)


def _sync(root, definition, commit, fetch, *, instance=None):
    m, lock = validate(definition)
    inst = managed_instance(root, instance)
    if game_running(inst): raise PackError('Hunters & Gates is running; sync will retry after it closes.')
    recover(root, instance=inst)
    game = inst/'.minecraft'
    meta = inside(inst, inst/'.mts-pack.json')
    old = read_json(meta) if meta.is_file() else {'files': {}, 'commit': None}
    if old.get('schema', 1) != 1 or not isinstance(old.get('files'), dict): raise PackError('Invalid pack ownership record.')
    if (inst/'instance.cfg').exists() and not meta.exists(): raise PackError('Existing unmanaged instance will not be changed.')
    # Validate ownership and detect manual changes before downloading or overwriting anything.
    for name, sha in old['files'].items():
        p = owned_path(name)
        f = inside(inst, game.joinpath(*p.parts))
        if name not in RUNTIME_CONFIGS and f.exists() and file_hash(f) != sha: raise PackError('Local file changed; resolve it before sync: '+name)
    for f in (game/'mods').glob('*.jar'):
        if 'mods/'+f.name not in old['files']: raise PackError('Unmanaged mod in dedicated profile: '+f.name)
    desired = {}
    for mod in all_mods(lock):
        if mod['side'] != 'server': desired['mods/'+mod['filename']] = mod_bytes(mod, inside(root, root/'cache'), fetch)
    for name in lock['overrides']:
        desired[name.removeprefix('overrides/')] = (definition/name).read_bytes()
    visual_resources = {}
    for pin in visual_pins(lock):
        name = 'resourcepacks/'+pin['filename']
        target = inside(inst, game/name)
        # Ignore unrelated packs, but do not adopt or overwrite a user's copy
        # of an identically named ZIP (including case-insensitive conflicts).
        for existing in target.parent.iterdir() if target.parent.is_dir() else ():
            if existing.name.casefold() == target.name.casefold() and (
                    existing.name != target.name or name not in old['files']):
                raise PackError('Unmanaged resource pack conflict: '+existing.name)
        data, resources = visual_bytes(pin, inside(root, root/'cache'), fetch)
        for resource in resources:
            logical = resource.removesuffix('.mcmeta')
            if logical in visual_resources and visual_resources[logical] != name:
                raise PackError('Conflicting managed resource pack asset: '+logical)
            visual_resources[logical] = name
        desired[name] = data
    for name in desired:
        f = inside(inst, game/name)
        if name not in RUNTIME_CONFIGS and f.exists() and name not in old['files']: raise PackError('Unmanaged configuration conflict: '+name)
    if game_running(inst): raise PackError('Hunters & Gates started during download; close it before synchronizing.')
    hashes = {name: digest(data) for name, data in desired.items()}
    if old.get('commit') == commit and old['files'] == hashes and all((game/n).is_file() for n in hashes):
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
    write_json(tx/'transaction.json', {'commit': commit, 'previous': old, 'files': {k: v is not None for k,v in before.items()},
                                      'had_meta':previous_meta is not None,'had_config':(inst/'instance.cfg').is_file(),
                                      'had_loader':previous_loader is not None,'backup_hashes':backup_hashes})
    write_json(inside(root,root/'pending.json'),{'backup':tx.name})
    try:
        for name in names:
            path = inside(inst, game/name)
            if name in RUNTIME_CONFIGS and (path.exists() or name not in desired):
                continue  # Seed absent runtime configs; never replace or delete them.
            if name in desired: atomic(path, desired[name])
            else: path.unlink(missing_ok=True)
        if not (inst/'instance.cfg').exists():
            atomic(inside(inst, inst/'instance.cfg'), b'[General]\nConfigVersion=1.2\nInstanceType=OneSix\nname=Hunters & Gates\nOverrideMemory=true\nMinMemAlloc=1024\nMaxMemAlloc=6144\n')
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
                  'first_party':[mod.copy() for mod in lock.get('first_party', []) if mod['side'] != 'server'],
                  'resource_packs':[pin.copy() for pin in visual_pins(lock)]}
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


def _backup_contents(root, tx, journal):
    """Read and verify the entire backup before any restore writes are permitted."""
    try:
        flags = journal['files']
        if not isinstance(flags, dict): raise PackError('Invalid transaction file list.')
        for flag in ('had_meta', 'had_loader', 'had_config'):
            if type(journal.get(flag)) is not bool: raise PackError('Invalid transaction flags.')
        for name, exists in flags.items():
            owned_path(name)
            if type(exists) is not bool:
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
        previous = json.loads(contents['previous-meta.json']) if journal['had_meta'] else {'files': {}}
        if not isinstance(previous.get('files'), dict): raise PackError('Invalid previous ownership record.')
        if journal['had_meta'] and 'previous' in journal and previous != journal['previous']:
            raise PackError('Backup ownership record disagrees with its transaction.')
        # Older schema1 transactions predate backup_hashes; their ownership hashes
        # still authenticate every backed-up managed mod and configuration file.
        for name, exists in flags.items():
            if exists:
                # New journals independently hash the actual before-image of
                # runtime settings, which may differ from the shipped default.
                if name in RUNTIME_CONFIGS and hashes is not None:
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


def recover(root, *, instance=None):
    """Recover an interrupted transaction before permitting another synchronization."""
    pending=inside(root,root/'pending.json')
    if not pending.is_file():return
    name=read_json(pending).get('backup','')
    if not re.fullmatch(r'[a-f0-9]{32}',name):raise PackError('Invalid interrupted transaction.')
    tx=inside(root,root/'backups'/name);journal=read_json(tx/'transaction.json')
    if not (tx/'complete.json').is_file():
        inst=managed_instance(root, instance)
        files, metadata, loader = _backup_contents(root, tx, journal)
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


def rollback(root, *, instance=None):
    root = Path(root).absolute()
    with exclusive(root):
        inst = managed_instance(root, instance)
        if game_running(inst): raise PackError('Close Hunters & Gates before rollback.')
        recover(root, instance=inst)
        meta = inside(inst, inst/'.mts-pack.json'); current = read_json(meta)
        for name,sha in current['files'].items():
            owned_path(name)
            f=inside(inst,inst/'.minecraft'/name)
            if name not in RUNTIME_CONFIGS and f.is_file() and file_hash(f)!=sha:raise PackError('Local file changed; resolve it before rollback: '+name)
        backup = current.get('backup', '')
        if not re.fullmatch(r'[a-f0-9]{32}', backup): raise PackError('No valid rollback backup.')
        tx = inside(root, root/'backups'/backup); journal = read_json(tx/'transaction.json')
        if not journal['previous'].get('commit'): raise PackError('No earlier installed pack version.')
        if (journal.get('commit') != current.get('commit')
                or set(journal['files']) != set(current['files']) | set(journal['previous']['files'])):
            raise PackError('Rollback transaction disagrees with the installed pack.')
        target, previous_meta, previous_loader = _backup_contents(root, tx, journal)
        if previous_meta is None: raise PackError('No earlier installed pack ownership record.')
        # A user may have recreated a filename removed by the upgrade. It is not ours to replace.
        for name in journal['files']:
            owned_path(name)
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
        write_json(undo/'transaction.json', {
            'commit':journal['previous']['commit'], 'previous':current,
            'files':{name:data is not None for name,data in before.items()},
            'had_meta':True, 'had_config':(inst/'instance.cfg').is_file(),
            'had_loader':current_loader is not None, 'backup_hashes':backup_hashes})
        write_json(inside(root, root/'pending.json'), {'backup':undo.name})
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
            recover(root, instance=inst)
            raise


def verify_installed(root, *, instance=None):
    root=Path(root).absolute()
    with exclusive(root):
        inst=managed_instance(root, instance)
        if game_running(inst):raise PackError('Hunters & Gates is already running.')
        recover(root, instance=inst)
        record=read_json(inside(inst,inst/'.mts-pack.json'))
        for name,sha in record['files'].items():
            owned_path(name)
            f=inside(inst,inst/'.minecraft'/name)
            if name not in RUNTIME_CONFIGS and (not f.is_file() or file_hash(f)!=sha):raise PackError('Managed pack file is missing or changed: '+name)
        mods={f.name for f in (inst/'.minecraft/mods').glob('*.jar')}
        if mods!={Path(n).name for n in record['files'] if n.startswith('mods/')}:
            raise PackError('Unmanaged mod found; synchronize or resolve the conflict before launching.')
        components=read_json(inside(inst,inst/'mmc-pack.json'))['components']
        versions={c['uid']:c['version'] for c in components}
        if versions.get('net.minecraft')!=record['minecraft'] or versions.get('net.neoforged')!=record['neoforge']:
            raise PackError('Profile loader differs from the installed pack.')
        return record
