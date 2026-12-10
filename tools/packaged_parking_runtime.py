"""Strict packaged-input and actual-JVM receipts for the separate parking proof.

No loose receipt is rewritten into a packaged one. The original gameplay,
commissioning and stopped-world checks remain in their existing verifiers.
"""
from __future__ import annotations

import hashlib
import io
import json
import os
from pathlib import Path
import re
import zipfile

import city_provider_package as city_package
import native_parking_profiles as profiles
import publish_power_release as core_package
import wukong_provider

CORE_VERSION = "0.6.0-alpha.5"
CORE_PATH = f"addon/build/libs/huntersgates-{CORE_VERSION}.jar"
PROVIDER_PATH = "addon/build/libs/" + city_package.FILENAME
LAUNCH_INPUT = "addon/build/city-parking-packaged-launch.json"
FIXTURE_ROOTS = ("addon/build/classes/java/cityParkingTest", "addon/build/resources/cityParkingTest")
FIXTURE_ID = "huntersgates_city_parking_test"
ARTIFACT_PATHS = {"huntersgates": CORE_PATH, city_package.MOD_ID: PROVIDER_PATH}
REPRESENTATIVES = {
    "huntersgates": ("com/huntersandgates/HuntersGates.class",
                     "com/huntersandgates/transport/service/TransportService.class",
                     "com/huntersandgates/transport/service/NativeRoadNavigation.class",
                     "com/huntersandgates/evolution/time/LivingTimeServer.class"),
    city_package.MOD_ID: ("com/huntersandgates/cityprovider/CityWorldProvider.class",),
    "wukong": ("com/p1nero/wukong/WukongMoveset.class",),
}
SHA = re.compile(r"[a-f0-9]{64}\Z")
REVISION = re.compile(r"[a-f0-9]{40}\Z")


def require(condition, message):
    if not condition:
        raise ValueError(message)


def digest(path):
    require(path.is_file() and not path.is_symlink(), "Missing or linked packaged input: " + str(path))
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def read(path, limit=8*1024*1024):
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= limit,
            "Missing, linked or unbounded packaged receipt: " + str(path))
    value = city_package._json(path.read_bytes())
    require(type(value) is dict, "Packaged receipt must be an object")
    return value


def hash_inventory(value):
    return (type(value) is dict and bool(value) and all(type(name) is str and name and
            type(checksum) is str and SHA.fullmatch(checksum) for name, checksum in value.items()))


def retain_artifacts(directory, root, manifest):
    """Retain original inspected bytes outside the world, never install/restore."""
    require(manifest.get("runtime_profile") == profiles.PACKAGED, "Only packaged proof retains packaged artifacts")
    folder = directory/"packaged-artifacts"
    require(not folder.exists() and not any(parent.is_symlink() for parent in (folder, *folder.parents)),
            "Packaged artifact evidence must be new and cannot follow links")
    folder.mkdir()
    for mod_id, relative in ARTIFACT_PATHS.items():
        artifact = manifest["artifacts"][mod_id]
        original = root/relative
        require(digest(original) == artifact["sha256"] and original.stat().st_size == artifact["size"],
                "Actual packaged artifact changed before retention")
        with (folder/Path(relative).name).open("xb") as output:
            output.write(original.read_bytes()); output.flush(); os.fsync(output.fileno())
    verify_retained_artifacts(directory, manifest)


def verify_retained_artifacts(directory, manifest):
    folder = directory/"packaged-artifacts"
    require(folder.is_dir() and not any(parent.is_symlink() for parent in (folder, *folder.parents))
            and {path.name for path in folder.iterdir()} == {Path(name).name for name in ARTIFACT_PATHS.values()},
            "Missing or changed retained paired artifact inventory")
    for mod_id, relative in ARTIFACT_PATHS.items():
        path = folder/Path(relative).name; artifact = manifest["artifacts"][mod_id]
        require(digest(path) == artifact["sha256"] and path.stat().st_size == artifact["size"],
                "Retained actual packaged bytes changed: "+mod_id)


def archive_entries(data):
    with zipfile.ZipFile(io.BytesIO(data)) as jar:
        return {entry.filename: hashlib.sha256(jar.read(entry)).hexdigest()
                for entry in jar.infolist() if not entry.is_dir()}


def validate_launch(launch, root, source):
    require(type(launch) is dict and launch.get("schema") == 1 and launch.get("runtime_profile") == profiles.PACKAGED
            and launch.get("source_commit") == source and type(launch.get("processes")) is dict
            and set(launch["processes"]) == set(profiles.PHASES), "Missing exact packaged ModDev launch inputs")
    allowed_roots = {(root/name).resolve() for name in FIXTURE_ROOTS}
    required_jars = {(root/name).resolve() for name in ARTIFACT_PATHS.values()}
    forbidden = {(root/"addon/build"/kind/name).resolve() for kind in ("classes/java", "resources") for name in ("main", "cityProvider", "cityProvider-metadata", "cityProvider-civilization", "cityProvider-construction")}
    for phase, row in launch["processes"].items():
        require(type(row) is dict and row.get("main_class") == "net.neoforged.devlaunch.Main"
                and row.get("task") == profiles.TASKS[profiles.PACKAGED][profiles.PHASES.index(phase)],
                "Packaged launch uses a different native task/entrypoint")
        cp = row.get("classpath")
        require(type(cp) is list and 0 < len(cp) <= 512 and all(type(value) is str for value in cp)
                and len(cp) == len(set(cp)), "Packaged classpath is missing, duplicated or unbounded")
        paths = {Path(value).resolve() for value in cp}
        require(required_jars <= paths and not paths.intersection(forbidden), "Packaged classpath has loose production output or lacks an actual artifact")
        for value in cp:
            path = Path(value)
            require(path.is_absolute() and not path.is_symlink() and (path.is_file() or path.resolve() in allowed_roots),
                    "Packaged classpath contains an unbound loose output")
            require(path.name != wukong_provider.FILENAME, "Packaged run must use only the core's nested Wukong provider")
            require(path.suffix.lower() != ".jar" or path.is_file(), "Missing packaged runtime JAR")
        folders = row.get("mod_classes")
        require(type(folders) is str and len(folders) <= 16384, "Missing bounded packaged mod-folder authority")
        require(len(folders.split(os.pathsep)) == len(FIXTURE_ROOTS), "Packaged fixture mod roots are duplicated or missing")
        actual_roots = set()
        for value in folders.split(os.pathsep):
            mod_id, delimiter, path = value.partition("%%")
            require(mod_id == FIXTURE_ID and delimiter and Path(path).is_absolute(), "Only the original test fixture may be a loose mod")
            actual_roots.add(Path(path).resolve())
        require(actual_roots == allowed_roots, "Packaged test fixture roots changed")
        arguments = row.get("jvm_provider_arguments")
        require(type(arguments) is list and len(arguments) <= 64 and all(type(value) is str and len(value) <= 131072 for value in arguments)
                and [value for value in arguments if value.startswith("-Dfml.modFolders=")] == ["-Dfml.modFolders="+folders],
                "Packaged JVM mod-folder arguments differ from their native export")
        require(all(not value.startswith("-Dfml.modFoldersFile=") or value == "-Dfml.modFoldersFile=" for value in arguments),
                "Packaged launch cannot merge an additional mod-folder file")
        hashes = row.get("argument_files_sha256")
        require(hash_inventory(hashes) and len(hashes) == 2 and set(hashes) == {row.get("vm_file"), row.get("program_file")},
                "Missing original generated JVM/program argument files")
        for name, checksum in hashes.items():
            path = Path(name)
            require(path.is_absolute() and path.resolve().is_relative_to(root/"addon/build/moddev") and digest(path) == checksum,
                    "Generated packaged launch arguments changed")
        # The JVM's own java.class.path is independently observed by the native
        # fixture. ModDev's merged provider classpath is retained here unchanged.
    return launch


def source_manifest(root, source, tree, ordinary, provider):
    require(core_package.version_at(root) == CORE_VERSION, "Packaged proof requires the exact core version")
    artifacts = {}
    build_inputs = {}
    resource_inputs = {}
    for mod_id, relative in ARTIFACT_PATHS.items():
        path = root/relative
        require(path.is_file() and not path.is_symlink(), "Missing actual packaged artifact: " + relative)
        limit = core_package.MAX_JAR if mod_id == "huntersgates" else city_package.MAX_JAR
        require(0 < path.stat().st_size <= limit, "Packaged artifact exceeds its unchanged bound")
        data = path.read_bytes()
        if mod_id == "huntersgates":
            try:
                core_package.inspect_jar(data, CORE_VERSION, require_provider=True)
            except core_package.ReleaseError as failure:
                raise ValueError("Actual packaged core failed its original release inspector: "+str(failure)) from failure
            compiled = root/"addon/build/classes/java/main"
            classes = {p.relative_to(compiled).as_posix():digest(p) for p in compiled.rglob("*.class")}
            require(bool(classes), "Missing independently compiled core inputs")
            expected = None
        else:
            compiled = root/"addon/build/classes/java/cityProvider-metadata"
            expected = city_package.source_provenance(root, compiled, verify_dependencies=True)
            require(expected["source"]["revision"] == source and expected["source"]["tree"] == tree,
                    "Provider artifact belongs to a different source commit/tree")
            city_package.inspect_provider(data, expected)
            classes = expected["classes_sha256"]
        entries = archive_entries(data)
        require({name:value for name,value in entries.items() if name.endswith(".class")} == classes,
                "Actual packaged classes differ from the independently compiled source outputs")
        if mod_id == "huntersgates":
            resources = root/"addon/build/resources/main"
            resource_hashes = {p.relative_to(resources).as_posix():digest(p) for p in sorted(resources.rglob("*")) if p.is_file()}
            extras = core_package.PROVIDER_FILES | {"META-INF/MANIFEST.MF"}
            require(bool(resource_hashes) and {name:value for name,value in entries.items()
                    if not name.endswith(".class") and name not in extras} == resource_hashes,
                    "Actual packaged resources differ from the independently processed main resources")
            resource_inputs = {(resources/name).relative_to(root).as_posix():checksum for name,checksum in resource_hashes.items()}
        build_inputs.update({(compiled/name).relative_to(root).as_posix():checksum for name,checksum in classes.items()})
        artifacts[mod_id] = {"path":relative, "filename":path.name, "sha256":digest(path), "size":path.stat().st_size,
                             "version":CORE_VERSION if mod_id == "huntersgates" else city_package.VERSION,
                             "entries_sha256":entries}
        if expected is not None: artifacts[mod_id]["provenance"] = expected
    core = artifacts["huntersgates"]
    with zipfile.ZipFile(root/CORE_PATH) as jar:
        nested = jar.read(wukong_provider.NESTED_PATH)
    nested_report = wukong_provider.inspect_provider(nested)
    nested_entries = archive_entries(nested)
    inventories = []
    for pins in (ordinary, provider):
        inventory = {}
        for name, pin in sorted(pins.items()):
            path = root/"addon/.runtime-libs"/name
            require(digest(path) == pin["sha256"] and path.stat().st_size == pin["size"], "Changed original packaged dependency: "+name)
            inventory[name] = pin["sha256"]
        inventories.append(inventory)
    compiled = {p.relative_to(root).as_posix():digest(p) for base in FIXTURE_ROOTS for p in sorted((root/base).rglob("*")) if p.is_file()}
    require(bool(compiled), "Missing original compiled parking fixture")
    sources = [root/name for name in ("addon/build.gradle", "addon/gradle.properties", "pack.lock.json", "addon/dependencies.lock.json",
               "addon/modern-city-dependencies.lock.json", "tools/run_native_parking_transport.py", "tools/verify_native_parking_transport.py",
               "tools/verify_native_parking_commission.py", "tools/native_parking_profiles.py", "tools/packaged_parking_runtime.py",
               "tools/city_provider_package.py", "tools/publish_power_release.py", "tools/wukong_provider.py")]
    for name in ("main", "cityProvider", "cityProviderPackage", "cityParkingTest"):
        sources.extend(p for p in (root/"addon/src"/name).rglob("*") if p.is_file())
    launch = validate_launch(read(root/LAUNCH_INPUT), root, source)
    return {"schema":2, "source_commit":source, "source_tree":tree, "runtime_profile":profiles.PACKAGED,
            "preset":city_package.PRESET_ID, "source_sha256":{p.relative_to(root).as_posix():digest(p) for p in sorted(sources)},
            "compiled_sha256":compiled, "build_compiled_sha256":build_inputs, "build_resources_sha256":resource_inputs,
            "runtime_sha256":inventories[0], "provider_sha256":inventories[1], "artifacts":artifacts,
            "artifact_sha256":{value["path"]:value["sha256"] for value in artifacts.values()},
            "nested_runtime_sha256":{wukong_provider.NESTED_PATH:nested_report["sha256"]},
            "nested_classes_sha256":{name:nested_entries[name] for name in REPRESENTATIVES["wukong"]},
            "launch":launch, "launch_sha256":digest(root/LAUNCH_INPUT)}


def validate_manifest(manifest, required_fixture):
    errors = []
    def check(value, reason):
        if not value: errors.append(reason)
    if type(manifest) is not dict:
        return ["Packaged manifest must be a JSON object"]
    check(type(manifest.get("schema")) is int and manifest["schema"] == 2 and manifest.get("runtime_profile") == profiles.PACKAGED
          and manifest.get("preset") == city_package.PRESET_ID, "Wrong explicit packaged profile/preset")
    compiled = manifest.get("compiled_sha256", {})
    check(hash_inventory(compiled) and required_fixture <= compiled.keys()
          and all(any(name.startswith(base+"/") for base in FIXTURE_ROOTS) for name in compiled),
          "Packaged runtime must retain only the original fixture as loose compiled input")
    build = manifest.get("build_compiled_sha256")
    check(hash_inventory(build), "Missing independent packaged build inputs")
    build = build if type(build) is dict else {}
    check(all(name.endswith(".class") and any(name.startswith("addon/build/classes/java/"+kind+"/")
                                              for kind in ("main", "cityProvider-metadata")) for name in build),
          "Unexpected independently compiled packaged build input")
    artifacts = manifest.get("artifacts")
    if type(artifacts) is not dict or set(artifacts) != set(ARTIFACT_PATHS):
        return errors + ["Missing exact paired packaged artifacts"]
    for mod_id, relative in ARTIFACT_PATHS.items():
        artifact = artifacts.get(mod_id, {})
        check(type(artifact) is dict and artifact.get("path") == relative
              and artifact.get("filename") == Path(relative).name and type(artifact.get("size")) is int
              and 0 < artifact["size"] <= (core_package.MAX_JAR if mod_id == "huntersgates" else city_package.MAX_JAR)
              and artifact.get("version") == (CORE_VERSION if mod_id == "huntersgates" else city_package.VERSION)
              and type(artifact.get("sha256")) is str and bool(SHA.fullmatch(artifact["sha256"]))
              and hash_inventory(artifact.get("entries_sha256")), "Invalid actual packaged artifact: "+mod_id)
        if mod_id == city_package.MOD_ID:
            try:
                expected = artifact["provenance"];city_package._provenance_contract(expected)
                require(expected["source"]["revision"] == manifest.get("source_commit")
                        and expected["source"]["tree"] == manifest.get("source_tree"), "Packaged provider source changed")
                require(set(artifact["entries_sha256"]) == city_package.FILES, "Packaged provider inventory changed")
                require(all(artifact["entries_sha256"].get(name) == checksum
                            for name, checksum in expected["classes_sha256"].items()),
                        "Packaged provider archive class hashes differ from its independent source")
            except (ValueError, KeyError, TypeError):errors.append("Missing independently bound exact provider provenance")
        if type(artifact) is dict and hash_inventory(artifact.get("entries_sha256")):
            base = "addon/build/classes/java/" + ("main" if mod_id == "huntersgates" else "cityProvider-metadata") + "/"
            classes = {base+name:checksum for name,checksum in artifact["entries_sha256"].items() if name.endswith(".class")}
            check(bool(classes) and classes == {name:checksum for name,checksum in build.items() if name.startswith(base)},
                  "Packaged class archive differs from original independently compiled inputs: "+mod_id)
            check(set(REPRESENTATIVES[mod_id]) <= artifact["entries_sha256"].keys(), "Missing representative packaged owner classes")
    check(manifest.get("artifact_sha256") == {row.get("path"):row.get("sha256") for row in artifacts.values() if type(row) is dict},
          "Packaged whole-artifact hash inventory differs")
    core = artifacts.get("huntersgates") if type(artifacts.get("huntersgates")) is dict else {}
    core_entries = core.get("entries_sha256") if hash_inventory(core.get("entries_sha256")) else {}
    resources = manifest.get("build_resources_sha256")
    check(hash_inventory(resources) and all(name.startswith("addon/build/resources/main/") for name in resources),
          "Missing independently processed packaged main resources")
    if type(resources) is dict:
        extras = core_package.PROVIDER_FILES | {"META-INF/MANIFEST.MF"}
        check({"addon/build/resources/main/"+name:checksum for name,checksum in core_entries.items()
               if not name.endswith(".class") and name not in extras} == resources,
              "Packaged main resource inventory differs from the original processed source")
    check(hash_inventory(manifest.get("nested_runtime_sha256"))
          and set(manifest.get("nested_runtime_sha256", {})) == {wukong_provider.NESTED_PATH}
          and core_entries.get(wukong_provider.NESTED_PATH)
             == manifest.get("nested_runtime_sha256", {}).get(wukong_provider.NESTED_PATH),
          "Missing original nested Wukong provider; external substitution is forbidden")
    check(hash_inventory(manifest.get("nested_classes_sha256"))
          and set(manifest.get("nested_classes_sha256", {})) == set(REPRESENTATIVES["wukong"]),
          "Missing original nested class identities")
    check("built_runtime_sha256" not in manifest, "Packaged evidence cannot admit a separate external Wukong runtime")
    check(hash_inventory({"launch":manifest.get("launch_sha256")}) and type(manifest.get("launch")) is dict
          and manifest["launch"].get("source_commit") == manifest.get("source_commit")
          and manifest["launch"].get("runtime_profile") == profiles.PACKAGED,
          "Missing original packaged launch provenance")
    return errors


def verify_receipt_binding(directory, phase, *reports):
    """Every original cut/stop binds its own already-written native observations."""
    import verify_native_parking_commission as commission
    require(phase in profiles.PHASES and bool(reports), "Unknown/missing packaged receipt phase")
    runtime_file = directory/f"city-parking-runtime-{phase}.json"
    generator_file = directory/f"city-parking-generator-{phase}.json"
    runtime, generator = read(runtime_file), read(generator_file)
    for report in reports:
        require(type(report) is dict and report.get("runtime_profile") == profiles.PACKAGED
                and report.get("runtime_attestation_sha256") == digest(runtime_file)
                and report.get("generator_attestation_sha256") == digest(generator_file)
                and type(report.get("process_id")) is int and report["process_id"] == runtime.get("process_id") == generator.get("process_id")
                and report.get("source") == runtime.get("source") == generator.get("source")
                and report.get("run_id") == runtime.get("run_id") == generator.get("run_id")
                and commission.identity(report.get("session")),
                "Original cut/stop lost its exact actual packaged process binding: "+phase)


def verify_completed_prefix(directory, manifest, through):
    """Fail before the next JVM if its predecessor lacked packaged provenance."""
    import verify_native_parking_commission as commission
    require(through in profiles.PHASES, "Unknown packaged process prefix")
    phases = profiles.PHASES[:profiles.PHASES.index(through)+1]
    reports = [read(directory/(commission.FILES[phase] if phase in commission.CUT_CODES else f"city-parking-{phase}.json"))
               for phase in phases]
    host = read(directory/"city-parking-host.json")
    verify_retained_artifacts(directory, manifest)
    result = verify_attestations(directory, manifest, reports, host, through=through)
    verify_receipt_binding(directory, "prepared", read(directory/commission.FILES["start"]))
    if "fresh" in phases:
        verify_receipt_binding(directory, "fresh", read(directory/commission.FILES["recovered"]),
                               read(directory/"city-parking-fresh-stopped.json"))
    if "reopen" in phases:
        verify_receipt_binding(directory, "reopen", read(directory/"city-parking-reopen-stopped.json"))
    return result


def verify_attestations(directory, manifest, reports, host, *, through=None):
    """Bind observations from every real JVM, including both abrupt exits."""
    import verify_native_parking_commission as commission
    require(manifest.get("runtime_profile") == profiles.PACKAGED, "Packaged runtime proof cannot verify a loose receipt")
    phases = profiles.PHASES
    if through is not None:
        require(through in phases, "Unknown packaged process prefix")
        phases = phases[:phases.index(through)+1]
    require(type(reports) is list and len(reports) == len(phases) and all(type(report) is dict for report in reports)
            and type(host) is dict and host.get("runtime_profile") == profiles.PACKAGED
            and host.get("source") == manifest.get("source_commit") and host.get("source_tree") == manifest.get("source_tree")
            and type(host.get("processes")) is list and len(host["processes"]) == len(phases)
            and all(type(row) is dict for row in host["processes"])
            and [row.get("phase") for row in host["processes"]] == list(phases),
            "Packaged provenance requires the complete original host process sequence")
    manifest_hash = digest(directory/"city-parking-source.json")
    runtime_hashes = {}
    sessions = set()
    pids = set()
    for phase, report, row in zip(phases, reports, host["processes"]):
        runtime_file = directory/f"city-parking-runtime-{phase}.json"
        generator_file = directory/f"city-parking-generator-{phase}.json"
        runtime, generator = read(runtime_file), read(generator_file)
        for observation in (runtime, generator):
            require(type(observation.get("schema")) is int and observation["schema"] == 1
                    and observation.get("status") == "observed" and observation.get("runtime_profile") == profiles.PACKAGED
                    and observation.get("source") == manifest["source_commit"] and observation.get("run_id") == manifest["run_id"]
                    and observation.get("source_manifest_sha256") == manifest_hash and observation.get("phase") == phase
                    and type(observation.get("process_id")) is int and observation["process_id"] == report["process_id"]
                    and row.get("native_process_id") == report["process_id"] and row.get("native_session") == report["session"]
                    and commission.identity(observation.get("session")),
                    "Missing or foreign actual packaged process attestation: "+phase)
            require(commission.timestamp_micros(row["started_utc"]) <= commission.timestamp_micros(observation.get("captured_utc"))
                    <= commission.timestamp_micros(row["finished_utc"]), "Packaged observation lies outside its original native host process")
        runtime_hash, generator_hash = digest(runtime_file), digest(generator_file)
        verify_receipt_binding(directory, phase, report)
        require(report.get("runtime_profile") == profiles.PACKAGED
                and report.get("runtime_attestation_sha256") == runtime_hash
                and report.get("generator_attestation_sha256") == generator_hash
                and generator.get("runtime_attestation_sha256") == runtime_hash
                and generator["session"] == runtime["session"], "Actual cut/paid receipt did not bind its packaged runtime and generator")
        require(runtime["session"] not in sessions and runtime["process_id"] not in pids,
                "Packaged native attestation reused another process/session")
        sessions.add(runtime["session"])
        pids.add(runtime["process_id"])
        mods = runtime.get("mods")
        require(type(mods) is dict and set(mods) == {"huntersgates", city_package.MOD_ID, "wukong"},
                "Missing actual packaged core/provider/nested ModList identities")
        for mod_id in ARTIFACT_PATHS:
            expected = manifest["artifacts"][mod_id]
            require(mods[mod_id] == {name:expected[name] for name in ("path", "sha256", "size", "version")},
                    "Actual ModList file differs from the frozen packaged artifact: "+mod_id)
        staff = mods["wukong"]
        require(type(staff) is dict and staff.get("parent_mod") == "huntersgates"
                and staff.get("parent_sha256") == manifest["artifacts"]["huntersgates"]["sha256"]
                and staff.get("sha256") == manifest["nested_runtime_sha256"][wukong_provider.NESTED_PATH]
                and staff.get("version") == wukong_provider.VERSION
                and type(staff.get("native_path")) is str and 0 < len(staff["native_path"]) <= 16384,
                "Actual native staff provider was external, changed or missing its original core parent")
        dependencies = runtime.get("native_dependencies")
        require(type(dependencies) is dict and set(dependencies) == {"cityworld", "roads", "tellus"},
                "Actual native runtime composition differs from the original three dependencies")
        for pin in manifest["artifacts"][city_package.MOD_ID]["provenance"]["native_dependencies"]:
            require(dependencies[pin["modId"]] == {"version":pin["version"], "path":"addon/.runtime-libs/"+pin["filename"], "sha256":pin["sha256"]},
                    "A candidate or missing runtime replaced the actual pinned native dependency")
        launch = manifest["launch"]["processes"][phase]
        require(runtime.get("java_class_path") == launch["classpath"] and runtime.get("mod_folders") == launch["mod_classes"],
                "Actual native packaged classpath/mod roots differ from the original launch authority")
        present = runtime.get("mod_classes_environment_present")
        require(type(present) is bool and runtime.get("mod_classes_environment") == (launch["mod_classes"] if present else "")
                and runtime.get("mod_folders_file") == "",
                "Actual FML environment/file authority changed the frozen fixture-only roots")
        classes = runtime.get("classes")
        require(type(classes) is dict and set(classes) == {name for names in REPRESENTATIVES.values() for name in names},
                "Missing actual loaded packaged class origins")
        for mod_id, names in REPRESENTATIVES.items():
            expected = manifest["nested_classes_sha256"] if mod_id == "wukong" else manifest["artifacts"][mod_id]["entries_sha256"]
            for name in names:
                observed = classes[name]
                require(type(observed) is dict and observed.get("sha256") == expected[name]
                        and observed.get("class_resource") == observed.get("mod_resource")
                        and all(type(observed.get(key)) is str and 0 < len(observed[key]) <= 16384
                                for key in ("module", "module_uri", "code_source", "class_resource", "mod_resource")),
                        "Loaded class did not come from its actual native packaged file/resource: "+name)
        allowed = {"addon/.runtime-libs/"+name:checksum for group in ("runtime_sha256", "provider_sha256") for name,checksum in manifest[group].items()}
        allowed.update(manifest["artifact_sha256"])
        files = runtime.get("mod_files")
        require(type(files) is list and 0 < len(files) <= 128, "Missing bounded actual native ModList file inventory")
        fixture_rows = 0
        observed_ids = set()
        for file in files:
            require(type(file) is dict and type(file.get("mods")) is list and 0 < len(file["mods"]) <= 64
                    and all(type(value) is str and bool(re.fullmatch(r"[a-z][a-z0-9_]{1,63}", value)) for value in file["mods"])
                    and len(file["mods"]) == len(set(file["mods"])) and not observed_ids.intersection(file["mods"]),
                    "Invalid or duplicated actual native mod-file row")
            observed_ids.update(file["mods"])
            if file.get("kind") == "original_fixture":
                require(file["mods"] == [FIXTURE_ID], "Another loose mod entered the packaged proof")
                fixture_rows += 1
            else:
                require(file.get("kind") in ("artifact", "nested") and file.get("parent_path") in allowed
                        and file.get("parent_sha256") == allowed[file["parent_path"]], "Actual native mod file is outside the frozen input inventory")
        require(fixture_rows == 1 and {FIXTURE_ID, "huntersgates", city_package.MOD_ID, "wukong", "cityworld", "roads", "tellus"} <= observed_ids,
                "The original fixture must be the sole loose mod with all actual packaged/native files observed")
        require(generator.get("dimension") == "minecraft:overworld" and generator.get("seed") == 9
                and generator.get("preset") == city_package.PRESET_ID
                and city_package.canonical(generator.get("settings")) == city_package.canonical(city_package.SETTINGS_VALUE)
                and type(generator.get("resolved_settings")) is dict and bool(generator["resolved_settings"]),
                "Actual packaged generator/settings do not match the accepted parking pilot")
        encoded = generator.get("generator")
        expected_generator = city_package.PRESET_VALUE["dimensions"]["minecraft:overworld"]["generator"]
        require(type(encoded) is dict and all(city_package.canonical(encoded.get(name)) == city_package.canonical(value)
                                            for name,value in expected_generator.items()),
                "Actual generator selected a test/default/terrain-patched preview")
        require(commission.timestamp_micros(runtime["captured_utc"]) <= commission.timestamp_micros(generator["captured_utc"]),
                "Packaged generator observation preceded its actual native runtime observation")
        runtime_hashes[phase] = {"runtime":runtime_hash, "generator":generator_hash}
    return runtime_hashes
