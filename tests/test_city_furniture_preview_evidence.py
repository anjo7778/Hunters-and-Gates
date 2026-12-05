"""Parser denial controls only; synthetic rows are never rendered/native evidence."""
import copy,sys,unittest
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_city_provider_preview import verify_native_furnishings
class NativeFurniturePreviewControls(unittest.TestCase):
    def evidence(self):
        blocks={'mcwfurnitures:blue_couch':3,'mcwfurnitures:oak_chair':4,'mcwfurnitures:oak_drawer':1}
        items=[{'position':[10,65,7],'contact':[10.5,65.5,7.5],'block':'mcwfurnitures:blue_couch'},{'position':[11,65,7],'contact':[11.5,65.5,7.5],'block':'mcwfurnitures:oak_chair'},{'position':[12,65,8],'contact':[12.5,65.5,8.5],'block':'mcwfurnitures:oak_drawer'}]
        interior={'visible_items':items,'step':'observed native furniture interior','native_type':'HouseLot','chunk':[0,0],'blocks':blocks,'camera_foot':[7.5,65,7.5],'visible_furniture':[10,65,7],'visible_block':'mcwfurnitures:blue_couch'}
        reopen=copy.deepcopy(interior);reopen['step']='observed reopened native furniture interior'
        return {'checks':[
            {'step':'observed pinned native furniture preview profile','version':'3.4.1','binary_sha256':'819fda8059b210e9de8b9275c8b8e0d931054af5a5ad47771c72d9fd4ab85e88','configuration':'a'*64,'pools':{'cityworld:furniture/'+str(i):2 for i in range(8)}},interior,reopen,
            {'step':'observed native residence bounds','schematic':'','nominal_street_y':64,'minimum_surface_y':65,'maximum_surface_y':74,'scan_min_y':65,'scan_max_y':81,'full_footprint_chunks':1,'footprint_columns':256,'footprint_chunks':[[0,0]]},
            {'step':'observed native residential facade','schematic':'','native_hit':[0,68,7],'hit_block':'minecraft:oak_planks','camera_foot':[-20.5,65,7.5],'look':[1,68,7]}],
            'frames':[{'name':'residential-interior','player_position':[7.5,65,7.5],'camera_position':[7.5,66.62,7.5],'native_furniture_views':items,'native_camera_yaw':-90,'native_camera_pitch':20,'native_fov':70},{'name':'residential-street','player_position':[-20.5,65,7.5]}]}
    def test_complete_separate_contract(self):verify_native_furnishings(self.evidence())
    def test_other_binary_or_unresolved_pools_denied(self):
        for k,v in [('version','3.4.0'),('binary_sha256','0'*64),('configuration','x'*64),('pools',{})]:
            d=self.evidence();d['checks'][0][k]=v
            with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_vanilla_or_metadata_only_furniture_denied(self):
        for k,v in [('native_type','ClipboardLot'),('blocks',{'minecraft:bed':16}),('visible_block','minecraft:bed'),('visible_furniture',[30,65,7])]:
            d=self.evidence();d['checks'][1][k]=v
            with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_saved_furniture_cannot_change(self):
        d=self.evidence();d['checks'][2]['blocks']['mcwfurnitures:blue_couch']=4
        with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_missing_or_duplicate_reopen_denied(self):
        for mode in [0,1]:
            d=self.evidence()
            if mode:d['checks'].append(copy.deepcopy(d['checks'][2]))
            else:d['checks'].pop(2)
            with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_wrong_frame_camera_or_foreground_denied(self):
        d=self.evidence();d['frames'][0]['player_position'][0]+=10
        with self.assertRaises(ValueError):verify_native_furnishings(d)
        d=self.evidence();d['checks'][4]['hit_block']='minecraft:oak_leaves'
        with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_partial_house_or_original_schematic_substitution_denied(self):
        d=self.evidence();d['checks'][3]['footprint_chunks']=[[1,0]]
        with self.assertRaises(ValueError):verify_native_furnishings(d)
        d=self.evidence();d['requested_architecture_building']='hg_terraced_row_homes_01'
        with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_an_old_top_down_closeup_cannot_substitute(self):
        for k,v in [('native_camera_pitch',46),('native_fov',40),('native_camera_yaw',90)]:
            d=self.evidence();d['frames'][0][k]=v
            with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_actual_client_must_observe_three_distinct_native_items(self):
        d=self.evidence();d['frames'][0]['native_furniture_views']=d['frames'][0]['native_furniture_views'][:2]
        with self.assertRaises(ValueError):verify_native_furnishings(d)
        d=self.evidence();d['frames'][0]['native_furniture_views'][0]['block']='minecraft:chest'
        with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_unobserved_client_or_duplicated_geometry_is_denied(self):
        d=self.evidence();d['frames'][0]['native_furniture_views']=copy.deepcopy(d['frames'][0]['native_furniture_views']);d['frames'][0]['native_furniture_views'][0]['position']=[30,65,7]
        with self.assertRaises(ValueError):verify_native_furnishings(d)
        d=self.evidence();d['frames'][0]['native_furniture_views'][0]['position']=[11,65,7]
        with self.assertRaises(ValueError):verify_native_furnishings(d)
    def test_missing_or_nonphysical_collision_contact_is_denied(self):
        for value in [None,[float('nan'),65,7],[10.5,70,7.5],[5,65,7.5]]:
            d=self.evidence();d['frames'][0]['native_furniture_views'][0]['contact']=value
            with self.assertRaises(ValueError):verify_native_furnishings(d)
if __name__=='__main__':unittest.main()
