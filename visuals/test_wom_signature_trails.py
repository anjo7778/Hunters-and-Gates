import copy
import unittest
import generate_wom_signature_trails as sig


class SignatureTests(unittest.TestCase):
    def test_only_texture_path_changes(self):
        for m,(_,original,fields,_) in sig.REVIEWED.items():
            source={k:{"native":"fixture"} for k in fields if k!="trail"}
            source["trail"]={"begin_pos":[0,0,-.2],"end_pos":[0,0,-2],
              "color":[90,100,110],"lifetime":6,"interpolations":24,
              "texture_path":original,"particle_type":"epicfight:swing_trail"}
            saved=copy.deepcopy(source)
            result=sig.rewrite(m,source,original)
            self.assertEqual(saved,source)
            self.assertNotEqual(result["trail"]["texture_path"],original)
            result["trail"]["texture_path"]=original
            self.assertEqual(result,saved)
            source["unexpected"]=True
            with self.assertRaises(ValueError):sig.rewrite(m,source,original)

if __name__=="__main__":unittest.main()
