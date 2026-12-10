"""Replay the isolated GPL CityWorld terrain patch against the exact original source."""
from __future__ import annotations
import argparse
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import shutil
import subprocess
import sys
import tarfile
import tempfile
import time
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'docs/modern-city-overhaul/vendor/cityworld'


def run_gradle(command: list[str], log_path: Path) -> None:
    """Retry observed dependency throttling within the original 900-second budget."""
    deadline = time.monotonic() + 900
    with log_path.open('ab', buffering=0) as log:
        for attempt in range(1, 4):
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise subprocess.TimeoutExpired(command, 900)
            log.write(f'CityWorld Gradle attempt {attempt}/3\n'.encode())
            start = log.tell()
            try:
                subprocess.run(command, stdout=log, stderr=subprocess.STDOUT,
                               check=True, timeout=remaining)
                return
            except subprocess.CalledProcessError:
                # Read only this attempt, retaining every original diagnostic.
                with log_path.open('rb') as recorded:
                    recorded.seek(max(start, log_path.stat().st_size - 65536))
                    tail = recorded.read().lower()
                delay = 2 ** attempt
                if (attempt == 3 or b'received status code 429' not in tail
                        or b'error:' in tail or b'compilation failed' in tail
                        or deadline - time.monotonic() <= delay):
                    raise
                log.write(f'Pinned dependency resolution was throttled; retry in {delay}s.\n'.encode())
                time.sleep(delay)


def digest(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def verified_inputs(source: Path | None = None) -> dict:
    source = SOURCE if source is None else source
    metadata = json.loads((source / 'source.json').read_text(encoding='utf-8'))
    if metadata['revision'] != '96353dc12247ed15cefcc4385f59e9b03e29149c':
        raise ValueError('Unexpected CityWorld source revision')
    if digest(source / 'terrain.patch') != metadata['patch_sha256']:
        raise ValueError('CityWorld patch differs from its source manifest')
    return metadata


def extract_source(archive: Path, output: Path) -> None:
    """Validate the complete archive before creating any output paths."""
    with tarfile.open(archive, 'r:') as source:
        entries = source.getmembers()
        if len(entries) > 100_000 or sum(item.size for item in entries) > 256 * 1024 * 1024:
            raise ValueError('CityWorld source archive exceeds its bounds')
        seen = set()
        for item in entries:
            name = PurePosixPath(item.name)
            if (not name.parts or name.is_absolute() or '..' in name.parts
                    or '\\' in item.name or ':' in item.name
                    or not (item.isdir() or item.isfile()) or item.size < 0):
                raise ValueError('Unsafe CityWorld source archive member')
            key = str(name).casefold()
            if key in seen:
                raise ValueError('Ambiguous CityWorld source archive member')
            seen.add(key)
        if output.exists():
            raise FileExistsError('Preserve the existing source/build; choose a new output directory')
        output.mkdir(parents=True)
        for item in entries:
            path = output.joinpath(*PurePosixPath(item.name).parts)
            if item.isdir():
                path.mkdir(parents=True, exist_ok=True)
            else:
                path.parent.mkdir(parents=True, exist_ok=True)
                with path.open('xb') as target, source.extractfile(item) as data:
                    while block := data.read(65536):
                        target.write(block)
                path.chmod(item.mode & 0o777)


def prepare(checkout: Path, output: Path, tellus: Path, source: Path = SOURCE) -> dict:
    metadata = verified_inputs(source)
    output = output.resolve()
    work = (ROOT / 'work/vendor-build').resolve()
    if output == work or not output.is_relative_to(work):
        raise ValueError('Build output must be a fresh directory under work/vendor-build')
    if output.exists():
        raise FileExistsError('An existing source/build may not be replaced')
    pins = json.loads((ROOT / 'addon/modern-city-dependencies.lock.json').read_text(encoding='utf-8'))
    pin = next(item for item in pins['mods'] if item['modId'] == 'tellus')
    if not tellus.is_file() or tellus.stat().st_size != pin['size'] or digest(tellus) != pin['sha256']:
        raise ValueError('Tellus compile dependency does not match the original locked JAR')
    revision = subprocess.check_output(['git', '-C', str(checkout), 'rev-parse', metadata['revision'] + '^{commit}'], text=True).strip()
    if revision != metadata['revision']:
        raise ValueError('Wrong upstream source')
    epoch = subprocess.check_output(['git', '-C', str(checkout), 'show', '-s', '--format=%ct', revision], text=True).strip()
    output.parent.mkdir(parents=True, exist_ok=True)
    fd, temporary = tempfile.mkstemp(prefix='cityworld-original-', suffix='.tar', dir=output.parent)
    try:
        with os.fdopen(fd, 'wb') as archive:
            subprocess.run(['git', '-C', str(checkout), 'archive', '--format=tar', revision,
                            'build.gradle', 'gradle.properties', 'settings.gradle', 'gradle',
                            'gradlew', 'gradlew.bat', 'src', 'LICENSE', 'README.md'],
                           stdout=archive, check=True, timeout=180)
        extract_source(Path(temporary), output)
    finally:
        Path(temporary).unlink(missing_ok=True)
    # The upstream Git objects contain CRLF; the reviewed portable diff uses LF.
    for name in metadata['modified_source_sha256']:
        path = output / name
        if path.is_file():
            path.write_bytes(path.read_bytes().replace(b'\r\n', b'\n'))
    subprocess.run(['git', '-C', str(output), 'init', '--quiet'], check=True)
    for arguments in [['--check'], []]:
        subprocess.run(['git', '-C', str(output), '-c', 'core.autocrlf=false', 'apply', '--whitespace=error', *arguments, str(source / 'terrain.patch')], check=True)
    for path, expected in metadata['modified_source_sha256'].items():
        if digest(output / path) != expected:
            raise ValueError('Patched source differs from the reviewed source manifest: ' + path)
    return {**metadata, 'upstream_epoch': epoch, 'output': str(output), 'tellus_sha256': pin['sha256'], 'status': 'SOURCE_PREPARED_ONLY'}


def build_with_dependency_retry(command: list[str], output: Path, result: dict) -> None:
    """Retry only explicit dependency-fetch throttling/unavailability, within the original 900 seconds.

    This never invokes Minecraft, changes source, skips artifact verification or retries a compiler failure.
    Every attempt remains immutable; the historical build-log path contains the latest attempt.
    """
    deadline = time.monotonic() + 900
    attempts = result.setdefault('build_attempts', [])
    for number in range(1, 4):
        remaining = deadline - time.monotonic()
        if remaining <= 0:
            raise subprocess.TimeoutExpired(command, 900)
        path = output / f'hg-terrain-build-attempt-{number}.log'
        started = time.monotonic()
        completed = None
        created = False
        try:
            with path.open('xb') as log:
                created = True
                completed = subprocess.run(command, stdout=log, stderr=subprocess.STDOUT, check=False, timeout=remaining)
        finally:
            if created:
                shutil.copyfile(path, output / 'hg-terrain-build.log')
                attempts.append({'number': number, 'log': path.name, 'sha256': digest(path),
                                 'returncode': None if completed is None else completed.returncode,
                                 'elapsed_seconds': round(time.monotonic() - started, 3)})
        if completed.returncode == 0:
            return
        tail = path.read_text(encoding='utf-8', errors='replace')[-64_000:]
        transient = (('Could not resolve' in tail or 'Could not get resource' in tail)
                     and re.search(r'Received status code (429|503)\b', tail) is not None
                     and 'Compilation failed' not in tail and not re.search(r'\berror:', tail))
        if not transient or number == 3:
            print(tail[-16_000:], file=sys.stderr)
            raise subprocess.CalledProcessError(completed.returncode, command)
        delay = 10 * number
        if deadline - time.monotonic() <= delay:
            raise subprocess.TimeoutExpired(command, 900)
        print(f'Original dependency fetch returned HTTP 429/503; preserved attempt {number}; retry in {delay}s', flush=True)
        time.sleep(delay)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--checkout', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--tellus', type=Path, required=True)
    parser.add_argument('--build', action='store_true')
    parser.add_argument('--profile', choices=['terrain', 'civilization', 'construction'], default='terrain')
    args = parser.parse_args()
    source = SOURCE if args.profile == 'terrain' else SOURCE.parent / ('cityworld-construction' if args.profile == 'construction' else 'cityworld-civilization')
    result = prepare(args.checkout.resolve(), args.output.resolve(), args.tellus.resolve(), source)
    receipt = args.output / 'hg-terrain-build.json'
    receipt.write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    if args.build:
        wrapper = ROOT / 'addon' / ('gradlew.bat' if os.name == 'nt' else 'gradlew')
        command = [str(wrapper), '-p', str(args.output.resolve()), '--no-daemon',
                   '-PhgTellusCompileJar=' + str(args.tellus.resolve()),
                   '-PhgTerrainPatchSha=' + result['patch_sha256'],
                   '-PhgTerrainBuildEpoch=' + result['upstream_epoch'], 'jar']
        try:
            build_with_dependency_retry(command, args.output, result)
            jars = list((args.output / 'build/libs').glob('cityworld-*.jar'))
            if len(jars) != 1:
                raise ValueError('Expected one source-built CityWorld artifact')
            jar = jars[0]
            with zipfile.ZipFile(jar) as artifact:
                required = 'me/daddychurchill/CityWorld/worldgen/TellusTerrainBridge.class'
                if required not in artifact.namelist():
                    raise ValueError('Built JAR lacks its actual native terrain bridge')
                manifest = artifact.read('META-INF/MANIFEST.MF').replace(b'\r\n ', b'')
                if result['patch_sha256'].encode() not in manifest:
                    raise ValueError('Built JAR lacks its exact source-patch identity')
            result.update(status='BUILT_NOT_GAMEPLAY_VERIFIED', jar=str(jar.resolve()), jar_size=jar.stat().st_size, jar_sha256=digest(jar))
        except Exception as error:
            result.update(status='BUILD_FAILED', error=str(error))
            raise
        finally:
            receipt.write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    print(json.dumps({key: result[key] for key in ['status', 'output', 'patch_sha256']}, indent=2))


if __name__ == '__main__':
    main()
