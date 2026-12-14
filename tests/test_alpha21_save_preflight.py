"""Synthetic byte-preservation controls only. No game fixture or user save."""
import gzip
import json
from pathlib import Path
import shutil
import struct
import subprocess
import sys
import tempfile
from types import SimpleNamespace
import unittest
import uuid
import zlib
from unittest.mock import patch

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools"))
import alpha21_save_preflight as preflight
import world_backup as backup

PLAYER = "playerdata/4c2224dd-2622-3554-8fc2-daca438e01df.dat"
ACTOR = "4c2224dd-2622-3554-8fc2-daca438e01df"
MARKER = "data/huntersgates_release_profile.dat"
POLICY = "data/huntersgates_world_powers.dat"
PROFILE = "alpha1-awakening-v1"
LEGACY = "legacy-unmarked"


def text(value):
    data = value.encode()
    return struct.pack(">H", len(data)) + data


def field(kind, name, value):
    return bytes([kind]) + text(name) + value


def number(name, value):
    return field(3, name, struct.pack(">i", value))


def compound(name, fields):
    return field(10, name, fields + b"\0")


def nbt(data):
    return gzip.compress(compound("", data), mtime=0)


def saved(payload):
    return nbt(number("DataVersion", 3955) + compound("data", payload))


def marker(profile=PROFILE, schema=number("schema", 1), extra=b""):
    return saved(schema + field(8, "profile", text(profile)) + extra)


def authority_body(schema, identities=None):
    names = identities if identities is not None else (
        "shadow", "destruction", "judgment", "frost", "evolution", "plague", "iron_body", "creation", "void")
    flags = ("fragments", "trading", "partial", "complete")
    access = b"".join(field(8, "monarch", text(name))
                      + b"".join(field(1, key, b"\1") for key in flags) + b"\0" for name in names)
    settings = (b"".join(field(1, "npc_" + key, bytes([key != "complete"])) for key in flags)
                + number("discovery_per_million", 100)
                + field(9, "npc_access", struct.pack(">Bi", 10, len(names)) + access))
    lists = ("discoveries", "fragments", "transactions", "attempts", "progress",
             "last_judgments", "judgment_completions", "judgment_ascensions", "monarch_journeys")
    return compound("settings", settings) + b"".join(
        field(9, key, struct.pack(">Bi", 0, 0)) for key in lists[:schema + 4])


def policy(schema=1, additional=b"", ledger=5, settings=1, holders=(), body=None):
    options = {"schema": settings, "families": {}, "player_pools": {},
               "npc_pools": {}, "npc_mastery": {}, "player_start": {}}
    return saved(number("schema", schema) + field(4, "revision", struct.pack(">q", 2))
                 + field(1, "legacy_unique_blocked", b"\0")
                 + field(8, "policy_json", text(json.dumps(options)))
                 + field(9, "holdings", struct.pack(">Bi", 10, len(holders))
                         + b"".join(row+b"\0" for row in holders))
                 + (b"" if ledger is None else compound(
                     "authority_v1", number("schema", ledger) + field(4, "revision", struct.pack(">q", 1))
                     + (authority_body(ledger) if body is None else body)))
                 + additional)


def level(version=3955, embedded=False):
    player = compound("Player", number("synthetic", 42)) if embedded else b""
    return nbt(compound("Data", number("DataVersion", version) + field(1, "initialized", b"\1") + player))


def fixture(path):
    # Only headers are NBT. Other owner bytes are deliberate opaque sentinels.
    files = {"session.lock": b"lock", "level.dat": level(), "level.dat_old": b"old level",
             MARKER: marker(), POLICY: policy(), PLAYER: b"inventory-rank-stats-monarch-XP-receipt",
             PLAYER + "_old": b"old actor", "data/hunter_society.dat": b"guild-roster",
             "advancements/" + ACTOR + ".json": b"{}", "dimensions/a/b/region/r.0.0.mca": b"region",
             "data/unknown_future.dat": b"opaque", "serverconfig/foreign.toml": b"foreign"}
    for name, payload in files.items():
        target = path / name
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_bytes(payload)
    (path / "empty").mkdir()


def player_fields(actor=ACTOR, xp=.125, duplicates=False, paid=False, vessel=("", "", 0), independent=False, extra_attachments=b""):
    native = b"".join(field(6, name, struct.pack(">d", xp if name == "Xp" else 40.0))
                      for name in ("Level", "Xp", "SkillPoints", "Classes", "HunterRank", "Strength",
                                   "Intelligence", "Vitality", "Durability", "perception", "Mana", "MP"))
    native += field(6, "golds", struct.pack(">d", 0.)) + field(6, "jobadvpoint", struct.pack(">d", 0.))
    native += field(6, "Speed", struct.pack(">d", 40.0)) + field(1, "Player", bytes([1]))
    native += field(8, "vesselType", text(vessel[0])) + field(8, "vesselIdentity", text(vessel[1]))
    native += field(6, "JOB", struct.pack(">d", vessel[2]))
    item = field(1, "Slot", b"\0") + field(8, "id", text("minecraft:bread")) + number("count", 1) + b"\0"
    count = 2 if duplicates else 1
    return (number("DataVersion", 3955) + field(11, "UUID", struct.pack(">i", 4) + uuid.UUID(actor).bytes)
            + field(9, "Inventory", struct.pack(">Bi", 10, count) + item*count)
            + compound("neoforge:attachments", compound("sololeveling:player_variables", native) + extra_attachments)
            + compound("NeoForgeData", compound("PlayerPersisted",
                       (compound("huntersgates:monarch_stage_xp_v1", b"") if paid else b"")
                       + (compound("huntersgates:independent_vessel_v1", b"") if independent else b""))))


class Preservation(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        self.source = self.root / "original"
        self.archive = self.root / "backup"
        self.restored = self.root / "rollback"
        fixture(self.source)

    def rehearse(self):
        backup.create(self.source, self.archive)
        self.manifest = self.archive / "manifest.json"
        self.pin = backup.digest(self.manifest)["sha256"]
        backup.verify(self.archive)
        shutil.copytree(self.archive / "world", self.restored)

    def check(self, expectation=PROFILE):
        return preflight.check(self.source, self.archive, self.restored, expectation, self.pin)

    def cli(self, *extra):
        return subprocess.run([sys.executable, "-B", str(ROOT / "tools/alpha21_save_preflight.py"),
                               str(self.source), str(self.archive), str(self.restored), PROFILE,
                               self.pin, *extra], text=True, capture_output=True, timeout=15)

    def strict_fixture(self, embedded):
        (self.source / PLAYER).write_bytes(nbt(player_fields()))
        (self.source / (PLAYER + "_old")).write_bytes(nbt(player_fields(xp=0)))
        data = number("DataVersion", 3955) + field(1, "initialized", b"\1") + compound("Player", embedded)
        (self.source / "level.dat").write_bytes(nbt(compound("Data", data)))

    def region(self, fields, *, slot=0, kind=2, record=None):
        raw = compound("", number("DataVersion",3955)+fields)
        payload = record if record is not None else {1:gzip.compress(raw),2:zlib.compress(raw),3:raw}.get(kind,raw)
        image = bytearray(12288)
        struct.pack_into(">I",image,slot*4,513)
        struct.pack_into(">IB",image,8192,len(payload)+1,kind)
        image[8197:8197+len(payload)] = payload
        return image

    def test_real_region_layout_including_negative_slots(self):
        (self.source/"dimensions/a/b/region/r.0.0.mca").write_bytes(self.region(number("xPos",0)+number("zPos",0)))
        for role,fields,kind in [
                ("region",number("xPos",-1)+number("zPos",-32),1),
                ("entities",field(11,"Position",struct.pack(">iii",2,-1,-32))+field(9,"Entities",bytes(5)),2),
                ("poi",compound("Sections",b""),3)]:
            (self.source/role).mkdir(exist_ok=True)
            (self.source/role/"r.-1.-1.mca").write_bytes(self.region(fields,slot=31,kind=kind))
        self.rehearse()
        result=self.cli("--region-checkpoints")
        self.assertEqual(0,result.returncode,result.stderr)
        row=json.loads(result.stdout)
        self.assertEqual(row["region_checkpoints"]["chunks"],dict(region=2,entities=1,poi=1))
        self.assertFalse(row["migration_authorized"])
        self.assertFalse(row["native_compatibility_verified"])

    def test_empty_auxiliary_native_files_are_flagged_and_never_approve_an_upgrade(self):
        (self.source/"dimensions/a/b/region/r.0.0.mca").write_bytes(self.region(number("xPos",0)+number("zPos",0)))
        for role in ("entities","poi"):
            (self.source/role).mkdir(exist_ok=True)
            (self.source/role/"r.0.0.mca").touch()
        self.rehearse()
        result=self.cli("--region-checkpoints")
        self.assertEqual(0,result.returncode,result.stderr)
        row=json.loads(result.stdout)
        self.assertFalse(row["migration_authorized"])
        self.assertFalse(row["native_compatibility_verified"])
        audit=row["region_checkpoints"]
        self.assertTrue(audit["needs_sidecar_review"])
        self.assertEqual(audit["empty_sidecars"],["entities/r.0.0.mca","poi/r.0.0.mca"])
        self.assertEqual(audit["chunks"],dict(region=1,entities=0,poi=0))

    def test_bad_region_cannot_pass_despite_equal_backup_bytes(self):
        self.rehearse()
        self.assertEqual(1,self.cli("--region-checkpoints").returncode)

    def test_entity_region_identities_and_nested_passengers(self):
        # Native entities persist UUID int arrays. A passenger is an entity,
        # whereas a mod-specific nested Owner tag is not an entity record.
        parent,child=uuid.UUID(ACTOR),uuid.UUID(int=2)
        def group(name,*bodies):
            return field(9,name,struct.pack(">bi",10,len(bodies))+b"".join(b+bytes(1) for b in bodies))
        def vector(name,kind,values):
            fmt="d" if kind==6 else "f"
            return field(9,name,struct.pack(">bi"+fmt*len(values),kind,len(values),*values))
        position=vector("Pos",6,(-0.25,70.,1.))
        motion=vector("Motion",6,(1.,-0.125,0.))
        rotation=vector("Rotation",5,(-90.,1.25))
        def mob(key,extra=b"",*,type_id="minecraft:pig",pos=position,vel=motion,angles=rotation):
            identifier=b"" if type_id is None else field(8,"id",text(type_id))
            return identifier+field(11,"UUID",number_bytes(key))+pos+vel+angles+extra
        def number_bytes(key):
            return struct.pack(">i",4)+key.bytes
        def scan(first,second):
            images={"region/r.0.0.mca":self.region(number("xPos",0)+number("zPos",0))}
            for rx,rows in enumerate((first,second)):
                images[f"entities/r.{rx}.0.mca"]=self.region(
                    field(11,"Position",struct.pack(">iii",2,rx*32,0))+rows)
            for key,raw in images.items():
                target=self.source/key
                target.parent.mkdir(exist_ok=True)
                target.write_bytes(raw)
            return preflight.inspect_regions(self.source,dict(files={k:dict(size=len(v)) for k,v in images.items()}))
        valid=group("Entities",mob(parent,group("Passengers",mob(child))))
        empty=group("Entities")
        sample=scan(valid,empty)
        self.assertEqual(sample["chunks"]["entities"],2)
        self.assertEqual(sample["entity_records"],2)
        self.assertEqual(scan(group("Entities",mob(parent,compound("Owner",mob(child)))),
                              group("Entities",mob(child)))["chunks"]["entities"],2)
        self.assertEqual(scan(group("Entities",mob(parent,type_id="example_2:water/river-fish")),
                              empty)["entity_records"],1)
        for label,fields in [
                ("missing type",dict(type_id=None)),
                ("missing namespace",dict(type_id="pig")),
                ("malformed type",dict(type_id="minecraft:Bad mob")),
                ("missing position",dict(pos=b"")),
                ("short position",dict(pos=vector("Pos",6,(0.,1.)))),
                ("float position",dict(pos=vector("Pos",5,(0.,0.,0.)))),
                ("infinite coordinate",dict(pos=vector("Pos",6,(0.,float("inf"),0.)))),
                ("missing motion",dict(vel=b"")),
                ("nonfinite velocity",dict(vel=vector("Motion",6,(float("nan"),0.,0.)))),
                ("wrong angle type",dict(angles=vector("Rotation",6,(0.,0.)))),
                ("extra angle",dict(angles=vector("Rotation",5,(0.,1.,2.)))),
                ("infinite yaw",dict(angles=vector("Rotation",5,(-float("inf"),0.))))]:
            invalid=mob(child,**fields)
            for nested in (True,False):
                with self.subTest(label=label,nested=nested),self.assertRaises(ValueError):
                    scan(group("Entities",mob(parent,group("Passengers",invalid)) if nested else invalid),empty)
        for label,one,two in [
                ("two regions",valid,group("Entities",mob(parent))),
                ("nested identity",valid,group("Entities",mob(child))),
                ("same chunk",group("Entities",mob(parent),mob(parent)),empty),
                ("recursive identity",group("Entities",mob(parent,group("Passengers",mob(parent)))),empty),
                ("zero",group("Entities",mob(uuid.UUID(int=0))),empty),
                ("missing",group("Entities",field(8,"id",text("minecraft:pig"))+position+motion+rotation),empty),
                ("wrong element",field(9,"Entities",struct.pack(">bii",3,1,42)),empty),
                ("wrong child type",group("Entities",mob(parent,number("Passengers",1))),empty)]:
            with self.subTest(label=label),self.assertRaises(ValueError):
                scan(one,two)

    def test_invalid_region_records(self):
        fields=number("xPos",0)+number("zPos",0)
        good=self.region(fields)
        def corrupt(i,n):
            image=good.copy()
            struct.pack_into(">I",image,i,n)
            return image
        for bad in [b'',good[:-1],corrupt(4,513),corrupt(0,257),corrupt(0,512),corrupt(0,769),
                    corrupt(8192,4093),self.region(fields,slot=1),self.region(fields,kind=130),
                    self.region(fields,record=zlib.compress(b"x")*2),
                    self.region(fields,record=zlib.compress(compound("",number("DataVersion",3956)+fields))),
                    self.region(fields,record=zlib.compress(compound("",number("DataVersion",3955)+fields)+b"x"))]:
            name="dimensions/a/b/region/r.0.0.mca"
            (self.source/name).write_bytes(bad)
            with self.assertRaises(ValueError):
                preflight.inspect_regions(self.source,dict(files={name:dict(size=len(bad))}))
        for encoded in [zlib.compress(bytes(1025)),zlib.compress(b"hello")[:-1],zlib.compress(b"hi")*2]:
            with self.assertRaises(ValueError):preflight.region_payload(encoded,2,1024)

    def test_paired_player_rehearsal_remains_offline(self):
        self.strict_fixture(player_fields())
        self.rehearse()
        result = self.cli("--player-checkpoints")
        self.assertEqual(0, result.returncode, result.stderr)
        report = json.loads(result.stdout)
        self.assertEqual({"schema": 1, "primary": 1, "previous": 1,
                          "integrated_pair_checked": True, "launch_verified": False}, report["player_checkpoints"])
        self.assertFalse(report["migration_authorized"])

    def claim_records(self, *entries):
        rows = b"".join(field(8, "Key", text(key)) + field(11, "Owner", struct.pack(">i", 4)
                         + uuid.UUID(owner).bytes) + b"\0" for key, owner in entries)
        return saved(field(9, "Claims", struct.pack(">Bi", 10, len(entries)) + rows))

    def test_vessel_claims_use_current_files_and_the_original_native_owner(self):
        chosen = player_fields(vessel=("ruler", "ashborn", 1))
        self.strict_fixture(chosen)
        (self.source / PLAYER).write_bytes(nbt(chosen))
        (self.source / preflight.CLAIMS).write_bytes(self.claim_records(("ruler:ashborn", ACTOR)))
        (self.source / (preflight.CLAIMS+"_old")).write_bytes(self.claim_records())
        self.rehearse()
        result = self.cli("--vessel-claims")
        self.assertEqual(0, result.returncode, result.stderr)
        report = json.loads(result.stdout)
        self.assertEqual(1, report["vessel_claims"]["matched_claims"])
        self.assertTrue(report["player_checkpoints"]["integrated_pair_checked"])
        for flag in preflight.REFUSALS:
            self.assertFalse(report[flag])

    def test_released_native_owner_remains_released_even_with_matching_backup(self):
        chosen = player_fields(vessel=("monarch", "huntersgates:soul_warden", 1000))
        self.strict_fixture(chosen)
        (self.source / PLAYER).write_bytes(nbt(chosen))
        (self.source / preflight.CLAIMS).write_bytes(self.claim_records())
        (self.source / (preflight.CLAIMS+"_old")).write_bytes(
            self.claim_records(("vessel:huntersgates:soul_warden", ACTOR)))
        self.rehearse()
        self.assertEqual(0, self.cli("--player-checkpoints").returncode)
        self.assertIn("lacks its exact current native claim", self.cli("--vessel-claims").stderr)
        self.assertEqual(self.pin, backup.digest(self.manifest)["sha256"])
        self.assertEqual(self.claim_records(), (self.source / preflight.CLAIMS).read_bytes())

    def test_current_claim_inventory_rejects_substitution_and_ambiguous_records(self):
        claim = self.source / preflight.CLAIMS
        player = self.source / PLAYER
        other = str(uuid.uuid4())
        proxy = {"files": {preflight.CLAIMS: {}, PLAYER: {}}, "directories": []}
        self.assertEqual(9, len(preflight.VESSELS))
        for identity, key in preflight.VESSELS.items():
            player.write_bytes(nbt(player_fields(vessel=identity)))
            claim.write_bytes(self.claim_records((key, ACTOR)))
            self.assertEqual(1, preflight.inspect_claims(self.source, proxy)["matched_claims"])
            for rows in ((), ((key, other),), ((key, ACTOR), (key, ACTOR)), ((key, ACTOR), (key, other)),
                         ((key, ACTOR), ("monarch:sillad", ACTOR)), (("unknown", ACTOR),),
                         ((key, str(uuid.UUID(int=0))),)):
                claim.write_bytes(self.claim_records(*rows))
                with self.assertRaises(ValueError):
                    preflight.inspect_claims(self.source, proxy)
        claim.write_bytes(self.claim_records(("monarch:sillad", ACTOR)))
        for vessel in (("", "", 0), ("monarch", "sillad", 9), ("monarch", "", 3), ("ruler", "sillad", 3)):
            player.write_bytes(nbt(player_fields(vessel=vessel)))
            with self.assertRaises(ValueError):
                preflight.inspect_claims(self.source, proxy)

    @staticmethod
    def chest(*slots, count=1):
        items = b"".join(field(1, "Slot", struct.pack(">b", slot)) + field(8, "id", text("minecraft:diamond"))
                         + number("count", count) + b"\0" for slot in slots)
        return field(9, "EnderItems", struct.pack(">Bi", 10, len(slots)) + items)

    def test_matching_hashes_do_not_resolve_an_ender_chest_disagreement(self):
        self.strict_fixture(player_fields() + self.chest(26, count=2))
        (self.source / PLAYER).write_bytes(nbt(player_fields() + self.chest(26)))
        self.rehearse()
        result = self.cli("--player-checkpoints")
        self.assertNotEqual(0, result.returncode)
        self.assertIn("diverge", result.stderr)

    def test_current_end_storage_hotbar_and_vanilla_experience_must_match(self):
        for left, right in ((self.chest(), b""), (self.chest(0), self.chest(1)),
                            (number("SelectedItemSlot", 8), number("SelectedItemSlot", 0)),
                            (number("XpLevel", 1), number("XpLevel", 0)),
                            (number("XpTotal", 1), number("XpTotal", 0)),
                            (field(5, "XpP", struct.pack(">f", .25)), field(5, "XpP", struct.pack(">f", 0)))):
            with self.subTest(left=left):
                self.strict_fixture(player_fields() + left)
                (self.source / PLAYER).write_bytes(nbt(player_fields() + right))
                ref = backup.describe(self.source, source=True)
                with self.assertRaisesRegex(ValueError, "diverge"):
                    preflight.inspect_players(self.source, ref)

    def test_full_owner_state_must_agree_without_whitelisting_mod_fields(self):
        def position(x):
            return field(9, "Pos", struct.pack(">Bi3d", 6, 3, x, 100, 22))

        for left, right in (
                (field(5, "Health", struct.pack(">f", 11)), field(5, "Health", struct.pack(">f", 10))),
                (number("foodLevel", 1), number("foodLevel", 0)),
                (field(8, "Dimension", text("minecraft:the_end")), field(8, "Dimension", text("minecraft:overworld"))),
                (position(11), position(10)), (position(0.0), position(-0.0)),
                (compound("abilities", field(1, "mayfly", b"\1")), compound("abilities", field(1, "mayfly", b"\0"))),
                (number("playerGameType", 1), number("playerGameType", 0)),
                (compound("third_party", number("visits", 1)), b""),
                (b"", compound("third_party", number("visits", 1)))):
            with self.subTest(left=left, right=right):
                self.strict_fixture(player_fields() + left)
                (self.source / PLAYER).write_bytes(nbt(player_fields() + right))
                ref = backup.describe(self.source, source=True)
                with self.assertRaisesRegex(ValueError, "diverge"):
                    preflight.inspect_players(self.source, ref)
                self.assertEqual(ref, backup.describe(self.source, source=True))

    def test_embedded_owner_version_inheritance_and_matching_unknown_state(self):
        extra = compound("third_party", number("visits", 1))
        version = number("DataVersion", 3955)
        original = player_fields()
        self.assertEqual(1, original.count(version))
        for embedded, valid in ((original.replace(version, b""), True), (original, True),
                                (original.replace(version, number("DataVersion", 1)), False)):
            with self.subTest(embedded=embedded):
                self.strict_fixture(extra + embedded)
                (self.source / PLAYER).write_bytes(nbt(original + extra))
                ref = backup.describe(self.source, source=True)
                if valid:
                    self.assertTrue(preflight.inspect_players(self.source, ref)["integrated_pair_checked"])
                else:
                    with self.assertRaisesRegex(ValueError, "Unsupported player version"):
                        preflight.inspect_players(self.source, ref)

    def test_item_codec_cannot_silently_drop_or_resize_a_stack(self):
        item = field(8, "id", text("minecraft:bread")) + number("count", 1)
        future = compound("components", field(8, "other:marker", text("preserve")))
        valid = field(8, "id", text("another:containers/blue.2")) + number("count", 99) + future
        current = player_fields().replace(item, valid) + self.chest(26, count=99)
        self.strict_fixture(current)
        (self.source / PLAYER).write_bytes(nbt(current))
        previous = self.source / (PLAYER + "_old")
        previous.write_bytes(nbt(current))
        self.assertTrue(preflight.inspect_players(self.source, backup.describe(self.source, source=True))["integrated_pair_checked"])
        for invalid in ("minecraft:air", "air", "Minecraft:bread", "minecraft:a:b", "minecraft:",
                        "bad namespace:item", "mod:bad path", "bad", "mod:spot\n"):
            with self.subTest(item=invalid):
                previous.write_bytes(nbt(player_fields().replace(item, field(8,"id",text(invalid))+number("count",1))))
                with self.assertRaises(ValueError):
                    preflight.inspect_players(self.source, backup.describe(self.source, source=True))
        for bad in (player_fields().replace(item, item+number("components", 1)),
                    player_fields().replace(item, item.replace(number("count",1), number("count",100))),
                    player_fields()+self.chest(0,count=100),
                    player_fields()+self.chest(0,count=2147483647)):
            with self.subTest(bad=bad[-55:]):
                previous.write_bytes(nbt(bad))
                with self.assertRaises(ValueError):
                    preflight.inspect_players(self.source, backup.describe(self.source, source=True))

    def test_previous_ender_inventory_can_differ_but_must_be_valid(self):
        current = player_fields() + self.chest(0, 26) + number("SelectedItemSlot", 8)
        self.strict_fixture(current)
        (self.source / PLAYER).write_bytes(nbt(current))
        old = self.source / (PLAYER + "_old")
        old.write_bytes(nbt(player_fields(xp=0) + self.chest(5)))
        ref = backup.describe(self.source, source=True)
        self.assertTrue(preflight.inspect_players(self.source, ref)["integrated_pair_checked"])
        for bad in (self.chest(-1), self.chest(27), self.chest(0, 0), self.chest(1, count=0),
                    field(9, "EnderItems", struct.pack(">Bi", 3, 0)), number("SelectedItemSlot", 9),
                    number("XpTotal", -1), number("XpLevel", -1), field(5, "XpP", struct.pack(">f", float("nan"))),
                    field(5, "XpP", struct.pack(">f", 1.125))):
            with self.subTest(data=bad):
                old.write_bytes(nbt(player_fields() + bad))
                with self.assertRaises(ValueError):
                    preflight.inspect_players(self.source, backup.describe(self.source, source=True))

    def test_matching_file_hashes_cannot_hide_divergent_integrated_xp(self):
        self.strict_fixture(player_fields(xp=1))
        self.rehearse()
        self.assertIn("diverge", self.cli("--player-checkpoints").stderr)

    def test_misfiled_previous_player_is_rejected(self):
        self.strict_fixture(player_fields())
        (self.source / (PLAYER + "_old")).write_bytes(nbt(player_fields(actor=str(uuid.uuid4()))))
        self.rehearse()
        self.assertIn("path and record disagree", self.cli("--player-checkpoints").stderr)

    @staticmethod
    def holder(key="PLAYER:"+ACTOR, families=("sans",), extra=b""):
        return (field(8,"holder",text(key)) + extra
                + field(9,"families",struct.pack(">Bi",8,len(families))+b"".join(map(text,families))))

    def test_duplicate_power_holder_blocks_equal_backup(self):
        entry = self.holder()
        (self.source / POLICY).write_bytes(policy(holders=(entry,entry)))
        self.rehearse()
        with self.assertRaisesRegex(ValueError,"Duplicate power holder"):
            self.check()

    def test_old_checkpoint_cannot_conceal_duplicate_power(self):
        (self.source / POLICY).write_bytes(policy(holders=(self.holder(),)))
        (self.source / (POLICY+"_old")).write_bytes(policy(holders=(self.holder(families=("sans","sans")),)))
        self.rehearse()
        with self.assertRaisesRegex(ValueError,"Duplicate saved family"):
            self.check()

    def test_typed_conflicts_are_preserved_without_merging_native_and_player_keys(self):
        rows = (self.holder(extra=field(8,"foreign",text("preserve"))),
                self.holder("NATIVE_HUNTER:"+ACTOR, ("sans","legacy_0")),
                self.holder("ENTITY_HUNTER:"+ACTOR, ("a"*80,)))
        raw = policy(holders=rows)
        (self.source / POLICY).write_bytes(raw)
        (self.source / (POLICY+"_old")).write_bytes(policy(holders=rows[:1]))
        self.rehearse()
        report = self.check()
        self.assertEqual(3,report["power_header"]["holding_count"])
        self.assertEqual(4,report["power_header"]["family_claims"])
        self.assertFalse(report["migration_authorized"])
        for root in (self.source,self.restored,self.archive/"world"):
            self.assertEqual(raw,(root/POLICY).read_bytes())

    def test_holder_and_family_shape_match_native_limits(self):
        path = self.source / POLICY
        def inspect(entry):
            path.write_bytes(policy(holders=(entry,)))
            return preflight.headers(self.source,backup.describe(self.source,source=True),PROFILE)
        for bad in ("", "HUNTER:"+ACTOR, "PLAYER:"+ACTOR.upper(), "PLAYER:"+str(uuid.UUID(int=0)),
                    "NATIVE_HUNTER:"+ACTOR+":extra", "player:"+ACTOR):
            with self.subTest(key=bad), self.assertRaises(ValueError):
                inspect(self.holder(bad))
        names=tuple("skill_"+str(i) for i in range(257))
        self.assertEqual(256,inspect(self.holder(families=names[:256]))["power_header"]["family_claims"])
        for families in (names, (), ("a"*81,), ("0name",), ("a:b",), ("UPPER",), ("a\n",), ("sans","sans")):
            with self.subTest(count=len(families)), self.assertRaises(ValueError):
                inspect(self.holder(families=families))
        for malformed in (number("holder",0),field(8,"holder",text("PLAYER:"+ACTOR)),
                          field(8,"holder",text("PLAYER:"+ACTOR))+field(9,"families",struct.pack(">Bii",3,1,1))):
            with self.assertRaises(ValueError):
                inspect(malformed)

    def test_unrelated_owner_names_are_preserved(self):
        path = self.source / POLICY
        path.write_bytes(policy(holders=(field(8, "unknown", text("judgment_initial")),)))
        report = preflight.policy_header(preflight.checkpoint(self.source, POLICY, 16 * preflight.MIB))
        self.assertEqual(1, report["holding_count"])
        player = self.source / PLAYER
        player.write_bytes(nbt(player_fields(extra_attachments=compound("foreign:judgment_initial", b""))))
        owner, _ = preflight.player_record(preflight.read_nbt(player))
        self.assertEqual(ACTOR, owner)

    def read_authority(self, **kwargs):
        (self.source / POLICY).write_bytes(policy(**kwargs))
        return preflight.policy_header(preflight.checkpoint(self.source, POLICY, 16 * preflight.MIB))

    def test_authority_envelope_tracks_native_versions_and_absence(self):
        for schema in (None, 1, 2, 3, 4, 5):
            with self.subTest(schema=schema):
                self.assertEqual(schema, self.read_authority(ledger=schema)["authority_schema"])

    def test_authority_missing_or_unexpected_lists_denied(self):
        for schema in range(1, 6):
            for body in (b"", authority_body(schema - 1), authority_body(schema) + number("future", 1)):
                with self.subTest(schema=schema, size=len(body)), self.assertRaises(ValueError):
                    self.read_authority(ledger=schema, body=body)

    def test_authority_list_types_and_fragment_limit(self):
        empty = field(9, "fragments", struct.pack(">Bi", 0, 0))
        for bad in (number("fragments", 0), field(9, "fragments", struct.pack(">Bib", 1, 1, 0)),
                    field(9, "fragments", struct.pack(">Bi", 10, 4097) + bytes(4097))):
            with self.subTest(size=len(bad)), self.assertRaises(ValueError):
                self.read_authority(body=authority_body(5).replace(empty, bad))

    def test_authority_settings_obey_native_bounds_and_identities(self):
        original = authority_body(5)
        for bad in (original.replace(text("void"), text("shadow")),
                    authority_body(5, ["void"]),
                    original.replace(number("discovery_per_million", 100), number("discovery_per_million", 1000001)),
                    original.replace(field(1, "partial", b"\1"), field(1, "partial", b"\2")),
                    original.replace(field(1, "npc_complete", b"\0"), number("npc_complete", 0))):
            with self.subTest(size=len(bad)), self.assertRaises(ValueError):
                self.read_authority(body=bad)

    def test_truncated_authority_in_rollback_generation_denied(self):
        (self.source / (POLICY + "_old")).write_bytes(policy(body=b""))
        self.rehearse()
        with self.assertRaisesRegex(ValueError, "Authority"):
            self.check()

    def test_unadopted_power_header_rejects_judgment_candidate(self):
        path = self.source / (POLICY + "_old")
        path.write_bytes(policy(additional=field(11, "judgment_candidate", struct.pack(">i", 4) + uuid.UUID(ACTOR).bytes)))
        self.rehearse()
        with self.assertRaisesRegex(ValueError, "Judgment"):
            self.check()

    def test_unadopted_holder_rejects_partial_judgment_rows(self):
        path = self.source / POLICY
        for row in (compound("judgment_history", b""), number("judgment_initial", 0)):
            with self.subTest(row=row):
                data = policy(holders=(number("sentinel", 1), row))
                path.write_bytes(data)
                with self.assertRaisesRegex(ValueError, "Judgment"):
                    preflight.policy_header(preflight.checkpoint(self.source, POLICY, 16 * preflight.MIB))
                self.assertEqual(data, path.read_bytes())

    def test_unadopted_player_rejects_orphan_judgment_attachment(self):
        path = self.source / PLAYER
        for extra in (compound("huntersgates:judgment_initial", b""), number("huntersgates:judgment_initial", 1)):
            with self.subTest(extra=extra):
                data = nbt(player_fields(extra_attachments=extra))
                path.write_bytes(data)
                with self.assertRaisesRegex(ValueError, "Judgment"):
                    preflight.player_record(preflight.read_nbt(path))
                self.assertEqual(data, path.read_bytes())

    def test_speed_requires_the_native_finite_stat(self):
        key = field(6, "Speed", struct.pack(">d", 40.0))
        self.reject_native_fields(key, [b"", number("Speed", 40)] + [
            field(6, "Speed", struct.pack(">d", value)) for value in (-1., float("nan"), float("inf"))])

    def guild_fixture(self, *, cross=False, seat_twice=False, orphan=False, duplicate=False,
                      deployed=False, repeat_profile=False, extra=False):
        def uid(name, n):
            return field(11, name, struct.pack(">i", 4) + uuid.UUID(int=n).bytes)

        def rows(name, *values):
            return field(9, name, struct.pack(">Bi", 10, len(values)) + b"".join(v + b"\0" for v in values))

        def guild(g, h):
            roster = uid("id", h) + field(8, "status", text("idle"))
            seat = text(str(uuid.UUID(int=5 if cross and g == 2 else h)))
            count = 2 if seat_twice else 1
            members = field(9, "members", struct.pack(">Bi", 8, count) + seat * count)
            return (uid("id", g) + uid("ownerUUID", g + 10) + number("level", 1)
                    + field(4, "xp", struct.pack(">q", 410)) + number("totalClears", 2)
                    + rows("members") + rows("deployments", *([b""] if deployed else []))
                    + compound("storage", rows("Items")) + rows("hunters", roster)
                    + rows("teams", uid("id", g + 20) + members))
        native = saved(rows("guilds", guild(1, 5), guild(2, 5 if duplicate else 6)))
        first = uid("hunterId", 5) + uid("slrGuildId", 1)
        second = uid("hunterId", 6) + uid("slrGuildId", 1 if orphan else 2)
        society = saved(rows("guilds", uid("slrGuildId", 1), uid("slrGuildId", 2))
                        + rows("hunters", first, second, first if repeat_profile else uid("hunterId", 7)))
        (self.source / preflight.GUILDS).write_bytes(native)
        (self.source / preflight.SOCIETY).write_bytes(society)
        if extra:
            (self.source / (preflight.SOCIETY + "_old")).write_bytes(society)

    def test_two_native_guild_owners_match_without_authorizing_migration(self):
        self.guild_fixture()
        self.rehearse()
        r = self.cli("--guild-rosters")
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)
        data = json.loads(r.stdout)
        self.assertFalse(data["migration_authorized"])
        found = data["guild_rosters"]
        self.assertEqual([found[k] for k in ("guilds", "owner_ids", "profiles", "affiliations", "teams", "seated")],
                         [2, 2, 3, 2, 2, 2])
        self.assertFalse(found["owner_rights_verified"] or found["native_reopen_verified"])

    def test_mismatched_or_unsupported_guilds_stay_untouched(self):
        for flag in ("cross", "seat_twice", "orphan", "duplicate", "deployed", "repeat_profile", "extra"):
            with self.subTest(flag=flag):
                self.guild_fixture(**{flag: True})
                files = {p: p.read_bytes() for p in (self.source / "data").iterdir() if p.is_file()}
                reference = {"files": {p.relative_to(self.source).as_posix(): {} for p in files}}
                with self.assertRaises(ValueError):
                    preflight.inspect_guilds(self.source, reference)
                self.assertTrue(all(p.read_bytes() == raw for p, raw in files.items()))

    def test_gold_and_job_values_must_be_original_finite_fields(self):
        for key in ("golds", "jobadvpoint", "JOB"):
            self.reject_native_fields(field(6, key, struct.pack(">d", 0.)), [b"", number(key, 0)] + [
                field(6, key, struct.pack(">d", v)) for v in (-1., float("inf"), float("nan"))])

    def test_system_player_requires_an_actual_boolean(self):
        key = field(1, "Player", bytes([1]))
        self.reject_native_fields(key, [b"", number("Player", 1), field(1, "Player", bytes([2])),
                                        field(1, "Player", bytes([255]))])
        path = self.source / PLAYER
        raw = nbt(player_fields().replace(key, field(1, "Player", bytes([0]))))
        path.write_bytes(raw)
        self.assertEqual(ACTOR, preflight.player_record(preflight.read_nbt(path))[0])
        self.assertEqual(raw, path.read_bytes())

    def reject_native_fields(self, original, variants):
        fields = player_fields()
        self.assertEqual(1, fields.count(original))
        path = self.source / PLAYER
        for variant in variants:
            with self.subTest(raw=variant):
                raw = nbt(fields.replace(original, variant))
                path.write_bytes(raw)
                with self.assertRaises(ValueError):
                    preflight.player_record(preflight.read_nbt(path))
                self.assertEqual(raw, path.read_bytes())

    def recovery_level(self,tick,*,seed=9,owner=ACTOR,xp=.125,paid=False,version=3955):
        player=compound("Player",player_fields(actor=owner,xp=xp,paid=paid)) if owner else b""
        return nbt(compound("Data",number("DataVersion",version)+field(1,"initialized",bytes([1]))+
                   field(4,"Time",struct.pack(">q",tick))+
                   compound("WorldGenSettings",field(4,"seed",struct.pack(">q",seed)))+player))

    def test_previous_world_has_its_own_earlier_balance(self):
        self.strict_fixture(player_fields())
        (self.source/"level.dat").write_bytes(self.recovery_level(91))
        (self.source/"level.dat_old").write_bytes(self.recovery_level(43,xp=0))
        self.rehearse()
        result=self.cli("--level-recovery")
        self.assertEqual(0,result.returncode,result.stderr)
        proof=json.loads(result.stdout)
        self.assertEqual(43,proof["level_recovery"]["previous_ticks"])
        self.assertTrue(proof["player_checkpoints"]["integrated_pair_checked"])
        self.assertFalse(proof["level_recovery"]["native_reopen_verified"])

    def test_previous_level_rejects_drift_and_later_rewards(self):
        (self.source/"level.dat").write_bytes(self.recovery_level(90))
        older=self.source/"level.dat_old"
        ref=backup.describe(self.source,source=True)
        for change in (dict(tick=91),dict(tick=-1),dict(seed=11),dict(version=12),
                       dict(owner=str(uuid.UUID(int=1))),dict(paid=True)):
            with self.subTest(change=change):
                raw=self.recovery_level(**({"tick":30}|change))
                older.write_bytes(raw)
                with self.assertRaises(ValueError):preflight.inspect_level_recovery(self.source,ref)
                self.assertEqual(raw,older.read_bytes())
        older.write_bytes(self.recovery_level(90,owner=None))
        self.assertFalse(preflight.inspect_level_recovery(self.source,ref)["previous_integrated"])
        older.unlink()
        with self.assertRaisesRegex(ValueError,"Missing previous"):
            preflight.inspect_level_recovery(self.source,backup.describe(self.source,source=True))

    def test_empty_inventory_requires_a_known_list_type(self):
        fields=player_fields()
        start=fields.index(bytes([9])+text("Inventory"))
        stop=fields.index(bytes([10])+text("neoforge:attachments"))
        for kind in (0,10,1,3,8,255):
            with self.subTest(element=kind):
                data=fields[:start]+field(9,"Inventory",struct.pack(">Bi",kind,0))+fields[stop:]
                self.strict_fixture(data)
                (self.source/PLAYER).write_bytes(nbt(data))
                ref=backup.describe(self.source,source=True)
                if kind in (0,10):
                    self.assertTrue(preflight.inspect_players(self.source,ref)["integrated_pair_checked"])
                else:
                    with self.assertRaises(ValueError):
                        preflight.inspect_players(self.source,ref)
                self.assertEqual(ref,backup.describe(self.source,source=True))

    def test_invalid_players_never_repaired(self):
        for fields in (player_fields(duplicates=True), player_fields(xp=float("nan")),
                       player_fields(xp=-1), player_fields(paid=True), player_fields(independent=True)):
            with self.subTest(fields=fields[:16]):
                path = self.source / PLAYER
                data = nbt(fields)
                path.write_bytes(data)
                with self.assertRaises(ValueError):
                    preflight.player_record(preflight.read_nbt(path))
                self.assertEqual(data, path.read_bytes())

    def test_independent_rollback_after_damage_to_disposable_working_copy(self):
        original = backup.describe(self.source)
        self.rehearse()
        working = self.root / "failed-trial"
        shutil.copytree(self.archive / "world", working)
        (working / PLAYER).write_bytes(b"interrupted")
        with self.assertRaises(ValueError):
            preflight.check(self.source, self.archive, working, PROFILE, self.pin)
        unchanged = [backup.describe(p) for p in (self.archive, self.restored)]
        result = self.cli()
        self.assertEqual(0, result.returncode, result.stderr)
        report = json.loads(result.stdout)
        self.assertEqual("preservation_bytes_verified", report["status"])
        self.assertEqual(5, report["power_header"]["authority_schema"])
        self.assertEqual(1, report["player_file_count"])
        for key in ("migration_authorized", "restore_authorized", "profile_switch_authorized",
                    "native_compatibility_verified"):
            self.assertIs(report[key], False)
        self.assertEqual(original, backup.describe(self.source))
        self.assertEqual(unchanged, [backup.describe(p) for p in (self.archive, self.restored)])
        self.assertEqual(b"interrupted", (working / PLAYER).read_bytes())

    def test_unmarked_requires_explicit_expectation_and_does_not_infer_legacy(self):
        (self.source / MARKER).unlink()
        self.rehearse()
        with self.assertRaises(ValueError):
            self.check()
        self.assertIsNone(self.check(LEGACY)["release_marker"])
        self.assertFalse((self.source / MARKER).exists())

    def test_integrated_only_exact_primary_and_recovery(self):
        (self.source / PLAYER).unlink()
        (self.source / (PLAYER + "_old")).unlink()
        (self.source / "level.dat").write_bytes(level(embedded=True))
        (self.source / (MARKER + "_old")).write_bytes(marker())
        (self.source / (POLICY + "_old")).write_bytes(policy())
        self.rehearse()
        self.assertTrue(self.check()["integrated_player"])
        self.assertEqual(0, self.check()["player_file_count"])

    def test_wrong_or_new_profile_and_apply_flag_refused(self):
        self.rehearse()
        for value in (LEGACY, "legacy", "alpha2-age-of-monarchs-v1", PROFILE + " "):
            with self.assertRaises(ValueError):
                self.check(value)
        self.assertEqual(2, self.cli("--apply").returncode)

    def test_recovery_only_marker_never_counts_as_unmarked(self):
        (self.source / MARKER).rename(self.source / (MARKER + "_old"))
        self.rehearse()
        for value in (PROFILE, LEGACY):
            with self.assertRaises(ValueError):
                self.check(value)

    def test_invalid_envelopes_block_even_when_all_copies_match(self):
        wrong = marker("alpha2-age-of-monarchs-v1")
        for index, (name, payload) in enumerate((
                ("level.dat", level(3956)), ("level.dat", None), (PLAYER, None), (POLICY, None),
                (MARKER, wrong), (MARKER, marker(schema=field(1, "schema", b"\1"))),
                (MARKER, marker(extra=number("schema", 1))), (MARKER, marker(extra=number("future", 0))),
                (MARKER, marker(schema=number("schema", 2))), (MARKER, marker()[:-3]),
                (MARKER + "_old", wrong), (POLICY, policy(2)), (POLICY, policy(ledger=6)),
                (POLICY, policy(additional=number("shared_progression_version", 1))),
                (POLICY, policy(additional=number("sans_ranged_version", 1))),
                (POLICY, policy(additional=compound("independent_monarch_evidence_v1", b""))),
                (POLICY + "_old", policy(additional=number("independent_monarch_evidence_v1", 0))),
                (POLICY, policy(settings=True)), (POLICY + "_old", policy(99)))):
            with self.subTest(index=index, name=name):
                stage = self.root / str(index)
                source, archive, restored = (stage / n for n in ("source", "backup", "restore"))
                shutil.copytree(self.source, source)
                if payload is None:
                    (source / name).unlink()
                else:
                    (source / name).write_bytes(payload)
                backup.create(source, archive)
                shutil.copytree(archive / "world", restored)
                pin = backup.digest(archive / "manifest.json")["sha256"]
                with self.assertRaises((ValueError, EOFError, OSError)):
                    preflight.check(source, archive, restored, PROFILE, pin)

    def test_every_file_and_empty_directory_preserved(self):
        self.rehearse()
        for file in self.restored.rglob("*"):
            if file.is_file():
                with self.subTest(file=file.name):
                    content = file.read_bytes()
                    file.write_bytes(content + b"!")
                    with self.assertRaises(ValueError):
                        self.check()
                    file.write_bytes(content)
        (self.restored / "empty").rmdir()
        with self.assertRaises(ValueError):
            self.check()

    def test_rollback_with_active_or_stale_session_lock_refused(self):
        self.rehearse()
        (self.restored / "session.lock").write_bytes(b"lock")
        with self.assertRaises(ValueError):
            self.check()

    def test_stale_pin_and_bool_schema_rejected(self):
        self.rehearse()
        record = json.loads(self.manifest.read_bytes())
        record["schema"] = True
        self.manifest.write_text(json.dumps(record, sort_keys=True, indent=2) + "\n", encoding="utf-8")
        with self.assertRaisesRegex(ValueError, "pin"):
            self.check()
        self.pin = backup.digest(self.manifest)["sha256"]
        with self.assertRaisesRegex(ValueError, "Noncanonical"):
            self.check()

    def test_held_source_lock_refused_without_writes(self):
        self.rehearse()
        with backup.world_lock(self.source):
            result = self.cli()
        self.assertEqual(1, result.returncode)
        self.assertEqual("", result.stdout)
        self.assertIn("session lock unavailable", json.loads(result.stderr)["reason"])

    def test_restore_cannot_alias_source_archive_or_hard_link(self):
        self.rehearse()
        for path in (self.archive / "world", self.source):
            with self.assertRaises(ValueError):
                preflight.check(self.source, self.archive, path, PROFILE, self.pin)
        target = self.restored / PLAYER
        target.unlink()
        target.hardlink_to(self.source / PLAYER)
        with self.assertRaisesRegex(ValueError, "hard links"):
            self.check()

    def test_original_change_during_read_refused(self):
        self.rehearse()
        original = preflight.headers

        def changed(*args):
            result = original(*args)
            (self.source / PLAYER).write_bytes(b"external")
            return result

        with patch.object(preflight, "headers", side_effect=changed):
            with self.assertRaisesRegex(ValueError, "Changed"):
                self.check()

    def test_simulated_windows_reparse_parent_refused_before_lock(self):
        self.rehearse()
        real = Path.lstat

        def reparse(path):
            info = real(path)
            if path == self.root:
                return SimpleNamespace(st_mode=info.st_mode, st_file_attributes=0x400)
            return info

        with patch.object(Path, "lstat", reparse), patch.object(backup, "world_lock") as lock:
            with self.assertRaisesRegex(backup.BackupError, "reparse"):
                self.check()
            lock.assert_not_called()

    def test_link_substitution_with_identical_bytes_during_observation_blocked(self):
        self.rehearse()
        original = preflight.headers

        def linked(*args):
            result = original(*args)
            target = self.restored / PLAYER
            target.unlink()
            target.hardlink_to(self.archive / "world" / PLAYER)
            return result

        with patch.object(preflight, "headers", side_effect=linked):
            with self.assertRaisesRegex(ValueError, "hard links"):
                self.check()

    def test_orphan_offline_player_refused_even_with_embedded_owner(self):
        (self.source / "level.dat").write_bytes(level(embedded=True))
        (self.source / PLAYER).unlink()
        self.rehearse()
        with self.assertRaisesRegex(ValueError, "orphan player"):
            self.check()

    def test_rewritten_backup_and_rebased_copies_do_not_match_original_pin(self):
        self.rehearse()
        for root in (self.source, self.archive / "world", self.restored):
            (root / PLAYER).write_bytes(b"rebased")
        replacement = backup.describe(self.archive / "world")
        self.manifest.write_text(json.dumps(replacement, sort_keys=True, indent=2) + "\n", encoding="utf-8")
        self.assertEqual(backup.verify(self.archive), replacement)
        with self.assertRaisesRegex(ValueError, "pin"):
            self.check()


if __name__ == "__main__":
    unittest.main()
