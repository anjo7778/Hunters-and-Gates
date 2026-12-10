"""Negative filesystem/NBT evidence controls, not native gameplay qualification."""
from pathlib import Path
from copy import deepcopy
import hashlib,json,sys,tempfile,unittest,zipfile
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import world_backup
import archive_progression_evidence as transfer
import verify_shared_progression_journey as gate
from test_native_parking_commission import nbt

class ProgressionBackupEvidenceTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name);world=self.root/'seed';world.mkdir()
        (world/'session.lock').write_bytes(b'lock');(world/'level.dat').write_bytes(b'level')
        (world/'empty').mkdir();(world/'data').mkdir();(world/'playerdata').mkdir()
        self.before={'data':(10,{'revision':(4,7),'unrelated':(8,'preserve original owner'),
                                'unknown':(10,{'nested':(8,'retain exact original')})})}
        self.after=deepcopy(self.before);self.after['data'][1].update(revision=(4,8),shared_progression_version=(3,1))
        (world/'data/huntersgates_world_powers.dat').write_bytes(nbt(self.before))
        self.host={'native_player_files':{'seed':{}}}
        for n in gate.LEVELS:
            name=gate.identity(n)+'.dat';raw=('original-player-'+str(n)).encode()
            (world/'playerdata'/name).write_bytes(raw)
            self.host['native_player_files']['seed'][name]=hashlib.sha256(raw).hexdigest()
        world_backup.create(world,self.root/'verified-backup')
        (self.root/'adopted-policy.dat').write_bytes(nbt(self.after))
        self.migration={'schema':1,'status':'ADOPTED_FOR_NEXT_START','previous_version':0,'target_version':1,
            'raw_player_or_npc_files_modified':False,
            'backup_manifest_sha256':world_backup.digest(self.root/'verified-backup/manifest.json')['sha256'],
            'policy_before_sha256':world_backup.digest(world/'data/huntersgates_world_powers.dat')['sha256'],
            'policy_after_sha256':world_backup.digest(self.root/'adopted-policy.dat')['sha256']}
    def verify(self):gate.verify_adoption_backup(self.root,self.host,self.migration)
    def test_full_backup_original_players_and_metadata_only_policy_pass(self):self.verify()
    def test_missing_empty_directory_or_altered_backup_file_is_not_a_complete_backup(self):
        empty=self.root/'verified-backup/world/empty';empty.rmdir()
        with self.assertRaises(world_backup.BackupError):self.verify()
        empty.mkdir();self.verify()
        (self.root/'verified-backup/world/level.dat').write_bytes(b'altered')
        with self.assertRaises(world_backup.BackupError):self.verify()
    def test_changed_manifest_cannot_be_replaced_by_a_successful_receipt(self):
        path=self.root/'verified-backup/manifest.json';path.write_bytes(path.read_bytes()+b'\n')
        with self.assertRaisesRegex(ValueError,'backup manifest'):self.verify()
    def test_unrelated_policy_mutation_fails_even_with_a_matching_after_hash(self):
        self.after['data'][1]['unrelated']=(8,'different owner')
        (self.root/'adopted-policy.dat').write_bytes(nbt(self.after))
        self.migration['policy_after_sha256']=world_backup.digest(self.root/'adopted-policy.dat')['sha256']
        with self.assertRaisesRegex(ValueError,'unrelated original policy'):self.verify()
    def test_seed_player_substitution_and_unearned_adoption_versions_fail(self):
        name=next(iter(self.host['native_player_files']['seed']))
        self.host['native_player_files']['seed'][name]='a'*64
        with self.assertRaisesRegex(ValueError,'original native playerdata'):self.verify()
        self.migration['previous_version']=1
        with self.assertRaisesRegex(ValueError,'original offline adoption'):self.verify()

class CompleteProgressionArchiveTests(unittest.TestCase):
    def test_artifact_transfer_preserves_empty_directories_hidden_files_and_exact_backup_bytes(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);source=root/'evidence';source.mkdir()
            (source/'empty/nested').mkdir(parents=True);(source/'.hidden').write_bytes(b'original hidden bytes')
            (source/'report.json').write_text('{"native":"fixture"}',encoding='utf-8')
            expected=world_backup.describe(source);output=root/'complete.zip'
            result=transfer.archive(source,output);self.assertEqual(result['status'],'passed')
            self.assertEqual(result['sha256'],world_backup.digest(output)['sha256'])
            with zipfile.ZipFile(output) as z:z.extractall(root/'transferred')
            self.assertEqual(world_backup.describe(root/'transferred'),expected)
            with self.assertRaises(ValueError):transfer.archive(source,output)
            self.assertEqual(world_backup.describe(source),expected)
    def test_archive_cannot_write_inside_or_overwrite_its_source(self):
        with tempfile.TemporaryDirectory() as tmp:
            root=Path(tmp);(root/'keep').write_bytes(b'keep')
            with self.assertRaises(ValueError):transfer.archive(root,root/'archive.zip')
            self.assertEqual((root/'keep').read_bytes(),b'keep')

if __name__=='__main__':unittest.main()
