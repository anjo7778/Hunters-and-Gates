"""Offline preservation rehearsal for disposable, stopped pre-Alpha-2 fixtures.

Compare an original, a separately pinned world_backup archive and a never-opened
rollback directory. No save writer, profile change, conversion or launch.
"""
import argparse
import hashlib
import json
import math
import re
import struct
import uuid
from pathlib import Path
import stat
import sys
import zlib

import world_backup as backup
from verify_native_parking_commission import checksum, decode_nbt, identity, parse_json, read_nbt, tag

PROFILE = "alpha1-awakening-v1"
UNMARKED = "legacy-unmarked"  # Operator assertion only. Absence proves no provenance.
MARKER = "data/huntersgates_release_profile.dat"
POLICY = "data/huntersgates_world_powers.dat"
VERSION = 3955  # Minecraft 1.21.1, also pinned by create_phase6_mine_gallery.py
MIB = 1024 * 1024
REFUSALS = {"migration_authorized": False, "native_compatibility_verified": False,
            "profile_switch_authorized": False, "restore_authorized": False}


def require(condition, message):
    if not condition:
        raise ValueError(message)


def directory(path):
    path = Path(path).absolute()
    require(".." not in path.parts, "Use an unambiguous directory path")
    for part in (*reversed(path.parents), path):
        require(stat.S_ISDIR(backup.checked_mode(part)), "Expected a directory")
    return path.resolve(strict=True)


def independent_file(path):
    require(stat.S_ISREG(backup.checked_mode(path)) and path.lstat().st_nlink == 1,
            "Expected an independent regular file without hard links")


def pinned(archive, sha):
    manifest = archive / "manifest.json"
    independent_file(manifest)
    require(checksum(sha) and 0 < manifest.stat().st_size <= 64 * MIB
            and backup.digest(manifest)["sha256"] == sha, "Missing or wrong independent manifest pin")
    inventory = backup.verify(archive)
    # verify() compares Python values. Also reject True/1, 1.0/1 and duplicate
    # fields by matching the exact schema-1 writer format (LF or CRLF).
    expected = (json.dumps(inventory, sort_keys=True, indent=2) + "\n").encode()
    raw = manifest.read_bytes()
    require(hashlib.sha256(raw).hexdigest() == sha and raw in (expected, expected.replace(b"\n", b"\r\n")),
            "Noncanonical backup manifest")
    return inventory


def checkpoint(root, name, limit):
    path = root / name
    require(0 < path.stat().st_size <= limit, "Empty or oversized checkpoint")
    nbt = read_nbt(path, limit=limit)
    require(tag(nbt, "DataVersion", 3) == VERSION, "Unsupported checkpoint DataVersion")
    return tag(nbt, "data", 10)


def authority_envelope(ledger, schema):
    # Header checks only. AuthorityLedgerCodec and AuthorityLedger still own
    # decoding individual records and validating their relationships.
    limits = {"discoveries": 16384, "fragments": 4096, "transactions": 16384,
              "attempts": 8192, "progress": 8192}
    later = ("last_judgments", "judgment_completions", "judgment_ascensions", "monarch_journeys")
    limits.update(dict.fromkeys(later[:schema - 1], 8192))
    require(set(ledger) == {"schema", "revision", "settings", *limits}, "Incomplete or unknown Authority fields")
    for name, maximum in limits.items():
        rows = tag(ledger, name, 9)
        require(len(rows) <= maximum and all(row.kind == 10 for row in rows), "Invalid Authority list")
    settings = tag(ledger, "settings", 10)
    flags = {"fragments", "trading", "partial", "complete"}
    global_flags = {"npc_" + name for name in flags}
    require(set(settings) == {"discovery_per_million", "npc_access", *global_flags}
            and 0 <= tag(settings, "discovery_per_million", 3) <= 1000000
            and all(tag(settings, name, 1) in (0, 1) for name in global_flags), "Invalid Authority settings")
    identities = {"shadow", "destruction", "judgment", "frost", "evolution", "plague", "iron_body", "creation", "void"}
    access = tag(settings, "npc_access", 9)
    require(len(access) == len(identities) and all(row.kind == 10 and set(row.value) == {"monarch", *flags}
            and all(tag(row.value, name, 1) in (0, 1) for name in flags) for row in access)
            and {tag(row.value, "monarch", 8) for row in access} == identities, "Invalid Authority access")


def policy_header(saved):
    # Scope v1 to schema-1 pre-adoption saves. SharedProgressionAdoption and
    # RangedKitAdoption remain separate, uninvoked native decisions.
    require(tag(saved, "schema", 3) == 1, "Unsupported world-power schema")
    for name in ("shared_progression_version", "sans_ranged_version"):
        require(name not in saved or tag(saved, name, 3) == 0, "Already adopted or unknown version")
    require("independent_monarch_evidence_v1" not in saved,
            "Unexpected independent Monarch history in a pre-adoption world")
    revision = tag(saved, "revision", 4)
    require(revision >= 0 and tag(saved, "legacy_unique_blocked", 1) in (0, 1), "Invalid ownership header")
    encoded = tag(saved, "policy_json", 8)
    require(0 < len(encoded) <= 262144, "Invalid settings length")
    settings = parse_json(encoded)
    require(type(settings) is dict and type(settings.get("schema")) is int
            and settings["schema"] in (1, 2)
            and (("monarchs" in settings) == (settings["schema"] == 2))
            and all(type(settings.get(k)) is dict for k in
                    ("families", "player_pools", "npc_pools", "npc_mastery", "player_start"))
            and ("monarchs" not in settings or type(settings["monarchs"]) is dict),
            "Unsupported settings envelope")
    holdings = tag(saved, "holdings", 9)
    require(len(holdings) <= 100000 and all(t.kind == 10 for t in holdings), "Invalid holdings envelope")
    # Match the original registration owners. Even a malformed or empty
    # partial record means the checkpoint is outside the pre-adoption profile.
    require("judgment_candidate" not in saved and all(
        "judgment_initial" not in row.value and "judgment_history" not in row.value for row in holdings
    ), "Unexpected Judgment registration in a pre-adoption world")
    authority = None
    if "authority_v1" in saved:
        ledger = tag(saved, "authority_v1", 10)
        authority = tag(ledger, "schema", 3)
        require(1 <= authority <= 5 and 0 <= tag(ledger, "revision", 4) <= revision,
                "Unsupported Authority checkpoint")
        authority_envelope(ledger, authority)
    return {"schema": 1, "revision": revision, "settings_schema": settings["schema"],
            "holding_count": len(holdings), "authority_schema": authority}


def policy_checkpoint(root, name):
    saved = checkpoint(root, name, 16 * MIB)
    result = policy_header(saved)
    # PowerHolder, PowerOwnership and PowerPolicy.requireId. The same family
    # may occur on multiple historical owners. Never resolve that conflict.
    seen = set()
    claims = 0
    for entry in tag(saved, "holdings", 9):
        key = tag(entry.value, "holder", 8)
        kind, _, actor = key.partition(":")
        require(kind in ("PLAYER", "NATIVE_HUNTER", "ENTITY_HUNTER") and identity(actor),
                "Unsupported or malformed power holder")
        require(key not in seen, "Duplicate power holder")
        seen.add(key)
        families = tag(entry.value, "families", 9)
        require(1 <= len(families) <= 256, "Invalid holder family count")
        ids = set()
        for family in families:
            require(family.kind == 8 and re.fullmatch(r"[a-z][a-z0-9_]{0,79}", family.value),
                    "Malformed family identifier")
            require(family.value not in ids, "Duplicate saved family")
            ids.add(family.value)
        claims += len(ids)
        require(claims <= 1_600_000, "Unsupported number of family claims")
    return dict(result, family_claims=claims)


def headers(root, record, source_profile):
    files = record["files"]
    require(source_profile in (PROFILE, UNMARKED), "Unsupported source expectation")
    require({"level.dat", POLICY} <= files.keys(), "Missing primary level or world-power checkpoint")
    names = [*files, *record["directories"]]
    require(len({name.casefold() for name in names}) == len(names), "Case-aliased paths")
    for name in names:
        for primary in (MARKER, POLICY):
            if name.casefold().startswith(primary[:-4]):
                require(name in (primary, primary + "_old") and name in files, "Ambiguous checkpoint path")
    level = tag(read_nbt(root / "level.dat", limit=64 * MIB), "Data", 10)
    require(tag(level, "DataVersion", 3) == VERSION and tag(level, "initialized", 1) == 1,
            "Unsupported or uninitialized level")
    embedded = "Player" in level
    if embedded:
        require(bool(tag(level, "Player", 10)), "Empty integrated player")
    players = set()
    for name, file in files.items():
        if name.casefold().startswith("playerdata/") and name.casefold().endswith((".dat", ".dat_old")):
            primary = name.removesuffix("_old")
            actor = primary.removeprefix("playerdata/").removesuffix(".dat")
            require(identity(actor) and primary == f"playerdata/{actor}.dat"
                    and primary in files and file["size"] > 0, "Ambiguous or orphan player checkpoint")
            players.add(primary)
    require(embedded or players, "Missing player checkpoint inventory")
    if source_profile == PROFILE:
        require(MARKER in files, "Missing primary Alpha 1 marker")
        for name in (MARKER, MARKER + "_old"):
            if name in files:
                saved = checkpoint(root, name, MIB)
                require(set(saved) == {"schema", "profile"} and tag(saved, "schema", 3) == 1
                        and tag(saved, "profile", 8) == PROFILE, "Unsupported or conflicting release marker")
    else:
        require(MARKER not in files and MARKER + "_old" not in files, "Unmarked fixture has release data")
    policy = policy_checkpoint(root, POLICY)
    if POLICY + "_old" in files:
        policy_checkpoint(root, POLICY + "_old")
    return {"release_marker": PROFILE if source_profile == PROFILE else None,
            "power_header": policy, "player_file_count": len(players), "integrated_player": embedded}


def check_items(saved, name):
    inventory = tag(saved, name, 9)
    # Preserve the list header even at count zero. Minecraft emits END
    # for an empty list and COMPOUND for an item list.
    if isinstance(inventory, tuple):
        element, inventory = inventory
        require(element == 10 or element == 0 and not inventory, "Invalid inventory list type")
    slots = set()
    for item in inventory:
        require(item.kind == 10, "Invalid native item record")
        slot = tag(item.value, "Slot", 1)
        allowed = (0 <= slot < 27 if name == "EnderItems" else
                   0 <= slot < 36 or 100 <= slot <= 103 or slot == -106)
        require(allowed and slot not in slots,
                "Unsupported or duplicate inventory slot")
        slots.add(slot)
        # Pinned 1.21.1 ItemStack.CODEC writes canonical registry names and
        # encodes counts with intRange(1, 99). A fallback to one or dropping
        # the item on load would silently change the preserved inventory.
        # Registry membership and per-item component semantics need the game.
        identifier = tag(item.value, "id", 8)
        require(re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", identifier)
                and identifier != "minecraft:air" and 1 <= tag(item.value, "count", 3) <= 99,
                "Invalid native item identity or quantity")
        if "components" in item.value:
            tag(item.value, "components", 10)


def player_record(saved, *, embedded=False):
    """Conservative audit of the pinned pre-adoption player layout. Never repair it."""
    if not embedded or "DataVersion" in saved:
        require(tag(saved, "DataVersion", 3) == VERSION, "Unsupported player version")
    words = tag(saved, "UUID", 11)
    require(len(words) == 4 and any(words), "Missing native player identity")
    actor = str(uuid.UUID(bytes=struct.pack(">4i", *words)))
    check_items(saved, "Inventory")
    if "EnderItems" in saved:
        check_items(saved, "EnderItems")
    if "SelectedItemSlot" in saved:
        require(0 <= tag(saved, "SelectedItemSlot", 3) < 9, "Invalid selected hotbar slot")
    for key in ("XpLevel", "XpTotal"):
        if key in saved:
            require(tag(saved, key, 3) >= 0, "Invalid vanilla experience counter")
    if "XpP" in saved:
        progress = tag(saved, "XpP", 5)
        if isinstance(progress, bytes):
            progress = struct.unpack(">f", progress)[0]
        require(math.isfinite(progress) and 0 <= progress <= 1, "Invalid vanilla experience progress")
    attachments = tag(saved, "neoforge:attachments", 10)
    require("huntersgates:judgment_initial" not in attachments,
            "Unexpected Judgment registration in a pre-adoption player")
    native = tag(attachments, "sololeveling:player_variables", 10)
    for key in ("Level", "Xp", "SkillPoints", "Classes", "HunterRank", "Strength", "Intelligence",
                "Vitality", "Durability", "perception", "Speed", "Mana", "MP", "golds", "JOB", "jobadvpoint"):
        value = tag(native, key, 6)
        # Exact decoding retains IEEE bytes for the cross-file comparison.
        # Unpack the validated DOUBLE locally for the numeric checks only.
        if isinstance(value, bytes):
            require(len(value) == 8, "Malformed double in player field " + key)
            value = struct.unpack(">d", value)[0]
        require(math.isfinite(value) and value >= 0, "Unsupported numeric player field " + key)
        if key in ("Level", "SkillPoints"):
            require(value.is_integer(), "Fractional player level or points")
    require(tag(native, "Player", 1) in (0, 1), "Invalid native System ownership flag")
    tag(native, "vesselIdentity", 8)
    extra = tag(saved, "NeoForgeData", 10) if "NeoForgeData" in saved else {}
    persisted = tag(extra, "PlayerPersisted", 10) if "PlayerPersisted" in extra else {}
    require("huntersgates:independent_vessel_v1" not in persisted,
            "Unexpected independent Vessel in a pre-adoption player")
    require("huntersgates:monarch_stage_xp_v1" not in persisted,
            "Unexpected stage rewards in a pre-adoption player")
    # The embedded copy can inherit DataVersion from the enclosing level.
    # All explicit versions were checked above. Compare every other current
    # field, including unknown mod data, raw float bits and list headers.
    # Older checkpoints are validated separately, never paired with current.
    return actor, {k: value for k, value in saved.items() if k != "DataVersion"}


def level_snapshot(data):
    require(tag(data, "DataVersion", 3) == VERSION and tag(data, "initialized", 1) == 1,
            "Unsupported recovery level")
    seed = tag(tag(data, "WorldGenSettings", 10), "seed", 4)
    tick = tag(data, "Time", 4)
    require(tick >= 0, "Negative world time")
    owner = player_record(tag(data, "Player", 10), embedded=True)[0] if "Player" in data else None
    return seed, tick, owner


def inspect_level_recovery(root, reference):
    names = ("level.dat", "level.dat_old")
    require(all(name in reference["files"] for name in names), "Missing previous level checkpoint")
    current, previous = (level_snapshot(tag(read_nbt(root / name, limit=64*MIB, exact_types=True)[1], "Data", 10))
                         for name in names)
    require(current[0] == previous[0], "Recovery seed differs")
    require(previous[1] <= current[1], "Recovery checkpoint is newer than the primary")
    require(previous[2] is None or previous[2] == current[2], "Recovery integrated owner differs")
    return {"schema": 1, "previous_ticks": previous[1], "current_ticks": current[1],
            "previous_integrated": previous[2] is not None, "native_reopen_verified": False}


def inspect_players(root, reference):
    paths = [name for name in reference["files"] if name.startswith("playerdata/")
             and name.endswith((".dat", ".dat_old"))]
    require(len(paths) <= 1024 and sum(reference["files"][n]["size"] for n in paths) <= 256*MIB,
            "Player audit batch exceeds the offline inspection bound")
    level = tag(read_nbt(root / "level.dat", limit=64*MIB, exact_types=True)[1], "Data", 10)
    integrated = player_record(tag(level, "Player", 10), embedded=True) if "Player" in level else None
    paired = False
    for name in sorted(paths):
        actor, state = player_record(read_nbt(root / name, limit=32*MIB, exact_types=True)[1])
        require(name.removesuffix("_old") == "playerdata/" + actor + ".dat", "Player path and record disagree")
        if integrated and name.endswith(".dat") and actor == integrated[0]:
            require(integrated[1] == state, "Integrated and standalone player checkpoints diverge")
            paired = True
    require(not integrated or paired, "No standalone counterpart for integrated owner")
    return {"schema": 1, "primary": sum(n.endswith(".dat") for n in paths),
            "previous": sum(n.endswith(".dat_old") for n in paths), "integrated_pair_checked": paired,
            "launch_verified": False}


GUILDS = "data/solocraft_guilds.dat"
SOCIETY = "data/hunter_society.dat"


def inspect_guilds(root, reference):
    """Read only settled NPC rosters. No inferred owner, deployment or approval."""
    names = reference["files"]
    for name in (GUILDS, SOCIETY):
        require(name in names, "Missing guild checkpoint")
        require(all(not path.casefold().startswith(name[:-4]) or path == name for path in names),
                "Additional guild generation or sidecar requires separate review")

    def key(row, name):
        words = tag(row, name, 11)
        require(len(words) == 4 and any(words), "Missing guild identity")
        return str(uuid.UUID(bytes=struct.pack(">4i", *words)))

    def records(parent, name, limit):
        rows = tag(parent, name, 9)
        require(len(rows) <= limit and all(item.kind == 10 for item in rows), "Unsupported guild rows")
        return [item.value for item in rows]

    slr = checkpoint(root, GUILDS, 32 * MIB)
    society = checkpoint(root, SOCIETY, 64 * MIB)
    require(set(slr) == {"guilds"}, "Unknown guild root field")
    guilds, owners, teams, seated = set(), set(), set(), set()
    contracts = {}
    for guild in records(slr, "guilds", 4096):
        gid, owner = key(guild, "id"), key(guild, "ownerUUID")
        require(gid not in guilds and owner not in owners, "Repeated guild or owner")
        guilds.add(gid)
        owners.add(owner)
        require(not tag(guild, "members", 9) and not tag(guild, "deployments", 9)
                and not tag(tag(guild, "storage", 10), "Items", 9),
                "Player memberships, deployments or goods need their own audit")
        require(all(tag(guild, k, t) >= 0 for k, t in [("level", 3), ("xp", 4), ("totalClears", 3)]),
                "Invalid guild progression")
        for hunter in records(guild, "hunters", 4096):
            hid = key(hunter, "id")
            require(hid not in contracts and tag(hunter, "status", 8) == "idle",
                    "Duplicate or unsettled guild hunter")
            contracts[hid] = gid
        for team in records(guild, "teams", 4096):
            tid = key(team, "id")
            require(tid not in teams, "Duplicate guild team")
            teams.add(tid)
            for member in tag(team, "members", 9):
                require(member.kind == 8 and contracts.get(member.value) == gid and member.value not in seated,
                        "Missing, cross-guild or repeated team member")
                seated.add(member.value)
    peers = [key(row, "slrGuildId") for row in records(society, "guilds", 4096)]
    require(guilds and len(peers) == len(guilds) and set(peers) == guilds, "Native guild identities differ")
    profiles, affiliated = set(), {}
    for profile in records(society, "hunters", 100_000):
        hid = key(profile, "hunterId")
        require(hid not in profiles, "Repeated Society hunter")
        profiles.add(hid)
        if "slrGuildId" in profile:
            affiliated[hid] = key(profile, "slrGuildId")
    require(contracts and contracts == affiliated, "Hunter affiliations differ across native saves")
    return {"scope": "settled NPC rosters only", "guilds": len(guilds), "owner_ids": len(owners),
            "teams": len(teams), "affiliations": len(contracts), "seated": len(seated),
            "unassigned": len(contracts) - len(seated), "profiles": len(profiles),
            "owner_rights_verified": False, "native_reopen_verified": False}


CLAIMS = "data/sololeveling_vessel_claims.dat"
# Pinned SLR 1.3.3 storage. Shadow uses the original Ruler identifier.
# Scope is a closed player-only fixture. Unknown or NPC-owned claims require
# a separate owner audit and must never be inferred from a legacy JOB number.
VESSELS = {
    ("ruler", "ashborn", 1): "ruler:ashborn",
    ("monarch", "sillad", 3): "monarch:sillad",
    ("monarch", "rakan", 9): "monarch:rakan",
    ("monarch", "antares", 10): "monarch:antares",
    **{("monarch", "huntersgates:"+name, 1000): "vessel:huntersgates:"+name
       for name in ("soul_warden", "plague", "iron_body", "creation", "void")},
}


def inspect_claims(root, reference):
    names = reference["files"]
    require(CLAIMS in names, "Missing original native claim checkpoint")
    for name in (*names, *reference["directories"]):
        if name.casefold().startswith(CLAIMS[:-4]):
            require(name in (CLAIMS, CLAIMS+"_old") and name in names, "Ambiguous claim checkpoint")
    def ledger(name):
        data = checkpoint(root, name, 16*MIB)
        rows = tag(data, "Claims", 9)
        require(set(data) == {"Claims"} and len(rows) <= len(VESSELS), "Unsupported claim inventory")
        claims = {}
        for row in rows:
            require(row.kind == 10 and set(row.value) == {"Key", "Owner"}, "Unsupported claim entry")
            words = tag(row.value, "Owner", 11)
            require(len(words) == 4 and any(words), "Missing claim owner")
            owner = str(uuid.UUID(bytes=struct.pack(">4i", *words)))
            key = tag(row.value, "Key", 8)
            require(key in VESSELS.values() and key not in claims and owner not in claims.values(),
                    "Unknown, duplicate or multiple native claims in single-holder audit")
            claims[key] = owner
        return claims
    observed = ledger(CLAIMS)
    if CLAIMS+"_old" in names:
        ledger(CLAIMS+"_old")  # Different generation. Never combine owners across saves.
    expected = {}
    for name in sorted(names):
        if not (name.startswith("playerdata/") and name.endswith(".dat")):
            continue
        data = read_nbt(root / name, limit=32*MIB)
        owner, _ = player_record(data)
        require(name == "playerdata/"+owner+".dat", "Current player path does not match")
        state = tag(tag(data, "neoforge:attachments", 10), "sololeveling:player_variables", 10)
        identity = (tag(state, "vesselType", 8), tag(state, "vesselIdentity", 8), tag(state, "JOB", 6))
        if identity == ("", "", 0):
            continue
        key = VESSELS.get(identity)
        require(key is not None, "Unsupported or inconsistent native Vessel identity")
        require(key not in expected, "Multiple current holders in single-holder audit")
        require(observed.get(key) == owner, "Saved Vessel lacks its exact current native claim")
        expected[key] = owner
    require(expected == observed, "Unmatched claim requires an independent owner audit")
    return {"schema": 1, "scope": "current player-only single-holder records",
            "matched_claims": len(expected), "native_reopen_verified": False}


def region_payload(encoded, kind, limit):
    if kind == 3:
        require(0 < len(encoded) <= limit, "Invalid uncompressed region payload size")
        return encoded
    require(kind in (1, 2), "Unsupported region compression or external payload")
    inflater = zlib.decompressobj(31 if kind == 1 else 15)
    raw = inflater.decompress(encoded, limit + 1)
    require(0 < len(raw) <= limit and inflater.eof and not inflater.unconsumed_tail
            and not inflater.unused_data, "Oversized, truncated or concatenated region payload")
    return raw


def check_region_entities(entries, seen):
    """Follow native root and passenger lists only. Never traverse arbitrary mod payloads."""
    stack = [iter(entries)]
    while stack:
        entry = next(stack[-1], None)
        if entry is None:
            stack.pop()
            continue
        require(entry.kind == 10, "Malformed saved entity or passenger")
        entity = entry.value
        # Native saves write namespaced registry keys and homogeneous vectors.
        # Resolving the key on the target runtime still requires a native reopen.
        require(re.fullmatch(r"[a-z0-9_.-]+:[a-z0-9_./-]+", tag(entity, "id", 8)),
                "Invalid saved entity type")
        for name, scalar, size in (("Pos", 6, 3), ("Motion", 6, 3), ("Rotation", 5, 2)):
            values = tag(entity, name, 9)
            require(len(values) == size and all(v.kind == scalar and math.isfinite(v.value) for v in values),
                    "Invalid saved entity " + name)
        words = tag(entity, "UUID", 11)
        require(len(words) == 4 and any(words), "Missing saved entity identity")
        key = struct.pack(">4i", *words)
        require(key not in seen, "Duplicate entity or passenger identity in dimension")
        seen.add(key)
        if "Passengers" in entity:
            stack.append(iter(tag(entity, "Passengers", 9)))


def inspect_regions(root, reference):
    files = reference["files"]
    names = sorted(n for n in files if n.lower().endswith((".mca", ".mcc", ".mcr")))
    require(0 < len(names) <= 1024 and sum(files[n]["size"] for n in names) <= 512*MIB,
            "Missing or oversized region cohort")
    counts = dict(region=0, entities=0, poi=0)
    empty_sidecars = []
    # The native entity manager and its UUID index belong to a level.
    # Keep a single index across that dimension's region files and slots.
    identities = {}
    expanded = 0
    for name in names:
        path = root / name
        role = path.parent.name
        match = re.fullmatch(r"r\.(-?[0-9]{1,7})\.(-?[0-9]{1,7})\.mca", path.name)
        require(role in counts and match, "Unknown region file or external storage")
        rx, rz = map(int, match.groups())
        require(path.name == f"r.{rx}.{rz}.mca", "Ambiguous region coordinates")
        size = files[name]["size"]
        # Native 1.21.1 can leave a never-populated auxiliary file at
        # zero bytes. Keep it in the manifest and flag it for independent
        # review. It cannot establish the absence of lost entities or POIs.
        if size == 0 and role in ("entities", "poi"):
            empty_sidecars.append(name)
            continue
        require(size >= 8192 and size % 4096 == 0, "Incomplete region header or sector")
        with path.open("rb") as stream:
            index = stream.read(4096)
            require(len(index) == 4096, "Truncated region index")
            occupied = {0, 1}
            for slot, (entry,) in enumerate(struct.iter_unpack(">I", index)):
                if not entry:
                    continue
                offset, length = entry >> 8, entry & 255
                sectors = range(offset, offset+length)
                require(length and offset+length <= size//4096 and occupied.isdisjoint(sectors),
                        "Outside or overlapping region allocation")
                occupied.update(sectors)
                stream.seek(offset*4096)
                header = stream.read(5)
                require(len(header) == 5, "Missing region chunk")
                used, kind = struct.unpack(">IB", header)
                require(1 < used <= length*4096-4, "Chunk escapes sector allocation")
                encoded = stream.read(used-1)
                require(len(encoded) == used-1, "Truncated region chunk")
                limit = min(8*MIB, 1024*MIB-expanded)
                require(limit > 0 and sum(counts.values()) < 65536, "Region inspection budget exceeded")
                raw = region_payload(encoded, kind, limit)
                expanded += len(raw)
                data = decode_nbt(raw, limit)
                require(tag(data, "DataVersion", 3) == VERSION, "Unknown chunk data version")
                coords = [32*rx + slot%32, 32*rz + slot//32]
                if role == "region":
                    require([tag(data, "xPos", 3), tag(data, "zPos", 3)] == coords,
                            "Terrain chunk stored in wrong slot")
                elif role == "entities":
                    require(list(tag(data, "Position", 11)) == coords, "Entity chunk stored in wrong slot")
                    check_region_entities(tag(data, "Entities", 9), identities.setdefault(path.parent, set()))
                else:
                    tag(data, "Sections", 10)
                counts[role] += 1
    require(counts["region"] > 0, "No terrain chunks in region inspection")
    return dict(files=len(names), chunks=counts, expanded_bytes=expanded,
                entity_records=sum(map(len, identities.values())),
                empty_sidecars=empty_sidecars, needs_sidecar_review=bool(empty_sidecars))


def check(source, archive, rollback, source_profile, manifest_sha256, *, player_checkpoints=False,
          vessel_claims=False, region_checkpoints=False, level_recovery=False, guild_rosters=False):
    roots = [directory(path) for path in (source, archive, rollback)]
    source, archive, rollback = roots
    for i, root in enumerate(roots):
        for other in roots[:i]:
            require(not root.samefile(other) and root not in other.parents and other not in root.parents,
                    "Use three separate, non-nested trees")
    lock = source / "session.lock"
    independent_file(lock)
    lock_id = lock.lstat()
    with backup.world_lock(source):
        reference = pinned(archive, manifest_sha256)
        for root in (source, archive / "world", rollback):
            if root != archive / "world":
                require(backup.describe(root, source=root == source) == reference,
                        "Source or rollback differs from the pinned backup")
            for name in reference["files"]:
                independent_file(root / name)
        observed = headers(archive / "world", reference, source_profile)
        if region_checkpoints:
            observed["region_checkpoints"] = inspect_regions(archive / "world", reference)
        if level_recovery:
            observed["level_recovery"] = inspect_level_recovery(archive / "world", reference)
        if player_checkpoints or vessel_claims or level_recovery:
            observed["player_checkpoints"] = inspect_players(archive / "world", reference)
        if guild_rosters:
            observed["guild_rosters"] = inspect_guilds(archive / "world", reference)
        if vessel_claims:
            observed["vessel_claims"] = inspect_claims(archive / "world", reference)
        require(pinned(archive, manifest_sha256) == reference
                and backup.describe(rollback) == reference
                and backup.describe(source, source=True) == reference, "Changed during inspection")
        # Byte equality alone cannot prove independent rollback custody.
        for root in (source, archive / "world", rollback):
            for name in reference["files"]:
                independent_file(root / name)
        independent_file(lock)
        require(lock.stat().st_ino == lock_id.st_ino and lock.stat().st_dev == lock_id.st_dev,
                "Original session lock replaced")
    return {"schema": 1, "status": "preservation_bytes_verified", **REFUSALS,
            "scope": "offline rehearsal only; owner semantics and reopen unverified",
            "source_expectation": source_profile, "minecraft_data_version": VERSION, **observed,
            "manifest_sha256": manifest_sha256, "files": len(reference["files"]),
            "directories": len(reference["directories"]),
            "bytes": sum(item["size"] for item in reference["files"].values())}


def main():
    parser = argparse.ArgumentParser(description=__doc__, allow_abbrev=False)
    for name in ("source", "archive", "rollback", "source_profile", "manifest_sha256"):
        parser.add_argument(name)
    parser.add_argument("--level-recovery", action="store_true",
                        help="Require level.dat_old, check seed, time and embedded owner. Includes player checks.")
    parser.add_argument("--region-checkpoints", action="store_true",
                        help="Check bounded original region allocations, compression and native chunk headers")
    parser.add_argument("--player-checkpoints", action="store_true",
                        help="Also inspect bounded native pre-adoption profiles, previous saves and paired owner data")
    parser.add_argument("--guild-rosters", action="store_true",
                        help="Compare settled NPC guild, team and affiliation identities across both native stores.")
    parser.add_argument("--vessel-claims", action="store_true",
                        help="Also compare current player-only single-holder identities with native claims. Includes player checks.")
    args = parser.parse_args()
    try:
        result = check(**vars(args))
    except (OSError, ValueError, EOFError, zlib.error, RecursionError, backup.BackupError) as exc:
        print(json.dumps({"schema": 1, "status": "blocked", **REFUSALS, "reason": str(exc)}), file=sys.stderr)
        return 1
    print(json.dumps(result, sort_keys=True))
    return 0


if __name__ == "__main__":
    sys.exit(main())
