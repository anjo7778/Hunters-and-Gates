"""Normal packaged-runtime world startup; test observer never enters user files."""
from pathlib import Path,PurePosixPath
import argparse,json,hashlib,os,shutil,subprocess,sys,tarfile,time,zipfile
ROOT=Path(__file__).resolve().parents[1]

def digest(p):return hashlib.sha256(p.read_bytes()).hexdigest()

def dedicated_arguments(values, game):
    if not values or values[0]!="cpw.mods.bootstraplauncher.BootstrapLauncher":
        raise ValueError("Expected the exact native BootstrapLauncher entrypoint")
    if "--launchTarget" not in values or values[values.index("--launchTarget")+1] != "forgeclientdev":
        raise ValueError("Expected the staged native client launcher")
    if "--gameDir" not in values:
        raise ValueError("Missing staged client game directory")
    result=[values[0],"--launchTarget","forgeserverdev"]
    for flag in ("--fml.fmlVersion","--fml.mcVersion","--fml.neoForgeVersion","--fml.neoFormVersion"):
        if flag not in values or values.index(flag)+1 >= len(values):
            raise ValueError("Missing native platform version: "+flag)
        result.extend([flag,values[values.index(flag)+1]])
    return result+["--gameDir",str(game),"--nogui"]

def run(runtime, output, export):
    BASE=Path(runtime).resolve();OUT=Path(output).resolve();EXPORT=Path(export).resolve()
    if not OUT.is_relative_to((ROOT/"work").resolve()):
        raise ValueError("Smoke output must be a new diagnostic directory under repository work")
    if os.name!="nt":
        raise ValueError("This smoke opens a staged Windows player-runtime snapshot")
    record=json.loads((BASE/"prepared-runtime.json").read_text())
    final=Path(record["working_directory"]).parent
    assert (BASE/"NOT_READY.txt").is_file() and not OUT.exists()
    for name,expected in record["runtime_files"].items():
        item=(BASE/name).resolve()
        assert item.is_relative_to(BASE),"Runtime entry escapes staging"
        assert digest(item)==expected,"Immutable runtime changed: "+name
    subjects=list((BASE/".minecraft/mods").glob("hg-city-dev-resources-*.jar"))
    if len(subjects)!=1:raise ValueError("Expected one ordinary city registry resource JAR")
    subject=subjects[0]
    assert digest(subject)==record["resource_mod_sha256"]
    OUT.mkdir();game=OUT/"game";game.mkdir();(game/"mods").mkdir()
    manifest=json.loads((EXPORT/"manifest.json").read_text())
    assert manifest["schema"]==1 and manifest["status"]=="VERIFIED_GENERATOR_PREVIEW"
    assert manifest["source"]==record["source"] and manifest["terrain_mode"]=="tellus"
    assert len(manifest["files"])<=20000 and manifest["uncompressed_bytes"]<=512*1024*1024
    archive=EXPORT/manifest["archive"];assert digest(archive)==manifest["archive_sha256"]
    expected={x["path"]:x for x in manifest["files"]};seen=set()
    world=game/"world";world.mkdir()
    with tarfile.open(archive,"r|gz") as bundle:
        for m in bundle:
            path=PurePosixPath(m.name)
            assert m.isfile() and not path.is_absolute() and path.parts[0]=="world" and ".." not in path.parts and ":" not in m.name and "\\" not in m.name
            key=PurePosixPath(*path.parts[1:]).as_posix();entry=expected[key]
            assert key not in seen and m.size==entry["size"] and m.size<512*1024*1024
            target=world/Path(*path.parts[1:]);assert target.resolve().is_relative_to(world.resolve())
            target.parent.mkdir(parents=True,exist_ok=True)
            with target.open("xb") as sink:shutil.copyfileobj(bundle.extractfile(m),sink)
            assert digest(target)==entry["sha256"];seen.add(key)
    assert seen==set(expected)
    for directory in ("config","defaultconfigs"):
        source=BASE/".minecraft"/directory
        if source.exists():shutil.copytree(source,game/directory)
    shutil.copy2(subject,game/"mods"/subject.name)
    (game/"city-player-package-smoke.marker").write_text("ISOLATED NORMAL-STARTUP COPY ONLY; NEVER A USER SAVE\n")
    (game/"eula.txt").write_text("eula=true\n")
    (game/"server.properties").write_text("server-ip=127.0.0.1\nserver-port=0\nonline-mode=false\nlevel-name=world\nview-distance=2\nsimulation-distance=3\nmax-tick-time=180000\n")
    def mapped(value):
        return value.replace(str(final),str(BASE)).replace(final.as_posix(),BASE.as_posix())
    command=[mapped(x) for x in record["command"]]
    cp=command[command.index("-cp")+1]
    java=Path(command[0]).with_name("java.exe")
    classes=OUT/"observer-classes";classes.mkdir()
    source=ROOT/"addon/src/cityPlayerSmoke/java/com/huntersandgates/test/city/CityPlayerPackageSmoke.java"
    javac_args=OUT/"observer-javac.args"
    args=["-proc:none","--release","21","-encoding","UTF-8","-cp",cp,"-d",str(classes),str(source)]
    javac_args.write_text("\n".join(json.dumps(x) for x in args)+"\n")
    subprocess.run([str(java.with_name("javac.exe")),"@"+str(javac_args)],check=True,cwd=OUT)
    with zipfile.ZipFile(game/"mods/hg-player-package-smoke.jar","x",compression=zipfile.ZIP_DEFLATED) as z:
        for p in classes.rglob("*.class"):z.write(p,p.relative_to(classes).as_posix())
        z.writestr("META-INF/neoforge.mods.toml",'modLoader="javafml"\nloaderVersion="[4,)"\nlicense="All Rights Reserved"\n[[mods]]\nmodId="huntersgates_city_package_smoke"\nversion="0.1.0"\ndisplayName="HG Player Package Startup Smoke - TEST ONLY"\n')
    vm=[json.loads(line) for line in (BASE/"client-vmargs.txt").read_text().splitlines() if line.strip()]
    legacy=OUT/"server-legacy-classpath.txt"
    legacy.write_text(mapped((BASE/"legacy-classpath.txt").read_text()))
    vm=[("-DlegacyClassPath.file="+str(legacy)) if x.startswith("-DlegacyClassPath.file=") else mapped(x) for x in vm]
    vmfile=OUT/"server-vmargs.txt";vmfile.write_text("\n".join(json.dumps(x) for x in vm)+"\n")
    values=[json.loads(line) for line in (BASE/"client-args.txt").read_text().splitlines() if line.strip()]
    program=dedicated_arguments(values,game)
    argsfile=OUT/"server-args.txt";argsfile.write_text("\n".join(json.dumps(x) for x in program)+"\n")
    for i,arg in enumerate(command):
        if arg=="@"+str(BASE/"client-vmargs.txt"):command[i]="@"+str(vmfile)
        elif arg=="@"+str(BASE/"client-args.txt"):command[i]="@"+str(argsfile)
    command[0]=str(java)
    command[1:1]=["-Dhuntersgates.playerPackageSmoke=true","-Dhuntersgates.playerPackageSource="+record["source"]]
    environment=dict(os.environ);shadow=OUT/"environment"
    for name in ("home","roaming","local","temp","prefs"):(shadow/name).mkdir(parents=True)
    environment.update(USERPROFILE=str(shadow/"home"),APPDATA=str(shadow/"roaming"),LOCALAPPDATA=str(shadow/"local"),TEMP=str(shadow/"temp"),TMP=str(shadow/"temp"),PYTHONDONTWRITEBYTECODE="1")
    environment["JAVA_TOOL_OPTIONS"]="-Djava.io.tmpdir="+str(shadow/"temp")+" -Duser.home="+str(shadow/"home")+" -Djava.util.prefs.userRoot="+str(shadow/"prefs")+" -Djava.util.prefs.systemRoot="+str(shadow/"prefs")+" -XX:ActiveProcessorCount=6 -XX:-UsePerfData"
    with (OUT/"server.log").open("wb") as log:
        process=subprocess.Popen(command,cwd=game,env=environment,stdout=log,stderr=subprocess.STDOUT,creationflags=subprocess.CREATE_NO_WINDOW)
        (OUT/"process.json").write_text(json.dumps({"pid":process.pid,"source":record["source"],"world_copy":str(world),"scope":"Owned dedicated startup copy only; no player instance opened or stopped."},indent=2))
        try:code=process.wait(timeout=240)
        except subprocess.TimeoutExpired:
            process.terminate();process.wait(timeout=15);raise
    result_path=game/"player-package-result.json"
    if code!=0 or not result_path.is_file():
        raise RuntimeError("Normal packaged startup failed before its native result; process exit="+str(code)+"; inspect "+str(OUT/"server.log"))
    result=json.loads(result_path.read_text())
    assert code==0 and result["status"]=="PASSED" and result["source"]==record["source"],result
    (OUT/"receipt.json").write_text(json.dumps({"status":"PASSED","native_result":result,"resource_jar_sha256":digest(subject),"original_world_archive_sha256":manifest["archive_sha256"],"observer_source_sha256":digest(source),"log_sha256":digest(OUT/"server.log"),"uses_immutable_player_runtime":True,"user_saves_modified":False},indent=2)+"\n")
    print(json.dumps(result,indent=2))

if __name__=="__main__":
    parser=argparse.ArgumentParser(description="Open a verified combined-terrain world copy with the immutable Windows player package on a normal headless server.")
    parser.add_argument("--runtime",type=Path,required=True)
    parser.add_argument("--output",type=Path,required=True)
    parser.add_argument("--export",type=Path,required=True)
    args=parser.parse_args();run(args.runtime,args.output,args.export)
