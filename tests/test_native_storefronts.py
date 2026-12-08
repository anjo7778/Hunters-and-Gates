"""Checker rejection controls; these synthetic reports are not native evidence."""
from copy import deepcopy
import json
from pathlib import Path
import sys
import tempfile
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "tools"))
import verify_native_storefronts as proof
from verify_native_parking_commission import NbtTag


def fixture():
    ids = ["native-storefront/"+c*64 for c in "ab"]
    observations = {"initial_capital": 1_000_000, "catalogue_facilities": 4,
                    "purchase": {"item": "minecraft:bread", "quantity": 1, "cost": 4,
                    "wallet_before": 100, "wallet_after": 96, "stock_before": 16, "stock_after": 15,
                    "city_gold_before": 1_000_000, "city_gold_after": 1_000_004}}
    rows = {}
    for index, phase in enumerate(("fresh", "reopen")):
        row = {"schema": 1, "source": "a"*40, "status": "passed", "phase": phase, "storefront_only": False,
               "session": f"00000000-0000-4000-8000-{index+1:012d}", "process_id": 100+index,
               "observed_utc": f"2026-12-08T19:0{index}:00Z", "infrastructure": "d"*64,
               "infrastructure_primary_sha256": "e"*64, "chunks": [[x,z] for z in range(7) for x in range(7)],
               "store_ids": ids, "checks": sorted(proof.FRESH | {"original_parking_endpoints_and_readiness_unchanged"}) if phase == "fresh" else sorted(proof.REOPEN),
               "observations": deepcopy(observations) if phase == "fresh" else {"startup_city_sha256": proof.sha("{}")}}
        rows[phase] = row
    return rows


class ReportControls(unittest.TestCase):
    def run_reports(self, rows):
        with tempfile.TemporaryDirectory() as temp:
            directory = Path(temp)
            for phase,row in rows.items():
                path = directory/f"storefront-{phase}.json"
                path.write_text(json.dumps(row), encoding="utf-8")
                stopped = {"schema": 1, "status": "passed", "source": "a"*40, "session": row["session"],
                           "process_id": row["process_id"], "city_json": "{}", "report_sha256": proof.digest(path),
                           "owners_sha256": {name:"b"*64 for name in proof.OWNERS}}
                (directory/f"storefront-{phase}-stopped.json").write_text(json.dumps(stopped), encoding="utf-8")
            return proof.reports(directory,"a"*40,False)

    def test_complete_checker_fixture_is_accepted(self):
        self.assertEqual({"fresh","reopen"},set(self.run_reports(fixture())))

    def test_missing_live_command_case_is_rejected(self):
        rows=fixture();rows["fresh"]["checks"].remove("actual_dedicated_permission_four_commands")
        with self.assertRaises(ValueError): self.run_reports(rows)

    def test_same_process_reopen_is_rejected(self):
        rows=fixture();rows["reopen"]["process_id"]=rows["fresh"]["process_id"]
        with self.assertRaises(ValueError): self.run_reports(rows)

    def test_missing_stock_or_payment_is_rejected(self):
        for field in ("wallet_after","stock_after","city_gold_after"):
            rows=fixture();rows["fresh"]["observations"]["purchase"][field]+=1
            with self.subTest(field=field),self.assertRaises(ValueError): self.run_reports(rows)

    def test_substituted_source_or_world_is_rejected(self):
        for field,value in (("source","b"*40),("infrastructure","f"*64),("infrastructure_primary_sha256","f"*64),
                            ("storefront_only",True),("store_ids",["native-storefront/"+"c"*64]*2)):
            rows=fixture();rows["reopen"][field]=value
            with self.subTest(field=field),self.assertRaises(ValueError): self.run_reports(rows)

    def test_reseeded_startup_city_is_rejected(self):
        rows=fixture();rows["reopen"]["observations"]["startup_city_sha256"]="f"*64
        with self.assertRaises(ValueError): self.run_reports(rows)


def endpoint():
    def col(x,height=1120):
        return {"x":NbtTag(3,x),"z":NbtTag(3,8),"surface16":NbtTag(3,height),"physical":NbtTag(8,"e"*64)}
    return {"provider":NbtTag(8,"d"*64),"lot":NbtTag(8,"huntersgates:cityworld/minecraft:overworld/9/lot/3/0"),
            "district":NbtTag(8,"native/district/0/0"),"chunk_x":NbtTag(3,3),"chunk_z":NbtTag(3,0),"hint":NbtTag(3,69),
            "country":NbtTag(3,0),"city":NbtTag(3,0),"scale":NbtTag(8,"CORNER_SHOP"),"trade":NbtTag(8,"GREENGROCER"),
            "door":NbtTag(4,((8+20037509)*40075018+50+20037509)*11472+70+640),"outward":NbtTag(8,"WEST"),"facade":NbtTag(8,"e"*64),
            "inside":NbtTag(10,col(51)),"connector":NbtTag(9,[NbtTag(10,col(x)) for x in (49,48,47)]),
            "commissioner":NbtTag(8,"00000000-0000-4000-8000-000000000001"),"committed":NbtTag(1,1)}


class OriginalReceiptControls(unittest.TestCase):
    def test_pinned_tellus_encoding_is_not_misread_as_vanilla(self):
        self.assertEqual((-533,71,814),proof.tellus_position(9212430999046935591))
        row=endpoint();row["door"]=NbtTag(4,(50<<38)|(8<<12)|70)
        with self.assertRaises(ValueError): proof.storefront(row,"d"*64)

    def test_stable_id_is_bound_to_original_provider_and_lot(self):
        row=endpoint();read=proof.storefront(row,"d"*64)
        lot=row["lot"].value
        self.assertEqual("native-storefront/"+proof.sha("d"*64+f"\n{len(lot)}:{lot}"),read["id"])
        self.assertIn("|west|",read["canonical"],"Java Direction.toString uses the lowercase serialized name")

    def test_prepared_or_unknown_receipt_cannot_be_claimed_as_committed(self):
        for field,value in (("committed",NbtTag(1,0)),("unreviewed",NbtTag(1,1)),("provider",NbtTag(8,"f"*64))):
            row=endpoint();row[field]=value
            with self.subTest(field=field),self.assertRaises(ValueError): proof.storefront(row,"d"*64)

    def test_disconnected_or_steep_native_connector_is_rejected(self):
        for field,value in (("x",NbtTag(3,46)),("surface16",NbtTag(3,1103))):
            row=endpoint();row["connector"].value[-1].value[field]=value
            with self.subTest(field=field),self.assertRaises(ValueError): proof.storefront(row,"d"*64)


if __name__ == "__main__":
    unittest.main()
