from pathlib import Path
import json,re,shutil,sys
r=Path(__file__).resolve().parent.parent.resolve()
name=sys.argv[1]
assert re.fullmatch(r'finish-monarch-solo-[a-z0-9-]+',name)
base=(r/'addon/build/gametest-world').resolve();source=(base/'world').resolve();cache=Path('E:/CodexBuildCache/gradle/monarch-test-world-archives').resolve();cache.mkdir(parents=True,exist_ok=True);destination=(cache/(name+'-prior-world')).resolve()
assert source.is_relative_to(base) and destination.parent==cache and source.is_dir() and not source.is_symlink()
complete_header=(source/'level.dat').is_file()
interrupted_owned_world=(source/'session.lock').is_file() and all((source/'data'/name).is_file()
    for name in ('huntersgates_monarch_solo_trials.dat','huntersgates_world_powers.dat'))
assert (complete_header or interrupted_owned_world) and not destination.exists()
shutil.move(str(source),str(destination))
print(json.dumps({'preserved_disposable_world':str(destination),'fresh_world_for':name,'complete_world_header':complete_header}))
