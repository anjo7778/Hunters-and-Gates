"""Read-only checks of actual storefront processes and original saved owners.

The Java probe tests live command/geometry behavior. This checker separately
binds its reports to source/classes/dependencies and decodes original NBT;
successful Gradle exit or a list of asserted checks alone cannot pass it.
"""
from __future__ import annotations

import argparse
import hashlib
from pathlib import Path
import re

from verify_native_parking_commission import (
    checksum, digest, identity, integer, native_evidence, parse_json, read,
    read_nbt, require, tag, timestamp_micros,
)
from verify_native_parking_transport import binding_fingerprint, runtime_pins

OWNERS = {"hunter_society", "huntersgates_city_provider", "huntersgates_infrastructure", "huntersgates_native_storefronts"}
FRESH = set("""cold_observation_requested_no_chunks_or_tickets actual_dedicated_permission_four_commands
denied_permission_two read_only_inspection two_original_generated_storefronts_registered
replay_did_not_reseed_stock_or_money original_native_blocks_and_container_nbt_unchanged
frozen_infrastructure_primary_unchanged original_citylife_bootstrap_conserved door_open_state_did_not_change_identity
damage_held_readiness_without_reminting_or_moving exact_facade_restore_reenabled_original_storefront
real_survival_player_bought_original_citylife_stock native_wallet_and_city_money_conserved""".split())
REOPEN = set("""committed_original_city_restored_before_fixture_planning distinct_normal_process
both_exact_storefronts_ready_after_bounded_loaded_observation cold_process_replay_preserved_citylife_state
cold_process_replay_preserved_native_blocks_and_containers cold_process_preserved_infrastructure_primary""".split())


def sha(text):
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def reports(directory, source, storefront_only):
    phases = {}
    for phase in ("fresh", "reopen"):
        row = read(directory / f"storefront-{phase}.json")
        stopped = read(directory / f"storefront-{phase}-stopped.json")
        required = (FRESH | {"storefront_only_root_without_invented_parking" if storefront_only else
                             "original_parking_endpoints_and_readiness_unchanged"}) if phase == "fresh" else REOPEN
        require(row.get("schema") == 1 and row.get("source") == source and row.get("status") == "passed"
                and row.get("phase") == phase and row.get("storefront_only") is storefront_only
                and identity(row.get("session")) and integer(row.get("process_id"), 1)
                and checksum(row.get("infrastructure")) and checksum(row.get("infrastructure_primary_sha256"))
                and type(row.get("checks")) is list and len(set(row["checks"])) == len(row["checks"])
                and required <= set(row["checks"]), "Incomplete or foreign native storefront process: " + phase)
        require(stopped.get("schema") == 1 and stopped.get("status") == "passed" and stopped.get("source") == source
                and stopped.get("session") == row["session"] and stopped.get("process_id") == row["process_id"]
                and stopped.get("report_sha256") == digest(directory / f"storefront-{phase}.json")
                and type(stopped.get("owners_sha256")) is dict and set(stopped["owners_sha256"]) == OWNERS
                and all(checksum(value) for value in stopped["owners_sha256"].values()),
                "Original native stop report is incomplete or differs from its actual process")
        chunks = row.get("chunks")
        require(type(chunks) is list and len(chunks) == 49
                and all(type(c) is list and len(c) == 2 and all(integer(v, -124999, 124999) for v in c) for c in chunks)
                and len({tuple(c) for c in chunks}) == 49, "Missing original bounded generated scene")
        ids = row.get("store_ids")
        require(type(ids) is list and len(set(ids)) == len(ids) == 2
                and all(type(v) is str and re.fullmatch(r"native-storefront/[a-f0-9]{64}", v) for v in ids),
                "Missing two distinct original native storefront identities")
        phases[phase] = row, stopped
    fresh, fresh_stop = phases["fresh"]
    reopen, _ = phases["reopen"]
    require(fresh["session"] != reopen["session"] and fresh["process_id"] != reopen["process_id"]
            and timestamp_micros(reopen["observed_utc"]) > timestamp_micros(fresh["observed_utc"])
            and all(fresh[key] == reopen[key] for key in ("infrastructure", "infrastructure_primary_sha256", "chunks", "store_ids"))
            and reopen["observations"].get("startup_city_sha256") == sha(fresh_stop["city_json"]),
            "Reopen did not retain the original world/economics in a distinct later process")
    purchase = fresh["observations"].get("purchase", {})
    require(purchase.get("item") == "minecraft:bread" and purchase.get("quantity") == 1 and purchase.get("cost") == 4
            and all(integer(purchase.get(k)) for k in ("wallet_before", "wallet_after", "stock_before", "stock_after", "city_gold_before", "city_gold_after"))
            and purchase["wallet_before"] == 100 and purchase["wallet_after"] == 96
            and purchase["stock_before"] == 16 and purchase["stock_after"] == 15
            and purchase["city_gold_before"] == 1_000_000 and purchase["city_gold_after"] == 1_000_004,
            "Native storefront purchase did not conserve original stock/payment")
    require(fresh["observations"].get("initial_capital") == 1_000_000
            and fresh["observations"].get("catalogue_facilities") == (2 if storefront_only else 4),
            "Storefront catalogue seeded a different original economy")
    return phases


def column(row):
    require(set(row) == {"x", "z", "surface16", "physical"} and checksum(tag(row, "physical", 8)), "Invalid original storefront column")
    x, z, h = (tag(row, key, 3) for key in ("x", "z", "surface16"))
    require(abs(x) <= 2_000_000 and abs(z) <= 2_000_000 and -1008 <= h <= 5088, "Unbounded original storefront column")
    return x, z, h, tag(row, "physical", 8)


def column_text(c):
    return f"Column[x={c[0]}, z={c[1]}, surface16={c[2]}, physicalFingerprint={c[3]}]\n"


def tellus_position(packed):
    # Pinned Tellus 0.8.4 globally replaces BlockPos's vanilla bit split with
    # global_mercator_land_v2, including vanilla-terrain CityWorld worlds.
    # This native profile includes Tellus and no Sable; never guess a codec
    # from whichever interpretation happens to fit an observed doorway.
    column_index, y_index = divmod(packed & ((1 << 64)-1), 11472)
    require(column_index < 40075018**2, "Noncanonical pinned Tellus packed position")
    y = y_index-640 if y_index < 11280 else y_index-11280-832
    return column_index % 40075018-20037509, y, column_index // 40075018-20037509


def storefront(row, provider):
    require(set(row) == set("provider lot district chunk_x chunk_z hint country city scale trade door outward facade inside connector commissioner committed".split())
            and tag(row, "committed", 1) == 1 and tag(row, "provider", 8) == provider
            and identity(tag(row, "commissioner", 8)) and checksum(tag(row, "facade", 8)), "Missing exact committed original storefront receipt")
    lot, district, scale, trade, direction = (tag(row, k, 8) for k in ("lot", "district", "scale", "trade", "outward"))
    x, z, hint, country, city = (tag(row, k, 3) for k in ("chunk_x", "chunk_z", "hint", "country", "city"))
    require(abs(x) <= 124999 and abs(z) <= 124999 and 0 <= country <= 31 and 0 <= city <= 8
            and lot == f"huntersgates:cityworld/minecraft:overworld/9/lot/{x}/{z}"
            and 0 < len(district) <= 128 and re.fullmatch(r"[A-Z][A-Z_]{0,31}", scale)
            and re.fullmatch(r"[A-Z][A-Z_]{0,47}", trade) and direction in {"NORTH", "EAST", "SOUTH", "WEST"},
            "Foreign original storefront lot or classification")
    packed = tag(row, "door", 4)
    dx, dy, dz = tellus_position(packed)
    ox, oz = {"NORTH": (0,-1), "EAST": (1,0), "SOUTH": (0,1), "WEST": (-1,0)}[direction]
    inside = column(tag(row, "inside", 10))
    connector = [column(value.value) for value in tag(row, "connector", 9) if value.kind == 10]
    require(1 <= len(connector) <= 33 and len(connector) == len(tag(row, "connector", 9))
            and (dx//16, dz//16) == (x,z) and -63 <= dy <= 313 and hint+1 <= dy <= hint+8
            and inside[:3] == (dx-ox, dz-oz, dy*16) and ((dx-ox)//16, (dz-oz)//16) == (x,z)
            and connector[0][:3] == (dx+ox, dz+oz, dy*16)
            and len({c[:2] for c in connector}) == len(connector)
            and all(abs(a[0]-b[0])+abs(a[1]-b[1]) == 1 and abs(a[2]-b[2]) <= 16 for a,b in zip(connector,connector[1:]))
            and all(abs(c[0]//16-x)+abs(c[1]//16-z) <= 1 for c in connector)
            and abs(connector[-1][0]//16-x)+abs(connector[-1][1]//16-z) == 1,
            "Original storefront doorway/connector is disconnected")
    length = lambda value: len(value.encode("utf-16-be"))//2
    canonical = (f"native_storefront_v1\n{provider}\n{length(lot)}:{lot}\n{length(district)}:{district}\n"
                 f"{x}|{z}|{hint}|{country}|{city}|{scale}|{trade}|{packed}|{direction.lower()}|{tag(row, 'facade', 8)}\n"
                 + column_text(inside) + "".join(column_text(c) for c in connector))
    return {"id": "native-storefront/" + sha(f"{provider}\n{length(lot)}:{lot}"),
            "country": country, "city": city, "chunk": [x,z], "trade": trade, "canonical": canonical,
            "commissioner": tag(row, "commissioner", 8)}


def owners(directory, phases, storefront_only):
    for phase, (report, stopped) in phases.items():
        folder = directory / "storefront-original-owners" / phase
        for name, expected in stopped["owners_sha256"].items():
            require(digest(folder / (name+".dat")) == expected, "Original stopped owner bytes changed: " + phase + "/" + name)
        root = tag(read_nbt(folder / "huntersgates_infrastructure.dat"), "data", 10)
        provider_owner = tag(read_nbt(folder / "huntersgates_city_provider.dat"), "data", 10)
        binding = tag(root, "binding", 10)
        require(binding == provider_owner and tag(root, "committed", 1) == 1
                and tag(root, "fingerprint", 8) == report["infrastructure"]
                and digest(folder / "huntersgates_infrastructure.dat") == report["infrastructure_primary_sha256"], "Original native root/source was changed")
        binding_values = {key: value.value for key,value in binding.items()}
        require(binding_values.get("schema") == 1 and binding_values.get("seed") == 9
                and binding_values.get("provider") == "huntersgates:cityworld" and binding_values.get("dimension") == "minecraft:overworld",
                "Unexpected original native generation binding")
        provider = binding_fingerprint(binding_values)
        if storefront_only:
            require(tag(root, "schema", 3) == 4 and tag(root, "source", 8) == "native_storefront_base_v1"
                    and not tag(root, "endpoints", 9)
                    and sha(f"native_storefront_base_v1\n9\n{tag(root, 'geometry', 8)}\n{provider}\n") == report["infrastructure"], "Storefront-only root invented native parking")
            parking_ids = set()
        else:
            require(tag(root, "schema", 3) == 3, "Original native parking schema changed")
            parking_ids = {e["id"] for e in native_evidence(root)["endpoints"]}
        saved = tag(read_nbt(folder / "huntersgates_native_storefronts.dat"), "data", 10)
        require(set(saved) == {"schema", "binding", "infrastructure", "fingerprint", "storefronts"}
                and tag(saved, "schema", 3) == 1 and tag(saved, "binding", 10) == binding
                and tag(saved, "infrastructure", 8) == report["infrastructure"], "Storefront receipt lost the original owner/source")
        rows = [storefront(value.value, provider) for value in tag(saved, "storefronts", 9) if value.kind == 10]
        ids = [row["id"] for row in rows]
        require(len(rows) == len(tag(saved, "storefronts", 9)) == 2 and ids == sorted(set(ids))
                and set(ids) == set(report["store_ids"]) and all(row["chunk"] in report["chunks"] for row in rows), "Original storefront receipt identities differ from the two generated shops")
        canonical = f"native_storefront_manifest_v1\n{report['infrastructure']}\n{provider}\n" + "".join(row["commissioner"]+"\n"+row["canonical"] for row in rows)
        require(sha(canonical) == tag(saved, "fingerprint", 8), "Original storefront manifest no longer binds its exact physical receipts")
        raw = tag(tag(tag(read_nbt(folder / "hunter_society.dat"), "data", 10), "huntersgates_society_services", 10), "citylife", 7)
        require(raw.decode("utf-8") == stopped["city_json"], "Actual original Society bytes differ from the stopped Citylife state")
        city = parse_json(stopped["city_json"])
        properties = {p["id"]:p for p in city["properties"]}
        businesses = {b["facility"]:b for b in city["businesses"]}
        require(city["infrastructure"] == report["infrastructure"] and set(properties) == set(ids)|parking_ids
                and set(businesses) == set(ids) and len(city["properties"]) == len(properties) and len(city["businesses"]) == 2
                and city["initialCapital"] == 1_000_000 and city["externalInflow"] == 4 and city["externalOutflow"] == 0,
                "Original Citylife owner gained, lost or substituted economic ownership")
        for row in rows:
            p, b = properties[row["id"]], businesses[row["id"]]
            require(p["kind"] == "SHOP" and p["country"] == b["country"] == row["country"] and p["city"] == row["city"]
                    and "finiteFoodSupplier" not in b, "Original storefront business/property or explicit supplier boundary changed")
        total = sum(p["amount"] for p in city["publicFunds"]) + sum(b["cash"] for b in city["businesses"]) + sum(c["gold"] for c in city["civilians"])
        require(total == 1_000_004, "Saved original Citylife cash was not conserved after the paid purchase")
    for name in OWNERS - {"hunter_society"}:
        require(phases["fresh"][1]["owners_sha256"][name] == phases["reopen"][1]["owners_sha256"][name], "Cold replay changed an original immutable native owner")
    for name, expected in phases["reopen"][1]["owners_sha256"].items():
        require(digest(directory / "world/data" / (name+".dat")) == expected, "The final stopped world lost an original saved owner")


def inputs(directory, repo, build, built_runtime, source, storefront_only):
    manifest = read(directory / "storefront-source.json")
    require(manifest.get("schema") == 1 and manifest.get("source") == source and manifest.get("storefront_only") is storefront_only, "Foreign source/profile manifest")
    expected = {repo/"addon"/p for p in ("build.gradle", "gradle.properties", "dependencies.lock.json", "modern-city-dependencies.lock.json")} | {repo/"pack.lock.json"}
    for name in ("main", "cityProvider", "cityStorefrontTest"):
        expected |= {p for p in (repo/"addon/src"/name).rglob("*") if p.is_file()}
    require(manifest.get("sources") == {p.relative_to(repo).as_posix():digest(p) for p in expected}, "Source inputs changed or were omitted from native qualification")
    compiled = {}
    for name in ("main", "cityProvider", "cityStorefrontTest"):
        for folder in (build/"classes/java"/name, build/"resources"/name):
            for p in folder.rglob("*"):
                if p.is_file():
                    key = name+"/"+p.relative_to(folder).as_posix()
                    require(key not in compiled, "Duplicate compiled/resource input")
                    compiled[key] = digest(p)
    require(compiled and manifest.get("compiled") == compiled, "Native compiled classes/resources changed or are incomplete")
    runtime = manifest.get("runtime", {})
    ordinary, provider = runtime_pins()
    pins = ordinary | provider
    require(type(runtime) is dict and set(runtime) == set(pins) | {built_runtime.name}
            and "Tellus-neoforge-1.21.1-0.8.4.jar" in runtime
            and all(runtime[name] == pin["sha256"] for name,pin in pins.items()),
            "Native runtime differs from the pinned pack/provider and Tellus coordinate profile")
    for name, value in runtime.items():
        require(Path(name).name == name and checksum(value), "Invalid native dependency identity")
        artifact = repo/"addon/.runtime-libs"/name
        if name == built_runtime.name:
            artifact = built_runtime
        require(digest(artifact) == value, "Native dependency changed after qualification: " + name)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--directory", type=Path, required=True)
    parser.add_argument("--expected-source", required=True)
    parser.add_argument("--storefront-only", action="store_true")
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parents[1])
    parser.add_argument("--build", type=Path)
    parser.add_argument("--built-runtime", type=Path)
    args = parser.parse_args()
    require(args.expected_source == "local" or re.fullmatch(r"[a-f0-9]{40}", args.expected_source), "Invalid expected source")
    repo = args.repo.resolve()
    build = args.build or repo/"addon/build"
    runtime = args.built_runtime or repo/"wukong-port-compile/build/libs/wukong-native-staff-1.0.0-neoforge-staff-port.1.jar"
    inputs(args.directory, repo, build, runtime, args.expected_source, args.storefront_only)
    phases = reports(args.directory, args.expected_source, args.storefront_only)
    owners(args.directory, phases, args.storefront_only)
    print('{"status":"verified","scope":"generated storefront registration, generic paid retail and normal process reopen"}')


if __name__ == "__main__":
    main()
