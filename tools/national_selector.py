"""Alpha 3.1.1 national and historical control selector. Pure offline planning, no execution."""
import argparse
import hashlib
import json
import os
import sys

BASE = "f15ede0061a672205d768b631e796af0a00b14b9"
HANDOFF = "009b4c25a236f8ec301cead60844e9854553a944"
PILOT = "3c17461109f2cae5f35ec67484b7a94af60ecc83"
PILOT_TREE = "c27793dc387d250543d3f6559c67a62db5270c7e"
TESTING = "318a27096985967af9583df4c8b701d6fc3617f6"
WINDOWS_BLOB = "6e72918b2f42a1d3475b81c91fa93e37455f3645"
PUBLIC_BLOB = "b9a5a03d5b4f1cd25e0e316b2f2d3d6c9b54c123"
CITYWORLD = "96353dc12247ed15cefcc4385f59e9b03e29149c"
PUBLIC = "anjo7778/Hunters-and-Gates"
PRIVATE = PUBLIC + "-Testing"
WINDOWS_WORKFLOW = "windows-native-city.yml"
PUBLIC_WORKFLOW = "tellus-cityworld-candidate.yml"
# Source policies are trusted code. A request cannot add a reviewed pin or choose a ref.
REVIEWED = {BASE: (49339697670, "grade-evidence"), HANDOFF: (49356609229, "heightmap-handoff")}
GIB = 1 << 30
LIMIT = 8192


class Denied(ValueError):
    pass


def require(condition, error):
    if not condition:
        raise Denied(error)


def exact(obj, keys):
    require(type(obj) is dict and set(obj) == set(keys.split()), "unexpected or missing fields")


def unique(pairs):
    require(len(pairs) == len(dict(pairs)), "duplicate JSON keys")
    return dict(pairs)


def parse(data):
    require(0 < len(data) <= LIMIT, "invalid request size")
    try:
        return json.loads(data.decode("utf-8"), object_pairs_hook=unique,
                          parse_constant=lambda _: require(False, "non-finite number"))
    except (ValueError, RecursionError):
        raise Denied("invalid JSON or duplicate keys") from None


def windows_control(state):
    exact(state, "testing_main slot free_b_bytes fresh_job_path")
    require(state["testing_main"] == TESTING, "unreviewed testing workflow revision")
    require(state["slot"] == "idle", "Windows occupied or unknown, including local heavy work")
    free = state["free_b_bytes"]
    require(type(free) is int and 30 * GIB <= free < 2**63, "Windows needs 30 GiB free on B")
    require(state["fresh_job_path"] is True, "Windows path must be fresh")


def validate_selection(sha, profile, country_plan):
    require(type(sha) is str and (sha in REVIEWED or sha == PILOT), "unreviewed project source")
    require(country_plan == "control" or (sha == PILOT and country_plan == "national"), "unsupported country plan")
    require(profile in ("construction", "startup"), "unsupported national control")


def linux_manual(sha, profile, country_plan="control"):
    validate_selection(sha, profile, country_plan)
    # Operators first reproduce the pinned prerequisites in a clean Linux checkout.
    base = [
        "set -euo pipefail",
        f"export GITHUB_SHA={sha}",
        'test "$(git rev-parse HEAD)" = "$GITHUB_SHA"',
        'test -z "$(git status --porcelain --untracked-files=no)"',
        "test ! -e work/vendor-build/native-construction",
        'test -d work/vendor-research/cityworld/.git',
        f'test "$(git -C work/vendor-research/cityworld rev-parse HEAD)" = "{CITYWORLD}"',
        'test -z "$(git -C work/vendor-research/cityworld status --porcelain --untracked-files=all)"',
        "test ! -e work/evidence/startup-benchmark",
        "python tools/fetch_addon_dependencies.py --full-pack",
        "python tools/fetch_city_provider_dependencies.py",
        "python tools/build_cityworld_terrain.py --profile construction --checkout work/vendor-research/cityworld --output work/vendor-build/native-construction --tellus addon/.runtime-libs/Tellus-neoforge-1.21.1-0.8.4.jar --build",
        "manifest=work/vendor-build/native-construction/hg-terrain-build.json",
        'CITY_NATIVE_JAR=$(python -c \'import sys,json,pathlib; print(pathlib.Path(json.load(open(sys.argv[1]))["jar"]).resolve(strict=True))\' "$manifest")',
        'CITY_NATIVE_SHA=$(python -c \'import sys,json; print(json.load(open(sys.argv[1]))["jar_sha256"])\' "$manifest")',
        'python -c \'import hashlib,json,sys; d=json.load(open(sys.argv[1])); sys.exit(0 if d["status"]=="BUILT_NOT_GAMEPLAY_VERIFIED" and hashlib.file_digest(open(sys.argv[2],"rb"),"sha256").hexdigest()==d["jar_sha256"] else 1)\' "$manifest" "$CITY_NATIVE_JAR"',
    ]
    if sha == PILOT:
        base.insert(3, f'test "$(git rev-parse HEAD^{{tree}})" = "{PILOT_TREE}"')
    if profile == "startup":
        command = 'python tools/run_city_construction_pair.py --source "$GITHUB_SHA" --jar "$CITY_NATIVE_JAR" --sha256 "$CITY_NATIVE_SHA" --run startup-benchmark --output work/evidence/startup-benchmark'
        if sha == PILOT:
            command += " --plan " + country_plan
        return base + [command]
    flags = '-PcityProviderPreview=true -PcityConstruction=true -PcityGeographicCandidate=true -PcityConstructionProof=true -PcityTerrainJar="$CITY_NATIVE_JAR" -PcityTerrainSha256="$CITY_NATIVE_SHA" -PfullPackRuntime=true -PtransportRuntime=true'
    if sha == PILOT:
        flags += f" -PcityGeographicPlan={country_plan} -PcityGeographicProjection=mercator"
    return base + [
        "cd addon",
        "test ! -e build/city-provider-native-construction",
        f"./gradlew --no-daemon -PwithoutSociety=true {flags} :compileCityProviderJava :compileGameTestJava :compileClientTestJava :verifyGameTestRuntimeIsolation",
        f"./gradlew --no-daemon {flags} -PcityPreviewRun=construction :test :compileClientTestJava :runCityProviderNative",
        'python ../tools/verify_city_construction_native.py build/city-provider-native-construction/city-construction-native-result.json --world build/city-provider-native-construction/world --source "$GITHUB_SHA"',
    ]


def linux(sha, profile, manual, country_plan="control"):
    validate_selection(sha, profile, country_plan)
    run, suffix = REVIEWED.get(sha, (None, None))
    job = "startup-benchmarks" if profile == "startup" else "native-construction"
    stages = ["cold fresh", "independently copied dataset-warm fresh", "same cold world reopen"]
    plan = dict(repository=PUBLIC, runner="ubuntu-24.04", project=sha,
                workflow=PUBLIC_WORKFLOW, workflow_blob=PUBLIC_BLOB,
                historical_branch=("ci/tellus-cityworld-construction-20261214-" + suffix if suffix else None),
                previous_run=run, focus=job, profile=profile,
                cityworld=CITYWORLD, prerequisites=(["native-country-sites"] if profile == "construction" else []) + ["native-input-pairs"],
                components=stages if profile == "startup" else ["absence compile", "native fresh", "independent verifier"],
                hosted_scope=["native-country-sites", "native-input-pairs", "native-construction",
                              "combined-terrain-native", "combined-terrain-rendered", "startup-benchmarks"],
                workflow_dispatch_supported=False,
                restriction="Workflow absent from inspected public main. Candidate branch conditions widen both suites.",
                timeout_minutes=60)
    if sha == PILOT:
        plan.update(tree=PILOT_TREE, projection="mercator", world_scale=30,
                    hosted_scope=[], restriction="Linux reproduction only. Hosted suite has no plan input.",
                    pair_driver="2d7df3c42d519070fc9d5ad8f06925f272214f91",
                    verifier="98f9846403800037da488ee2b468f03c39606f35")
    if manual:
        plan["manual_bash_component_only"] = linux_manual(sha, profile, country_plan)
    return plan


def windows(manual):
    require(not manual or not any(os.environ.get(k) for k in ("CI", "GITHUB_ACTIONS")), "private commands unavailable under CI")
    plan = dict(repository=PRIVATE, runner="hunters-gates", project=BASE, workflow=WINDOWS_WORKFLOW,
                workflow_blob=WINDOWS_BLOB, testing_main=TESTING, event="workflow_dispatch",
                input_names=[], profile="construction", focus="native-city",
                timeout_minutes=75, previous_run=49367512749,
                components=["absence compile", "native fresh", "independent verifier", "same-world reopen if verified"],
                group="hunters-gates-local-testing", concurrency=1, cancel_in_progress=False)
    if manual:
        # Data only. The public job never receives a private command, token or event.
        plan["operator_only"] = [
            "From a trusted operator terminal, separately confirm local exclusivity, fresh job path and runner prerequisites.",
            "Do not run from public CI. Stop on any head change. Verify the exact testing revision and source again in the resulting job.",
        ]
        plan["manual_powershell"] = [
            f"$head = gh api --method GET repos/{PRIVATE}/commits/main --jq .sha",
            f"if ($LASTEXITCODE -ne 0 -or $head -cne '{TESTING}') {{ throw 'Unreviewed testing main' }}",
            f"gh workflow run {WINDOWS_WORKFLOW} --repo {PRIVATE} --ref main",
        ]
    return plan


def schedule(request, manual=False):
    require(type(manual) is bool, "manual must be a boolean")
    exact(request, "version queue windows")
    require(type(request["version"]) is int and request["version"] == 1, "unknown request version")
    queue = request["queue"]
    require(type(queue) is list and 1 <= len(queue) <= 4, "need one to four waves")
    waves, used = [], set()
    for item in queue:
        require(type(item) is dict, "entry must be an object")
        exact(item, "project profile runner country_plan" if "country_plan" in item else "project profile runner")
        sha, profile, runner = (item[k] for k in ("project", "profile", "runner"))
        country = item.get("country_plan", "national" if sha == PILOT else "control")
        validate_selection(sha, profile, country)
        require(runner in ("auto", "linux", "windows"), "unsupported runner")
        supported = (sha == BASE and profile == "construction")
        require(runner != "windows" or supported, "Windows profile or source unsupported")
        selected = {}
        if runner != "windows":
            selected["linux"] = linux(sha, profile, manual, country)
        if runner == "windows" or (runner == "auto" and supported):
            windows_control(request["windows"])
            selected["windows"] = windows(manual)
        for host in selected:
            selected[host].update(country_plan=country, countries=1 if country == "national" else 8,
                                  planned_sites=5 if country == "national" else 32)
            key = (host, sha, profile, country)
            require(key not in used, "duplicate assignment")
            used.add(key)
        waves.append(dict(after_previous_exit_and_archive=len(waves) > 0,
                          independent_jobs=selected))
    if not any(host == "windows" for host, *_ in used):
        require(request["windows"] is None, "omit Windows state by setting windows to null")
    request_id = hashlib.sha256(json.dumps(request, sort_keys=True, separators=(",", ":")).encode()).hexdigest()
    return dict(version=1, request_sha256=request_id, dry_run=True, dispatched=False, reserved=False,
                scope="Alpha 3.1.1, planned sites only. Count admission and construction independently.",
                evidence="Retain exact project, job and original failures. Native result, startup metrics, owner bytes and independent verifier required.",
                known_blocker="Historical pins lack schema 4 verification. Pilot includes a schema 4 reader. No qualification.",
                windows_capacity=1, serial_waves=waves)


def main():
    cli = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    cli.add_argument("--manual", action="store_true", help="include optional commands as inert text")
    args = cli.parse_args()
    try:
        result = schedule(parse(sys.stdin.buffer.read(LIMIT + 1)), args.manual)
    except Denied as e:
        print(json.dumps(dict(dry_run=True, dispatched=False, rejected=str(e))))
        return 2
    print(json.dumps(result, indent=2, sort_keys=True))
    return 0


if __name__ == "__main__":
    sys.exit(main())
