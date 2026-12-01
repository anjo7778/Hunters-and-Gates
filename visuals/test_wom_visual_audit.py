import io
import json
import unittest
import zipfile
from generate_slr_compat_pack import dimensions
import audit_wom_visuals as audit


def archive(files):
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,"w") as z:
        for p,value in files.items():z.writestr(p,value)
    return zipfile.ZipFile(io.BytesIO(buf.getvalue()))


def skin(**updates):
    data={"color":[240,80,100],"begin_pos":[0,.1,-.1],"end_pos":[0,-.05,-.95],
          "lifetime":4,"interpolations":5,"texture_path":audit.GENERIC,
          "particle_type":"epicfight:swing_trail","block_light":7}
    data.update(updates)
    return {"trail":data}


class WomAuditTests(unittest.TestCase):
    def scan(self,values,missing=()):
        files={}
        for stem,obj in values.items():
            files["assets/wom/item_skins/"+stem+".json"]=json.dumps(obj)
            if stem not in missing:files["assets/wom/models/item/"+stem+".json"]="{}"
        with archive(files) as wom,archive({"assets/epicfight/textures/particle/swing_trail.png":b"test"}) as epic:
            return audit.scan(wom,epic)

    def test_safe_records_only_change_texture(self):
        report,chosen=self.scan({"satsujin":skin(),"moonless":skin(end_pos=[0,0,-2]),
                                 "other":skin(),"custom":skin(particle_type="wom:unique"),
                                 "unique":skin(texture_path="wom:textures/particle/original.png"),
                                 "nested":dict(skin(),force_vanilla_first_person=True)})
        self.assertEqual(report["selected_items"],["satsujin","moonless","other"])
        self.assertEqual(set(chosen),{"satsujin","moonless","other"})
        files,_,records=audit.catalog(chosen)
        self.assertEqual(len(files),8)
        self.assertEqual(files,audit.catalog(chosen)[0])
        for name,spec in chosen.items():
            record=records[name]
            replaced=json.loads(files[record["skin"]])["trail"]
            self.assertNotEqual(replaced.pop("texture_path"),spec["source"]["texture_path"])
            original=dict(spec["source"]);original.pop("texture_path")
            self.assertEqual(replaced,original)
            self.assertEqual(record["changed_fields"],["texture_path"])
            self.assertEqual(dimensions(files[record["texture"]]),(128,64))
            self.assertEqual(record["native_acceptance"],"pending")

    def test_refuse_unknown_metadata_and_geometry(self):
        report,chosen=self.scan({"no_model":skin(),"time":skin(start_time=.1),
                "huge":skin(end_pos=[0,0,-100]),"bad_light":skin(block_light=16),
                "bad_color":skin(color=[True,3,4]),"long":skin(lifetime=200),
                "short":skin(begin_pos=[0,0,0],end_pos=[0,0,0])},missing=("no_model",))
        self.assertFalse(chosen)
        self.assertTrue(all(not row["eligible"] for row in report["item_skins"]))
        with self.assertRaises(ValueError):audit.catalog(chosen)

    def test_bounded_selection_and_priority(self):
        records={"other_"+str(i):skin() for i in range(20)}
        records["satsujin"]=skin()
        report,chosen=self.scan(records)
        self.assertEqual(len(report["eligible_items"]),21)
        self.assertEqual(len(chosen),12)
        self.assertEqual(list(chosen)[0],"satsujin")

    def test_ambiguous_paths_refused(self):
        with archive({"assets/wom/item_skins/a.json":"{}","assets/wom/item_skins/A.json":"{}"}) as wom,archive({}) as epic:
            with self.assertRaises(ValueError):audit.scan(wom,epic)

    def test_original_masks_have_distinct_transparent_ribbons(self):
        self.assertEqual(len({audit.digest(audit.mask(i)) for i in range(3)}),3)
        for i in range(3):
            pixels=[audit.mask_pixel(i,x,y) for x in range(128) for y in range(64)]
            self.assertTrue(all(r==g==b and 0<=a<=255 for r,g,b,a in pixels))
            self.assertGreater(max(p[3] for p in pixels),150)
            self.assertLess(max(audit.mask_pixel(i,x,63)[3] for x in range(128)),20)


if __name__=="__main__":unittest.main()
