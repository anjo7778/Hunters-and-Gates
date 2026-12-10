"""Retain original bounded regional native reports; never grant qualification."""
from __future__ import annotations
import argparse
import hashlib
import json
from pathlib import Path
import re

# The existing native journey reader and addon report collector use16MiB.
MAX_REPORT_BYTES=16*1024*1024
REPORTS=("gametest-results.xml","logs/latest.log",
    "growth-journey-evidence/automatic-annex-development.json",
    "housing-journey-evidence/full-house-occupancy.json",
    "world/development-journey-evidence/bed-edge-native-movement.json",
    "world/development-journey-evidence/bed-edge-airborne.json")

def retain(directory: Path,output: Path,source: str)->dict:
    if re.fullmatch(r"[0-9a-f]{40}",source) is None:
        raise ValueError("Require the exact original CI source")
    if not directory.is_dir() or directory.is_symlink() or directory.is_junction():
        raise ValueError("Require an original regular native fixture directory")
    if output.exists() or output.resolve().is_relative_to(directory.resolve()):
        raise ValueError("Preserve prior output and keep original native reports untouched")
    output.mkdir(parents=True)
    retained={};unavailable={};total=0
    for name in REPORTS:
        path=directory/name
        parts=[path,*path.parents][:len(Path(name).parts)]
        if not path.is_file() or any(p.is_symlink() or p.is_junction() for p in parts):
            unavailable[name]="missing_or_linked";continue
        before=path.stat()
        if not 0<before.st_size<=MAX_REPORT_BYTES:
            unavailable[name]="empty_or_exceeds_existing_report_bound";continue
        with path.open("rb") as stream:data=stream.read(MAX_REPORT_BYTES+1)
        after=path.stat()
        if len(data)!=before.st_size or before.st_size!=after.st_size or before.st_mtime_ns!=after.st_mtime_ns:
            unavailable[name]="changed_during_read";continue
        target=output/name;target.parent.mkdir(parents=True,exist_ok=True)
        with target.open("xb") as stream:stream.write(data)
        digest=hashlib.sha256(data).hexdigest()
        if hashlib.sha256(target.read_bytes()).hexdigest()!=digest:
            raise ValueError("Original retained report failed readback")
        retained[name]={"bytes":len(data),"sha256":digest};total+=len(data)
    manifest={"schema":1,"status":"original_reports_retained_only","source_commit":source,
        "scope":"Original success/failure bytes only; no gameplay, source-manifest or combined-acceptance qualification",
        "file_limit":len(REPORTS),"file_byte_limit":MAX_REPORT_BYTES,
        "total_byte_limit":len(REPORTS)*MAX_REPORT_BYTES,"retained_bytes":total,
        "retained":retained,"unavailable":unavailable}
    with (output/"retained-originals.json").open("x",encoding="utf-8",newline="\n") as stream:
        json.dump(manifest,stream,indent=2);stream.write("\n")
    return manifest

def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument("--directory",required=True,type=Path);p.add_argument("--output",required=True,type=Path)
    p.add_argument("--source",required=True);a=p.parse_args()
    print(json.dumps(retain(a.directory,a.output,a.source),sort_keys=True))
if __name__=="__main__":main()
