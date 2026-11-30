from pathlib import Path
import hashlib
import io
import json
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
import zipfile

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import packlib as p
from compatibility import scrub


def fixture(root,version='0.1.0',text=b'initial'):
    root.mkdir(parents=True,exist_ok=True)
    buf=io.BytesIO()
    with zipfile.ZipFile(buf,'w') as z:z.writestr('META-INF/neoforge.mods.toml','[[mods]]\nmodId="fixture"\nversion="1.0"')
    data=buf.getvalue();cfg='overrides/config/example.toml'
    m={'manifestType':'minecraftModpack','manifestVersion':1,'minecraft':{'version':'1.21.1','modLoaders':[{'id':'neoforge-21.1.259','primary':True}]},
       'overrides':'overrides','version':version,'files':[{'projectID':1,'fileID':2,'required':True}]}
    lock={'schema':1,'minecraft':'1.21.1','neoforge':'21.1.259','mods':[{'projectID':1,'fileID':2,'name':'Fixture','filename':'fixture.jar',
           'url':'https://edge.forgecdn.net/files/0/2/fixture.jar','sha256':p.digest(data),'size':len(data),'side':'both'}],'overrides':{cfg:p.digest(text)}}
    p.atomic(root/cfg,text);p.write_json(root/'manifest.json',m);p.write_json(root/'pack.lock.json',lock)
    return data


class PackTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.base=Path(self.temp.name).resolve();self.source=self.base/'definition'
        self.data=fixture(self.source);self.root=self.base/'runtime'
    def tearDown(self):self.temp.cleanup()
    def sync(self,commit='a'*40):return p.sync(self.root,self.source,commit,lambda _:self.data)
    def test_real_definition_is_complete_and_does_not_bundle_mod_jars(self):
        source=Path(__file__).resolve().parents[1];m,lock=p.validate(source)
        self.assertEqual(len(lock['mods']),6)
        # Build outputs and hash-verified runtime caches are not source artifacts.
        # Inspect the Git source set so a normal local build remains testable.
        if (source/'.git').exists():
            result=subprocess.run(['git','-C',str(source),'ls-files','--cached','--others',
                                   '--exclude-standard','-z'],check=True,capture_output=True,text=True)
            jars={name for name in result.stdout.split('\0') if name.endswith('.jar')}
        else:
            # Source archives have no Git index. Exclude only generated addon
            # directories; a bundled JAR anywhere else must still fail this gate.
            generated={'build','.gradle','.runtime-libs','.runtime-cache','run','runs','repo'}
            jars={str(path.relative_to(source)).replace('\\','/') for path in source.rglob('*.jar')
                  if not (path.relative_to(source).parts[0]=='addon'
                          and len(path.relative_to(source).parts)>2
                          and path.relative_to(source).parts[1] in generated)}
        wrapper='addon/gradle/wrapper/gradle-wrapper.jar'
        self.assertEqual(jars,{wrapper})
        # The only committed JAR is the official Gradle 9.2.1 build wrapper.
        self.assertEqual(hashlib.sha256((source/wrapper).read_bytes()).hexdigest(),
                         '423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9')
    def test_separate_profile_backups_and_rollback_preserve_world_and_neighbor(self):
        neighbor=self.base/'MTS-SAO';neighbor.mkdir();(neighbor/'sentinel').write_bytes(b'SAO')
        self.sync();inst=self.root/'prism/instances/MTS-Hunters-and-Gates';game=inst/'.minecraft'
        world=game/'saves/keep.dat';world.parent.mkdir();world.write_bytes(b'world')
        fixture(self.source,'0.1.1',b'changed');r=self.sync('b'*40)
        self.assertEqual((game/'config/example.toml').read_bytes(),b'changed')
        self.assertTrue((self.root/'backups'/r['backup']/'config/example.toml').is_file())
        restored=p.rollback(self.root)
        self.assertEqual(restored['commit'],'a'*40);self.assertEqual((game/'config/example.toml').read_bytes(),b'initial')
        self.assertEqual(world.read_bytes(),b'world');self.assertEqual((neighbor/'sentinel').read_bytes(),b'SAO')
    def test_bad_download_never_installs(self):
        with self.assertRaises(p.PackError):p.sync(self.root,self.source,'a'*40,lambda _:b'bad')
        self.assertFalse((self.root/'prism/instances/MTS-Hunters-and-Gates/.mts-pack.json').exists())
    def test_manual_edit_and_unmanaged_mod_are_not_overwritten(self):
        self.sync();game=self.root/'prism/instances/MTS-Hunters-and-Gates/.minecraft'
        config=game/'config/example.toml';config.write_bytes(b'user edit')
        with self.assertRaises(p.PackError):self.sync('b'*40)
        self.assertEqual(config.read_bytes(),b'user edit')
        config.write_bytes(b'initial');(game/'mods/extra.jar').write_bytes(b'not managed')
        with self.assertRaises(p.PackError):self.sync('b'*40)
    def test_exception_rolls_back_partial_configuration_change(self):
        self.sync();inst=self.root/'prism/instances/MTS-Hunters-and-Gates';before=(inst/'.mts-pack.json').read_bytes()
        fixture(self.source,'0.1.1',b'changed');original=p.atomic;failed=False
        def failing(path,data):
            nonlocal failed
            if Path(path)==inst/'mmc-pack.json' and not failed:
                failed=True;raise OSError('simulated disk error')
            return original(path,data)
        with patch.object(p,'atomic',side_effect=failing):
            with self.assertRaises(OSError):self.sync('b'*40)
        self.assertEqual((inst/'.mts-pack.json').read_bytes(),before)
        self.assertEqual((inst/'.minecraft/config/example.toml').read_bytes(),b'initial')
    def test_override_tampering_manifest_drift_and_unsafe_names(self):
        (self.source/'overrides/config/example.toml').write_bytes(b'tampered')
        with self.assertRaises(p.PackError):p.validate(self.source)
        for name in ('../escape','config/../../world','C:/private','config/CON','mods/x.jar:stream'):
            with self.assertRaises(p.PackError):p.relative(name)
    def test_logs_scrub_common_private_values(self):
        s=scrub('access_token=secret person@example.com C:\\Users\\personal\\file 192.168.1.2 12345678-1234-1234-1234-123456789abc')
        for secret in ('=secret','person@example','personal','192.168','12345678'):self.assertNotIn(secret,s)
    def test_runtime_tutorial_progress_survives_sync(self):
        self.sync();inst=self.root/'prism/instances/MTS-Hunters-and-Gates'
        tutorial=inst/'.minecraft/config/sls-tutorial.properties';tutorial.write_bytes(b'completedChapters=personal-progress')
        fixture(self.source,'0.1.1',b'updated');self.sync('b'*40)
        self.assertEqual(tutorial.read_bytes(),b'completedChapters=personal-progress')
        self.assertEqual(p.verify_installed(self.root)['commit'],'b'*40)
    def test_interrupted_transaction_recovers_before_launch(self):
        self.sync();inst=self.root/'prism/instances/MTS-Hunters-and-Gates'
        tx=self.root/'backups'/('f'*32);tx.mkdir()
        p.atomic(tx/'config/example.toml',b'initial')
        p.atomic(tx/'previous-meta.json',(inst/'.mts-pack.json').read_bytes())
        p.atomic(tx/'mmc-pack.json',(inst/'mmc-pack.json').read_bytes())
        p.write_json(tx/'transaction.json',{'files':{'config/example.toml':True},'had_meta':True,'had_loader':True,'had_config':True})
        p.write_json(self.root/'pending.json',{'backup':tx.name})
        (inst/'.minecraft/config/example.toml').write_bytes(b'interrupted update')
        p.verify_installed(self.root)
        self.assertEqual((inst/'.minecraft/config/example.toml').read_bytes(),b'initial')
        self.assertFalse((self.root/'pending.json').exists())
    def test_missing_owned_jar_blocks_launch(self):
        self.sync();p.verify_installed(self.root)
        (self.root/'prism/instances/MTS-Hunters-and-Gates/.minecraft/mods/fixture.jar').unlink()
        with self.assertRaises(p.PackError):p.verify_installed(self.root)


if __name__=='__main__':unittest.main()
