"""Compare one retained mismatching source archive against independently pinned historical members; no rerun."""
import base64
import hashlib
import json
import os
from pathlib import Path, PurePosixPath
import re
import stat
import subprocess
import urllib.error
import urllib.parse
import urllib.request
import zipfile

REPO = "anjo7778/Hunters-and-Gates"
API = "https://api.github.com/repos/" + REPO
ROOT = Path("tested-source").resolve()
OUT = Path("io-source-mismatch-originals").resolve()
WORK = Path(os.environ["RUNNER_TEMP"]) / "phase6-io-source-mismatch-originals"
MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512
PORTABLE_TOTAL = 4 << 20
TOKEN = os.environ["GH_TOKEN"]
CANONICAL_SOURCES = {
    ".github/workflows/phase6-pinned-io-default-source.yml": "56e1f0e9087a50cc095be2a2b60fb6933491bf0c",
    "docs/evidence/phase6-landmark-work-observation-2be1a446/pinned-source-inventory.json": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
    "docs/evidence/phase6-readiness-failure-observation-2be1a446/pinned-source-manifest.json": "e90933e8833bc5b1191e1786934cdda454f6e608"
}

class InspectionError(ValueError):
    pass

def require(condition, message):
    if not condition:
        raise InspectionError(message)

def unique(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, "Duplicate JSON key")
        result[key] = value
    return result

def invalid_constant(_):
    raise InspectionError("Nonfinite JSON constant")

def decode(raw):
    return json.loads(raw, object_pairs_hook=unique, parse_constant=invalid_constant)

SPEC = decode(os.environ["TERMINAL_SPEC_JSON"])
OUT.mkdir(parents=True, exist_ok=True)
WORK.mkdir(parents=True, exist_ok=True)

def identity(raw):
    return {"bytes": len(raw), "sha256": hashlib.sha256(raw).hexdigest(),
            "git_blob": hashlib.sha1(b"blob " + str(len(raw)).encode() + b"\0" + raw).hexdigest()}

def write_json(name, value):
    raw = (json.dumps(value, indent=2, allow_nan=False) + "\n").encode()
    (OUT / name).write_bytes(raw)
    return raw

def read_bounded(path, limit):
    require(path.is_file() and not path.is_symlink(), "Missing or linked inspection input")
    with path.open("rb") as stream:
        raw = stream.read(limit + 1)
    require(len(raw) <= limit, "Inspection input exceeds explicit byte bound")
    return raw

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, message, headers, newurl):
        return None

OPENER = urllib.request.build_opener(NoRedirect())

def api(path):
    require(path.startswith("/") and "://" not in path, "Invalid API-relative path")
    request = urllib.request.Request(API + path, headers={
        "Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json",
        "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-rail-original-reader"})
    with OPENER.open(request, timeout=60) as response:
        raw = response.read((4 << 20) + 1)
    require(len(raw) <= 4 << 20, "API JSON exceeds bound")
    return decode(raw)

FIXED = {
    "schema": 1,
    "repository": "anjo7778/Hunters-and-Gates",
    "source_commit": "0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b",
    "source_tree": "f670de1f88f900518b0d65a13be515740d223340",
    "source_parent": "d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "source_role": "push_head",
    "source_event": "push",
    "source_branch": "diagnostic/phase6-pinned-io-default-source-20261205",
    "source_workflow": ".github/workflows/phase6-pinned-io-default-source.yml",
    "source_workflow_git_blob": "56e1f0e9087a50cc095be2a2b60fb6933491bf0c",
    "run_id": 47463325956,
    "run_attempt": 1,
    "run_conclusion": "failure",
    "job_id": 145493935241,
    "job_name": "inspect-pinned-io-sources",
    "job_conclusion": "failure",
    "artifact_id": 15908906435,
    "artifact_name": "phase6-pinned-io-source-47463325956",
    "artifact_bytes": 8193620,
    "artifact_sha256": "3621b57c47eddbc939e0a8f06f2378289ff36efb215fb769910155b6d09a0846",
    "helper_branch": "diagnostic/phase6-pinned-io-mismatch-inspection-20261205",
    "helper_parent": "0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b",
    "tested_source_commit": "d285f20293a1d60d08a8604749ab5467f4c59d6c",
    "expected_receipt": {
        "path": "inspection.json",
        "bytes": 18129,
        "sha256": "7e0f66ab2d116fa1b66b5bc31e8064ff51709a7a7865311ddfce359f15651631",
        "git_blob": "fb5daa1b63ddd4c0e7ac95186eaa4b9775d2e775"
    },
    "expected_process_log": {
        "path": "dependency-source-materialization.log",
        "bytes": 4708,
        "sha256": "b3d4d20830dced1af1e71f23887787f44bd1d4422ff43ca3a6e66b628ff87929",
        "git_blob": "0d428877478ba16d2387201fe422fc9875f24017"
    },
    "metadata_binding": "50a6640515b1a632a88bdcfa558889bbada2c668",
    "original_actions_log": {
        "git_blob": "463f6742448572c3de8e3fab3b3bedc236e4388f",
        "bytes": 152501,
        "sha256": "8a185614ab21140af16a7af6042421a20c23df91ece80293b43cd912f93a020b",
        "custody": "7265e410d23bfdd9f81b9e76dc465708a903b018",
        "scope": "Already consumed and saved by root. This inspector never requests any Actions log or reruns materialization."
    },
    "event_head": "0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b",
    "expected_inner_archive": {
        "path": "inputs/sourcesWithNeoForge.zip",
        "bytes": 9400903,
        "sha256": "7cb48653ca94f9d43eda6f8b3b56d0503815cd07b76a5405f91297fa73f7bfd3",
        "git_blob": "7a8e9ac90cd3ed7335307636c037d7558d681897"
    },
    "historical_archive": {
        "filename": "sourcesWithNeoForge.zip",
        "historical_cache_filename": "sourcesWithNeoForge_c27764b7a30f2bf728484099f782a0465b572a3f_output.zip",
        "bytes": 9400903,
        "sha256": "cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3"
    },
    "historical_inventories": [
        {
            "path": "docs/evidence/phase6-landmark-work-observation-2be1a446/pinned-source-inventory.json",
            "git_blob": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
            "sha256": "faa7d7c897306b42adc4118d214d7a2e70a8b5ae0d8885b13d577a1875c54e11",
            "array": "pinned_source_files",
            "path_key": "path",
            "bytes_key": "bytes",
            "count": 21,
            "bytes": 7081
        },
        {
            "path": "docs/evidence/phase6-readiness-failure-observation-2be1a446/pinned-source-manifest.json",
            "git_blob": "e90933e8833bc5b1191e1786934cdda454f6e608",
            "sha256": "a73ca94d52a7a71fc0771d2786a009087762f2374938739bda92745da4d93868",
            "array": "files",
            "path_key": "member",
            "bytes_key": "size",
            "count": 16,
            "bytes": 3077
        }
    ],
    "historical_member_pins": [
        {
            "member": "net/minecraft/gametest/framework/GameTestHelper.java",
            "bytes": 43982,
            "sha256": "b6f853221e379c1413ab80c74b6ca90a063061fbc8c4a771b885939adb57005b",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 15
                }
            ]
        },
        {
            "member": "net/minecraft/gametest/framework/GameTestInfo.java",
            "bytes": 12018,
            "sha256": "6aeb45168ffbeed2bf34fa5c9078815437c4c7d7c33ffbc05f42a2c816b89d57",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 9
                }
            ]
        },
        {
            "member": "net/minecraft/gametest/framework/GameTestRunner.java",
            "bytes": 10080,
            "sha256": "abfbaad0ff667c8ac8fd30d13ce37bc9708040637ba4a5b4db2fa9e47229538a",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 10
                }
            ]
        },
        {
            "member": "net/minecraft/gametest/framework/GameTestSequence.java",
            "bytes": 4929,
            "sha256": "25f74df973952dd617e879510b2d8cdc6a70eb74a6a4dc98012f3571a0854904",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 11
                }
            ]
        },
        {
            "member": "net/minecraft/gametest/framework/GameTestServer.java",
            "bytes": 12362,
            "sha256": "c0ddbf8323f4205e999937e946c7d4789c5c15a8e3d8f47372717f86ac72b93d",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 12
                }
            ]
        },
        {
            "member": "net/minecraft/gametest/framework/GameTestTicker.java",
            "bytes": 1159,
            "sha256": "084cf8b156631ab19729ecca1f13589379bcf97ac2e8372db90487fcefd38d55",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 13
                }
            ]
        },
        {
            "member": "net/minecraft/gametest/framework/JUnitLikeTestReporter.java",
            "bytes": 3331,
            "sha256": "1ba97b06d42e4836ac482610088d270e975aece03fc18887aec63c7f5605c963",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 15
                }
            ]
        },
        {
            "member": "net/minecraft/server/MinecraftServer.java",
            "bytes": 83629,
            "sha256": "b906c6597095e206ade6a9db34f76993f667bdf2bfacaeca793ba9ce14e568ed",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 16
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/ChunkGenerationTask.java",
            "bytes": 7136,
            "sha256": "4eac7a513787444ae16acadb5f4bc1c07682356edb2a1cc3a1ef5e0ccc98794d",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 1
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/ChunkHolder.java",
            "bytes": 14918,
            "sha256": "2da0c42a6f8efd52ecd3db07c072f028cc943f6d8ab6d24dbbf4be66b34b83b6",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 2
                },
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 1
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/ChunkMap.java",
            "bytes": 60373,
            "sha256": "8051062b0f0b25b1f64704371b0d0fb0e9bfc06dd289eae297163bee5164d648",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 3
                },
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 5
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/ChunkTaskPriorityQueueSorter.java",
            "bytes": 9401,
            "sha256": "da2a616c658c29332599be75054026bf4643453cce137272e7bd88d701b5b167",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 7
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/DistanceManager.java",
            "bytes": 23492,
            "sha256": "fd837adb673cdaabee87a195a23f16aceec1ce58f9486bf0f4d9ef217e7ca760",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 0
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/GenerationChunkHolder.java",
            "bytes": 13192,
            "sha256": "e6c100571befa4fa2736b8bc03b46d73aa30bf9912d3dc5bb7f282feb628900c",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 14
                },
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 2
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/ServerChunkCache.java",
            "bytes": 22621,
            "sha256": "02465fed32fb76cf2bc415c6ec58ba3d7cdf7b2580af2de6f9ba0c278c1bf306",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 19
                },
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 4
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/ServerLevel.java",
            "bytes": 77451,
            "sha256": "8d1086b8e63b11d340853e7595a63f2f27edc0d690311c9a0d46d5098eb21925",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 20
                },
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 3
                }
            ]
        },
        {
            "member": "net/minecraft/server/level/Ticket.java",
            "bytes": 2301,
            "sha256": "7ee631cb9ac4d977d20d37112ca2f246fde1794a473faeb0445ed83c3f950044",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 13
                }
            ]
        },
        {
            "member": "net/minecraft/util/SortedArraySet.java",
            "bytes": 6333,
            "sha256": "b6e7f72ef110f026d29b28a64fe930fb2b30ebc45bf831c2af87434cff83e0da",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 14
                }
            ]
        },
        {
            "member": "net/minecraft/util/thread/BlockableEventLoop.java",
            "bytes": 4762,
            "sha256": "042868a63fd726b69217efe694d3acea684b128b552ea72b15dad66c86b3d912",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 0
                }
            ]
        },
        {
            "member": "net/minecraft/util/thread/ProcessorMailbox.java",
            "bytes": 4670,
            "sha256": "33df74040d084448616c6ea2d878e11f4f659649126db5f7886c2d4df09270a6",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 17
                },
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 11
                }
            ]
        },
        {
            "member": "net/minecraft/util/thread/ReentrantBlockableEventLoop.java",
            "bytes": 689,
            "sha256": "f1eb2aec1fe0fe1a44c87e5c6ca130c46a87aad93bdda997136bcbb4766678f1",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 18
                }
            ]
        },
        {
            "member": "net/minecraft/util/thread/StrictQueue.java",
            "bytes": 2945,
            "sha256": "a15b7da181b252c4e1bdc3ec236151cad14fed99200c41252463208d2752ae72",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 12
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/chunk/status/ChunkPyramid.java",
            "bytes": 4378,
            "sha256": "5e0f31fc8ff435f2d82667712958a5bbd2f732a6ffe9300a8c88c0f2b89d910c",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 4
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/chunk/status/ChunkStatusTasks.java",
            "bytes": 11504,
            "sha256": "60133f536d79165089b628dcbaec2a7e2745fac1dba70ae513889f78bc2b70bc",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 5
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/chunk/status/ChunkStep.java",
            "bytes": 6161,
            "sha256": "d567d5fe44a80323fdde0b83b930343d70ffb8d0272bc5b069ea0538bc2981d2",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 6
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/chunk/storage/EntityStorage.java",
            "bytes": 6510,
            "sha256": "bcebab541a366207a6f10f8d45b540b995b5a1cb89723b2b44a204cc03774a80",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 8
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/chunk/storage/IOWorker.java",
            "bytes": 11438,
            "sha256": "a72ead740db0ccc239a4de8e3ef96ff4c3a4aae3bd3c7ab18aaf7b00938248fc",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 10
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/chunk/storage/SimpleRegionStorage.java",
            "bytes": 1991,
            "sha256": "9ac13716bcf93967f0aab60c22111ab4c694085ac36f6df04a6eba0b40b75153",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 9
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/entity/ChunkEntities.java",
            "bytes": 606,
            "sha256": "947e3cb5d30dbdb733eb02ddfa37e7e88af3f2db097df98bba9a8199f044c2e9",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 7
                }
            ]
        },
        {
            "member": "net/minecraft/world/level/entity/PersistentEntitySectionManager.java",
            "bytes": 20144,
            "sha256": "12122c6cd7e2645f9e8d1f3f495298e70e68b9631da5d5ea883199718c255395",
            "provenance": [
                {
                    "inventory": "e90933e8833bc5b1191e1786934cdda454f6e608",
                    "index": 6
                }
            ]
        },
        {
            "member": "net/neoforged/neoforge/gametest/GameTestHooks.java",
            "bytes": 4321,
            "sha256": "94aaab3ae341e8f0b9ecc861fda7f0eac5017dc145d397bde28b1c42f93b818b",
            "provenance": [
                {
                    "inventory": "9802633f7589a5c25e6c204ed46d1a2194202cfb",
                    "index": 8
                }
            ]
        }
    ],
    "historical_pin_union_count": 31,
    "historical_pin_overlap_count": 6,
    "historical_archive_recovered": False,
    "limits": {
        "inner_archive": 16777216,
        "inner_member": 2097152,
        "inner_expanded": 268435456,
        "inner_members": 32768,
        "manifest": 8388608,
        "matched_source_total": 2097152,
        "source_path_chars": 512
    },
    "scope": "Read-only comparison of the exact retained mismatching archive. Complete source members may be exported only when independently recorded historical size/SHA256 both match. Full historical archive remains unrecovered; no unpinned historical identity or container-only explanation is inferred."
}

def validate_spec():
    require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")
    require(all(SPEC.get(key) == value and type(SPEC.get(key)) is type(value) for key, value in FIXED.items()),
            "Fixed source-materialization custody specification differs")
    require(SPEC["artifact_bytes"] <= MAX_ZIP, "Original ZIP exceeds inspection bound")
    require(os.environ.get("GITHUB_EVENT_NAME") == "push" and os.environ.get("GITHUB_REF") == "refs/heads/" + SPEC["helper_branch"],
            "Wrong inspection event or ref")

def git(*args):
    return subprocess.check_output(["git", *args], cwd=ROOT,
        env={**os.environ, "GIT_NO_LAZY_FETCH": "1"}, timeout=30).decode().strip()

def source_proof():
    require(git("rev-parse", "HEAD") == SPEC["source_commit"], "Checkout differs from tested source")
    require(git("rev-parse", "HEAD^{tree}") == SPEC["source_tree"], "Checkout tree differs")
    require(git("status", "--porcelain", "--untracked-files=all") == "", "Original checkout is not clean")
    rows = []
    for path, expected in CANONICAL_SOURCES.items():
        raw = read_bounded(ROOT / path, 1 << 20)
        found = identity(raw)
        require(found["git_blob"] == expected, "Canonical original collector/report source bytes changed")
        rows.append({"path": path, **found})
    return rows

def download_original(target):
    request = urllib.request.Request(API + "/actions/artifacts/" + str(SPEC["artifact_id"]) + "/zip",
        headers={"Authorization": "Bearer " + TOKEN, "Accept": "application/vnd.github+json",
                 "X-GitHub-Api-Version": "2022-11-28", "User-Agent": "phase6-rail-original-reader"})
    try:
        response = OPENER.open(request, timeout=60)
    except urllib.error.HTTPError as error:
        require(error.code == 302, "Artifact API did not supply the expected redirect")
        location = error.headers.get("Location", "")
        parsed = urllib.parse.urlsplit(location)
        require(parsed.scheme == "https" and parsed.hostname and not parsed.username and not parsed.password
                and parsed.port in (None, 443), "Unsafe artifact redirect")
        require(parsed.hostname.endswith((".blob.core.windows.net", ".amazonaws.com", ".githubusercontent.com")),
                "Unexpected artifact storage host")
        # Fresh request: no token, cookies or Authorization header. Onward redirects remain disabled.
        response = OPENER.open(urllib.request.Request(location,
            headers={"User-Agent": "phase6-rail-original-reader"}), timeout=60)
    else:
        response.close()
        raise InspectionError("Artifact API unexpectedly returned a non-redirect response")
    count = 0
    sha256 = hashlib.sha256()
    blob = hashlib.sha1(b"blob " + str(SPEC["artifact_bytes"]).encode() + b"\0")
    with response, target.open("xb") as output:
        while True:
            part = response.read(min(1 << 20, SPEC["artifact_bytes"] + 1 - count))
            if not part:
                break
            count += len(part)
            require(count <= SPEC["artifact_bytes"], "Original ZIP exceeds exact API size")
            sha256.update(part)
            blob.update(part)
            output.write(part)
    require(count == SPEC["artifact_bytes"] and sha256.hexdigest() == SPEC["artifact_sha256"],
            "Original ZIP differs from fixed size or digest")
    return {"bytes": count, "sha256": sha256.hexdigest(), "git_blob": blob.hexdigest()}

def inspect_zip(path, destination):
    destination.mkdir()
    names, rows, total = set(), [], 0
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= MAX_MEMBERS, "Original member count exceeds bound")
        for item in entries:
            name, relative = item.filename, PurePosixPath(item.filename)
            require(name and item.orig_filename == name and not relative.is_absolute() and ".." not in relative.parts
                    and "\\" not in name and ":" not in name and not any(ord(c) < 32 or ord(c) == 127 for c in name)
                    and relative.as_posix() == (name[:-1] if name.endswith("/") else name), "Unsafe ZIP member")
            require(name.casefold() not in names and not item.flag_bits & 1
                    and not stat.S_ISLNK(item.external_attr >> 16), "Duplicate, encrypted or linked ZIP member")
            require(item.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED), "Unsupported ZIP method")
            names.add(name.casefold())
            require(0 <= item.file_size <= MAX_MEMBER, "Original member exceeds bound")
            total += item.file_size
            require(total <= MAX_TOTAL, "Expanded archive exceeds bound")
            with archive.open(item) as stream:
                raw = stream.read(MAX_MEMBER + 1)  # Reading through EOF checks the original CRC.
            require(len(raw) == item.file_size, "Original member length differs")
            row = {"name": name, "directory": item.is_dir(), "crc32": f"{item.CRC:08x}", **identity(raw)}
            if item.is_dir():
                require(not raw and item.CRC == 0, "Nonempty ZIP directory")
                (destination / name).mkdir(parents=True, exist_ok=True)
            else:
                target = destination / name
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_bytes(raw)
            rows.append(row)
    return rows

def check_originals(destination, rows):
    for row in rows:
        if not row["directory"]:
            require(identity(read_bounded(destination / row["name"], MAX_MEMBER)) ==
                    {key: row[key] for key in ("bytes", "sha256", "git_blob")}, "Original member changed during inspection")

def export_frames(items):
    consumed = 0
    for name, payload, original, encoding in items:
        header = {"schema": 1, "name": name, "source": SPEC["source_commit"], "run": SPEC["run_id"],
                  "job": SPEC["job_id"], "artifact": SPEC["artifact_id"], "payload": identity(payload),
                  "original": identity(original), "payload_format": encoding, "transport_encoding": "base64"}
        if consumed + len(payload) > PORTABLE_TOTAL:
            print("HG_RAIL_ORIGINAL_PORTABLE_OMITTED " + json.dumps({**header, "reason": "aggregate_4MiB_payload_budget"}, sort_keys=True))
            continue
        consumed += len(payload)
        print("HG_RAIL_ORIGINAL_BASE64_BEGIN " + json.dumps(header, sort_keys=True))
        encoded = base64.b64encode(payload).decode("ascii")
        for start in range(0, len(encoded), 1024):
            print(encoded[start:start + 1024])
        print("HG_RAIL_ORIGINAL_BASE64_END " + json.dumps(
            {"name": name, "bytes": len(payload), "sha256": header["payload"]["sha256"],
             "git_blob": header["payload"]["git_blob"], "artifact": SPEC["artifact_id"]}, sort_keys=True))

def saved_receipt():
    pin = SPEC["expected_receipt"]
    blob = api("/git/blobs/" + pin["git_blob"])
    require(blob.get("sha") == pin["git_blob"] and blob.get("size") == pin["bytes"]
            and blob.get("encoding") == "base64" and type(blob.get("content")) is str,
            "Saved immutable source receipt metadata differs")
    encoded = "".join(blob["content"].splitlines())
    require(len(encoded) == 4 * ((pin["bytes"] + 2) // 3), "Saved receipt base64 length differs")
    raw = base64.b64decode(encoded, validate=True)
    require(base64.b64encode(raw).decode("ascii") == encoded
            and identity(raw) == {key: pin[key] for key in ("bytes", "sha256", "git_blob")},
            "Saved immutable source receipt bytes differ")
    return raw

def historical_pins():
    pins, provenance, overlaps = {}, [], 0
    for declaration in SPEC["historical_inventories"]:
        raw = read_bounded(ROOT / declaration["path"], declaration["bytes"])
        require(identity(raw) == {key: declaration[key] for key in ("bytes", "sha256", "git_blob")},
                "Historical inventory complete identity differs")
        inventory = decode(raw.decode("utf-8", "strict"))
        if declaration["array"] == "pinned_source_files":
            archive = inventory.get("pinned_archive", {})
            require(archive.get("bytes") == SPEC["historical_archive"]["bytes"]
                    and archive.get("sha256") == SPEC["historical_archive"]["sha256"]
                    and archive.get("actual_archive_sha256_independently_checked") is True,
                    "Historical inventory archive provenance differs")
        else:
            require(inventory.get("archive_sha256") == SPEC["historical_archive"]["sha256"],
                    "Readiness inventory archive provenance differs")
        rows = inventory.get(declaration["array"])
        require(type(rows) is list and len(rows) == declaration["count"], "Historical inventory row count differs")
        own_names = set()
        for index, value in enumerate(rows):
            name, size, sha = value.get(declaration["path_key"]), value.get(declaration["bytes_key"]), value.get("sha256")
            require(type(name) is str and name.endswith(".java") and name not in own_names
                    and type(size) is int and 0 < size <= SPEC["limits"]["inner_member"]
                    and type(sha) is str and re.fullmatch(r"[0-9a-f]{64}", sha), "Invalid historical member pin")
            own_names.add(name)
            row = {"member": name, "bytes": size, "sha256": sha, "provenance": []}
            if name in pins:
                require(pins[name]["bytes"] == size and pins[name]["sha256"] == sha,
                        "Historical inventories disagree on overlapping member")
                overlaps += 1
            else:
                pins[name] = row
            pins[name]["provenance"].append({"inventory": declaration["git_blob"], "index": index})
        provenance.append({"path": declaration["path"], **identity(raw), "pin_rows": len(rows)})
    ordered = [pins[name] for name in sorted(pins)]
    require(ordered == SPEC["historical_member_pins"]
            and len(ordered) == SPEC["historical_pin_union_count"]
            and overlaps == SPEC["historical_pin_overlap_count"],
            "Complete historical member union or six overlap agreements differ")
    return ordered, provenance


def inspect_mismatched_archive(path, outer_members, pins):
    rows, names, selected_bytes = [], set(), {}
    limits = SPEC["limits"]
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        require(0 < len(entries) <= limits["inner_members"], "Inner source member count exceeds bound")
        require(all(0 <= item.file_size <= limits["inner_member"] for item in entries),
                "Inner member exceeds bound before reads")
        declared = sum(item.file_size for item in entries)
        require(0 <= declared <= limits["inner_expanded"]
                and sum(row["bytes"] for row in outer_members) + declared <= MAX_TOTAL,
                "Combined outer and inner expansion exceeds bound before inner reads")
        pin_names = {row["member"]: row for row in pins}
        for item in entries:
            name, relative = item.filename, PurePosixPath(item.filename)
            mode = stat.S_IFMT(item.external_attr >> 16)
            require(name and len(name) <= limits["source_path_chars"] and item.orig_filename == name
                    and not relative.is_absolute() and ".." not in relative.parts
                    and "\\" not in name and ":" not in name
                    and not any(ord(c) < 32 or ord(c) == 127 for c in name)
                    and relative.as_posix() == (name[:-1] if name.endswith("/") else name),
                    "Unsafe inner source ZIP member")
            require(name.casefold() not in names and not item.flag_bits & 1
                    and mode in (0, stat.S_IFREG, stat.S_IFDIR)
                    and (item.is_dir() or mode != stat.S_IFDIR)
                    and (not item.is_dir() or mode != stat.S_IFREG),
                    "Duplicate, encrypted, linked or nonregular inner source member")
            require(item.compress_type in (zipfile.ZIP_STORED, zipfile.ZIP_DEFLATED)
                    and 0 <= item.file_size <= limits["inner_member"], "Inner source size or compression exceeds bounds")
            names.add(name.casefold())
            with archive.open(item) as stream:
                raw = stream.read(limits["inner_member"] + 1)  # Full EOF read validates CRC.
            require(len(raw) == item.file_size, "Inner source member length differs")
            if item.is_dir():
                require(not raw and item.CRC == 0, "Nonempty inner directory")
            facts = identity(raw)
            rows.append({"name": name, "directory": item.is_dir(), "crc32": f"{item.CRC:08x}", **facts,
                         "zip_metadata": {"date_time": list(item.date_time), "compressed_bytes": item.compress_size,
                         "compression": item.compress_type, "flags": item.flag_bits, "create_system": item.create_system,
                         "create_version": item.create_version, "extract_version": item.extract_version,
                         "internal_attr": item.internal_attr, "external_attr": item.external_attr,
                         "header_offset": item.header_offset, "extra_base64": base64.b64encode(item.extra).decode("ascii"),
                         "comment_base64": base64.b64encode(item.comment).decode("ascii")}})
            if name in pin_names and not item.is_dir() and facts["bytes"] == pin_names[name]["bytes"] \
                    and facts["sha256"] == pin_names[name]["sha256"]:
                selected_bytes[name] = raw
        archive_comment = base64.b64encode(archive.comment).decode("ascii")
    by_name = {row["name"]: row for row in rows}
    comparisons, matched, total = [], [], 0
    for pin in pins:
        actual = by_name.get(pin["member"])
        comparison = {"member": pin["member"], "expected": {"bytes": pin["bytes"], "sha256": pin["sha256"]},
                      "provenance": pin["provenance"], "status": "missing", "actual": None}
        if actual is not None:
            comparison["actual"] = {key: actual[key] for key in ("directory", "bytes", "sha256", "git_blob", "crc32")}
            comparison["status"] = ("matched" if not actual["directory"] and actual["bytes"] == pin["bytes"]
                                    and actual["sha256"] == pin["sha256"] else "mismatched")
        if comparison["status"] == "matched":
            raw = selected_bytes[pin["member"]]
            total += len(raw)
            require(total <= limits["matched_source_total"], "Individually matched source aggregate exceeds bound")
            matched.append((pin, raw))
        comparisons.append(comparison)
    manifest = {"schema": 1, "kind": "complete_retained_mismatching_source_archive_member_manifest",
                "archive": SPEC["expected_inner_archive"], "historical_archive": SPEC["historical_archive"],
                "historical_archive_matched": False, "historical_archive_recovered": False,
                "archive_comment_base64": archive_comment, "members": rows,
                "all_member_crcs_checked": True, "all_member_complete_hashes_checked": True,
                "expanded_bytes": sum(row["bytes"] for row in rows),
                "metadata_scope": "Metadata belongs only to the retained actual archive; no old full directory exists for comparison."}
    manifest_raw = (json.dumps(manifest, indent=2, allow_nan=False) + "\n").encode()
    require(len(manifest_raw) <= limits["manifest"], "Complete inner manifest exceeds explicit bound")
    (OUT / "source-archive-member-manifest.json").write_bytes(manifest_raw)
    return manifest, manifest_raw, comparisons, matched


def main():
    validate_spec()
    source_rows = source_proof()
    original_commit = api("/git/commits/" + SPEC["source_commit"])
    helper = api("/git/commits/" + os.environ["GITHUB_SHA"])
    require(SPEC["source_role"] == "push_head"
            and original_commit["sha"] == SPEC["source_commit"]
            and original_commit["tree"]["sha"] == SPEC["source_tree"]
            and [p["sha"] for p in original_commit["parents"]] == [SPEC["source_parent"]],
            "Original source-only helper identity or sole parent differs")
    require(helper["sha"] == os.environ["GITHUB_SHA"]
            and [p["sha"] for p in helper["parents"]] == [SPEC["helper_parent"]],
            "Custody helper is not the exact single-parent child of the source-only helper")
    run = api("/actions/runs/" + str(SPEC["run_id"]))
    job = api("/actions/jobs/" + str(SPEC["job_id"]))
    artifact = api("/actions/artifacts/" + str(SPEC["artifact_id"]))
    require(run["id"] == SPEC["run_id"] and run["head_sha"] == SPEC["source_commit"] and run["event"] == SPEC["source_event"]
            and run["run_attempt"] == SPEC["run_attempt"] and run["head_branch"] == SPEC["source_branch"]
            and run["path"] == SPEC["source_workflow"] and run["status"] == "completed"
            and run["conclusion"] == SPEC["run_conclusion"], "Original source-only run identity or failure differs")
    require(job["id"] == SPEC["job_id"] and job["run_id"] == SPEC["run_id"] and job["name"] == SPEC["job_name"]
            and job["status"] == "completed" and job["conclusion"] == SPEC["job_conclusion"]
            and job["head_sha"] == SPEC["source_commit"] and job["run_attempt"] == SPEC["run_attempt"],
            "Original source-only job identity or failure differs")
    require(artifact["id"] == SPEC["artifact_id"] and artifact["name"] == SPEC["artifact_name"]
            and artifact["size_in_bytes"] == SPEC["artifact_bytes"] and artifact["digest"] == "sha256:" + SPEC["artifact_sha256"]
            and not artifact["expired"] and artifact["workflow_run"]["id"] == SPEC["run_id"]
            and artifact["workflow_run"]["head_sha"] == SPEC["source_commit"]
            and artifact["workflow_run"]["head_branch"] == SPEC["source_branch"], "Retained artifact metadata differs")
    prior = saved_receipt()
    pins, provenance = historical_pins()  # Both exact inventories and all overlaps precede acquisition.
    for name, value in (("original-run-api.json", run), ("original-job-api.json", job),
                        ("original-artifact-api.json", artifact), ("original-source-api.json", original_commit),
                        ("inspection-commit-api.json", helper)):
        write_json(name, value)
    zip_identity = download_original(OUT / "original.zip")  # One new retained artifact; no retry.
    destination = WORK / "original-members"
    members = inspect_zip(OUT / "original.zip", destination)
    by_name = {row["name"]: row for row in members}
    for pin in (SPEC["expected_receipt"], SPEC["expected_process_log"], SPEC["expected_inner_archive"]):
        row = by_name.get(pin["path"])
        require(row is not None and not row["directory"]
                and all(row[key] == pin[key] for key in ("bytes", "sha256", "git_blob")),
                "Required complete retained member differs or is missing")
    receipt = read_bounded(destination / SPEC["expected_receipt"]["path"], SPEC["expected_receipt"]["bytes"])
    require(receipt == prior, "Original inspection is not byte-identical to its saved complete Git copy")
    original = decode(receipt.decode("utf-8", "strict"))
    materialization = original.get("materialization") if type(original) is dict else None
    require(type(original) is dict and original.get("schema") == 1
            and original.get("kind") == "pinned_native_io_java_source_inspection"
            and original.get("status") == "inspection_error" and original.get("source_binding_verified") is True
            and original.get("source_commit") == SPEC["tested_source_commit"]
            and original.get("helper_commit") == SPEC["source_commit"]
            and original.get("run_id") == str(SPEC["run_id"])
            and original.get("run_attempt") == str(SPEC["run_attempt"])
            and original.get("job") == SPEC["job_name"] and original.get("sources") == []
            and original.get("error_message") == "Materialized archive differs from exact historical primary input"
            and type(materialization) is dict and materialization.get("return_code") == 0
            and materialization.get("timed_out") is False and materialization.get("overflow") is False
            and materialization.get("reader_error") is None and materialization.get("eof") is True
            and materialization.get("process_stopped") is True and materialization.get("reader_stopped") is True,
            "Exact original archive-mismatch context differs")
    require(original.get("fixed_spec", {}).get("archive") == SPEC["historical_archive"],
            "Historical archive requirement changed")
    inner_pin = SPEC["expected_inner_archive"]
    inner_identity = {key: inner_pin[key] for key in ("bytes", "sha256", "git_blob")}
    require(original.get("materialized_archive") == {**inner_identity, "retained_path": inner_pin["path"],
                                                   "verified_against_historical_pin": False}
            and inner_pin["sha256"] != SPEC["historical_archive"]["sha256"]
            and SPEC["historical_archive_recovered"] is False,
            "Retained archive was relabeled as the historical archive")
    expected_log = SPEC["expected_process_log"]
    require(materialization.get("log") == {**{key: expected_log[key] for key in ("bytes", "sha256", "git_blob")},
                                           "retained_path": expected_log["path"]},
            "Original inspection process-log identity differs")
    inner_raw = read_bounded(destination / inner_pin["path"], SPEC["limits"]["inner_archive"])
    require(identity(inner_raw) == inner_identity, "Retained inner source archive identity differs")
    retained_inner = OUT / inner_pin["path"]
    retained_inner.parent.mkdir(parents=True, exist_ok=True)
    retained_inner.write_bytes(inner_raw)  # Untouched mismatch bytes; never normalize or repackage.
    manifest, manifest_raw, comparisons, matched = inspect_mismatched_archive(retained_inner, members, pins)
    selected, items = [], []
    for pin, output, role in (
            (SPEC["expected_receipt"], "original-source-inspection.json", "original_source_recovery_receipt"),
            (SPEC["expected_process_log"], "dependency-source-materialization.log", "original_dependency_process_log")):
        raw = read_bounded(destination / pin["path"], pin["bytes"])
        require(identity(raw) == {key: pin[key] for key in ("bytes", "sha256", "git_blob")},
                "Selected original member changed")
        (OUT / output).write_bytes(raw)
        selected.append({"name": pin["path"], "output": output, "layer": "outer", "role": role,
                         "original": identity(raw), "payload": identity(raw), "payload_format": "raw",
                         "status": "retained_in_inspection_artifact", "retained_in_original_zip": True,
                         "retained_in_inspection_artifact": True, "portable_completion_requires_end_marker": True})
        items.append((output, raw, raw, "raw"))
    for pin, raw in matched:
        output = "matched-members/" + pin["member"]
        target = OUT / output
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(raw)
        selected.append({"name": pin["member"], "output": output, "layer": "inner",
                         "role": "individually_matched_historical_source_member",
                         "original": identity(raw), "payload": identity(raw), "payload_format": "raw",
                         "historical_size_sha256_matched": True, "historical_archive_recovered": False,
                         "provenance": pin["provenance"], "text_state": "raw_bytes_not_decoded",
                         "status": "retained_in_inspection_artifact", "retained_in_original_zip": True,
                         "retained_in_inspection_artifact": True, "portable_completion_requires_end_marker": True})
        items.append((output, raw, raw, "raw"))
    # Full manifest follows all required bounded source exports. Any aggregate omission is explicit.
    selected.append({"name": None, "output": "source-archive-member-manifest.json", "layer": "derived",
                     "role": "complete_retained_inner_member_manifest", "original": identity(manifest_raw),
                     "payload": identity(manifest_raw), "payload_format": "raw",
                     "status": "retained_in_inspection_artifact", "retained_in_original_zip": False,
                     "retained_in_inspection_artifact": True, "portable_completion_requires_end_marker": True})
    items.append(("source-archive-member-manifest.json", manifest_raw, manifest_raw, "raw"))
    check_originals(destination, members)
    require(identity(read_bounded(OUT / "original.zip", MAX_ZIP)) == zip_identity, "Outer ZIP changed during inspection")
    require(identity(read_bounded(retained_inner, SPEC["limits"]["inner_archive"])) == inner_identity,
            "Retained inner ZIP changed during inspection")
    for row in selected:
        require(identity(read_bounded(OUT / row["output"], SPEC["limits"]["manifest"])) == row["original"],
                "Selected output changed during inspection")
    require(source_proof() == source_rows, "Source helper checkout changed during inspection")
    summary = {"schema": 1, "kind": "retained_mismatching_source_archive_comparison",
               "inspection_complete": True, "native_acceptance_granted": False,
               "historical_archive_recovered": False, "historical_archive_matched": False,
               "original_source_recovery_status": "inspection_error",
               "source": SPEC["source_commit"], "source_tree": SPEC["source_tree"],
               "source_parent": SPEC["source_parent"], "source_role": SPEC["source_role"],
               "inspection_commit": os.environ["GITHUB_SHA"], "fixed_original_spec": SPEC,
               "original_run_conclusion": run["conclusion"], "original_job_conclusion": job["conclusion"],
               "original_steps": job.get("steps", []), "original_zip": zip_identity,
               "original_zip_retained_in_inspection_artifact": "original.zip", "members": members,
               "all_member_crcs_checked": True, "canonical_source_helper_workflow": source_rows,
               "original_receipt_byte_identical_to_saved_git_blob": True, "saved_receipt": identity(prior),
               "retained_inner_archive": {**inner_identity, "path": inner_pin["path"]},
               "historical_archive": SPEC["historical_archive"], "historical_inventory_provenance": provenance,
               "historical_pin_union_count": len(pins), "historical_pin_overlap_count": SPEC["historical_pin_overlap_count"],
               "member_comparisons": comparisons,
               "member_comparison_counts": {status: sum(row["status"] == status for row in comparisons)
                                            for status in ("matched", "mismatched", "missing")},
               "inner_manifest": {"output": "source-archive-member-manifest.json", **identity(manifest_raw),
                                  "members": len(manifest["members"]), "expanded_bytes": manifest["expanded_bytes"]},
               "all_inner_member_crcs_checked": True, "all_inner_member_complete_hashes_checked": True,
               "inner_zip_hash_unchanged_after_inspection": True,
               "selected_original_exports": selected, "all_original_member_hashes_unchanged_after_inspection": True,
               "original_zip_hash_unchanged_after_inspection": True, "source_checkout_clean_before_and_after": True,
               "portable_aggregate_payload_limit": PORTABLE_TOTAL,
               "archive_limits": {"zip": MAX_ZIP, "member": MAX_MEMBER, "expanded": MAX_TOTAL, "members": MAX_MEMBERS},
               "inner_archive_limits": SPEC["limits"], "dependency_or_native_rerun": False, "actions_log_request": False,
               "scope": ["One new retained outer artifact acquisition; no original Actions-log request or materialization rerun.",
                         "Outer ZIP and untouched mismatching inner ZIP remain retained; all members are CRC/hash checked.",
                         "Both historical inventories and all six overlapping pins must agree before comparison or export.",
                         "Each exported Java member independently matches its complete historical size and SHA256.",
                         "The complete historical archive remains unrecovered; unpinned historical identity is not inferred.",
                         "No old full directory exists to prove container-only differences; actual ZIP metadata is observational.",
                         "Successful comparison does not grant source-wide, native, gameplay, acceptance or release qualification."]}
    summary_raw = write_json("inspection.json", summary)
    require(len(summary_raw) <= 1 << 20, "Inspection receipt exceeds portable bound")
    require(len(summary_raw) + sum(len(raw) for name, raw, _, _ in items if name != "source-archive-member-manifest.json")
            <= PORTABLE_TOTAL, "Required receipt and matched source exports exceed aggregate budget")
    items.insert(0, ("inspection.json", summary_raw, summary_raw, "raw"))
    print("HG_RAIL_INSPECTION_SCOPE " + json.dumps(
        {"native_acceptance_granted": False, "historical_archive_recovered": False,
         "original_job": job["conclusion"], "strict_replay": "not_requested",
         "archive": zip_identity, "members": len(members)}, sort_keys=True))
    export_frames(items)

try:
    main()
except Exception as error:
    # No signed URL, token or arbitrary HTTP exception text is printed.
    failure = {"schema": 1, "inspection_complete": False, "native_acceptance_granted": False,
               "error_type": type(error).__name__}
    if isinstance(error, InspectionError):
        failure["reason"] = str(error)[:500]
    if isinstance(error, urllib.error.HTTPError):
        failure["http_status"] = error.code
    write_json("inspection-error.json", failure)
    print("HG_RAIL_INSPECTION_FAILED " + json.dumps(failure, sort_keys=True))
    raise SystemExit(1)
