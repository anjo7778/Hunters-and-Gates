"""Parser denial cases, never substituted for native furniture gameplay."""
import copy,hashlib,importlib.util,json,tempfile,unittest
from pathlib import Path
S=importlib.util.spec_from_file_location('furniture',Path(__file__).parents[1]/'tools/verify_city_furniture_native.py');M=importlib.util.module_from_spec(S);S.loader.exec_module(M)
class FurnitureEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup);self.root=Path(self.tmp.name);self.result=self.root/'result.json'
        self.data=dict(schema=1,status='passed',native_stop_completed=True,mode='fresh',source='a'*40,elapsed_ms=20000,selected_chunk=[2,3],checks=[
            dict(name='actual_pinned_native_furniture_and_resolved_pools',mod_version='3.4.1',binary_sha256=M.PIN,configuration='b'*64,pools={'cityworld:furniture/p'+str(i):1 for i in range(8)}),
            dict(name='actual_generated_native_house_furniture',chunk=[2,3],native_type='HouseLot',materials={'mcwfurnitures:chair':1,'mcwfurnitures:drawer':1,'mcwfurnitures:table':1},storage=[35,65,50],chair=[36,65,50]),
            dict(name='actual_native_storage_menu_conserves_items',storage=[35,65,50],stored_bread_before=0,stored_bread_after=6,player_bread_after=0,complete_items_and_components_conserved=True,native_menu='net.minecraft.world.inventory.ChestMenu'),
            dict(name='actual_native_seating_and_ordinary_dismount_cleanup',chair=[36,65,50],seat_uuid='550e8400-e29b-41d4-a716-446655440000',empty_seat_removed=True,observed_seated_ticks=5,cleanup_ticks=1)])
    def verify(self,reopen=False,original=None):self.result.write_text(json.dumps(self.data));return M.verify(self.result,'a'*40,reopen,original)
    def test_complete_parser_example(self):self.verify()
    def test_no_stale_or_partial_shutdown_acceptance(self):
        for key,val in [('source','c'*40),('status','awaiting_native_stop'),('native_stop_completed',False),('elapsed_ms',180001)]:
            old=self.data[key];self.data[key]=val
            with self.assertRaises(ValueError):self.verify()
            self.data[key]=old
    def test_original_binary_and_native_pools_required(self):
        old=copy.deepcopy(self.data['checks'][0])
        for key,val in [('binary_sha256','0'*64),('mod_version','3.0'),('pools',{})]:
            self.data['checks'][0][key]=val
            with self.assertRaises(ValueError):self.verify()
            self.data['checks'][0]=copy.deepcopy(old)
    def test_missing_duplicate_or_metadata_only_house_denied(self):
        original=copy.deepcopy(self.data)
        for mutation in ['duplicate','missing','vanilla','wrong_position']:
            self.data=copy.deepcopy(original)
            if mutation=='duplicate':self.data['checks'][2]=self.data['checks'][1]
            if mutation=='missing':self.data['checks'].pop()
            if mutation=='vanilla':self.data['checks'][1]['materials']={'minecraft:oak_stairs':10}
            if mutation=='wrong_position':self.data['checks'][1]['storage']=[100,65,50]
            with self.assertRaises(ValueError):self.verify()
    def test_items_components_and_actual_menu_must_conserve(self):
        original=copy.deepcopy(self.data['checks'][2])
        for key,val in [('stored_bread_after',7),('player_bread_after',6),('complete_items_and_components_conserved',False),('native_menu','net.minecraft.world.inventory.InventoryMenu')]:
            self.data['checks'][2][key]=val
            with self.assertRaises(ValueError):self.verify()
            self.data['checks'][2]=copy.deepcopy(original)
    def test_seat_needs_actual_native_identity_ticks_and_cleanup(self):
        original=copy.deepcopy(self.data['checks'][3])
        for key,val in [('seat_uuid','fake'),('observed_seated_ticks',0),('cleanup_ticks',41),('empty_seat_removed',False)]:
            self.data['checks'][3][key]=val
            with self.assertRaises(ValueError):self.verify()
            self.data['checks'][3]=copy.deepcopy(original)
    def reopen(self):
        self.verify();old=self.root/'original.json';old.write_bytes(self.result.read_bytes());self.data['mode']='reopen';self.data['previous_result_sha256']=hashlib.sha256(old.read_bytes()).hexdigest();c=self.data['checks'][2];c['name']='actual_native_storage_inventory_survives_reopen';c['stored_bread_before']=6;self.data['checks'][3]['seat_uuid']='550e8400-e29b-41d4-a716-446655440001';return old
    def test_real_reopen_must_preserve_native_items_and_original_report(self):
        old=self.reopen();self.verify(True,old);self.data['checks'][2]['stored_bread_before']=5
        with self.assertRaises(ValueError):self.verify(True,old)
    def test_reopen_cannot_reuse_old_seat_or_substitute_original_bytes(self):
        old=self.reopen();self.data['checks'][3]['seat_uuid']='550e8400-e29b-41d4-a716-446655440000'
        with self.assertRaises(ValueError):self.verify(True,old)
        self.data['checks'][3]['seat_uuid']='550e8400-e29b-41d4-a716-446655440001';old.write_bytes(old.read_bytes()+b' ')
        with self.assertRaises(ValueError):self.verify(True,old)
if __name__=='__main__':unittest.main()
