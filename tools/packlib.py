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
import uuid
import zipfile

MAX_FILE = 128 * 1024 * 1024
HEX = re.compile(r'[a-f0-9]{64}\Z')
HOSTS = {'edge.forgecdn.net', 'mediafilez.forgecdn.net', 'media.forgecdn.net',
         'maven.neoforged.net', 'codeload.github.com', 'api.github.com'}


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


def checked_url(url):
    u = urlparse(url)
    if u.scheme != 'https' or u.hostname not in HOSTS or u.username or u.password or u.port not in {None, 443}:
        raise PackError('Download host is not allowed.')
    return url


class SafeRedirect(HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        checked_url(newurl)
        return super().redirect_request(req, fp, code, msg, headers, newurl)


def download(url, limit=MAX_FILE):
    checked_url(url)
    try:
        with build_opener(SafeRedirect()).open(Request(url, headers={'User-Agent': 'Hunters-and-Gates/0.1'}), timeout=90) as r:
            data = r.read(limit + 1)
        if len(data) > limit: raise PackError('Download exceeds size limit.')
        return data
    except PackError: raise
    except Exception as e: raise PackError('Download failed; check availability and connection.') from e


def validate(root):
    root = Path(root)
    m, lock = read_json(root/'manifest.json'), read_json(root/'pack.lock.json')
    if (lock.get('schema') != 1 or m.get('manifestVersion') != 1 or m.get('manifestType') != 'minecraftModpack'
        or m.get('overrides') != 'overrides' or m.get('minecraft', {}).get('version') != '1.21.1'
        or lock.get('minecraft') != '1.21.1' or not re.fullmatch(r'21\.1\.[0-9]+', lock.get('neoforge', ''))
        or m['minecraft'].get('modLoaders') != [{'id': 'neoforge-'+lock['neoforge'], 'primary': True}]):
        raise PackError('Unsupported Minecraft / NeoForge manifest.')
    pairs, filenames = set(), set()
    if not 0 < len(lock.get('mods', [])) <= 150: raise PackError('Invalid mod count.')
    for mod in lock['mods']:
        p = relative(mod['filename'])
        if len(p.parts) != 1 or p.suffix != '.jar' or mod['filename'].lower() in filenames: raise PackError('Invalid or duplicate mod filename.')
        filenames.add(mod['filename'].lower())
        pair = (mod['projectID'], mod['fileID'])
        if pair in pairs or any(type(i) is not int or i <= 0 for i in pair): raise PackError('Invalid mod IDs.')
        pairs.add(pair)
        if not HEX.fullmatch(mod['sha256']) or type(mod['size']) is not int or not 0 < mod['size'] <= MAX_FILE:
            raise PackError('Missing mod hash / size.')
        checked_url(mod['url'])
        if urlparse(mod['url']).hostname not in {'edge.forgecdn.net', 'mediafilez.forgecdn.net', 'media.forgecdn.net'}:
            raise PackError('Mods must use official CurseForge CDN URLs.')
        if mod.get('side') not in {'both', 'client', 'server'}: raise PackError('Unknown mod side.')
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


def mod_bytes(mod, cache, fetch=download):
    cache = Path(cache); cache.mkdir(parents=True, exist_ok=True)
    path = inside(cache, cache/(mod['sha256']+'.jar'))
    if path.is_file() and file_hash(path) == mod['sha256'] and path.stat().st_size == mod['size']:
        return path.read_bytes()
    data = fetch(mod['url'])
    if len(data) != mod['size'] or digest(data) != mod['sha256'] or not zipfile.is_zipfile(io.BytesIO(data)):
        raise PackError('Mod download failed SHA-256 / size / ZIP validation: '+mod['name'])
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


def sync(root, definition, commit, fetch=download):
    """One fixed, dedicated Prism profile. Existing unrelated instances are unreachable."""
    root = Path(root).absolute()
    if not re.fullmatch(r'[a-f0-9]{40}', commit): raise PackError('A full pinned commit is required.')
    inside(root, root)
    with exclusive(root):
        return _sync(root, Path(definition), commit, fetch)


def _sync(root, definition, commit, fetch):
    m, lock = validate(definition)
    inst = inside(root, root/'prism/instances/MTS-Hunters-and-Gates')
    if game_running(inst): raise PackError('Hunters & Gates is running; sync will retry after it closes.')
    recover(root)
    game = inst/'.minecraft'
    meta = inside(root, inst/'.mts-pack.json')
    old = read_json(meta) if meta.is_file() else {'files': {}, 'commit': None}
    if old.get('schema', 1) != 1 or not isinstance(old.get('files'), dict): raise PackError('Invalid pack ownership record.')
    if (inst/'instance.cfg').exists() and not meta.exists(): raise PackError('Existing unmanaged instance will not be changed.')
    # Validate ownership and detect manual changes before downloading or overwriting anything.
    for name, sha in old['files'].items():
        p = relative(name)
        if p.parts[0] not in {'mods', 'config', 'defaultconfigs'}: raise PackError('Unsafe ownership record.')
        f = inside(root, game.joinpath(*p.parts))
        if f.exists() and file_hash(f) != sha: raise PackError('Local file changed; resolve it before sync: '+name)
    for f in (game/'mods').glob('*.jar'):
        if 'mods/'+f.name not in old['files']: raise PackError('Unmanaged mod in dedicated profile: '+f.name)
    desired = {}
    for mod in lock['mods']:
        if mod['side'] != 'server': desired['mods/'+mod['filename']] = mod_bytes(mod, inside(root, root/'cache'), fetch)
    for name in lock['overrides']:
        desired[name.removeprefix('overrides/')] = (definition/name).read_bytes()
    for name in desired:
        f = inside(root, game/name)
        if f.exists() and name not in old['files']: raise PackError('Unmanaged configuration conflict: '+name)
    hashes = {name: digest(data) for name, data in desired.items()}
    if old.get('commit') == commit and old['files'] == hashes and all((game/n).is_file() for n in hashes):
        return old
    tx = inside(root, root/'backups'/uuid.uuid4().hex)
    tx.mkdir(parents=True)
    names = sorted(set(old['files']) | set(desired))
    before = {}
    for name in names:
        f = inside(root, game/name)
        before[name] = f.read_bytes() if f.is_file() else None
        if before[name] is not None: atomic(tx/name, before[name])
    previous_meta = meta.read_bytes() if meta.is_file() else None
    if (inst/'mmc-pack.json').is_file():atomic(tx/'mmc-pack.json',(inst/'mmc-pack.json').read_bytes())
    if previous_meta is not None:atomic(tx/'previous-meta.json',previous_meta)
    write_json(tx/'transaction.json', {'commit': commit, 'previous': old, 'files': {k: v is not None for k,v in before.items()},
                                      'had_meta':previous_meta is not None,'had_config':(inst/'instance.cfg').is_file(),
                                      'had_loader':(inst/'mmc-pack.json').is_file()})
    write_json(inside(root,root/'pending.json'),{'backup':tx.name})
    try:
        for name in names:
            if name in desired: atomic(inside(root, game/name), desired[name])
            else: inside(root, game/name).unlink(missing_ok=True)
        if not (inst/'instance.cfg').exists():
            atomic(inside(root, inst/'instance.cfg'), b'[General]\nConfigVersion=1.2\nInstanceType=OneSix\nname=Hunters & Gates\nOverrideMemory=true\nMinMemAlloc=1024\nMaxMemAlloc=6144\n')
        # Loader changes are owned and backed up along with the files.
        loader = inst/'mmc-pack.json'
        write_json(inside(root, loader), {'formatVersion': 1, 'components': [
            {'uid':'net.minecraft','version':'1.21.1','important':True},
            {'uid':'net.neoforged','version':lock['neoforge'],'important':True}]})
        prism = inside(root, root/'prism/prismlauncher.cfg')
        if not prism.exists(): atomic(prism, b'[General]\nConfigVersion=1.3\nInstanceDir=instances\n')
        record = {'schema':1, 'repository':'anjo7778/Hunters-and-Gates', 'commit':commit,
                  'version':m['version'], 'minecraft':'1.21.1','neoforge':lock['neoforge'], 'files':hashes, 'backup':tx.name}
        write_json(meta, record)
        write_json(tx/'complete.json', {'ok':True})
        inside(root,root/'pending.json').unlink(missing_ok=True)
        return record
    except BaseException:
        for name, data in before.items():
            f = inside(root, game/name)
            if data is None: f.unlink(missing_ok=True)
            else: atomic(f, data)
        if previous_meta is None: meta.unlink(missing_ok=True)
        else: atomic(meta, previous_meta)
        if (tx/'mmc-pack.json').exists(): atomic(inst/'mmc-pack.json', (tx/'mmc-pack.json').read_bytes())
        else:(inst/'mmc-pack.json').unlink(missing_ok=True)
        if not read_json(tx/'transaction.json')['had_config']:(inst/'instance.cfg').unlink(missing_ok=True)
        inside(root,root/'pending.json').unlink(missing_ok=True)
        raise


def recover(root):
    """Recover an interrupted transaction before permitting another synchronization."""
    pending=inside(root,root/'pending.json')
    if not pending.is_file():return
    name=read_json(pending).get('backup','')
    if not re.fullmatch(r'[a-f0-9]{32}',name):raise PackError('Invalid interrupted transaction.')
    tx=inside(root,root/'backups'/name);journal=read_json(tx/'transaction.json')
    if not (tx/'complete.json').is_file():
        inst=inside(root,root/'prism/instances/MTS-Hunters-and-Gates')
        for name,exists in journal['files'].items():
            relative(name)
            if name.split('/')[0] not in {'mods','config','defaultconfigs'}:raise PackError('Unsafe recovery path.')
            f=inside(root,inst/'.minecraft'/name)
            if exists:atomic(f,inside(root,tx/name).read_bytes())
            else:f.unlink(missing_ok=True)
        for name,flag,backup in [('.mts-pack.json','had_meta','previous-meta.json'),('mmc-pack.json','had_loader','mmc-pack.json')]:
            f=inside(root,inst/name)
            if journal[flag]:atomic(f,inside(root,tx/backup).read_bytes())
            else:f.unlink(missing_ok=True)
        if not journal['had_config']:inside(root,inst/'instance.cfg').unlink(missing_ok=True)
    pending.unlink(missing_ok=True)


def rollback(root):
    root = Path(root).absolute()
    with exclusive(root):
        inst = inside(root, root/'prism/instances/MTS-Hunters-and-Gates')
        if game_running(inst): raise PackError('Close Hunters & Gates before rollback.')
        meta = inside(root, inst/'.mts-pack.json'); current = read_json(meta)
        for name,sha in current['files'].items():
            relative(name)
            f=inside(root,inst/'.minecraft'/name)
            if f.is_file() and file_hash(f)!=sha:raise PackError('Local file changed; resolve it before rollback: '+name)
        backup = current.get('backup', '')
        if not re.fullmatch(r'[a-f0-9]{32}', backup): raise PackError('No valid rollback backup.')
        tx = inside(root, root/'backups'/backup); journal = read_json(tx/'transaction.json')
        if not journal['previous'].get('commit'): raise PackError('No earlier installed pack version.')
        for name, exists in journal['files'].items():
            relative(name)
            if name.split('/')[0] not in {'mods','config','defaultconfigs'}: raise PackError('Unsafe rollback path.')
            f = inside(root, inst/'.minecraft'/name)
            if exists: atomic(f, inside(root, tx/name).read_bytes())
            else: f.unlink(missing_ok=True)
        if (tx/'mmc-pack.json').is_file(): atomic(inst/'mmc-pack.json', (tx/'mmc-pack.json').read_bytes())
        write_json(meta, journal['previous'])
        return journal['previous']


def verify_installed(root):
    root=Path(root).absolute()
    with exclusive(root):
        inst=inside(root,root/'prism/instances/MTS-Hunters-and-Gates')
        if game_running(inst):raise PackError('Hunters & Gates is already running.')
        recover(root)
        record=read_json(inside(root,inst/'.mts-pack.json'))
        for name,sha in record['files'].items():
            relative(name)
            if name.split('/')[0] not in {'mods','config','defaultconfigs'}:raise PackError('Unsafe install record.')
            f=inside(root,inst/'.minecraft'/name)
            if not f.is_file() or file_hash(f)!=sha:raise PackError('Managed pack file is missing or changed: '+name)
        mods={f.name for f in (inst/'.minecraft/mods').glob('*.jar')}
        if mods!={Path(n).name for n in record['files'] if n.startswith('mods/')}:
            raise PackError('Unmanaged mod found; synchronize or resolve the conflict before launching.')
        components=read_json(inside(root,inst/'mmc-pack.json'))['components']
        versions={c['uid']:c['version'] for c in components}
        if versions.get('net.minecraft')!=record['minecraft'] or versions.get('net.neoforged')!=record['neoforge']:
            raise PackError('Profile loader differs from the installed pack.')
        return record
