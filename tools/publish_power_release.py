"""Package a tested first-party addon and publish a new immutable version via CI."""
from __future__ import annotations

import argparse
import hashlib
import io
import json
import os
from pathlib import Path, PurePosixPath
import re
import sys
import tomllib
import urllib.error
import urllib.parse
import urllib.request
import zipfile


REPOSITORY = "anjo7778/Hunters-and-Gates"
MOD_ID = "huntersgates"
CHECKSUMS = "SHA256SUMS"
RECEIPT = "release.json"
MAX_JAR = 20 * 1024 * 1024
SHA = re.compile(r"[a-f0-9]{40}")
DIGEST = re.compile(r"[a-f0-9]{64}")
VERSION = re.compile(r"(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)\.(?:0|[1-9][0-9]*)(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?")


class ReleaseError(RuntimeError):
    pass


def digest(data: bytes) -> str:
    return hashlib.sha256(data).hexdigest()


def version_at(root: Path) -> str:
    values = re.findall(r"^mod_version=(\S+)\s*$", (root / "addon/gradle.properties").read_text(), re.M)
    if len(values) != 1 or not VERSION.fullmatch(values[0]):
        raise ReleaseError("Expected one safe addon mod_version.")
    return values[0]


def release_ref(version: str, ref: str) -> str:
    tag = "huntersgates-v" + version
    if ref != "refs/heads/release/" + tag:
        raise ReleaseError("Release branch must be release/huntersgates-v<addon mod_version>.")
    return tag


def publish_context(version: str, source_sha: str, environment: dict[str, str]) -> None:
    if (environment.get("GITHUB_ACTIONS") != "true"
            or environment.get("GITHUB_EVENT_NAME") != "push"
            or environment.get("GITHUB_REPOSITORY") != REPOSITORY
            or environment.get("GITHUB_SHA") != source_sha
            or not SHA.fullmatch(source_sha)):
        raise ReleaseError("Publishing requires this repository's exact release-branch push context.")
    release_ref(version, environment.get("GITHUB_REF", ""))


def inspect_jar(data: bytes, version: str) -> None:
    """Allow only our production classes, metadata and namespaced resources."""
    if not 0 < len(data) <= MAX_JAR:
        raise ReleaseError("Unexpected addon JAR size.")
    try:
        with zipfile.ZipFile(io.BytesIO(data)) as jar:
            entries = jar.infolist()
            if len(entries) > 10000 or sum(entry.file_size for entry in entries) > 100 * 1024 * 1024:
                raise ReleaseError("Oversized addon archive.")
            seen = set()
            for entry in entries:
                name = entry.filename
                path = PurePosixPath(name.rstrip("/"))
                if (not name or "\\" in entry.orig_filename or ":" in name or path.is_absolute()
                        or any(part in {"", ".", ".."} for part in name.rstrip("/").split("/"))
                        or name.lower() in seen or ((entry.external_attr >> 16) & 0o170000) == 0o120000):
                    raise ReleaseError("Unsafe or duplicate addon archive entry.")
                seen.add(name.lower())
                if entry.is_dir():
                    continue
                if name.endswith(".class"):
                    if not name.startswith("com/huntersandgates/") or name.startswith("com/huntersandgates/test/"):
                        raise ReleaseError("Production JAR contains test or third-party classes.")
                    header = jar.read(name)[:8]
                    if len(header) != 8 or header[:4] != b"\xca\xfe\xba\xbe" or int.from_bytes(header[6:8], "big") != 65:
                        raise ReleaseError("Expected Java 21 addon bytecode.")
                elif name not in {"META-INF/MANIFEST.MF", "META-INF/neoforge.mods.toml", "pack.mcmeta",
                                 "huntersgates.mixins.json",
                                 "huntersgates.society.mixins.json",
                                 "huntersgates.client.mixins.json",
                                 "huntersgates.lostcities.mixins.json",
                                 "META-INF/licenses/FxUndertale-MIT.txt",
                                 "META-INF/licenses/Kenney-CC0.txt",
                                 "META-INF/licenses/Quaternius-CC0.txt",
                                 "META-INF/licenses/Wings-MIT.txt",
                                 "META-INF/licenses/Civic-Original.txt",
                                 "META-INF/licenses/Inter-OFL.txt",
                                 "META-INF/licenses/Rajdhani-OFL.txt",
                                 "META-INF/licenses/Orbitron-OFL.txt",
                                 "META-INF/licenses/Polyy-CC0.txt",
                                 "META-INF/licenses/MedievalItems-CC0.txt",
                                 "META-INF/licenses/ZaddyVoxel-CC0.txt",
                                 "META-INF/licenses/QuaterniusMonsters-CC0.txt",
                                 "META-INF/licenses/Cleannrooster-MIT.txt",
                                 "data/minecraft/tags/block/mineable/pickaxe.json",
                                 "data/minecraft/tags/block/needs_iron_tool.json",
                                 "data/minecraft/tags/block/needs_diamond_tool.json",
                                 "data/minecraft/tags/item/axes.json",
                                 "data/curios/tags/item/ring.json",
                                 "data/curios/tags/item/necklace.json",
                                 "data/curios/tags/item/back.json",
                                 "huntersgates.transport.mixins.json",
                                 "huntersgates.aircraft.mixins.json",
                                 "huntersgates.modern.mixins.json",
                                 "huntersgates.dungeons.mixins.json",
                                 "META-INF/licenses/Smartphone-Original.txt",
                                 "META-INF/licenses/Modern-Original.txt",
                                 "huntersgates.workshop.mixins.json", "META-INF/licenses/Immersion-Original.txt", "META-INF/licenses/Appearance-Original.txt"}:
                    if not name.startswith(("assets/huntersgates/", "data/huntersgates/")) or name.lower().endswith(".jar"):
                        raise ReleaseError("Production JAR contains an unexpected bundled file.")
            # Curios is an external dependency. Permit only our three exact,
            # additive compatibility tags, never its implementation or overrides.
            allowed_curios = {
                "data/curios/tags/item/ring.json": {"huntersgates:regeneration_ring", "huntersgates:dimensional_ring", "huntersgates:voidstep_ring", "huntersgates:suppression_bracelet", "huntersgates:nullstrike_bracelet", "huntersgates:kinetic_gauntlet", "huntersgates:titan_gauntlet", "huntersgates:windstep_ring", "huntersgates:gale_strider_ring", "huntersgates:miners_seal", "huntersgates:deepforge_seal", "huntersgates:bastion_ring", "huntersgates:citadel_ring", "huntersgates:springheel_ring", "huntersgates:skyrunner_band", "huntersgates:valor_band", "huntersgates:warheart_band", "huntersgates:hunters_mark", "huntersgates:truthseeker_eye", "huntersgates:snare_seal", "huntersgates:gravitic_binding", "huntersgates:frostbind_sigil", "huntersgates:winters_grasp", "huntersgates:emberfang_seal", "huntersgates:dragonfire_signet", "huntersgates:nullstone_relic"},
                "data/curios/tags/item/necklace.json": {"huntersgates:guardian_pendant", "huntersgates:eternal_aegis", "huntersgates:mana_heart", "huntersgates:spatial_compass", "huntersgates:astral_compass", "huntersgates:ember_ward", "huntersgates:inferno_ward", "huntersgates:tidal_pendant", "huntersgates:abyss_diver_pendant", "huntersgates:clarity_pendant", "huntersgates:purifying_amulet", "huntersgates:mercy_pendant", "huntersgates:lifeweaver_pendant", "huntersgates:frost_ward", "huntersgates:winterheart_ward", "huntersgates:nightglass_charm", "huntersgates:eclipse_lens", "huntersgates:cinderbreak_seal", "huntersgates:ashen_refuge", "huntersgates:breathstone", "huntersgates:abyssal_lung", "huntersgates:field_medic_charm", "huntersgates:lifebond_pendant", "huntersgates:purity_seal", "huntersgates:sanctum_relic", "huntersgates:scouts_beacon", "huntersgates:pathfinder_standard", "huntersgates:iron_covenant", "huntersgates:bulwark_emblem", "huntersgates:soul_anchor", "huntersgates:monarchs_crown"},
                "data/curios/tags/item/back.json": {"huntersgates:phantom_cloak", "huntersgates:feather_charm", "huntersgates:skyfall_cloak"},
            }
            for name, allowed in allowed_curios.items():
                if name not in seen:
                    continue
                try:
                    raw = jar.read(name)
                    if len(raw) > 4096:
                        raise ValueError("oversized accessory tag")
                    tag = json.loads(raw)
                    if (type(tag) is not dict or set(tag) != {"replace", "values"}
                            or tag["replace"] is not False or not isinstance(tag["values"], list)
                            or any(type(v) is not str for v in tag["values"])
                            or set(tag["values"]) != allowed or len(tag["values"]) != len(allowed)):
                        raise ValueError("non-additive or foreign accessory tag")
                except (ValueError, KeyError, TypeError) as error:
                    raise ReleaseError("Invalid Curios artifact compatibility tag: " + name) from error
            # Only this exact additive vanilla axe tag is authorized.
            axe_tag = "data/minecraft/tags/item/axes.json"
            if axe_tag in seen:
                try:
                    raw = jar.read(axe_tag)
                    allowed_axes = {"huntersgates:argentite_battleaxe", "huntersgates:mithril_waraxe", "huntersgates:adamantite_cleaver", "huntersgates:orichalcum_executioner", "huntersgates:aetherium_battleaxe", "huntersgates:abyssium_waraxe", "huntersgates:astralite_cleaver", "huntersgates:voidsteel_executioner", "huntersgates:primordium_worldsplitter"}
                    tag = json.loads(raw)
                    if (len(raw) > 2048 or type(tag) is not dict or set(tag) != {"replace", "values"}
                            or tag["replace"] is not False or not isinstance(tag["values"], list)
                            or any(type(v) is not str for v in tag["values"])
                            or set(tag["values"]) != allowed_axes or len(tag["values"]) != len(allowed_axes)):
                        raise ValueError("non-additive or foreign axe tag")
                except (ValueError, KeyError, TypeError) as error:
                    raise ReleaseError("Invalid native battleaxe compatibility tag.") from error
            if "com/huntersandgates/huntersgates.class" not in seen:
                raise ReleaseError("Production addon entrypoint is missing.")
            metadata = tomllib.loads(jar.read("META-INF/neoforge.mods.toml").decode("utf-8"))
    except (zipfile.BadZipFile, KeyError, UnicodeError, tomllib.TOMLDecodeError) as error:
        raise ReleaseError("Invalid NeoForge addon archive or metadata.") from error
    mods = metadata.get("mods", [])
    if (metadata.get("modLoader") != "javafml" or len(mods) != 1
            or mods[0].get("modId") != MOD_ID or mods[0].get("version") != version):
        raise ReleaseError("Addon metadata does not match the sole expected mod and version.")
    dependencies = {item.get("modId"): item for item in metadata.get("dependencies", {}).get(MOD_ID, [])}
    for mod, expected in {"minecraft": "[1.21.1]", "neoforge": "[21.1.259,21.2)", "sololeveling": "[1.3.3]"}.items():
        if dependencies.get(mod, {}).get("type") != "required" or dependencies[mod].get("versionRange") != expected:
            raise ReleaseError("Addon metadata does not match the tested native dependency versions.")


def verified_results(path: Path, source_sha: str) -> dict:
    result = json.loads(path.read_text())
    if result.get("commit") != source_sha:
        raise ReleaseError("Test evidence must belong to the exact source commit being packaged.")
    for name, minimum in (("unit_tests", 16), ("native_integration", 33)):
        suite = result.get(name, {})
        if (suite.get("status") != "pass" or type(suite.get("tests")) is not int
                or suite["tests"] < minimum or suite.get("failed") != 0 or suite.get("skipped") != 0):
            raise ReleaseError("Both complete unit and native test suites must pass before packaging.")
    return {name: result[name]["tests"] for name in ("unit_tests", "native_integration")}


def verified_society_results(root: Path) -> dict | None:
    from collect_addon_results import SOCIETY_SOURCE, society_coverage
    if not (root / SOCIETY_SOURCE).is_file():
        return None
    evidence = root / "test-results/powers"
    actual = society_coverage(root, [evidence / "gametest-world/gametest-results.xml"],
                              [evidence / "gametest-without-society/gametest-results.xml"])
    recorded = json.loads((evidence / "result.json").read_text()).get("society_coverage")
    if actual.get("status") != "pass" or recorded != actual:
        raise ReleaseError("Every current expanded society GameTest must pass exactly once; wire and tournament suppression tests must also pass without Hunter Society.")
    return {domain: result["passed"] for domain, result in actual["domains"].items()} | {
        "wire_without_optional_society": actual["without_optional_society"]["passed"],
        "tournament_suppression_without_optional_society": actual["tournament_suppression_without_optional_society"]["passed"]}


def package(root: Path, output: Path, source_sha: str) -> dict:
    if not SHA.fullmatch(source_sha):
        raise ReleaseError("A full source commit SHA is required.")
    version = version_at(root)
    filename = f"{MOD_ID}-{version}.jar"
    data = (root / "addon/build/libs" / filename).read_bytes()
    inspect_jar(data, version)
    if (root / "asset-library/manifest.json").is_file():
        from verify_asset_library import verify
        verify(root, io.BytesIO(data))
    if (root / "addon/src/main/resources/data/huntersgates/powers/catalog.json").is_file():
        from family_evidence import catalog_at, catalog_hash_at, verify_gameplay
        try:
            verify_gameplay(catalog_at(root),json.loads((root / "test-results/powers/family-evidence.json").read_text()),source_sha,catalog_hash_at(root))
        except (OSError,ValueError,KeyError,TypeError) as error:
            raise ReleaseError("Every current family kit must pass native player/NPC coverage before packaging.") from error
    record = {"schema": 1, "repository": REPOSITORY, "source_sha": source_sha,
              "version": version, "tag": "huntersgates-v" + version, "filename": filename,
              "size": len(data), "sha256": digest(data),
              "tests": verified_results(root / "test-results/powers/result.json", source_sha)}
    if society := verified_society_results(root):
        record["tests"]["society_coverage"] = society
    if output.exists() and any(output.iterdir()):
        raise ReleaseError("Packaging destination must be empty; stale artifacts are not reused.")
    output.mkdir(parents=True, exist_ok=True)
    (output / filename).write_bytes(data)
    (output / CHECKSUMS).write_text(f"{record['sha256']}  {filename}\n", encoding="ascii", newline="\n")
    (output / RECEIPT).write_text(json.dumps(record, indent=2) + "\n", encoding="utf-8")
    return record


def verify_bundle(root: Path, folder: Path, source_sha: str, expected_sha256: str, expected_size: int) -> tuple[dict, bytes, bytes]:
    """Recheck against independent build-job outputs, not just bundled checksums."""
    version = version_at(root)
    record = json.loads((folder / RECEIPT).read_text())
    filename = f"{MOD_ID}-{version}.jar"
    if {p.name for p in folder.iterdir()} != {filename, CHECKSUMS, RECEIPT} or any(p.is_symlink() or not p.is_file() for p in folder.iterdir()):
        raise ReleaseError("Only the verified addon, checksum and build receipt may be published.")
    if (not SHA.fullmatch(source_sha) or not DIGEST.fullmatch(expected_sha256)
            or record.get("schema") != 1 or record.get("repository") != REPOSITORY
            or record.get("source_sha") != source_sha or record.get("version") != version
            or record.get("tag") != "huntersgates-v" + version or record.get("filename") != filename
            or record.get("sha256") != expected_sha256 or record.get("size") != expected_size):
        raise ReleaseError("Downloaded artifact does not match the tested source and build outputs.")
    data = (folder / filename).read_bytes()
    checksums = (folder / CHECKSUMS).read_bytes()
    if (len(data) != expected_size or digest(data) != expected_sha256
            or checksums != f"{expected_sha256}  {filename}\n".encode("ascii")):
        raise ReleaseError("Downloaded addon checksum or size mismatch.")
    inspect_jar(data, version)
    return record, data, checksums


class _NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, *args, **kwargs):
        return None


class GitHub:
    def __init__(self, token: str):
        if not token:
            raise ReleaseError("The publication job token is missing.")
        self.token = token
        self.opener = urllib.request.build_opener(_NoRedirect())

    def request(self, method: str, path: str, *, payload=None, data=None, upload=False, missing=False):
        host = "uploads.github.com" if upload else "api.github.com"
        if not path.startswith("/repos/" + REPOSITORY + "/"):
            raise ReleaseError("Release API request is outside the fixed project.")
        headers = {"Accept": "application/vnd.github+json", "Authorization": "Bearer " + self.token,
                   "X-GitHub-Api-Version": "2026-03-10", "User-Agent": "huntersgates-release"}
        if payload is not None:
            data = json.dumps(payload).encode()
            headers["Content-Type"] = "application/json"
        elif data is not None:
            headers["Content-Type"] = "application/octet-stream"
        request = urllib.request.Request("https://" + host + path, data=data, headers=headers, method=method)
        try:
            with self.opener.open(request, timeout=60) as response:
                body = response.read(2 * 1024 * 1024 + 1)
                if len(body) > 2 * 1024 * 1024:
                    raise ReleaseError("Unexpectedly large release API response.")
                return json.loads(body)
        except urllib.error.HTTPError as error:
            if missing and error.code == 404:
                return None
            raise ReleaseError(f"GitHub release request failed with HTTP {error.code}; no published version is overwritten.") from error
        except urllib.error.URLError as error:
            raise ReleaseError("GitHub release service could not be reached.") from error


def release_body(record: dict) -> str:
    return (f"Hunter powers {record['version']} for Minecraft 1.21.1, NeoForge 21.1.259 and SLR 1.3.3.\n\n"
            f"Source commit: `{record['source_sha']}`\n\n"
            f"SHA-256: `{record['sha256']}`\n\nSize: {record['size']} bytes.\n\n"
            f"Passed {record['tests']['unit_tests']} unit tests and {record['tests']['native_integration']} native Minecraft GameTests. "
            "Publication also requires ordinary rendered singleplayer, city native/rendered checks, "
            "complete modern paid passenger and private-aircraft journeys, the coastal ferry with its native clock-pause check, "
            "and independent city/modern generation-order jobs on this source. "
            "Their separate artifacts retain native identities, actual save/reopen records and original framebuffer captures. "
            "Physical combat input and visual polish remain separate playtests.\n\n"
            f"[Phase 4 player guide](https://github.com/{REPOSITORY}/blob/{record['source_sha']}/docs/PHASE4_PLAYER_GUIDE.md) "
            f"and [Phase 6 source acceptance record](https://github.com/{REPOSITORY}/blob/{record['source_sha']}/docs/PHASE6_NATIVE_COMPLETION_STATUS.md). "
            f"The [current Phase 6 acceptance and activation record](https://github.com/{REPOSITORY}/blob/main/docs/PHASE6_NATIVE_COMPLETION_STATUS.md) "
            "tracks the separately verified released-pack activation. "
            "Managed installation uses the separately accepted pack manifest and lock on main.\n\n"
            "Licensed visual asset notices are included in META-INF/licenses; the repository asset library records provenance.\n\n"
            "This download contains only the Hunters & Gates addon. Its third-party dependencies are separate downloads.")


def publish_verified(client: GitHub, record: dict, jar: bytes, checksums: bytes) -> dict:
    """Create or finish our matching draft; never edit a published release or tag."""
    base = "/repos/" + REPOSITORY
    tag = record["tag"]
    main_ref = client.request("GET", base + "/git/ref/heads/main")
    main_sha = main_ref.get("object", {}).get("sha", "")
    if main_ref.get("object", {}).get("type") != "commit" or not SHA.fullmatch(main_sha):
        raise ReleaseError("Cannot verify the reviewed main branch.")
    source = client.request("GET", base + "/git/commits/" + record["source_sha"])
    main = client.request("GET", base + "/git/commits/" + main_sha)
    source_tree = source.get("tree", {}).get("sha", "")
    if not SHA.fullmatch(source_tree) or source_tree != main.get("tree", {}).get("sha"):
        raise ReleaseError("Release source tree must match current main before publication.")
    release = client.request("GET", base + "/releases/tags/" + tag, missing=True)
    # Include drafts even on API installations where lookup-by-tag only finds published releases.
    if release is None:
        for page in range(1, 101):
            releases = client.request("GET", base + f"/releases?per_page=100&page={page}")
            release = next((item for item in releases if item.get("tag_name") == tag), None)
            if release is not None or len(releases) < 100:
                break
        else:
            raise ReleaseError("Release history exceeds the bounded lookup limit.")
    expected_body = release_body(record)
    if release is not None and (release.get("draft") is not True
                                or release.get("prerelease") is not True
                                or release.get("target_commitish") != record["source_sha"]
                                or release.get("body") != expected_body):
        raise ReleaseError("This version already exists or its draft differs; published versions cannot be overwritten.")
    ref = client.request("GET", base + "/git/ref/tags/" + tag, missing=True)
    if ref is not None and (ref.get("object", {}).get("type") != "commit"
                            or ref.get("object", {}).get("sha") != record["source_sha"]):
        # Annotated or differently targeted tags are deliberately not repointed.
        raise ReleaseError("Existing release tag does not point directly at the tested source commit.")
    if ref is None:
        client.request("POST", base + "/git/refs", payload={"ref": "refs/tags/" + tag, "sha": record["source_sha"]})
    if release is None:
        release = client.request("POST", base + "/releases", payload={
            "tag_name": tag, "target_commitish": record["source_sha"],
            "name": "Hunters & Gates " + record["version"], "body": expected_body,
            "draft": True, "prerelease": True, "make_latest": "false"})
    release_id = release.get("id")
    if type(release_id) is not int or release_id <= 0:
        raise ReleaseError("Invalid draft release identifier.")
    assets_path = base + f"/releases/{release_id}/assets"
    expected = {record["filename"]: jar, CHECKSUMS: checksums}
    assets = client.request("GET", assets_path)
    if len({asset.get("name") for asset in assets}) != len(assets) or any(asset.get("name") not in expected for asset in assets):
        raise ReleaseError("Draft contains unexpected assets; nothing will be overwritten.")
    existing = {asset["name"]: asset for asset in assets}
    for name, data in expected.items():
        asset = existing.get(name)
        if asset is None:
            asset = client.request("POST", assets_path + "?name=" + urllib.parse.quote(name, safe=""), data=data, upload=True)
        if (asset.get("name") != name or asset.get("state") != "uploaded"
                or asset.get("size") != len(data) or asset.get("digest") != "sha256:" + digest(data)):
            raise ReleaseError("Release asset hash/size verification failed; draft remains unpublished.")
    published = client.request("PATCH", base + f"/releases/{release_id}", payload={"draft": False, "prerelease": True, "make_latest": "false"})
    if published.get("draft") is not False or published.get("tag_name") != tag or published.get("prerelease") is not True:
        raise ReleaseError("Release publication response did not match the requested prerelease.")
    return {"name": "Hunters & Gates powers", "repository": REPOSITORY, "modId": MOD_ID,
            "version": record["version"], "tag": tag, "filename": record["filename"],
            "url": f"https://github.com/{REPOSITORY}/releases/download/{tag}/{record['filename']}",
            "size": record["size"], "sha256": record["sha256"], "side": "both"}


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=("validate-ref", "package", "publish"))
    parser.add_argument("--root", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--artifact-dir", type=Path)
    parser.add_argument("--source-sha", default=os.environ.get("GITHUB_SHA", ""))
    parser.add_argument("--expected-sha256")
    parser.add_argument("--expected-size", type=int)
    args = parser.parse_args()
    root = args.root.resolve()
    version = version_at(root)
    if args.command == "validate-ref":
        print(release_ref(version, os.environ.get("GITHUB_REF", "")))
        return
    folder = args.artifact_dir or root / "addon/build/release"
    if args.command == "package":
        record = package(root, folder, args.source_sha)
        if output := os.environ.get("GITHUB_OUTPUT"):
            with open(output, "a", encoding="utf-8") as stream:
                for name in ("version", "filename", "size", "sha256"):
                    stream.write(f"{name}={record[name]}\n")
        print(json.dumps(record, indent=2))
    else:
        publish_context(version, args.source_sha, dict(os.environ))
        record, jar, checksums = verify_bundle(root, folder, args.source_sha, args.expected_sha256 or "", args.expected_size)
        pin = publish_verified(GitHub(os.environ.get("GH_TOKEN", "")), record, jar, checksums)
        text = json.dumps({"first_party": [pin]}, indent=2)
        print(text)
        if summary := os.environ.get("GITHUB_STEP_SUMMARY"):
            with open(summary, "a", encoding="utf-8") as stream:
                stream.write("### Published first-party prerelease\n\n```json\n" + text + "\n```\n")


if __name__ == "__main__":
    try:
        main()
    except (ReleaseError, OSError, ValueError) as error:
        print("Release stopped: " + str(error), file=sys.stderr)
        sys.exit(1)
