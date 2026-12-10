"""Synthetic census controls only; no original blocks, excavation or production claim."""
from pathlib import Path
import copy,json,sys,unittest
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_native_natural_census as gate
from test_native_natural_census import original
def quarry():
    value=json.loads(original(10,20));value.update(schema=2,policy=gate.QUARRY_POLICY,live=7,cells=[{'x':2,'y':66,'z':2,'block':'minecraft:iron_ore'},{'x':3,'y':66,'z':2,'block':'minecraft:stone'},{'x':2,'y':67,'z':2,'block':'minecraft:dirt'}]);return value
class OriginalQuarryCensusControls(unittest.TestCase):
    def saved(self,value):
        palette=[];data=[0]*256
        for cell in value['cells']:
            if cell['block'] not in palette:palette.append(cell['block'])
            index=((cell['y']&15)<<8)|(cell['z']<<4)|cell['x'];data[index//16]|=palette.index(cell['block'])<<((index%16)*4)
        return {'sections':[{'Y':4,'block_states':{'palette':[{'Name':p} for p in palette],'data':data}}]}
    def test_original_native_quarry_cells_must_match_actual_saved_palette_and_retired_soil_is_not_credit(self):
        value=quarry();row={'initial_census':json.dumps(value),'final_census':json.dumps(value)};stored=self.saved(value)
        self.assertEqual({'faces':1,'resource_cells':2,'soil_cells':1},gate.original_quarry(row,stored))
        changed=copy.deepcopy(stored);changed['sections'][0]['block_states']['palette'][2]['Name']='minecraft:stone'
        with self.assertRaises(ValueError):gate.original_quarry(row,changed)
        value['live']=3;row['final_census']=json.dumps(value)
        self.assertEqual({'faces':1,'resource_cells':2,'soil_cells':0},gate.original_quarry(row,stored),'A restored retired soil block grants no new quarry credit')
        value['live']=7;row['initial_census']=row['final_census'];row['final_census']=json.dumps(value)
        with self.assertRaises(ValueError):gate.original_quarry(row,stored)

    def test_new_finite_face_preserves_immutable_identity_after_depletion(self):
        value=quarry();_,before=gate.census(json.dumps(value));value['live']=3;decoded,after=gate.census(json.dumps(value));self.assertEqual(before,after);self.assertEqual(decoded['live'],3)
    def test_old_original_census_never_acquires_soil_authority(self):
        old=json.loads(original(10,20));_,old_hash=gate.census(json.dumps(old));old['cells'][0]['block']='minecraft:dirt'
        with self.assertRaises(ValueError):gate.census(json.dumps(old))
        new=quarry();new.update(schema=1,policy=gate.POLICY)
        with self.assertRaises(ValueError):gate.census(json.dumps(new))
        self.assertEqual(gate.census(original(10,20))[1],old_hash)
    def test_future_mixed_broader_deeper_empty_unrelated_and_expanded_authority_is_rejected(self):
        edits=[lambda r:r.update(schema=3),lambda r:r.update(schema=1),lambda r:r.update(policy=gate.POLICY),lambda r:r['cells'][1].update(x=4),lambda r:r['cells'][1].update(z=4),lambda r:r['cells'][-1].update(y=74),lambda r:r.update(cells=[],live=0),lambda r:[c.update(block='minecraft:dirt') for c in r['cells']],lambda r:r['cells'][0].update(block='minecraft:diamond_ore'),lambda r:r.update(live=8),lambda r:r['cells'].extend(copy.deepcopy(r['cells'])*11)]
        for edit in edits:
            value=quarry();edit(value)
            with self.subTest(edit=edit),self.assertRaises(ValueError):gate.census(json.dumps(value))
if __name__=='__main__':unittest.main()
