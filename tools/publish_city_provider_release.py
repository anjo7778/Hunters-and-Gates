"""Package and publish the separately qualified, immutable parking provider.

This module never changes an active pack definition or installs a runtime.
Publication is restricted to the exact provider release-branch push; preparing
a bundle or checking a published pair does not publish anything.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess
import sys
import urllib.parse
import uuid

import city_provider_package as provider
import native_parking_profiles as profiles
import publish_power_release as core

REPOSITORY = core.REPOSITORY
VERSION = provider.VERSION
TAG = "huntersgates-city-provider-v" + VERSION
CORE_VERSION = provider.BUILD_PROPERTIES["mod_version"]
CORE_TAG = "huntersgates-v" + CORE_VERSION
CORE_FILENAME = "huntersgates-" + CORE_VERSION + ".jar"
RECEIPT = "release.json"
CHECKSUMS = core.CHECKSUMS
MAX_RECEIPT = 128 * 1024
REPEAT_FILE = "addon/build/city-package-repeat-checksums.txt"
INDEPENDENT_FILE = "city-parking-independent-verification.json"
SCOPE = "qualified_optional_stock_cityworld_parking_provider"
ReleaseError = core.ReleaseError
GitHub = core.GitHub


def require(value, message):
    if not value:
        raise ReleaseError(message)


def digest(data):
    return hashlib.sha256(data).hexdigest()


def encoded(value):
    return (json.dumps(value, sort_keys=True, indent=2, allow_nan=False) + "\n").encode("utf-8")


def read_bytes(path: Path, maximum: int) -> bytes:
    require(path.is_file() and not path.is_symlink() and 0 < path.stat().st_size <= maximum,
            "Missing, linked or oversized release input: " + str(path))
    with path.open("rb") as stream:
        value = stream.read(maximum + 1)
    require(0 < len(value) <= maximum, "Release input exceeded its read bound")
    return value


def read_json(path: Path, maximum=MAX_RECEIPT):
    value = provider._json(read_bytes(path, maximum))
    require(type(value) is dict, "Release input must be a JSON object")
    return value


def release_ref(ref: str) -> str:
    require(ref == "refs/heads/release/" + TAG,
            "Provider publication requires release/" + TAG)
    return TAG


def publish_context(source: str, environment: dict[str, str]) -> None:
    require(environment.get("GITHUB_ACTIONS") == "true" and environment.get("GITHUB_EVENT_NAME") == "push"
            and environment.get("GITHUB_REPOSITORY") == REPOSITORY and environment.get("GITHUB_SHA") == source
            and type(source) is str and bool(provider.REVISION.fullmatch(source)),
            "Provider publication requires this repository's exact release-branch push context")
    release_ref(environment.get("GITHUB_REF", ""))


def artifact_contract(row, *, version, tag, filename, maximum):
    require(type(row) is dict and set(row) == {"version", "tag", "filename", "sha256", "size"}
            and row["version"] == version and row["tag"] == tag and row["filename"] == filename
            and type(row["sha256"]) is str and bool(provider.SHA.fullmatch(row["sha256"]))
            and type(row["size"]) is int and 0 < row["size"] <= maximum,
            "Unreviewed paired release artifact identity or bound")


def validate_record(record, *, historical_provider=False):
    """Keep current publication and the pinned Studio reader contracts closed.

    Only read-only historical acquisition passes historical_provider=True.
    Preparing or publishing a new candidate always uses the current builder.
    No inventory is inferred from untrusted receipt contents.
    """
    require(type(historical_provider) is bool, "Provider inspection scope must be explicit")
    keys = {"schema", "scope", "repository", "source_sha", "source_tree", "version", "tag", "filename",
            "sha256", "size", "provider_provenance", "paired_core", "qualification"}
    require(type(record) is dict and set(record) == keys and type(record["schema"]) is int and record["schema"] == 1
            and record["scope"] == SCOPE and record["repository"] == REPOSITORY,
            "Wrong provider release receipt identity")
    for key in ("source_sha", "source_tree"):
        require(type(record[key]) is str and bool(provider.REVISION.fullmatch(record[key])), "Missing exact release source/tree")
    artifact_contract({key:record[key] for key in ("version", "tag", "filename", "sha256", "size")},
                      version=VERSION, tag=TAG, filename=provider.FILENAME, maximum=provider.MAX_JAR)
    artifact_contract(record["paired_core"], version=CORE_VERSION, tag=CORE_TAG, filename=CORE_FILENAME, maximum=core.MAX_JAR)
    if historical_provider:
        import city_provider_inspector as historical
        historical._provenance_contract(record["provider_provenance"])
    else:
        provider._provenance_contract(record["provider_provenance"])
    original = record["provider_provenance"]["source"]
    require(original["revision"] == record["source_sha"] and original["tree"] == record["source_tree"],
            "Provider source provenance differs from its independently qualified release")
    q = record["qualification"]
    hashes = {"source_manifest_sha256", "independent_verification_sha256", "host_sha256", "repeat_checksums_sha256"}
    require(type(q) is dict and set(q) == hashes | {"status", "runtime_profile", "source", "source_tree", "run_id"}
            and q["status"] == "passed" and q["runtime_profile"] == profiles.PACKAGED
            and q["source"] == record["source_sha"] and q["source_tree"] == record["source_tree"]
            and all(type(q[key]) is str and bool(provider.SHA.fullmatch(q[key])) for key in hashes),
            "Provider release lacks its exact completed packaged qualification")
    require(type(q["run_id"]) is str and str(uuid.UUID(q["run_id"])) == q["run_id"], "Missing original packaged run identity")
    require(len(encoded(record)) <= MAX_RECEIPT, "Provider release receipt exceeds its original bound")
    return record


def verify_repeated_artifacts(root, manifest, repeat_file):
    """Bind the original CI first-build transcript to both final tested files."""
    raw = read_bytes(repeat_file, 1024)
    expected = b""
    for mod_id, relative in (("huntersgates", "addon/build/libs/" + CORE_FILENAME),
                             (provider.MOD_ID, "addon/build/libs/" + provider.FILENAME)):
        artifact = manifest["artifacts"][mod_id]
        data = read_bytes(root / relative, core.MAX_JAR if mod_id == "huntersgates" else provider.MAX_JAR)
        require(artifact["path"] == relative and artifact["size"] == len(data) and artifact["sha256"] == digest(data),
                "Repeated artifact differs from the independently tested packaged bytes")
        expected += (digest(data) + "  " + relative + "\n").encode("ascii")
    require(raw == expected, "The original first-build checksum inventory must match both repeated packaged JARs exactly")
    return digest(raw)


def package(root: Path, output: Path, proof_directory: Path, source: str, repeat_file: Path) -> dict:
    import verify_native_parking_transport as parking
    root = root.resolve()
    require(parking.ROOT.resolve() == root, "Qualification must use the verifier from the exact source checkout")
    tree = parking.exact_source(source)
    result = parking.verify_files(proof_directory, source, runtime_profile=profiles.PACKAGED)
    independent_bytes = read_bytes(proof_directory / INDEPENDENT_FILE, MAX_RECEIPT)
    independent = provider._json(independent_bytes)
    require(result.get("status") == "passed" and result.get("errors") == [] and result.get("runtime_profile") == profiles.PACKAGED
            and result.get("source") == source and independent == result,
            "Complete packaged proof and its independent post-run verification must agree and pass")
    manifest_path = proof_directory / "city-parking-source.json"
    manifest = read_json(manifest_path, 8 * 1024 * 1024)
    require(manifest.get("source_commit") == source and manifest.get("source_tree") == tree
            and manifest.get("runtime_profile") == profiles.PACKAGED and manifest.get("run_id") == result.get("run_id"),
            "Packaged source manifest does not bind the current tested pair")
    repeat_hash = verify_repeated_artifacts(root, manifest, repeat_file)
    expected = provider.source_provenance(root, root / "addon/build/classes/java/cityProvider-metadata", verify_dependencies=True)
    data = read_bytes(root / "addon/build/libs" / provider.FILENAME, provider.MAX_JAR)
    provider.inspect_provider(data, expected)
    require(manifest["artifacts"][provider.MOD_ID]["provenance"] == expected,
            "Provider provenance was not independently reconstructed from this qualified source/classes/pins")
    original_core = manifest["artifacts"]["huntersgates"]
    core_data = read_bytes(root / "addon/build/libs" / CORE_FILENAME, core.MAX_JAR)
    core.inspect_jar(core_data, CORE_VERSION, require_provider=True)
    require(original_core["sha256"] == digest(core_data) and original_core["size"] == len(core_data),
            "Paired core differs from the actual packaged native proof")
    record = {"schema":1, "scope":SCOPE, "repository":REPOSITORY, "source_sha":source, "source_tree":tree,
              "version":VERSION, "tag":TAG, "filename":provider.FILENAME, "size":len(data), "sha256":digest(data),
              "provider_provenance":expected,
              "paired_core":{"version":CORE_VERSION, "tag":CORE_TAG, "filename":CORE_FILENAME,
                             "size":len(core_data), "sha256":digest(core_data)},
              "qualification":{"status":"passed", "runtime_profile":profiles.PACKAGED, "source":source,
                  "source_tree":tree, "run_id":result["run_id"], "source_manifest_sha256":digest(read_bytes(manifest_path, 8*1024*1024)),
                  "independent_verification_sha256":digest(independent_bytes),
                  "host_sha256":digest(read_bytes(proof_directory / "city-parking-host.json", MAX_RECEIPT)),
                  "repeat_checksums_sha256":repeat_hash}}
    validate_record(record)
    require(parking.exact_source(source) == tree, "Source changed while packaging the qualified provider")
    require(not any(path.is_symlink() for path in (output, *output.parents))
            and (not output.exists() or output.is_dir() and not any(output.iterdir())), "Release destination must be empty and unlinked")
    output.mkdir(parents=True, exist_ok=True)
    for filename, value in ((provider.FILENAME, data), (CHECKSUMS, checksum_bytes(record)), (RECEIPT, encoded(record))):
        with (output / filename).open("xb") as stream:
            stream.write(value)
    return record


def checksum_bytes(record):
    return (record["sha256"] + "  " + record["filename"] + "\n").encode("ascii")


def verify_bundle(root, folder, source, expected_sha256, expected_size, expected_receipt_sha256, expected_core_sha256, expected_core_size):
    require(folder.is_dir() and not any(path.is_symlink() for path in (folder, *folder.parents))
            and {path.name for path in folder.iterdir()} == {provider.FILENAME, CHECKSUMS, RECEIPT},
            "Only the exact provider, checksum and independent build receipt may be published")
    receipt = read_bytes(folder / RECEIPT, MAX_RECEIPT)
    require(type(expected_receipt_sha256) is str and bool(provider.SHA.fullmatch(expected_receipt_sha256))
            and digest(receipt) == expected_receipt_sha256, "Provider receipt differs from the independent build-job digest")
    record = validate_record(provider._json(receipt))
    require(receipt == encoded(record) and record["source_sha"] == source
            and record["sha256"] == expected_sha256 and type(expected_size) is int and record["size"] == expected_size
            and record["paired_core"]["sha256"] == expected_core_sha256
            and type(expected_core_size) is int and record["paired_core"]["size"] == expected_core_size,
            "Provider bundle differs from the exact source and independently tested paired build outputs")
    # The expected class hashes come from the build-job-digest-bound receipt,
    # while every source input is independently read from the tested Git commit.
    actual = subprocess.check_output(["git", "-C", str(root), "rev-parse", source + "^{tree}"], text=True).strip()
    require(actual == record["source_tree"], "Release source tree differs from its tested receipt")
    for name, expected in record["provider_provenance"]["source"]["inputs_sha256"].items():
        raw = subprocess.check_output(["git", "-C", str(root), "show", source + ":" + name])
        require(digest(raw) == expected, "Release provider source input differs from its exact commit: " + name)
    data = read_bytes(folder / provider.FILENAME, provider.MAX_JAR)
    checksums = read_bytes(folder / CHECKSUMS, 1024)
    require(len(data) == expected_size and digest(data) == expected_sha256 and checksums == checksum_bytes(record),
            "Provider checksum/size differs from the independent build outputs")
    provider.inspect_provider(data, record["provider_provenance"])
    return record, data, checksums, receipt


def pin(record, artifact, *, extension):
    """Format only; publication authority comes from verify_published_pair."""
    result = {"name":"Hunters & Gates CityWorld Parking Pilot" if extension else "Hunters & Gates powers",
              "repository":REPOSITORY, "modId":provider.MOD_ID if extension else core.MOD_ID,
              **artifact, "url":f"https://github.com/{REPOSITORY}/releases/download/{artifact['tag']}/{artifact['filename']}",
              "side":"both", "sourceCommit":record["source_sha"], "sourceTree":record["source_tree"]}
    result["releaseProvenance"] = {"schema":1, "repository":REPOSITORY, "tag":artifact["tag"],
        "sourceCommit":record["source_sha"], "sourceTree":record["source_tree"],
        "asset":{key:artifact[key] for key in ("filename", "sha256", "size")}}
    if extension:
        result["provenance"] = record["provider_provenance"]
    return result


def _tag_commit(client, tag, source, tree):
    base = "/repos/" + REPOSITORY
    ref = client.request("GET", base + "/git/ref/tags/" + tag)
    require(type(ref) is dict and ref.get("object", {}).get("type") == "commit"
            and ref["object"].get("sha") == source, "Published paired tag must point directly at the exact tested source commit")
    commit = client.request("GET", base + "/git/commits/" + source)
    require(type(commit) is dict and commit.get("tree", {}).get("sha") == tree, "Published paired commit has a different source tree")


def _assets(client, release, expected):
    identifier = release.get("id")
    require(type(identifier) is int and identifier > 0, "Invalid paired release identifier")
    rows = client.request("GET", "/repos/" + REPOSITORY + f"/releases/{identifier}/assets")
    require(type(rows) is list and len(rows) == len(expected) and all(type(row) is dict for row in rows)
            and {row.get("name") for row in rows} == set(expected), "Paired release has a missing, extra or duplicated asset")
    for row in rows:
        checksum, size = expected[row["name"]]
        url = f"https://github.com/{REPOSITORY}/releases/download/{release['tag_name']}/{row['name']}"
        require(row.get("state") == "uploaded" and type(row.get("size")) is int and row["size"] == size
                and row.get("digest") == "sha256:" + checksum and row.get("browser_download_url") == url,
                "Published paired asset does not match its exact digest, size or immutable URL")


def verify_published_core(client, record, *, historical_provider=False):
    validate_record(record, historical_provider=historical_provider)
    artifact = record["paired_core"]
    _tag_commit(client, artifact["tag"], record["source_sha"], record["source_tree"])
    release = client.request("GET", "/repos/" + REPOSITORY + "/releases/tags/" + artifact["tag"])
    require(type(release) is dict and release.get("draft") is False and release.get("prerelease") is True
            and release.get("tag_name") == artifact["tag"] and release.get("target_commitish") == record["source_sha"],
            "The matching original core prerelease must already be published on the exact source")
    checksums = checksum_bytes(artifact)
    _assets(client, release, {artifact["filename"]:(artifact["sha256"], artifact["size"]), CHECKSUMS:(digest(checksums), len(checksums))})
    return pin(record, artifact, extension=False)


def verify_published_pair(client, record, receipt_bytes, *, historical_provider=False):
    """Read-only publication provenance; caller separately hashes downloaded bytes."""
    validate_record(record, historical_provider=historical_provider)
    require(receipt_bytes == encoded(record), "Published provider receipt is not its exact canonical release record")
    original_core = verify_published_core(client, record, historical_provider=historical_provider)
    _tag_commit(client, TAG, record["source_sha"], record["source_tree"])
    release = client.request("GET", "/repos/" + REPOSITORY + "/releases/tags/" + TAG)
    require(type(release) is dict and release.get("draft") is False and release.get("prerelease") is True
            and release.get("tag_name") == TAG and release.get("target_commitish") == record["source_sha"]
            and release.get("body") == release_body(record), "Provider release is unpublished or differs from the exact paired record")
    checksums = checksum_bytes(record)
    _assets(client, release, {provider.FILENAME:(record["sha256"], record["size"]), CHECKSUMS:(digest(checksums), len(checksums)),
                             RECEIPT:(digest(receipt_bytes), len(receipt_bytes))})
    artifact = {key:record[key] for key in ("version", "tag", "filename", "sha256", "size")}
    return {"first_party":[original_core], "city_provider":pin(record, artifact, extension=True)}


def release_body(record):
    return (f"Optional CityWorld Parking Pilot provider {VERSION} for Hunters & Gates {CORE_VERSION}.\n\n"
            f"Source commit: `{record['source_sha']}`\nSource tree: `{record['source_tree']}`\n\n"
            f"Provider SHA-256: `{record['sha256']}` ({record['size']} bytes).\n"
            f"Paired core SHA-256: `{record['paired_core']['sha256']}`.\n"
            f"Independent qualification run: `{record['qualification']['run_id']}`.\n"
            f"Release receipt SHA-256: `{digest(encoded(record))}`.\n\n"
            "Both original JARs were repeat-built from this source. The packaged runtime completed the original "
            "PREPARED and economics process cuts, paid native taxi/freight, and stopped-world cold reopen, with "
            "independent custody, clock, actual loaded-mod and original-file checks.\n\n"
            "This separate optional provider includes only its owned adapter and reviewed parking-pilot preset. "
            "The exact stock CityWorld 7.3.1, Roads 2.0.0 and Tellus 0.8.4 runtimes are separate original downloads. "
            "Managed activation and Windows first installation remain separate delivery gates; no existing world is migrated.")


def _main_tree(client, record):
    base = "/repos/" + REPOSITORY
    main = client.request("GET", base + "/git/ref/heads/main")
    require(type(main) is dict, "Missing current reviewed main reference")
    sha = main.get("object", {}).get("sha", "")
    require(main.get("object", {}).get("type") == "commit" and type(sha) is str and bool(provider.REVISION.fullmatch(sha)),
            "Cannot verify current reviewed main")
    commit = client.request("GET", base + "/git/commits/" + sha)
    source = client.request("GET", base + "/git/commits/" + record["source_sha"])
    require(type(commit) is dict and type(source) is dict
            and commit.get("tree", {}).get("sha") == source.get("tree", {}).get("sha") == record["source_tree"],
            "Provider publication requires current main to match the exact tested source tree")


def publish_verified(client, record, jar, checksums, receipt, *, environment):
    validate_record(record)
    publish_context(record["source_sha"], environment)
    require(receipt == encoded(record) and checksums == checksum_bytes(record)
            and digest(jar) == record["sha256"] and len(jar) == record["size"], "Publication inputs differ from the verified provider bundle")
    provider.inspect_provider(jar, record["provider_provenance"])
    _main_tree(client, record)
    verify_published_core(client, record)  # All paired prerequisites precede any remote mutation.
    base = "/repos/" + REPOSITORY
    release = client.request("GET", base + "/releases/tags/" + TAG, missing=True)
    if release is None:
        for page in range(1, 101):
            rows = client.request("GET", base + f"/releases?per_page=100&page={page}")
            require(type(rows) is list and len(rows) <= 100, "Invalid bounded release history")
            matches = [row for row in rows if type(row) is dict and row.get("tag_name") == TAG]
            require(len(matches) <= 1, "Duplicated provider release identity")
            release = matches[0] if matches else None
            if release is not None or len(rows) < 100:
                break
        else:
            raise ReleaseError("Provider release history exceeds the original lookup bound")
    body = release_body(record)
    require(release is None or type(release) is dict and release.get("tag_name") == TAG and release.get("draft") is True
            and release.get("prerelease") is True and release.get("target_commitish") == record["source_sha"]
            and release.get("body") == body, "Published versions or nonmatching drafts cannot be overwritten")
    ref = client.request("GET", base + "/git/ref/tags/" + TAG, missing=True)
    require(ref is None or ref.get("object", {}).get("type") == "commit" and ref["object"].get("sha") == record["source_sha"],
            "Existing provider tag is not the exact direct tested commit; it cannot be moved")
    if ref is None:
        client.request("POST", base + "/git/refs", payload={"ref":"refs/tags/" + TAG, "sha":record["source_sha"]})
    if release is None:
        release = client.request("POST", base + "/releases", payload={"tag_name":TAG, "target_commitish":record["source_sha"],
            "name":"Hunters & Gates CityWorld Parking Pilot " + VERSION, "body":body,
            "draft":True, "prerelease":True, "make_latest":"false"})
    identifier = release.get("id")
    require(type(identifier) is int and identifier > 0, "Invalid provider draft identifier")
    path = base + f"/releases/{identifier}/assets"
    expected = {provider.FILENAME:jar, CHECKSUMS:checksums, RECEIPT:receipt}
    rows = client.request("GET", path)
    require(type(rows) is list and len(rows) <= len(expected) and all(type(row) is dict for row in rows)
            and len({row.get("name") for row in rows}) == len(rows) and all(row.get("name") in expected for row in rows),
            "Provider draft has unexpected or duplicated assets; nothing is overwritten")
    existing = {row["name"]:row for row in rows}
    for name, data in expected.items():
        asset = existing.get(name)
        if asset is None:
            asset = client.request("POST", path + "?name=" + urllib.parse.quote(name, safe=""), data=data, upload=True)
        require(asset.get("name") == name and asset.get("state") == "uploaded" and type(asset.get("size")) is int
                and asset["size"] == len(data) and asset.get("digest") == "sha256:" + digest(data),
                "Provider upload digest/size mismatch; the draft remains unpublished")
    _main_tree(client, record)
    verify_published_core(client, record)
    _tag_commit(client, TAG, record["source_sha"], record["source_tree"])
    client.request("PATCH", base + f"/releases/{identifier}", payload={"draft":False, "prerelease":True, "make_latest":"false"})
    return verify_published_pair(client, record, receipt)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("validate-ref", "package", "publish"))
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--artifact-dir", type=Path)
    parser.add_argument("--proof-directory", type=Path)
    parser.add_argument("--repeat-checksums", type=Path)
    parser.add_argument("--source-sha", default=os.environ.get("GITHUB_SHA", ""))
    parser.add_argument("--expected-sha256")
    parser.add_argument("--expected-size", type=int)
    parser.add_argument("--expected-receipt-sha256")
    parser.add_argument("--expected-core-sha256")
    parser.add_argument("--expected-core-size", type=int)
    args = parser.parse_args()
    if args.command == "validate-ref":
        print(release_ref(os.environ.get("GITHUB_REF", "")))
        return
    root = args.root.resolve()
    folder = args.artifact_dir or root / "addon/build/city-provider-release"
    if args.command == "package":
        require(args.proof_directory is not None, "The complete packaged proof directory is required")
        record = package(root, folder, args.proof_directory, args.source_sha, args.repeat_checksums or root / REPEAT_FILE)
        if output := os.environ.get("GITHUB_OUTPUT"):
            values = {key:record[key] for key in ("version", "filename", "size", "sha256", "source_tree")}
            values.update(receipt_sha256=digest(encoded(record)), core_sha256=record["paired_core"]["sha256"], core_size=record["paired_core"]["size"])
            with open(output, "a", encoding="utf-8") as stream:
                for key, value in values.items():
                    stream.write(f"{key}={value}\n")
        print(encoded(record).decode(), end="")
    else:
        publish_context(args.source_sha, dict(os.environ))
        bundle = verify_bundle(root, folder, args.source_sha, args.expected_sha256, args.expected_size,
                               args.expected_receipt_sha256, args.expected_core_sha256, args.expected_core_size)
        result = publish_verified(GitHub(os.environ.get("GH_TOKEN", "")), *bundle, environment=dict(os.environ))
        print(encoded(result).decode(), end="")


if __name__ == "__main__":
    try:
        main()
    except (ReleaseError, OSError, ValueError, KeyError, TypeError, subprocess.CalledProcessError) as error:
        print("Provider release stopped: " + str(error), file=sys.stderr)
        sys.exit(1)
