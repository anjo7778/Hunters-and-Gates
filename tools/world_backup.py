"""Offline world backup before a reviewed Hunters & Gates migration.

This is an operator tool, not a live-server backup or automatic restore.
It takes the existing Minecraft session lock, excludes only that transient
lock file, preserves the rest of the world tree, and verifies exact bytes.
Keep Minecraft and external world editors closed throughout.
"""
import argparse
from contextlib import contextmanager
import hashlib
import json
import os
from pathlib import Path
import shutil
import stat
import sys

CHUNK = 1024 * 1024


class BackupError(RuntimeError):
    pass


def checked_mode(path):
    info = path.lstat()
    if stat.S_ISLNK(info.st_mode) or getattr(info, "st_file_attributes", 0) & 0x400:
        raise BackupError("Symbolic links and reparse points are not supported: " + str(path))
    return info.st_mode


@contextmanager
def world_lock(world):
    path = world / "session.lock"
    if not stat.S_ISREG(checked_mode(path)):
        raise BackupError("Expected an existing regular Minecraft session.lock")
    with path.open("r+b") as handle:
        # Java Minecraft DirectoryLock takes an exclusive native file lock.
        # Windows uses byte-range locking; POSIX uses record locks (not flock).
        if os.name == "nt":
            import msvcrt
            def acquire():
                handle.seek(0)
                msvcrt.locking(handle.fileno(), msvcrt.LK_NBLCK, 1)
            def release():
                handle.seek(0)
                msvcrt.locking(handle.fileno(), msvcrt.LK_UNLCK, 1)
        elif os.name == "posix":
            import fcntl
            def acquire():
                fcntl.lockf(handle, fcntl.LOCK_EX | fcntl.LOCK_NB)
            def release():
                fcntl.lockf(handle, fcntl.LOCK_UN)
        else:
            raise BackupError("Unsupported session-lock platform")
        try:
            acquire()
        except OSError as exc:
            raise BackupError("World session lock unavailable; close Minecraft and retry") from exc
        try:
            yield
        finally:
            release()


def inventory(root, *, source=False):
    directories, files = [], []
    def visit(folder):
        for path in sorted(folder.iterdir(), key=lambda p: p.name):
            relative = path.relative_to(root).as_posix()
            if source and relative == "session.lock":
                continue
            mode = checked_mode(path)
            if stat.S_ISDIR(mode):
                directories.append(relative)
                visit(path)
            elif stat.S_ISREG(mode):
                files.append(relative)
            else:
                raise BackupError("Unsupported world entry: " + relative)
    if not stat.S_ISDIR(checked_mode(root)):
        raise BackupError("Expected a regular world directory")
    visit(root)
    return sorted(directories), sorted(files)


def digest(path):
    result = hashlib.sha256()
    size = 0
    if not stat.S_ISREG(checked_mode(path)):
        raise BackupError("Expected regular file: " + str(path))
    with path.open("rb") as handle:
        while block := handle.read(CHUNK):
            result.update(block)
            size += len(block)
    return {"size": size, "sha256": result.hexdigest()}


def describe(root, *, source=False):
    directories, files = inventory(root, source=source)
    return {"schema": 1, "directories": directories,
            "files": {name: digest(root / name) for name in files}}


def create(world, backup):
    world = Path(world).resolve(strict=True)
    requested = Path(backup)
    if requested.name in ("", ".", ".."):
        raise BackupError("Choose a new backup directory")
    backup = requested.parent.resolve(strict=True) / requested.name
    if backup == world or world in backup.parents:
        raise BackupError("Backup must be outside the source world")
    with world_lock(world):
        before = describe(world, source=True)
        if not any(name in before["files"] for name in ("level.dat", "level.dat_old")):
            raise BackupError("Expected a Minecraft world with level.dat or its recovery copy")
        # Exclusive directory creation protects older backups. On failure,
        # retain the partial copy without a manifest; never delete source data.
        backup.mkdir()
        target = backup / "world"
        target.mkdir()
        for name in before["directories"]:
            (target / name).mkdir(parents=True, exist_ok=True)
        for name in before["files"]:
            src, dst = world / name, target / name
            if not stat.S_ISREG(checked_mode(src)):
                raise BackupError("Source changed during backup: " + name)
            shutil.copy2(src, dst)
        if describe(target) != before or describe(world, source=True) != before:
            raise BackupError("World or copied bytes changed; backup is incomplete")
        # Manifest is written only after the copy and both inventories agree.
        with (backup / "manifest.json").open("x", encoding="utf-8") as handle:
            json.dump(before, handle, sort_keys=True, indent=2)
            handle.write("\n")
            handle.flush()
            os.fsync(handle.fileno())
        return before


def verify(backup):
    backup = Path(backup).resolve(strict=True)
    manifest = backup / "manifest.json"
    if not stat.S_ISREG(checked_mode(manifest)):
        raise BackupError("Expected a completed backup manifest")
    expected = json.loads(manifest.read_text(encoding="utf-8"))
    # Compute the actual tree rather than following paths from a manifest.
    # A malformed or malicious manifest cannot choose files outside the backup.
    actual = describe(backup / "world")
    if expected != actual or not any(name in actual["files"] for name in ("level.dat", "level.dat_old")):
        raise BackupError("Backup inventory or SHA-256 mismatch")
    return actual


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    make = sub.add_parser("create", help="copy a stopped world into a NEW backup directory")
    make.add_argument("world", type=Path)
    make.add_argument("backup", type=Path)
    check = sub.add_parser("verify", help="verify an existing completed backup")
    check.add_argument("backup", type=Path)
    args = parser.parse_args()
    try:
        record = create(args.world, args.backup) if args.command == "create" else verify(args.backup)
    except (OSError, ValueError, BackupError) as exc:
        print("BLOCKED: " + str(exc), file=sys.stderr)
        return 1
    print(json.dumps({"status": "verified_copy", "files": len(record["files"]),
                      "bytes": sum(f["size"] for f in record["files"].values()),
                      "scope": "file_integrity_only; not native save compatibility"}))
    return 0


if __name__ == "__main__":
    sys.exit(main())
