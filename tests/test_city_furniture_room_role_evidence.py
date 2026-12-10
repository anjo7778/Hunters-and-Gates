"""Parser controls only; never native generation or visual acceptance."""
import copy,hashlib,json,sys,tempfile,unittest
from pathlib import Path
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
from verify_city_furniture_palette import verify,PIN
ROOT=Path(__file__).resolve().parents[1]
SOURCE='a'*40
class NativeRoomRoleEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup);self.base=Path(self.tmp.name)
        self.manifest=json.loads((ROOT/'addon/src/cityFurnishingsRooms/resources/data/huntersgates_city_architecture/furniture-palette.json').read_text())
        self.observation={'name':'actual_pinned_native_furniture_and_resolved_pools','furniture_palette':'neutral_2','binary_sha256':PIN,
            'pools':{'cityworld:furniture/'+k:len(v) for k,v in self.manifest['pools'].items()},'room_role_adapter':'0.1.1','room_role_pools':{'living_table':2,'accent_table':2}}
        self.generated={'name':'actual_generated_native_house_furniture','materials':{'mcwfurnitures:oak_coffee_table':1,'mcwfurnitures:oak_end_table':1,'mcwfurnitures:gray_couch':4}}
        self.data={'source':SOURCE,'status':'passed','native_stop_completed':True,'checks':[self.observation,self.generated]}
    def check(self):
        manifest=self.base/'manifest.json';manifest.write_text(json.dumps(self.manifest));self.observation['palette_resource_sha256']=hashlib.sha256(manifest.read_bytes()).hexdigest()
        result=self.base/'result.json';result.write_text(json.dumps(self.data));return verify(result,manifest,SOURCE,'neutral_2')
    def test_native_role_identity_still_requires_original_gameplay_reader(self):
        d=self.check();self.assertEqual(4,d['native_role_entries']);self.assertTrue(d['original_native_or_preview_reader_still_required'])
    def test_missing_adapter_is_denied(self):
        self.observation.pop('room_role_adapter')
        with self.assertRaises(ValueError):self.check()
    def test_wrong_actual_role_membership_count_is_denied(self):
        self.observation['room_role_pools']['living_table']=1
        with self.assertRaises(ValueError):self.check()
    def test_boolean_role_count_is_not_an_integer_receipt(self):
        self.observation['room_role_pools']['living_table']=True
        with self.assertRaises(ValueError):self.check()
    def test_duplicate_declared_roles_are_denied(self):
        self.manifest['native_roles']['living_table']*=2
        with self.assertRaises(ValueError):self.check()
    def test_unknown_declared_role_is_denied(self):
        self.manifest['native_roles']['anything']=['mcwfurnitures:oak_table']
        with self.assertRaises(ValueError):self.check()
    def test_non_string_role_reference_is_cleanly_denied(self):
        self.manifest['native_roles']['living_table']=[{'block':'mcwfurnitures:oak_coffee_table'}]
        with self.assertRaises(ValueError):self.check()
    def test_resolved_roles_without_actual_native_placement_are_denied(self):
        self.generated['materials'].pop('mcwfurnitures:oak_coffee_table')
        with self.assertRaises(ValueError):self.check()
    def test_native_lamp_pool_cannot_select_arbitrary_vanilla_world_blocks(self):
        self.manifest['pools']['lamp']=['minecraft:lava']
        with self.assertRaises(ValueError):self.check()
    def test_old_adapter_cannot_claim_revised_room_layout(self):
        self.observation['room_role_adapter']='0.1.0'
        with self.assertRaises(ValueError):self.check()
    def client(self):
        self.data.update(status='PREVIEW_COMPLETE',architecture_mode='native_furnishings_1');self.observation['step']='observed pinned native furniture preview profile'
        items=[{'block':self.manifest['native_roles']['living_table'][0]},{'block':self.manifest['native_roles']['accent_table'][0]},{'block':'mcwfurnitures:gray_couch'}]
        self.data['checks'] += [{'step':'observed native furniture interior','visible_items':copy.deepcopy(items)},{'step':'observed reopened native furniture interior','visible_items':copy.deepcopy(items)}]
    def test_actual_client_must_show_both_roles_before_and_after_reopen(self):
        self.client();self.assertEqual('client',self.check()['kind'])
    def test_generic_three_types_cannot_replace_the_declared_role_proof(self):
        self.client();self.data['checks'][-1]['visible_items']=[{'block':'mcwfurnitures:oak_table'},{'block':'mcwfurnitures:oak_modern_chair'},{'block':'mcwfurnitures:gray_couch'}]
        with self.assertRaises(ValueError):self.check()
