"""Synthetic receipt-parser contracts only; these do not replace native Minecraft proof."""
from pathlib import Path
import hashlib, importlib.util, json, tempfile, unittest
spec=importlib.util.spec_from_file_location("facility_verifier",Path(__file__).resolve().parents[1]/"tools/verify_city_facility_native.py")
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class FacilityEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup);self.root=Path(self.temp.name)
        self.sites=self.root/"sites.json";self.result=self.root/"result.json"
        self.sites.write_text(json.dumps({"minecraft:overworld":[{"x":261,"z":258,"radius":8,"ground":71,"margin":2,"paved":False}],"minecraft:the_end":[{"x":1_000_000,"z":-1_000_000,"radius":1,"ground":300,"margin":2,"paved":False}]}))
    def sample(self,reopen=False):
        sha=hashlib.sha256(self.sites.read_bytes()).hexdigest();fingerprint="b"*64
        records={name:{"name":name} for name in (module.REOPEN if reopen else module.FRESH)}
        records["native_generated_facility_ground_and_collision_clearance"].update(actual_full_chunks=9,sampled_columns=9,clear_blocks=432,noncolliding_nonair_blocks=5,ground_y=71,clear_top_y=119)
        if reopen:
            records["native_reservation_survives_real_server_reopen"]["native_sites_sha256"]=sha
            records["provider_binding_survives_real_server_reopen"]["configuration"]=fingerprint
        else:
            records["fresh_native_facility_reserved_before_generation"].update(center=[261,258],radius=8,cold_chunks=441,ground_y=71,clear_top_y=119,clearance=32)
            records["reservation_is_not_facility_completion"]["configuration"]=fingerprint
        return {"schema":1,"status":"passed","source":"expected","mode":"reopen" if reopen else "fresh","elapsed_ms":60_000,"configuration":fingerprint,"native_sites_sha256":sha,
                "request":{"facility":"f/0/0/airport/0","min_x":4096,"min_z":4096,"max_x":4287,"max_z":4191,"ground_y":71,"clear_top_y":119,"clearance":32},"checks":list(records.values())}
    def verify(self,data,reopen=False):
        self.result.write_text(json.dumps(data));return module.verify(self.result,"expected",self.sites,reopen)
    def test_complete_native_fresh_and_reopen_contracts(self):
        self.assertEqual(9,len(self.verify(self.sample())["checks"]))
        self.assertEqual(4,len(self.verify(self.sample(True),True)["checks"]))
    def test_failed_or_stale_result_cannot_pass(self):
        for key,value in (("status","failed"),("source","old"),("mode","other"),("elapsed_ms",181_000)):
            data=self.sample();data[key]=value
            with self.assertRaises(ValueError):self.verify(data)
    def test_missing_or_duplicate_case_cannot_pass(self):
        data=self.sample();data["checks"].pop()
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample();data["checks"][-1]=data["checks"][0]
        with self.assertRaises(ValueError):self.verify(data)
    def test_changed_actual_native_bytes_cannot_pass(self):
        data=self.sample();self.sites.write_text("{}")
        with self.assertRaises(ValueError):self.verify(data)
    def test_zero_physical_measurements_cannot_pass(self):
        for key,value in (("actual_full_chunks",0),("sampled_columns",0),("clear_blocks",0),("ground_y",72)):
            data=self.sample();next(x for x in data["checks"] if x["name"]=="native_generated_facility_ground_and_collision_clearance")[key]=value
            with self.assertRaises(ValueError):self.verify(data)
    def test_smaller_clearance_or_fabricated_reopen_identity_cannot_pass(self):
        data=self.sample();data["request"]["clearance"]=0
        with self.assertRaises(ValueError):self.verify(data)
        data=self.sample(True);next(x for x in data["checks"] if x["name"]=="provider_binding_survives_real_server_reopen")["configuration"]="c"*64
        with self.assertRaises(ValueError):self.verify(data,True)
if __name__=="__main__":unittest.main()
