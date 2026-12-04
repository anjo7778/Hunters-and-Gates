
def inspection_error(error):
    result = {"error_type": type(error).__name__}
    if isinstance(error, InspectionError):
        result["reason"] = str(error)[:2048]
    if isinstance(error, urllib.error.HTTPError):
        result["http_status"] = error.code
    return result

def queue_export(path, lane, artifact, original_identity=None, payload_format="raw", priority=50):
    require(path.resolve().is_relative_to(OUT), "Export outside inspection output")
    require(len(EXPORTS) < 4096, "Portable export inventory exceeds separately reviewed 4096-entry bound")
    EXPORTS.append({"path": str(path), "name": str(path.relative_to(OUT)), "lane": lane,
                    "artifact": artifact, "original": original_identity or file_identity(path, 64 << 20),
                    "payload_format": payload_format, "priority": priority})

def gzip_original(source, target, limit):
    original = file_identity(source, limit)
    target.parent.mkdir(parents=True, exist_ok=True)
    with source.open("rb") as inp, target.open("xb") as out:
        with gzip.GzipFile(filename="", mode="wb", compresslevel=9, mtime=0, fileobj=out) as stream:
            shutil.copyfileobj(inp, stream, length=1 << 20)
    digest = hashlib.sha256()
    count = 0
    with gzip.open(target, "rb") as inp:
        for part in iter(lambda: inp.read(1 << 20), b""):
            count += len(part)
            require(count <= original["bytes"], "Lossless gzip reinspection expanded beyond original")
            digest.update(part)
    require(count == original["bytes"] and digest.hexdigest() == original["sha256"], "Gzip did not reproduce original bytes")
    return original

def original_log(lane, outdir):
    log = lane["original_log"]
    if log["state"] != "present":
        return {"state": log["state"], "retrieval_receipt_blob": log.get("retrieval_receipt_blob"),
                "original_actions_log_requests_by_reader": 0}
    record = api("/git/blobs/" + log["git_blob"], 2 * log["bytes"] + (1 << 20))
    require(record.get("sha") == log["git_blob"] and record.get("size") == log["bytes"]
            and record.get("encoding") == "base64", "Preserved log Git metadata differs")
    encoded = record["content"]
    require(type(encoded) is str and re.fullmatch(r"[A-Za-z0-9+/=\r\n]*", encoded) is not None, "Invalid Git base64")
    raw = base64.b64decode(encoded.replace("\r", "").replace("\n", ""), validate=True)
    found = identity(raw)
    require(found == {k: log[k] for k in ("bytes", "sha256", "git_blob")}, "Preserved log bytes differ")
    raw.decode("utf-8")
    path = outdir / "original-job-log.utf8.txt"
    path.write_bytes(raw)
    compressed = outdir / "original-job-log.utf8.txt.gz"
    gzip_original(path, compressed, 16 << 20)
    queue_export(compressed, lane["key"], None, found, "gzip", 15 if not LANES[lane["key"]]["artifact_names"] else 70)
    path.unlink()  # The complete lossless gzip is retained; this is our new copy, not original custody.
    excerpts = literal_excerpts(raw)
    save_json(outdir / "original-log-excerpts.derived.json", excerpts)
    queue_export(outdir / "original-log-excerpts.derived.json", lane["key"], None, priority=30)
    return {"state": "present", "identity": found, "retained_gzip": file_identity(compressed, 32 << 20),
            "retrieval_receipt_blob": log["retrieval_receipt_blob"],
            "binding_scope": "Frozen reviewed Git blob and original retrieval receipt; the reader never requests an Actions log.",
            "original_actions_log_requests_by_reader": 0}

def literal_excerpts(raw):
    markers = (b"HUNTERS_GATES_", b"HG_", b"FAILED", b"PASSED", b"BUILD SUCCESSFUL", b"BUILD FAILED",
               b"HEAD is now", b"Checking out", b"Exception", b"Caused by:", b"/ERROR]", b"##[error]")
    first, tail = [], []
    first_bytes = tail_bytes = offset = matches = omitted = evicted = 0
    for number, line in enumerate(raw.splitlines(keepends=True), 1):
        start = offset
        offset += len(line)
        if not any(marker in line for marker in markers):
            continue
        matches += 1
        if len(line) > 8192:
            omitted += 1
            continue
        try:
            text = line.decode("utf-8")
        except UnicodeDecodeError:
            omitted += 1
            continue
        row = {"line": number, "byte_start": start, "byte_end_exclusive": offset,
               "identity": identity(line), "text": text}
        if len(first) < 8 and first_bytes + len(line) <= 16 << 10:
            first.append(row)
            first_bytes += len(line)
        else:
            tail.append(row)
            tail_bytes += len(line)
            while len(tail) > 32 or tail_bytes > 32 << 10:
                tail_bytes -= tail.pop(0)["identity"]["bytes"]
                evicted += 1
    return {"schema": 1, "original": identity(raw), "matching_lines": matches,
            "long_or_non_utf8_matches_omitted": omitted, "tail_evictions": evicted,
            "first": first, "last": tail,
            "scope": "Literal original UTF8 lines and exact byte ranges only; absence of a selected line is not evidence of absent execution."}

def all_xml_summary(original, rows, outdir):
    facts = []
    for row in rows:
        if row["directory"] or not row["name"].lower().endswith(".xml"):
            continue
        try:
            facts.append({"name": row["name"], "parsed": True, **xml_facts(original / row["name"])})
        except Exception as error:
            facts.append({"name": row["name"], "parsed": False, **inspection_error(error)})
    save_json(outdir / "all-original-xml.json", {"schema": 1, "files": facts, "count_semantics": "All retained XML files; records and unique case identities are distinct."})
    return {"xml_files": len(facts), "parse_failures": sum(not f["parsed"] for f in facts),
            "records": sum(f.get("records", 0) for f in facts),
            "bad_records": sum(f.get("bad_records", 0) for f in facts),
            "receipt": file_identity(outdir / "all-original-xml.json", 16 << 20)}

def report_summary(original, rows):
    names = [x["name"] for x in rows if not x["directory"] and PurePosixPath(x["name"]).name in
             ("result.json", "qualification.json", "host-result.json", "verified-provider.json", "source.json")]
    values = []
    for name in names[:64]:
        try:
            raw = read_bounded(original / name, 32 << 20)
            report = decode(raw)
            require(type(report) is dict, "Original report is not an object")
            fields = {}
            for key in ("schema", "status", "source", "source_commit", "current_step", "error", "scope", "city_audit_acceptance"):
                if key not in report:
                    continue
                encoded = json.dumps(report[key], allow_nan=False, separators=(",", ":")).encode()
                fields[key] = report[key] if len(encoded) <= 4096 else {
                    "derived_summary_field_omitted": True, "original_value_json": identity(encoded)}
            values.append({"name": name, "identity": identity(raw), "fields": fields})
        except Exception as error:
            values.append({"name": name, "summary_unavailable": True, **inspection_error(error)})
    return {"reports": values, "reports_omitted": max(0, len(names) - 64)}

def png_report_binding(original, name, actual_sha):
    path = original / name
    report_dir = path.parent
    require((report_dir / "result.json").is_file(), "Missing exact containing original PNG report")
    report = decode(read_bounded(report_dir / "result.json", 32 << 20))
    captures = report.get("screenshots")
    require(type(captures) is dict and 0 < len(captures) <= 4096, "Missing bounded original screenshot map")
    stem = path.stem
    record = captures.get(stem)
    require(type(record) is dict and record.get("filename") == stem + ".png"
            and record.get("sha256") == actual_sha, "Selected PNG lacks its exact original stem/filename/hash record")
    return {"report": str((report_dir / "result.json").relative_to(original)),
            "report_identity": file_identity(report_dir / "result.json", 32 << 20),
            "screenshot_key": stem, "filename": path.name,
            "record_filename": record["filename"], "record_sha256": record["sha256"]}

def retain_selected(lane, original, rows, outdir, artifact_id):
    selected = []
    files = {row["name"]: row for row in rows if not row["directory"]}
    # Fixed text families; all original members remain in the unchanged retained ZIP.
    candidates = [name for name in sorted(files) if name.endswith((".json", ".xml"))
                  or ("log" in PurePosixPath(name).name.lower() and name.endswith(".txt"))
                  or "watchdog" in PurePosixPath(name).name.lower()]
    preferred = {"result.json", "evidence.json", "source-manifest.json", "prepared-source.json",
                 "host-result.json", "verified-provider.json", "qualification.json", "source.json"}
    candidates.sort(key=lambda name: (0 if PurePosixPath(name).name in preferred else
                    1 if "watchdog" in name.lower() or "diagnostic" in name.lower() or "log" in name.lower() else 2, name))
    for name in candidates[:96]:
        row = files[name]
        if row["bytes"] > 32 << 20:
            selected.append({"name": name, "status": "portable_omitted", "reason": "text_member32MiB_bound", "identity": row})
            continue
        target = outdir / "selected-originals" / (name + ".gz")
        original_id = gzip_original(original / name, target, 32 << 20)
        queue_export(target, lane["key"], artifact_id, original_id, "gzip",
                     35 if PurePosixPath(name).name in preferred else 55)
        selected.append({"name": name, "status": "lossless_copy_retained", "original": original_id,
                         "payload": file_identity(target, 64 << 20), "payload_format": "gzip"})
    if len(candidates) > 96:
        selected.append({"status": "portable_omitted", "reason": "fixed96_text_selection_limit", "members_omitted": len(candidates) - 96})
    for name in lane["portable_png_members"]:
        if name not in files:
            selected.append({"name": name, "status": "manual_png_omitted", "reason": "original_member_missing"})
            continue
        row = files[name]
        if row["bytes"] > LIMITS["portable_png_member_bytes"]:
            selected.append({"name": name, "status": "manual_png_omitted", "reason": "individual_png_export_bound", "identity": row})
            continue
        try:
            binding = png_report_binding(original, name, row["sha256"])
            raw = read_bounded(original / name, LIMITS["portable_png_member_bytes"])
            require(raw.startswith(b"\x89PNG\r\n\x1a\n"), "Selected original member lacks PNG signature")
            target = outdir / "selected-original-pngs" / name
            target.parent.mkdir(parents=True, exist_ok=True)
            target.write_bytes(raw)
            queue_export(target, lane["key"], artifact_id, identity(raw), "png", 45)
            selected.append({"name": name, "status": "original_manual_candidate_retained", "identity": identity(raw), "report_binding": binding,
                             "manual_visual_acceptance": False})
        except Exception as error:
            selected.append({"name": name, "status": "manual_png_omitted", **inspection_error(error)})
    return selected

def run_replay(spec, lane, original, outdir, source):
    role = LANES[lane["key"]]["role"]
    root = ROOTS["head" if role == "head" else "merge"]
    derived = outdir / "replay"
    derived.mkdir()
    config = {"key": lane["key"], "source": source, "root": str(root), "original": str(original),
              "derived": str(derived), "result": str(derived / "replay.json")}
    config_path = WORK / (lane["key"] + "-replay-input.json")
    save_json(config_path, config)
    stdout, stderr = derived / "stdout.txt", derived / "stderr.txt"
    environment = {k: v for k, v in os.environ.items()
                   if not any(word in k.upper() for word in ("TOKEN", "SECRET", "PASSWORD"))
                   and k not in ("GITHUB_SHA", "FINAL21_SPEC_JSON")}
    environment["PYTHONDONTWRITEBYTECODE"] = "1"
    environment["GIT_NO_LAZY_FETCH"] = "1"
    with stdout.open("wb") as out, stderr.open("wb") as err:
        try:
            completed = subprocess.run([sys.executable, "-B", str(Path(__file__).resolve()), "--replay", str(config_path)],
                                       cwd=root, env=environment, stdout=out, stderr=err,
                                       timeout=LIMITS["replay_seconds_per_lane"])
            code = completed.returncode
            if Path(config["result"]).is_file():
                result = decode(read_bounded(Path(config["result"]), 8 << 20))
                require(code == 0, "Replay worker returned failure with a result")
            else:
                result = {"status": "failed", "reason": "Read-only replay worker produced no complete result", "returncode": code}
        except subprocess.TimeoutExpired:
            result = {"status": "failed", "reason": "Separate inspection processing bound exhausted; original native limits unchanged", "returncode": None}
    result["stdout"] = file_identity(stdout, 32 << 20)
    result["stderr"] = file_identity(stderr, 32 << 20)
    result["native_acceptance_granted"] = False
    save_json(derived / "replay-summary.json", result)
    for path in sorted(derived.rglob("*")):
        # Reconstructed NBT/world bytes stay in the original ZIP and derived artifact, outside portable text selection.
        if not path.is_file() or path.suffix not in (".json", ".txt"):
            continue
        if path.stat().st_size <= 32 << 20:
            zipped = outdir / "derived-portable" / (str(path.relative_to(derived)) + ".gz")
            original_id = gzip_original(path, zipped, 32 << 20)
            priority = 20 if path.name in ("replay.json", "replay-summary.json") or "source-binding" in path.name else 40
            queue_export(zipped, lane["key"], lane["artifacts"][0].get("id"), original_id, "gzip", priority)
    return result

def inspect_lane(spec, lane):
    outdir = OUT / lane["key"]
    outdir.mkdir()
    run, job, source = original_metadata(spec, lane)
    save_json(outdir / "original-run-attempt-api.json", run)
    save_json(outdir / "original-job-api.json", job)
    result = {"schema": 1, "lane": lane["key"], "definition": LANES[lane["key"]],
              "fixed_original": lane, "api_run_head": run["head_sha"], "executed_source": source,
              "source_role": LANES[lane["key"]]["role"], "original_job_conclusion": job["conclusion"],
              "original_steps": job.get("steps", []), "artifacts": [], "native_acceptance_granted": False,
              "scope": "Frozen original attempts/bytes only; this reader cannot grant a native, source, release or manual-visual qualification."}
    retained = []
    # Retain each separately bound original ZIP before optional log readback or any replay.
    # Failure in one artifact/adapter does not suppress custody of another slot.
    for index, artifact in enumerate(lane["artifacts"]):
        facts = {"role": artifact["role"], "state": artifact["state"], "name": artifact["name"],
                 "inspection_complete": False}
        result["artifacts"].append(facts)
        try:
            metadata = artifact_metadata(spec, lane, artifact, index, source)
            if metadata is None:
                facts["inspection_complete"] = True
                continue
            save_json(outdir / (artifact["role"] + "-artifact-api.json"), metadata)
            facts["api"] = metadata
            zip_path = OUT / "original-zips" / (lane["key"] + "-" + artifact["role"] + "-" + str(artifact["id"]) + ".zip")
            zip_id = download_original(artifact, zip_path)  # One attempt only; no retry loop.
            facts.update(zip=zip_id, zip_retained_unchanged_in_inspection_artifact=True)
            retained.append((artifact, facts, zip_path, zip_id))
        except Exception as error:
            facts.update(inspection_error(error))
        save_json(outdir / "inspection-progress.json", result)
    try:
        result["original_log"] = original_log(lane, outdir)
        result["log_readback_complete"] = True
    except Exception as error:
        result["original_log"] = {"state": "preserved_git_log_readback_failed",
                                  "fixed_original": lane["original_log"], **inspection_error(error)}
        result["log_readback_complete"] = False
    result["log_custody_complete"] = result["log_readback_complete"] and (
        bool(LANES[lane["key"]]["artifact_names"]) or lane["original_log"]["state"] == "present")
    for artifact, facts, zip_path, zip_id in retained:
        directory = WORK / (lane["key"] + "-" + artifact["role"])
        rows = None
        try:
            rows = inspect_zip(zip_path, directory, artifact["bounds"])
            manifest_path = outdir / (artifact["role"] + "-all-members.json")
            manifest_id = save_json(manifest_path, {"schema": 1, "original_zip": zip_id, "members": rows,
                                                   "all_member_crc_checks_completed": True})
            zipped_manifest = outdir / (artifact["role"] + "-all-members.json.gz")
            gzip_original(manifest_path, zipped_manifest, 32 << 20)
            queue_export(zipped_manifest, lane["key"], artifact["id"], manifest_id, "gzip", 15)
            facts.update(members=len(rows), expanded_bytes=sum(r["bytes"] for r in rows),
                         member_manifest=manifest_id, all_member_crcs_checked=True)
            if artifact["role"] == "evidence":
                facts["xml"] = all_xml_summary(directory, rows, outdir)
                facts["original_reports"] = report_summary(directory, rows)
                facts["unchanged_replay"] = run_replay(spec, lane, directory, outdir, source)
                facts["selected_originals"] = retain_selected(lane, directory, rows, outdir, artifact["id"])
                xml_path = outdir / "all-original-xml.json"
                zipped_xml = outdir / "all-original-xml.json.gz"
                xml_id = gzip_original(xml_path, zipped_xml, 16 << 20)
                queue_export(zipped_xml, lane["key"], artifact["id"], xml_id, "gzip", 25)
            else:
                facts["scope"] = "Unchanged candidate-build package ZIP only; not a published release or compiled game-test reinspection."
            facts["inspection_complete"] = True
        except Exception as error:
            facts.update(inspection_complete=False, **inspection_error(error))
        finally:
            try:
                if rows is not None:
                    check_originals(directory, rows, artifact["bounds"])
                    facts["all_original_members_unchanged_after_replay"] = True
                require(file_identity(zip_path, artifact["bounds"]["zip_bytes_max"]) == zip_id, "Original ZIP changed during replay")
                facts["original_zip_unchanged_after_inspection"] = True
            except Exception as error:
                facts["inspection_complete"] = False
                facts["post_inspection_custody_error"] = inspection_error(error)
        if rows is not None and facts.get("all_original_members_unchanged_after_replay") is True:
            shutil.rmtree(directory)  # Temporary verified extraction only; complete original ZIP remains retained.
        save_json(outdir / "inspection-progress.json", result)
    result["inspection_complete"] = result["log_readback_complete"] and all(
        facts["inspection_complete"] for facts in result["artifacts"])
    save_json(outdir / "inspection.json", result)
    return result

def export_frames(spec, summary_path):
    # Portable custody is independently bounded. Complete ZIPs and receipts remain in
    # the always-upload output even when a selected portable item is explicitly omitted.
    rows = [{"path": str(summary_path), "name": str(summary_path.relative_to(OUT)), "lane": "all21",
             "artifact": None, "original": file_identity(summary_path, 4 << 20),
             "payload_format": "raw", "priority": 0}]
    for name in ("source-before.json", "source-after.json"):
        path = OUT / name
        compressed = OUT / (name + ".gz")
        original = gzip_original(path, compressed, 16 << 20)
        rows.append({"path": str(compressed), "name": compressed.name, "lane": "all21",
                     "artifact": None, "original": original, "payload_format": "gzip", "priority": 5})
    for lane in spec["lanes"]:
        path = OUT / lane["key"] / "inspection.json"
        if path.is_file():
            compressed = path.with_suffix(".json.gz")
            original = gzip_original(path, compressed, 16 << 20)
            rows.append({"path": str(compressed), "name": str(compressed.relative_to(OUT)),
                         "lane": lane["key"], "artifact": None, "original": original,
                         "payload_format": "gzip", "priority": 10})
    rows += EXPORTS
    rows.sort(key=lambda row: row["priority"])
    consumed = png_consumed = metadata_bytes = framed = 0
    emitted = []
    seen = set()
    for ordinal, item in enumerate(rows):
        if item["path"] in seen:
            continue
        seen.add(item["path"])
        path = Path(item["path"])
        found = file_identity(path, 64 << 20)
        header = {"schema": 1, "name": item["name"], "lane": item["lane"], "artifact": item["artifact"],
                  "helper_commit": os.environ["GITHUB_SHA"], "source": spec["source"],
                  "payload": found, "original": item["original"], "payload_format": item["payload_format"],
                  "transport_encoding": "base64"}
        begin = "HG_FINAL21_BASE64_BEGIN " + json.dumps(header, sort_keys=True)
        end = "HG_FINAL21_BASE64_END " + json.dumps(
            {"name": item["name"], "bytes": found["bytes"], "sha256": found["sha256"],
             "git_blob": found["git_blob"], "lane": item["lane"], "artifact": item["artifact"]}, sort_keys=True)
        framing_bytes = len((begin + "\n" + end + "\n").encode())
        reason = None
        if ordinal >= 512:
            reason = "bounded512_portable_candidates"
        elif consumed + found["bytes"] > PORTABLE_MAX:
            reason = "aggregate4MiB_payload_budget"
        elif item["payload_format"] == "png" and png_consumed + found["bytes"] > LIMITS["portable_png_total_bytes"]:
            reason = "aggregate2MiB_original_png_budget"
        elif metadata_bytes + framing_bytes > 1 << 20:
            reason = "aggregate1MiB_framing_metadata_budget"
        if reason:
            row = {"name": item["name"], "status": "omitted", "reason": reason, "payload": found}
            omission = "HG_FINAL21_PORTABLE_OMITTED " + json.dumps(row, sort_keys=True)
            omission_bytes = len((omission + "\n").encode())
            if ordinal < 512 and metadata_bytes + omission_bytes <= 1 << 20:
                print(omission)
                metadata_bytes += omission_bytes
                row["omission_record_logged"] = True
            else:
                row["omission_record_logged"] = False
            emitted.append(row)
            continue
        consumed += found["bytes"]
        metadata_bytes += framing_bytes
        framed += 1
        if item["payload_format"] == "png":
            png_consumed += found["bytes"]
        print(begin)
        with path.open("rb") as stream:
            for part in iter(lambda: stream.read(768), b""):
                print(base64.b64encode(part).decode("ascii"))
        print(end)
        emitted.append({"name": item["name"], "status": "framed", "payload": found,
                        "readback_completion_requires_matching_end_marker_and_independent_hash": True})
    index = {"schema": 1, "payload_bytes": consumed, "framing_metadata_bytes": metadata_bytes,
             "original_png_payload_bytes": png_consumed, "framed_items": framed,
             "items": emitted, "portable_candidates_limit": 512, "framing_metadata_limit_bytes": 1 << 20,
             "scope": "Framing records emission only; root must verify complete recovered bytes. Full inventory and original ZIPs remain in the custody artifact. Base64 adds one-third payload size plus bounded line breaks."}
    index_id = save_json(OUT / "portable-exports.json", index)
    print("HG_FINAL21_PORTABLE_INDEX " + json.dumps(
        {"identity": index_id, "items": len(emitted), "framed_items": framed,
         "omitted_items": sum(x["status"] == "omitted" for x in emitted),
         "omission_records_not_logged": sum(x.get("omission_record_logged") is False for x in emitted),
         "payload_bytes": consumed, "framing_metadata_bytes": metadata_bytes}, sort_keys=True))

def main():
    spec = decode(os.environ["FINAL21_SPEC_JSON"])
    validate_spec(spec)
    OUT.mkdir()
    WORK.mkdir()
    before = source_proof(spec)
    save_json(OUT / "source-before.json", before)
    results = []
    for lane in spec["lanes"]:
        try:
            results.append(inspect_lane(spec, lane))
        except Exception as error:
            result = {"schema": 1, "lane": lane["key"], "inspection_complete": False,
                      "native_acceptance_granted": False, **inspection_error(error)}
            save_json(OUT / lane["key"] / "inspection.json", result)
            results.append(result)
    source_after_verified = False
    try:
        after = source_proof(spec)
        require(after["checkout_files"] == before["checkout_files"], "Source bytes changed during replay")
        source_after_verified = True
    except Exception as error:
        after = {"source_after_verified": False, **inspection_error(error)}
    save_json(OUT / "source-after.json", after)
    summary = {"schema": 1, "kind": "fixed_final21_original_evidence_inspection_only",
               "inspection_complete": source_after_verified and all(x.get("inspection_complete") is True for x in results),
               "native_acceptance_granted": False, "source": spec["source"], "helper_commit": os.environ["GITHUB_SHA"],
               "case_inventory_review_blob": spec["case_inventory_review_blob"],
               "mandatory_leaf_count": 21, "root_workflow_count": 8,
               "original_job_conclusions": {lane["key"]: lane["job_conclusion"] for lane in spec["lanes"]},
               "inspection_results": [{"lane": x["lane"], "inspection_complete": x.get("inspection_complete"),
                  "log_custody_complete": x.get("log_custody_complete"),
                  "error_type": x.get("error_type"), "reason": x.get("reason"),
                  "artifact_replays": [{"role": a["role"], "state": a["state"], "zip": a.get("zip"),
                                       "replay_status": a.get("unchanged_replay", {}).get("status")}
                                      for a in x.get("artifacts", [])]} for x in results],
               "source_checkout_clean_before_and_after": source_after_verified,
               "original_actions_log_requests": 0, "spec": spec,
               "scope": ["Every original failure/skip/missing input remains explicit; inspection completion never qualifies native behavior.",
                         "Each complete original ZIP is retained in the90-day custody artifact even if later inspection fails. Successful archive inspections record all-member CRC/hash and post-replay byte checks; any incomplete custody remains explicit.",
                         "Read-only replay uses exact original Python verifier APIs/CLIs only. No collector, JVM, Gradle, Minecraft, display, publishing or ref action.",
                         "Per-artifact bounds are separately reviewed custody limits; restart raw files are streamed whole, not truncated to JSON limits.",
                         "PNG samples are exact optional manual-review candidates; no visual acceptance is manufactured, and failed verifiers may not reach image checks.",
                         "Full original Actions logs are never requested here; fixed already-preserved Git log bytes are separately authenticated and retained.",
                         "Core candidate package is not a public release. Source21, release12+publisher, activation and released-pack operation checks remain distinct."]}
    summary_path = OUT / "inspection-summary.json"
    save_json(summary_path, summary)
    require(summary_path.stat().st_size <= 4 << 20, "Portable overall summary exceeds bound")
    export_frames(spec, summary_path)
    print("HG_FINAL21_INSPECTION_SCOPE " + json.dumps(
        {"inspection_complete": summary["inspection_complete"], "native_acceptance_granted": False,
         "original_conclusions": summary["original_job_conclusions"], "lanes": 21}, sort_keys=True))
    return 0 if summary["inspection_complete"] else 1

if __name__ == "__main__":
    try:
        if len(sys.argv) == 3 and sys.argv[1] == "--replay":
            replay_worker(sys.argv[2])
            raise SystemExit(0)
        raise SystemExit(main())
    except Exception as error:
        # Do not print arbitrary HTTP exception text, signed storage URLs or tokens.
        failure = {"inspection_complete": False, "native_acceptance_granted": False, **inspection_error(error)}
        if OUT.exists():
            save_json(OUT / "inspection-error.json", failure)
        print("HG_FINAL21_INSPECTION_FAILED " + json.dumps(failure, sort_keys=True))
        raise SystemExit(1)
