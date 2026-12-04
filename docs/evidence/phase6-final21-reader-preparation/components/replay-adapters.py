
SOURCE_TREES = {}
SOURCE_HASHES = {}

def declared_source_binding(root, manifest_path, output):
    manifest = decode(read_bounded(manifest_path, 16 << 20))
    entries = manifest.get("source_files")
    require(type(entries) is dict and 0 < len(entries) <= 10000, "Missing bounded declared source map")
    root_key = str(root)
    if root_key not in SOURCE_TREES:
        raw = subprocess.check_output(["git", "ls-tree", "-r", "-z", "HEAD"], cwd=root,
            env={**os.environ, "GIT_NO_LAZY_FETCH": "1"}, timeout=60)
        tree = {}
        for item in raw.split(b"\0"):
            if not item:
                continue
            meta, name = item.split(b"\t", 1)
            mode, kind, sha = meta.decode("ascii").split(" ")
            tree[name.decode("utf-8")] = (mode, kind, sha)
        SOURCE_TREES[root_key] = tree
    rows = []
    for name, checksum in sorted(entries.items()):
        safe_relative(name)
        require(is_sha(checksum, 64), "Malformed declared source SHA256")
        item = SOURCE_TREES[root_key].get(name)
        require(item is not None and item[1] == "blob" and item[0] in ("100644", "100755"),
                "Declared source absent from exact tested Git tree")
        cache = (root_key, name)
        if cache not in SOURCE_HASHES:
            SOURCE_HASHES[cache] = file_identity(owned_path(root, name), 32 << 20)
        found = SOURCE_HASHES[cache]
        require(found["sha256"] == checksum and found["git_blob"] == item[2],
                "Declared source does not match actual tested bytes and Git object")
        rows.append({"path": name, "mode": item[0], **found})
    receipt = {"source": git(root, "rev-parse", "HEAD"), "source_tree": git(root, "rev-parse", "HEAD^{tree}"),
               "source_files": len(rows), "source_bytes": sum(r["bytes"] for r in rows),
               "inspection_source_entry_cap": 10000, "source_entry_cap_is_canonical": False,
               "manifest_identity": file_identity(manifest_path, 16 << 20), "files": rows,
               "compiled_class_bodies_reinspected": False, "native_jar_bodies_reinspected": False}
    receipt_id = save_json(output, receipt)
    return {"source_files": len(rows), "source_bytes": receipt["source_bytes"], "full_receipt": receipt_id,
            "receipt_name": output.name, "compiled_class_bodies_reinspected": False, "native_jar_bodies_reinspected": False}

def xml_facts(path):
    raw = read_bounded(path, 32 << 20)
    require(b"<!DOCTYPE" not in raw.upper() and b"<!ENTITY" not in raw.upper(), "Original XML declaration is refused")
    root = ET.fromstring(raw)
    cases = [x for x in root.iter() if x.tag.rsplit("}", 1)[-1] == "testcase"]
    bad, pair_counts, bad_count = [], {}, 0
    suite_nonzero = []
    for node in root.iter():
        tag = node.tag.rsplit("}", 1)[-1]
        if tag in ("testsuite", "testsuites"):
            for name in ("failures", "errors", "skipped", "disabled"):
                value = node.attrib.get(name)
                if value is not None:
                    require(re.fullmatch(r"\d+", value) is not None, "Malformed original suite counter")
                    if int(value):
                        suite_nonzero.append({"suite": node.get("name"), "counter": name, "value": int(value)})
    for case in cases:
        pair = (case.get("classname", ""), case.get("name", ""))
        pair_counts[pair] = pair_counts.get(pair, 0) + 1
        failures = [x for x in case if x.tag.rsplit("}", 1)[-1] in ("failure", "error", "skipped", "disabled")]
        if failures or case.get("status", "run") not in {"run", "pass", "passed"} or case.get("disabled") in ("true", "1"):
            bad_count += 1
            if len(bad) < 32:
                bad.append({"classname": pair[0], "name": pair[1], "time": case.get("time"),
                            "nodes": [{"kind": x.tag.rsplit("}", 1)[-1], "message": (x.get("message", "") + " " + (x.text or ""))[:2048]} for x in failures],
                            "status": case.get("status"), "disabled": case.get("disabled")})
    return {"identity": identity(raw), "records": len(cases), "unique_pairs": len(pair_counts),
            "bad_records": bad_count, "bad_examples": bad, "bad_examples_omitted": max(0, bad_count - len(bad)),
            "nonzero_suite_counters": suite_nonzero[:64], "nonzero_suite_counter_count": len(suite_nonzero)}

def xml_group(directory, patterns, expected, output):
    paths = sorted({p for pattern in patterns for p in directory.glob(pattern) if p.is_file()})
    facts = [{"name": str(p.relative_to(directory)), **xml_facts(p)} for p in paths]
    records = sum(x["records"] for x in facts)
    receipt = {"records": records, "expected_records": expected, "files": facts,
               "count_semantics": "Original records; duplicate classname/name pairs are not rejected."}
    save_json(output, receipt)
    require(paths, "Missing required original XML group")
    require(records == expected, "Original XML record count differs from reviewed source inventory")
    require(all(x["bad_records"] == 0 and x["nonzero_suite_counter_count"] == 0 for x in facts),
            "Original XML contains failed/error/skipped/disabled evidence")
    return receipt

def acquisition(root, original, derived, kind, source):
    definition = ACQUISITION[kind]
    prefix = original / definition["artifact_prefix"]
    reconstructed = derived / definition["directory_basename"]
    reconstructed.mkdir()
    copied = []
    for name, target_name in definition["map"].items():
        source_file = owned_path(prefix, name)
        require(source_file.is_file(), "Missing original acquisition input")
        target = owned_path(reconstructed, target_name)
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(source_file, target)
        found = file_identity(source_file, 32 << 20)
        require(file_identity(target, 32 << 20) == found, "Acquisition reconstruction differs")
        copied.append({"original": definition["artifact_prefix"] + name, "reconstructed": target_name, **found})
    binding = declared_source_binding(root, prefix / "source-manifest.json",
                                      derived / (kind + "-source-binding.json"))
    module = importlib.import_module("verify_god_acquisition" if kind == "god" else "verify_npc_aegis_acquisition")
    result, original_files = module.verify_run(reconstructed, None)
    require(type(result) is dict and result.get("status") == "pass"
            and result.get("workspace_bytes_verified") is False, "Acquisition replay scope/status differs")
    hosted = decode(read_bounded(prefix / "result.json", 8 << 20))
    require(hosted.get("source_commit") == source and hosted.get("committed_source_clean") is True
            and hosted.get("workspace_bytes_verified") is True, "Original hosted source/compiled-byte receipt is missing")
    for key, value in result.items():
        if key == "workspace_bytes_verified":
            continue
        require(hosted.get(key) == value, "Replay and original hosted acquisition field differ")
    return {"result": result, "source_binding": binding, "copied_original_inputs": copied,
            "original_hosted_result_identity": file_identity(prefix / "result.json", 8 << 20),
            "hosted_workspace_bytes_verified": True, "replay_workspace_bytes_verified": False,
            "original_file_keys": sorted(str(key) for key in original_files),
            "scope": "Unchanged receipt/NBT replay and every source-file hash; actual compiled classes remain original hosted evidence only."}

def invoke_cli(root, script, args, output_path, required_status):
    command = [sys.executable, "-B", str(root / script), *args]
    result = subprocess.run(command, cwd=root, timeout=240, check=False)
    require(output_path.is_file(), "Original verifier produced no separate derived result")
    parsed = decode(read_bounded(output_path, 16 << 20))
    require(result.returncode == 0 and parsed.get("status") == required_status, "Original verifier returned failure")
    return {"command": command, "returncode": result.returncode, "result": parsed,
            "output_identity": file_identity(output_path, 16 << 20)}

def replay_worker(config_path):
    config = decode(read_bounded(Path(config_path), 1 << 20))
    root, directory, derived = (Path(config[x]).resolve() for x in ("root", "original", "derived"))
    key, source = config["key"], config["source"]
    derived.mkdir(parents=True, exist_ok=True)
    sys.path.insert(0, str(root / "tools"))
    calls = []
    def call(name, operation):
        try:
            value = operation()
            row = {"name": name, "status": "passed", "returned_type": type(value).__name__}
            if type(value) is dict:
                raw = (json.dumps(value, indent=2, allow_nan=False) + "\n").encode()
                path = derived / (name + ".result.json")
                path.write_bytes(raw)
                row.update(result_identity=identity(raw), result_file=path.name,
                           returned_status=value.get("status"),
                           scope=value.get("scope"))
            calls.append(row)
            return value
        except Exception as error:
            calls.append({"name": name, "status": "failed", "error_type": type(error).__name__,
                          "error": str(error)[:2048], "traceback": traceback.format_exc()[-16384:]})
            return None
    def verify(module, function="verify", *args, **kwargs):
        return getattr(importlib.import_module(module), function)(*args, **kwargs)
    if key == "client":
        call("client", lambda: verify("verify_client_smoke", "verify", directory, source, "baseline", False))
        call("appearance", lambda: verify("verify_phase2_appearance", "verify", directory, source, None))
        call("history", lambda: verify("verify_history_client", "verify", directory, source))
    elif key == "city":
        call("city", lambda: verify("verify_city_smoke", "verify", directory, source))
        call("native-city", lambda: xml_group(directory, ["native-city-tests.xml"], 1052, derived / "native-city-xml-facts.json"))
    elif key == "journey":
        call("journey", lambda: verify("verify_modern_journeys", "verify", directory, source, 24, 1024))
    elif key == "ferry":
        call("ferry", lambda: verify("verify_modern_ferry", "verify", directory, source, 70, 8, 4096, 3, require_clock_pause=True))
    elif key.startswith("city-order-"):
        seed = int(key.rsplit("-", 1)[1])
        call("city-order", lambda: verify("verify_city_terrain_audit", "verify", directory, source, seed))
    elif key.startswith("modern-order-"):
        seed = int(key.rsplit("-", 1)[1])
        def modern_order():
            m = importlib.import_module("compare_modern_generation_order")
            result = m.compare(m.read(directory / f"modern-order-{seed}-forward/modern-evidence", source, seed, "forward"),
                               m.read(directory / f"modern-order-{seed}-reverse/modern-evidence", source, seed, "reverse"))
            result["source_commit"] = source
            raw = (json.dumps(result, indent=2) + "\n").encode()
            (derived / "original-cli-comparison.json").write_bytes(raw)
            require(read_bounded(directory / f"modern-order-{seed}-comparison.json", 32 << 20) == raw,
                    "Complete original modern comparison bytes differ")
            require(result.get("status") == "passed", "Original generation-order comparison is failed")
            return result
        call("modern-order", modern_order)
    elif key == "city-disabled":
        def city_disabled():
            m = importlib.import_module("compare_city_order_control")
            result = m.compare(m.read_report(directory / "city-order-control-forward/city-order-control-evidence/result.json"),
                               m.read_report(directory / "city-order-control-reverse/city-order-control-evidence/result.json"), source)
            raw = (json.dumps(result, indent=2, sort_keys=True) + "\n").encode()
            (derived / "original-cli-comparison.json").write_bytes(raw)
            require(read_bounded(directory / "city-order-control-comparison.json", 32 << 20) == raw,
                    "Complete original disabled-profile comparison bytes differ")
            require(result.get("status") == "diagnostic_completed" and result.get("city_audit_acceptance") is False,
                    "Disabled profile diagnostic scope/status differs")
            return result
        call("disabled-profile-diagnostic", city_disabled)
    elif key == "staff":
        call("staff", lambda: verify("verify_wukong_staff_client", "verify", directory / "client-evidence", source))
        call("staff-native", lambda: xml_group(directory, ["gametest-results.xml"], 5, derived / "staff-native-xml-facts.json"))
    elif key == "core":
        call("units", lambda: xml_group(directory, ["test-results/test/TEST-*.xml"], 951, derived / "unit-xml-facts.json"))
        call("full-native", lambda: xml_group(directory, ["gametest-world/gametest-results.xml"], 1011, derived / "full-native-xml-facts.json"))
        call("society-absence", lambda: xml_group(directory, ["gametest-without-society/gametest-results.xml"], 595, derived / "absence-xml-facts.json"))
        call("god", lambda: acquisition(root, directory, derived, "god", source))
        call("npc", lambda: acquisition(root, directory, derived, "npc", source))
    elif key == "native-modern":
        call("full-native", lambda: xml_group(directory, ["full-native.xml"], 1111, derived / "full-native-xml-facts.json"))
        call("society-absence", lambda: xml_group(directory, ["without-society.xml"], 681, derived / "absence-xml-facts.json"))
        def modern_source():
            report = decode(read_bounded(directory / "source.json", 1 << 20))
            require(report.get("source_commit") == source, "Original modern source declaration differs")
            return report
        call("native-modern-source", modern_source)
    elif key == "preflight-linux":
        output = derived / "linux-preflight" / "result.json"
        call("linux-preflight", lambda: invoke_cli(root, "tools/verify_phase6_workshop_preflight.py",
             ["--source", source, "--report", str(directory / "native.xml"), "--output", str(output)], output, "pass"))
        call("god", lambda: acquisition(root, directory, derived, "god", source))
        call("npc", lambda: acquisition(root, directory, derived, "npc", source))
    elif key == "preflight-windows":
        output = derived / "windows-preflight" / "qualification.json"
        call("windows-preflight", lambda: invoke_cli(root, "tools/verify_phase6_workshop_windows.py",
             ["--source", source, "--native-report", str(directory / "gametest-results.xml"),
              "--unit-reports", str(directory), "--output", str(output)], output, "pass"))
        call("npc", lambda: acquisition(root, directory, derived, "npc", source))
    elif key.startswith("restart-"):
        def restart():
            expected_os = "Linux" if key == "restart-linux" else "Windows"
            result = verify("verify_workshop_restart", "verify_run", directory / "host-result.json",
                            expected_source=source, required_os=expected_os)
            require(result.get("status") == "passed" and result.get("expected") == 6 and result.get("passed") == 6,
                    "Original six-cut restart result is incomplete")
            hosted = decode(read_bounded(directory / "verified-provider.json", 16 << 20))
            require(hosted == result, "Original and replay restart result fields differ")
            binding = declared_source_binding(root, directory / "prepared-source.json",
                                              derived / "restart-source-binding.json")
            return {"result": result, "source_binding": binding,
                    "compiled_and_jar_reinspection": False,
                    "scope": "All original six-cut native worlds and owner files verified by unchanged digest streaming. This Python replay does not execute a Windows/Linux native process or reopen absent compiled/JAR bytes."}
        call("restart", restart)
    elif key == "compatibility":
        def compatibility():
            result = decode(read_bounded(directory / "result.json", 2 << 20))
            require(result.get("status") == "pass" and result.get("minecraft") == "1.21.1", "Original compatibility result is not pass")
            require(all(result.get("stages", {}).get(s) == "pass" for s in
                        ("manifest", "mod_downloads", "loader_install", "startup", "tick_save_shutdown")),
                    "Original compatibility stage evidence is incomplete")
            return {"original_report": result, "scope": "Read original report and XML only. No compatibility main(), EULA acceptance, loader install or server boot was performed."}
        call("compatibility-original-report", compatibility)
        call("compatibility-original-xml", lambda: xml_group(directory, ["junit.xml"], 1, derived / "compatibility-xml-facts.json"))
    else:
        raise InspectionError("No artifact replay adapter for fixed lane")
    result = {"schema": 1, "lane": key, "source": source,
              "status": "passed" if calls and all(x["status"] == "passed" for x in calls) else "failed",
              "calls": calls, "native_acceptance_granted": False,
              "scope": "Original read-only evidence checks only; reported success is replay success, not new native execution or manual visual acceptance."}
    save_json(Path(config["result"]), result)
