"""Approved invocation-only output routing; original sources and archived outputs remain untouched."""
from pathlib import Path
import json, os, shutil
CACHE=Path(__file__).resolve().parent
REPO=CACHE.parent/'hunters-monarchs'
ROUTED=os.environ.get('HG_ROUTED_OUTPUTS','false')=='true'
BUILD_ROOT=Path('/tmp/hunters-monarchs-build-20261206')
EVIDENCE_ROOT=Path('/tmp/hunters-monarchs-verification-20261206') if ROUTED else CACHE
ADDON_BUILD=BUILD_ROOT/'addon' if ROUTED else REPO/'addon/build'
PROVIDER_BUILD=BUILD_ROOT/'wukongProvider' if ROUTED else REPO/'wukong-port-compile/build'

def prepare_output_root():
    if ROUTED:
        for path in (BUILD_ROOT,EVIDENCE_ROOT,ADDON_BUILD,PROVIDER_BUILD):
            if path.is_symlink():raise RuntimeError('Refusing a replaced routed output root')
            path.mkdir(parents=True,exist_ok=True)
    return EVIDENCE_ROOT

def paths():
    return {'routing_enabled':ROUTED,'source_repository':str(REPO),'addon_build':str(ADDON_BUILD),
            'wukong_provider_build':str(PROVIDER_BUILD),'new_evidence_root':str(EVIDENCE_ROOT),
            'gradle_build_cache_enabled':not ROUTED,'source_and_prior_outputs_unchanged':True}

def preflight(output):
    primary=shutil.disk_usage(EVIDENCE_ROOT);workspace=shutil.disk_usage(REPO)
    record=paths()|{'output_free_bytes':primary.free,'output_minimum_free_bytes':int(1.5*1024**3),
                   'workspace_free_bytes':workspace.free,
                   'workspace_minimum_free_bytes':512*1024**2 if ROUTED else int(1.5*1024**3),
                   'scope':'The unchanged 1.5 GiB floor applies to actual heavy build/world/evidence outputs. Approved tmpfs routing retains a separate 512 MiB reserve for remaining workspace Gradle metadata; large build-cache writes are disabled.'}
    if ROUTED and (ADDON_BUILD.stat().st_dev!=EVIDENCE_ROOT.stat().st_dev or PROVIDER_BUILD.stat().st_dev!=EVIDENCE_ROOT.stat().st_dev):
        raise RuntimeError('Build and evidence outputs are not on the verified same filesystem')
    (output/'filesystem-space-before.json').write_text(json.dumps(record,indent=2)+'\n')
    (output/'output-paths.json').write_text(json.dumps(paths(),indent=2)+'\n')
    if primary.free<record['output_minimum_free_bytes'] or workspace.free<record['workspace_minimum_free_bytes']:
        raise SystemExit('Refusing invocation below its actual output or workspace metadata reserve')
