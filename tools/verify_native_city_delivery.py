"""Actual Windows first installation of an immutable published parking profile.

No Minecraft process is started. Launch verification is the exact Studio guard.
This proves first install, same-release repair/rollback and an actual interrupted
repair; it never calls those operations a later-version upgrade or a game test.
"""
from __future__ import annotations

import argparse
from datetime import datetime, timezone
import json
import os
from pathlib import Path
import subprocess
import sys
import time
import uuid

import native_city_definition as definitions
import native_city_profile as native
import packlib as pack
import publish_city_provider_release as publication

SCOPE = "windows_published_native_city_first_install_and_same_release_repair"
CUT_CODE = 91
CUT_BOUNDARY = "original_mmc_pack_atomic_return_before_owner_commit"
DEADLINE_SECONDS = 17 * 60
PHASES = ("first_install", "first_install_rollback_denied", "missing_provider_launch_denied",
          "same_release_repaired", "same_release_repair_rolled_back", "same_release_repaired_again",
          "actual_repair_process_interrupted", "original_pending_recovered", "final_same_release_repair")
require = definitions.require


def now():
    return datetime.now(timezone.utc).isoformat().replace("+00:00", "Z")


def create_json(path, value):
    """Create one immutable proof record; never overwrite an earlier attempt."""
    path = Path(path)
    pack.inside(path.parent, path)
    path.parent.mkdir(parents=True, exist_ok=True)
    with path.open("xb") as stream:
        stream.write(definitions.encoded(value))
        stream.flush()
        os.fsync(stream.fileno())


def layout(output):
    output = Path(output).absolute()
    pack.inside(output.parent, output)
    root = output/"installation/studio/modpacks"/native.ROOT_NAME
    instance = output/"installation/prism/instances"/native.INSTANCE
    return root, instance


def file_identity(path):
    path = Path(path)
    pack.inside(path.parent, path)
    if not path.exists():
        return None
    require(path.is_file(), "Expected an ordinary proof file.")
    return {"sha256":pack.file_hash(path), "size":path.stat().st_size}


def owner_snapshot(instance, record):
    names = {".mts-pack.json", "mmc-pack.json", "instance.cfg"}
    names.update(".minecraft/" + name for name in record["files"])
    return {name:file_identity(pack.inside(instance, instance/name)) for name in sorted(names)}


def preserved_files(output, instance):
    """Disposable physical files stand for unrelated user state, never game proof."""
    game, installation = instance/".minecraft", output/"installation"
    return {
        game/"saves/DeliveryPreservation/level.dat":b"disposable world preservation marker\n",
        game/"options.txt":b"key_key.attack:key.mouse.left\n",
        game/"config/neoforge-client.toml":b"# existing runtime-owned settings\n",
        installation/"studio/modpacks/hunters-and-gates/cache/legacy-marker":b"legacy cache remains separate\n",
        installation/"studio/modpacks/hunters-and-gates/backups/legacy-marker":b"legacy backup remains separate\n",
        instance.parent/"MTS-Hunters-and-Gates/instance.cfg":b"legacy profile instance marker\n",
        instance.parent/"MTS-Hunters-and-Gates/.minecraft/saves/Legacy/level.dat":b"legacy world marker\n",
        instance.parent/"MTS-SAO/instance.cfg":b"SAO project marker\n",
        instance.parent/"MTS-Colony/.minecraft/saves/Colony/level.dat":b"colony world marker\n",
        installation/"prism/prismlauncher.cfg":b"[General]\nInstanceDir=instances\n",
        installation/"prism/accounts.json":b'{"accounts":[],"disposable_marker":true}\n',
    }


def check_preserved(files):
    for path, data in files.items():
        require(path.is_file() and not pack.linked(path) and path.read_bytes() == data,
                "An unrelated world, option, runtime setting or project file changed: " + str(path))


def check_installed(root, instance, definition, commit):
    manifest, lock = pack.validate(definition, profile=native.PROFILE)
    require(not (root/"pending.json").exists(), "An unfinished transaction cannot qualify delivery.")
    record = pack.verify_installed(root, instance=instance, profile=native.PROFILE)
    require(record["commit"] == commit and record["version"] == manifest["version"]
            and record["native_identity"] == native.identity(lock, commit), "Installed native definition/source identity differs.")
    mods = {pin["filename"]:pin for pin in pack.all_mods(lock) if pin["side"] != "server"}
    actual = {path.name for path in (instance/".minecraft/mods").iterdir() if path.is_file()}
    require(actual == set(mods), "Installed mod inventory differs from the complete qualified runtime.")
    cache = root/"cache"/native.PROFILE/record["native_identity"]["pair_sha256"]
    for name, pin in mods.items():
        expected = {"size":pin["size"], "sha256":pin["sha256"]}
        require(file_identity(instance/".minecraft/mods"/name) == expected
                and file_identity(cache/(pin["sha256"] + ".jar")) == expected,
                "Installed or cached bytes differ from their exact published/dependency pin: " + name)
    require(not (root/"prism").exists(), "Native delivery wrote a second private instance instead of the selected shared instance.")
    loader = pack.read_native_json(instance/"mmc-pack.json")
    require(loader == {"formatVersion":1, "components":[
        {"uid":"net.minecraft", "version":"1.21.1", "important":True},
        {"uid":"net.neoforged", "version":"21.1.259", "important":True}]}, "Installed loader identity changed.")
    return record


def require_missing_provider_denial(root, instance):
    try:
        pack.verify_installed(root, instance=instance, profile=native.PROFILE)
    except pack.PackError as error:
        require("missing or changed" in str(error), "Unexpected launch-verification failure: " + str(error))
        return str(error)
    raise pack.PackError("A missing original provider did not block Studio launch verification.")


class ArtifactDownloads:
    """Bound real downloads to the exact definition's original distribution URLs."""
    def __init__(self, lock, output):
        self.expected, self.rows, self.output = {}, [], Path(output)
        for pin in pack.all_mods(lock):
            if pin["side"] == "server":
                continue
            original = pin.get("sourceArtifact", pin)
            expected = {"sha256":original["sha256"], "size":original["size"]}
            require(original["url"] not in self.expected or self.expected[original["url"]] == expected,
                    "Ambiguous original dependency URL.")
            self.expected[original["url"]] = expected

    def __call__(self, url, limit=pack.MAX_FILE):
        require(url in self.expected, "Installer attempted a download outside its immutable complete definition.")
        expected = self.expected[url]
        data = pack.download(url, min(limit, expected["size"]))
        require(type(data) is bytes and len(data) == expected["size"] and pack.digest(data) == expected["sha256"],
                "Original runtime download differs from its exact upstream bytes.")
        self.rows.append({"url":url, **expected, "captured_utc":now()})
        pack.write_json(self.output/"installer-downloads.json", self.rows)
        return data


def deny_download(url, limit=pack.MAX_FILE):
    raise pack.PackError("Repair unexpectedly needed a new download instead of its already verified exact cache.")


def interrupt_repair(checkout, output):
    """The child calls the original installer; only its real durable return exits."""
    require(os.name == "nt", "The actual interruption proof requires Windows.")
    context = pack.read_native_json(output/"context.json")
    require(set(context) == {"schema", "scope", "run_id", "source", "definition_commit", "output", "parent_process_id", "started_utc"}
            and context["schema"] == 1 and context["scope"] == SCOPE and context["output"] == str(output.resolve())
            and str(uuid.UUID(context["run_id"])) == context["run_id"] and context["parent_process_id"] == os.getppid(),
            "Interrupted repair lacks its original process/source/output binding.")
    require(definitions.source_state(checkout, context["source"]["commit"]) == context["source"], "Child source tree differs.")
    definitions.verify_mirrors(checkout)
    root, instance = layout(output)
    definition = root/"sources"/native.PROFILE/context["definition_commit"]
    _, lock = pack.validate(definition, profile=native.PROFILE)
    pack.verify_definition_identity(definition, lock, context["definition_commit"])
    provider = instance/".minecraft/mods"/lock["city_provider"]["filename"]
    require(not provider.exists() and not (root/"pending.json").exists(), "Child must start at the original missing-provider repair checkpoint.")
    baseline = pack.read_native_json(output/"interruption-before.json")
    previous = pack.read_native_json(instance/".mts-pack.json")
    require(owner_snapshot(instance, previous) == baseline["owners"], "Child owner inputs changed before the real repair.")
    original = pack.atomic

    def observe_atomic(path, data):
        original(path, data)  # Original write executes exactly once, unchanged.
        if Path(path) != instance/"mmc-pack.json":
            return
        pending = pack.read_native_json(root/"pending.json")
        transaction = root/"backups"/pending["backup"]
        journal = pack.read_native_json(transaction/"transaction.json")
        native.journal(journal, pending)
        require(not (transaction/"complete.json").exists() and journal["previous"] == previous
                and journal["files"].get("mods/" + lock["city_provider"]["filename"]) is False
                and file_identity(provider) == {"sha256":lock["city_provider"]["sha256"], "size":lock["city_provider"]["size"]}
                and file_identity(instance/".mts-pack.json") == baseline["owners"][".mts-pack.json"],
                "Original durable repair boundary is not the expected uncommitted transaction.")
        create_json(output/"interruption-cut.json", {
            "schema":1, "scope":SCOPE, "run_id":context["run_id"], "source":context["source"],
            "definition_commit":context["definition_commit"], "process_id":os.getpid(),
            "parent_process_id":os.getppid(), "captured_utc":now(), "boundary":CUT_BOUNDARY, "exit_code":CUT_CODE,
            "pending_sha256":pack.file_hash(root/"pending.json"),
            "journal_sha256":pack.file_hash(transaction/"transaction.json"), "transaction":pending["backup"],
            "owners":owner_snapshot(instance, previous)})
        os._exit(CUT_CODE)

    pack.atomic = observe_atomic
    try:
        pack.sync(root, definition, context["definition_commit"], deny_download, instance=instance, profile=native.PROFILE)
    finally:
        pack.atomic = original
    raise pack.PackError("Original installer did not reach its expected interrupted-repair boundary.")


def validate_cut(output, context, child_pid, returncode, root, instance, record):
    receipt = pack.read_native_json(output/"interruption-cut.json")
    fields = {"schema", "scope", "run_id", "source", "definition_commit", "process_id", "parent_process_id",
              "captured_utc", "boundary", "exit_code", "pending_sha256", "journal_sha256", "transaction", "owners"}
    require(type(receipt) is dict and set(receipt) == fields, "Interrupted process receipt has missing or extra fields.")
    require(returncode == CUT_CODE and type(child_pid) is int and child_pid > 0 and child_pid != os.getpid()
            and type(receipt["process_id"]) is int and receipt["process_id"] == child_pid
            and receipt.get("parent_process_id") == os.getpid()
            and type(receipt["schema"]) is int and receipt["schema"] == 1
            and receipt.get("scope") == SCOPE and receipt.get("run_id") == context["run_id"]
            and receipt.get("source") == context["source"] and receipt.get("definition_commit") == context["definition_commit"]
            and receipt.get("boundary") == CUT_BOUNDARY and type(receipt["exit_code"]) is int and receipt["exit_code"] == CUT_CODE,
            "Actual interrupted process exit/receipt identity differs.")
    try:
        started, captured = (datetime.fromisoformat(value.replace("Z", "+00:00"))
                             for value in (context["started_utc"], receipt["captured_utc"]))
        require(started.tzinfo is not None and captured.tzinfo is not None
                and started <= captured <= datetime.now(timezone.utc), "Child cut time is outside its original host interval.")
    except (ValueError, TypeError, AttributeError) as error:
        raise pack.PackError("Interrupted process receipt has an invalid original timestamp.") from error
    pending = pack.read_native_json(root/"pending.json")
    transaction = root/"backups"/pending["backup"]
    journal = pack.read_native_json(transaction/"transaction.json")
    native.journal(journal, pending)
    require(receipt.get("transaction") == pending["backup"]
            and receipt.get("pending_sha256") == pack.file_hash(root/"pending.json")
            and receipt.get("journal_sha256") == pack.file_hash(transaction/"transaction.json")
            and receipt.get("owners") == owner_snapshot(instance, record)
            and not (transaction/"complete.json").exists(), "Actual pending journal/files changed after child interruption.")
    return receipt


def run(checkout, output, source, commit):
    require(os.name == "nt", "Published-byte Windows qualification must run on Windows; controls on other systems are not qualification.")
    checkout, output = Path(checkout).resolve(), Path(output).absolute()
    pack.inside(output.parent, output)
    require(not output.is_relative_to(checkout) and not output.exists(), "Use a new disposable evidence directory outside the source checkout.")
    before = definitions.source_state(checkout, source)
    mirror = definitions.verify_mirrors(checkout)
    require(definitions.availability(checkout, commit)["status"] == "ready", "There is no complete committed native definition to qualify.")
    output.mkdir(parents=True)
    start, run_id = time.monotonic(), str(uuid.uuid4())
    context = {"schema":1, "scope":SCOPE, "run_id":run_id, "source":before, "definition_commit":commit,
               "output":str(output.resolve()), "parent_process_id":os.getpid(), "started_utc":now()}
    create_json(output/"context.json", context)
    phases = []
    report = {**context, "status":"running", "platform":sys.platform, "studio":mirror, "phases":phases,
              "later_version_upgrade":"unexecuted_no_previous_native_release", "native_gameplay":"not_run_by_delivery_checker"}
    pack.write_json(output/"report.json", report)
    root, instance = layout(output)

    def checkpoint(name, record, preserved, **details):
        require(name == PHASES[len(phases)], "Delivery proof phase ordering changed.")
        require(time.monotonic() - start < DEADLINE_SECONDS, "Published delivery proof exceeded its unchanged workflow budget.")
        check_preserved(preserved)
        require(definitions.source_state(checkout, source) == before, "Source changed during delivery.")
        row = {"phase":name, "captured_utc":now(), "owners":owner_snapshot(instance, record),
               "preserved_sha256":{path.relative_to(output).as_posix():pack.digest(data) for path,data in preserved.items()}, **details}
        create_json(output/("phase-" + str(len(phases)+1).zfill(2) + ".json"), row)
        phases.append({"phase":name, "receipt_sha256":pack.file_hash(output/("phase-" + str(len(phases)+1).zfill(2) + ".json"))})
        print("PASS " + name, flush=True)
        pack.write_json(output/"report.json", report)

    try:
        require(not (root/"cache").exists(), "First installation must begin with an empty native cache.")
        definition = definitions.definition(root, commit)
        manifest, lock = pack.validate(definition, profile=native.PROFILE)
        published = definitions.acquire_published_pair(publication.GitHub(os.environ.get("GH_TOKEN", "")))
        require({key:lock[key] for key in ("first_party", "city_provider")} == published.pins,
                "Committed definition differs from the independently verified published pair.")
        core = published.pins["first_party"][0]
        original = definitions.GitSource(checkout, core["sourceCommit"], core["sourceTree"])
        expected = definitions.assemble(published.pins, original)
        require(all((definition/name).read_bytes() == data for name,data in expected.items()),
                "Committed profile is not the exact complete qualified ordinary/native runtime and original overrides.")
        create_json(output/"definition-source.json", {"definition_commit":commit,
                    "source_commit":original.commit, "source_tree":original.tree,
                    "original_source_inputs_sha256":original.hashes,
                    "definition_files_sha256":{name:pack.digest(data) for name,data in expected.items()}})
        for name, data in published.files.items():
            path = output/"published-assets"/name
            pack.atomic(path, data)
        create_json(output/"published-downloads.json", published.downloads)
        preserved = preserved_files(output, instance)
        for path, data in preserved.items():
            pack.atomic(path, data)
        downloads = ArtifactDownloads(lock, output)
        first = pack.sync(root, definition, commit, downloads, instance=instance, profile=native.PROFILE)
        require({row["url"] for row in downloads.rows} == set(downloads.expected)
                and len(downloads.rows) == len(downloads.expected), "Fresh cache did not fetch each exact original runtime once.")
        require(check_installed(root, instance, definition, commit) == first, "First installation receipt changed.")
        checkpoint("first_install", first, preserved, cache_was_empty=True, original_downloads=len(downloads.rows))
        original_owners = owner_snapshot(instance, first)
        try:
            pack.rollback(root, instance=instance, profile=native.PROFILE)
        except pack.PackError as error:
            require(str(error) == "No earlier installed pack version.", "Unexpected first-install rollback error.")
        else:
            raise pack.PackError("First installation incorrectly claimed an earlier version for rollback.")
        require(owner_snapshot(instance, first) == original_owners, "Refused first-install rollback changed actual owner files.")
        checkpoint("first_install_rollback_denied", first, preserved)
        provider = instance/".minecraft/mods"/lock["city_provider"]["filename"]
        provider.unlink()
        missing = owner_snapshot(instance, first)
        denial = require_missing_provider_denial(root, instance)
        checkpoint("missing_provider_launch_denied", first, preserved, denial=denial)
        repaired = pack.sync(root, definition, commit, deny_download, instance=instance, profile=native.PROFILE)
        require(check_installed(root, instance, definition, commit) == repaired, "Same-release repair changed its owner.")
        checkpoint("same_release_repaired", repaired, preserved)
        require(pack.rollback(root, instance=instance, profile=native.PROFILE) == first, "Repair rollback did not restore its actual prior owner.")
        require(owner_snapshot(instance, first) == missing, "Repair rollback did not restore the exact earlier missing-provider files.")
        denial = require_missing_provider_denial(root, instance)
        checkpoint("same_release_repair_rolled_back", first, preserved, denial=denial)
        repaired = pack.sync(root, definition, commit, deny_download, instance=instance, profile=native.PROFILE)
        check_installed(root, instance, definition, commit)
        checkpoint("same_release_repaired_again", repaired, preserved)
        provider.unlink()
        interrupted_before = owner_snapshot(instance, repaired)
        create_json(output/"interruption-before.json", {"run_id":run_id, "owners":interrupted_before})
        command = [sys.executable, str(Path(__file__).resolve()), "interrupt-repair", "--root", str(checkout), "--output", str(output)]
        with (output/"interruption-child.log").open("xb") as log:
            with subprocess.Popen(command, stdout=log, stderr=subprocess.STDOUT) as child:
                try:
                    child.wait(timeout=90)
                except subprocess.TimeoutExpired:
                    child.kill()
                    child.wait(timeout=10)
                    raise
                child_pid, child_exit = child.pid, child.returncode
        require((output/"interruption-child.log").stat().st_size <= 1024*1024, "Interrupted child log exceeds its bounded diagnostic size.")
        cut = validate_cut(output, context, child_pid, child_exit, root, instance, repaired)
        checkpoint("actual_repair_process_interrupted", repaired, preserved,
                   child_process_id=cut["process_id"], actual_exit=child_exit,
                   cut_receipt_sha256=pack.file_hash(output/"interruption-cut.json"))
        with pack.exclusive(root):
            pack.recover(root, instance=instance, profile=native.PROFILE)
        require(not (root/"pending.json").exists() and owner_snapshot(instance, repaired) == interrupted_before,
                "Original pending recovery did not restore the exact pre-interruption files.")
        denial = require_missing_provider_denial(root, instance)
        checkpoint("original_pending_recovered", repaired, preserved, denial=denial)
        final = pack.sync(root, definition, commit, deny_download, instance=instance, profile=native.PROFILE)
        require(check_installed(root, instance, definition, commit) == final, "Final original cached repair is invalid.")
        checkpoint("final_same_release_repair", final, preserved)
        require(tuple(row["phase"] for row in phases) == PHASES, "Published delivery proof is incomplete.")
        report.update(status="passed", finished_utc=now(), elapsed_seconds=round(time.monotonic()-start, 3),
                      source_after=definitions.source_state(checkout, source),
                      installed_identity=final["native_identity"], published_pair=published.pins,
                      final_ownership_sha256=pack.file_hash(instance/".mts-pack.json"),
                      installed_jar_count=len([pin for pin in pack.all_mods(lock) if pin["side"] != "server"]))
        pack.write_json(output/"report.json", report)
        return report
    except BaseException as error:
        report.update(status="failed", finished_utc=now(), elapsed_seconds=round(time.monotonic()-start, 3),
                      error={"type":type(error).__name__, "message":str(error)[:2048]})
        pack.write_json(output/"report.json", report)
        raise


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("run", "interrupt-repair"))
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--source-sha")
    parser.add_argument("--definition-commit")
    arguments = parser.parse_args()
    if arguments.command == "interrupt-repair":
        interrupt_repair(arguments.root.resolve(), arguments.output.resolve())
    else:
        result = run(arguments.root, arguments.output, arguments.source_sha, arguments.definition_commit)
        print(definitions.encoded(result).decode("utf-8"), end="")


if __name__ == "__main__":
    main()
