from pathlib import Path
from copy import deepcopy
import hashlib
import io
import json
import subprocess
import sys
import tempfile
import tomllib
import unittest
from unittest.mock import patch
import warnings
import zipfile

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import packlib as p
from compatibility import scrub


def fixture(root,version='0.1.0',text=b'initial'):
    root.mkdir(parents=True,exist_ok=True)
    buf=io.BytesIO()
    # Repeated fixtures describe the same dependency bytes even across a ZIP's
    # two-second timestamp boundary. Configuration changes are the test subject.
    with zipfile.ZipFile(buf,'w') as z:z.writestr(zipfile.ZipInfo('META-INF/neoforge.mods.toml'),'[[mods]]\nmodId="fixture"\nversion="1.0"')
    data=buf.getvalue();cfg='overrides/config/example.toml'
    m={'manifestType':'minecraftModpack','manifestVersion':1,'minecraft':{'version':'1.21.1','modLoaders':[{'id':'neoforge-21.1.259','primary':True}]},
       'overrides':'overrides','version':version,'files':[{'projectID':1,'fileID':2,'required':True}]}
    lock={'schema':1,'minecraft':'1.21.1','neoforge':'21.1.259','mods':[{'projectID':1,'fileID':2,'name':'Fixture','filename':'fixture.jar',
           'url':'https://edge.forgecdn.net/files/0/2/fixture.jar','sha256':p.digest(data),'size':len(data),'side':'both'}],'overrides':{cfg:p.digest(text)}}
    p.atomic(root/cfg,text);p.write_json(root/'manifest.json',m);p.write_json(root/'pack.lock.json',lock)
    return data


class PackTests(unittest.TestCase):
    def test_native_profile_metadata_registers_each_mixin_configuration_once(self):
        root=Path(__file__).resolve().parents[1]
        descriptors=sorted(root.glob('*/src/*/resources/META-INF/neoforge.mods.toml'))
        self.assertTrue(descriptors, 'Native mod descriptors must be present')
        configs={}
        for descriptor in descriptors:
            with self.subTest(descriptor=descriptor.relative_to(root).as_posix()):
                document=tomllib.loads(descriptor.read_text(encoding='utf-8'))
                registered=[entry['config'] for entry in document.get('mixins',[])]
                self.assertEqual(len(registered),len(set(registered)),
                                 'NeoForge must decorate each mixin configuration only once')
                configs[descriptor.relative_to(root).as_posix()]=set(registered)
        main=configs['addon/src/main/resources/META-INF/neoforge.mods.toml']
        for source_set in ('gameTest','clientTest'):
            with self.subTest(profile=source_set):
                test=configs[f'addon/src/{source_set}/resources/META-INF/neoforge.mods.toml']
                self.assertFalse(main & test, 'A native test profile must not register a production mixin twice')

    def test_native_profile_mixin_classes_and_json_keys_are_unique(self):
        root=Path(__file__).resolve().parents[1]
        configurations={}
        def unique_keys(pairs):
            value={}
            for key,item in pairs:
                self.assertNotIn(key,value, f'Duplicate mixin JSON key: {key}')
                value[key]=item
            return value
        for descriptor in sorted(root.glob('*/src/*/resources/META-INF/neoforge.mods.toml')):
            module,_,source_set,*_=descriptor.relative_to(root).parts
            registered=tomllib.loads(descriptor.read_text(encoding='utf-8')).get('mixins',[])
            configurations[module,source_set]=[]
            for registration in registered:
                config=descriptor.parent.parent/registration['config']
                with self.subTest(config=config.relative_to(root).as_posix()):
                    document=json.loads(config.read_text(encoding='utf-8'),object_pairs_hook=unique_keys)
                    configurations[module,source_set].append((config,document))
        for module,source_set in configurations:
            active=list(configurations[module,source_set])
            if source_set!='main':
                active+=configurations.get((module,'main'),[])
            sides=('client','server') if source_set=='main' else (('client',) if source_set=='clientTest' else ('server',))
            for side in sides:
                seen={}
                with self.subTest(module=module,profile=source_set,side=side):
                    for config,document in active:
                        for mixin in document.get('mixins',[])+document.get(side,[]):
                            qualified=f"{document['package']}.{mixin}"
                            self.assertNotIn(qualified,seen,
                                f'{qualified} is registered in both {seen.get(qualified)} and {config}')
                            seen[qualified]=config

    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.base=Path(self.temp.name).resolve();self.source=self.base/'definition'
        self.data=fixture(self.source);self.root=self.base/'runtime'
    def tearDown(self):self.temp.cleanup()
    def sync(self,commit='a'*40):return p.sync(self.root,self.source,commit,lambda _:self.data)
    def test_real_definition_is_complete_and_does_not_bundle_mod_jars(self):
        source=Path(__file__).resolve().parents[1];m,lock=p.validate(source)
        self.assertEqual(len(lock['mods']),{1:7,2:11,3:13}[lock['schema']])
        if lock['schema']>=2:
            # Retain the reviewed Phase 2 dependencies and Phase 6 Curios together.
            # Keep the exact dependency inventory and compare the new entries with
            # the development lock rather than accepting arbitrary extra mods.
            expected_projects={388172,1003429,1666256,1673957,1679201,1686831,405076,
                               918614,482378,1259252,309927}
            if lock['schema']==3: expected_projects|={269024,266707}
            self.assertEqual({mod['projectID'] for mod in lock['mods']},expected_projects)
            runtime=json.loads((source/'addon/dependencies.lock.json').read_text(encoding='utf-8'))
            for project in (918614,482378,1259252):
                with self.subTest(project=project):
                    self.assertEqual([mod for mod in lock['mods'] if mod['projectID']==project],
                                     [mod for mod in runtime['mods'] if mod['projectID']==project])
        if lock['schema']>=2:
            self.assertEqual(len(lock['first_party']),1)
            self.assertEqual(lock['first_party'][0]['modId'],'huntersgates')
        if lock['schema']==3:
            self.assertEqual({m['projectID'] for m in lock['external_runtime']}, {658286,388908})
        # Build outputs and hash-verified runtime caches are not source artifacts.
        # Inspect the Git source set so a normal local build remains testable.
        if (source/'.git').exists():
            result=subprocess.run(['git','-C',str(source),'ls-files','--cached','--others',
                                   '--exclude-standard','-z'],capture_output=True,text=True)
            self.assertEqual(result.returncode,0,'Git source inspection failed: '+result.stderr[:2000])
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


def released_jar(mod_id='huntersgates',version='0.2.0-alpha.1',extra_mod=False,duplicate=False):
    metadata='modLoader="javafml"\n[[mods]]\nmodId='+json.dumps(mod_id)+'\nversion='+json.dumps(version)+'\n'
    if extra_mod:metadata+='[[mods]]\nmodId="unexpected"\nversion="1.0.0"\n'
    buffer=io.BytesIO()
    with zipfile.ZipFile(buffer,'w') as jar:
        info=zipfile.ZipInfo('META-INF/neoforge.mods.toml',(2026,1,1,0,0,0))
        jar.writestr(info,metadata)
        if duplicate:
            with warnings.catch_warnings():
                warnings.simplefilter('ignore',UserWarning)
                jar.writestr(info,metadata)
    return buffer.getvalue()


def release_entry(data,version='0.2.0-alpha.1',side='both'):
    tag='huntersgates-v'+version;filename='huntersgates-'+version+'.jar'
    return {'name':'Hunters and Gates','repository':'anjo7778/Hunters-and-Gates','modId':'huntersgates',
            'version':version,'tag':tag,'filename':filename,
            'url':'https://github.com/anjo7778/Hunters-and-Gates/releases/download/'+tag+'/'+filename,
            'sha256':p.digest(data),'size':len(data),'side':side}


class FirstPartyPackTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.base=Path(self.temp.name).resolve()
        self.source=self.base/'definition';self.root=self.base/'runtime'
        self.data=fixture(self.source)
        lock=p.read_json(self.source/'pack.lock.json')
        self.blobs={lock['mods'][0]['url']:self.data}
        self.inst=self.root/'prism/instances/MTS-Hunters-and-Gates';self.game=self.inst/'.minecraft'

    def tearDown(self):self.temp.cleanup()

    def sync(self,commit='a'*40):
        return p.sync(self.root,self.source,commit,self.blobs.__getitem__)

    def upgrade(self,data=None,version='0.2.0-alpha.1',side='both'):
        data=released_jar(version=version) if data is None else data
        manifest=p.read_json(self.source/'manifest.json');lock=p.read_json(self.source/'pack.lock.json')
        dependency=released_jar('dependency','2.0.0')
        dep={'name':'Added dependency','projectID':3,'fileID':4,'filename':'dependency-2.0.jar',
             'url':'https://edge.forgecdn.net/files/0/4/dependency-2.0.jar',
             'size':len(dependency),'sha256':p.digest(dependency),'side':'both'}
        lock['mods']=[mod for mod in lock['mods'] if mod['projectID']!=3]+[dep]
        lock['schema']=2;entry=release_entry(data,version,side);lock['first_party']=[entry]
        config='overrides/config/example.toml';p.atomic(self.source/config,b'upgraded')
        lock['overrides'][config]=p.digest(b'upgraded')
        manifest['version']=version
        manifest['files']=[{'projectID':mod['projectID'],'fileID':mod['fileID'],'required':True} for mod in lock['mods']]
        p.write_json(self.source/'manifest.json',manifest);p.write_json(self.source/'pack.lock.json',lock)
        self.blobs[dep['url']]=dependency;self.blobs[entry['url']]=data
        return entry

    def personal_files(self):
        files={self.game/'saves/keep/level.dat':b'world',self.game/'options.txt':b'player options',
               self.game/'config/sls-tutorial.properties':b'completedChapters=personal-progress',
               self.inst/'instance.cfg':b'[General]\nname=My Hunters\nMaxMemAlloc=8192\n',
               self.root/'prism/prismlauncher.cfg':b'[General]\nLastHostname=personal-host\n',
               self.base/'MTS-SAO/sentinel':b'SAO'}
        for path,data in files.items():p.atomic(path,data)
        return files

    def assert_personal_files(self,files):
        for path,data in files.items():self.assertEqual(path.read_bytes(),data,str(path))

    def test_schema1_upgrade_owns_addon_and_dependency_and_reuses_verified_cache(self):
        self.sync();entry=self.upgrade();record=self.sync('b'*40)
        _,lock=p.validate(self.source)
        self.assertEqual(len(lock['mods']),2);self.assertEqual(len(p.all_mods(lock)),3)
        self.assertEqual(len(p.read_json(self.source/'manifest.json')['files']),2)
        self.assertEqual(record['schema'],1);self.assertEqual(record['first_party'],[entry])
        self.assertEqual((self.game/'mods'/entry['filename']).read_bytes(),self.blobs[entry['url']])
        self.assertIn('mods/dependency-2.0.jar',record['files'])
        self.assertIn('mods/'+entry['filename'],record['files'])
        self.assertEqual(p.verify_installed(self.root),record)
        with patch.object(p,'_first_party_metadata',wraps=p._first_party_metadata) as check:
            cached=p.sync(self.root,self.source,'b'*40,lambda _:self.fail('Verified cache should avoid fetching.'))
            self.assertEqual(cached,record);check.assert_called_once()

    def test_bad_release_hash_or_metadata_cannot_change_existing_install_or_enter_cache(self):
        self.sync();previous=(self.inst/'.mts-pack.json').read_bytes()
        variants=[('hash',released_jar()),('mod ID',released_jar('wrong')),
                  ('version',released_jar(version='9.0.0')),('extra mod',released_jar(extra_mod=True)),
                  ('duplicate metadata',released_jar(duplicate=True))]
        for kind,data in variants:
            with self.subTest(kind=kind):
                entry=self.upgrade(data)
                if kind=='hash':
                    lock=p.read_json(self.source/'pack.lock.json');lock['first_party'][0]['sha256']='0'*64
                    entry=lock['first_party'][0];p.write_json(self.source/'pack.lock.json',lock)
                with self.assertRaises(p.PackError):self.sync('b'*40)
                self.assertEqual((self.inst/'.mts-pack.json').read_bytes(),previous)
                self.assertEqual((self.game/'config/example.toml').read_bytes(),b'initial')
                self.assertFalse((self.game/'mods'/entry['filename']).exists())
                self.assertFalse((self.game/'mods/dependency-2.0.jar').exists())
                self.assertFalse((self.root/'cache'/(entry['sha256']+'.jar')).exists())
                self.assertFalse((self.root/'pending.json').exists())

    def test_cached_addon_identity_is_checked_again_before_install(self):
        self.sync();entry=self.upgrade(released_jar('wrong'))
        p.atomic(self.root/'cache'/(entry['sha256']+'.jar'),self.blobs[entry['url']])
        with self.assertRaisesRegex(p.PackError,'mod ID or version'):
            self.sync('b'*40)
        self.assertEqual(p.verify_installed(self.root)['commit'],'a'*40)

    def test_lock_rejects_cross_repository_urls_ambiguous_identity_and_unsafe_versions(self):
        self.upgrade();good=p.read_json(self.source/'pack.lock.json')
        changes=[('repository','someone-else/Hunters-and-Gates'),('modId','othermod'),
                 ('url',good['first_party'][0]['url']+'?different=1'),('tag','latest'),
                 ('filename','../huntersgates.jar'),('version','1.2.3/escape'),
                 ('version','01.2.3'),('version','1.2.3-01'),('side','unknown'),('projectID',99)]
        for key,value in changes:
            with self.subTest(key=key,value=value):
                lock=deepcopy(good);lock['first_party'][0][key]=value
                p.write_json(self.source/'pack.lock.json',lock)
                with self.assertRaises(p.PackError):p.validate(self.source)
        for kind in ('schema1','missing','twice','filename collision'):
            with self.subTest(kind=kind):
                lock=deepcopy(good)
                if kind=='schema1':lock['schema']=1
                elif kind=='missing':del lock['first_party']
                elif kind=='twice':lock['first_party']*=2
                else:lock['mods'][0]['filename']=lock['first_party'][0]['filename']
                p.write_json(self.source/'pack.lock.json',lock)
                with self.assertRaises(p.PackError):p.validate(self.source)
        # Future explicit releases remain possible; no floating/latest release lookup is used.
        for version in ('1.2.3','1.2.3-rc.1+build.42'):
            lock=deepcopy(good);lock['first_party']=[release_entry(released_jar(version=version),version)]
            p.write_json(self.source/'pack.lock.json',lock);p.validate(self.source)

    def test_redirect_policy_follows_artifact_origin_without_network(self):
        self.upgrade();entry=p.read_json(self.source/'pack.lock.json')['first_party'][0]
        cases=[(entry['url'],'https://release-assets.githubusercontent.com/assets/1?signature=test',True),
               (entry['url'],'https://edge.forgecdn.net/other.jar',False),
               (entry['url'],'https://github.com.attacker.invalid/asset.jar',False),
               (entry['url'],'http://github.com/asset.jar',False),
               ('https://edge.forgecdn.net/original.jar','https://mediafilez.forgecdn.net/asset.jar',True),
               ('https://edge.forgecdn.net/original.jar','https://github.com/asset.jar',False)]
        class Response(io.BytesIO):
            def __init__(self,url):super().__init__(b'payload');self.url=url
            def geturl(self):return self.url
        for start,target,allowed in cases:
            with self.subTest(start=start,target=target):
                def opener(handler):
                    class Opener:
                        def open(self,request,timeout):
                            handler.redirect_request(request,None,302,'Found',{},target)
                            return Response(target)
                    return Opener()
                with patch.object(p,'build_opener',side_effect=opener):
                    if allowed:self.assertEqual(p.download(start),b'payload')
                    else:
                        with self.assertRaises(p.PackError):p.download(start)

    def test_unmanaged_addon_and_local_modification_are_rejected_before_fetch(self):
        self.sync();entry=self.upgrade();addon=self.game/'mods'/entry['filename']
        addon.write_bytes(b'user managed addon')
        with self.assertRaisesRegex(p.PackError,'Unmanaged mod'):
            p.sync(self.root,self.source,'b'*40,lambda _:self.fail('Conflict must be checked before fetching.'))
        self.assertEqual(addon.read_bytes(),b'user managed addon')
        addon.unlink();self.sync('b'*40);addon.write_bytes(b'local edit')
        with self.assertRaisesRegex(p.PackError,'Local file changed'):
            p.sync(self.root,self.source,'c'*40,lambda _:self.fail('Edit must be checked before fetching.'))
        self.assertEqual(addon.read_bytes(),b'local edit')

    def test_combined_rollback_preserves_world_settings_and_other_profile(self):
        previous=self.sync();personal=self.personal_files();entry=self.upgrade();self.sync('b'*40)
        restored=p.rollback(self.root)
        self.assertEqual(restored,previous)
        self.assertFalse((self.game/'mods'/entry['filename']).exists())
        self.assertFalse((self.game/'mods/dependency-2.0.jar').exists())
        self.assertEqual((self.game/'config/example.toml').read_bytes(),b'initial')
        self.assert_personal_files(personal);self.assertEqual(p.verify_installed(self.root),previous)

    def test_rollback_does_not_overwrite_recreated_unmanaged_old_filename(self):
        self.sync();self.upgrade();lock=p.read_json(self.source/'pack.lock.json')
        lock['mods'][0]['filename']='fixture-new.jar';p.write_json(self.source/'pack.lock.json',lock)
        current=self.sync('b'*40);old_name=self.game/'mods/fixture.jar';old_name.write_bytes(b'unmanaged replacement')
        with self.assertRaisesRegex(p.PackError,'Unmanaged file conflicts with rollback'):p.rollback(self.root)
        self.assertEqual(old_name.read_bytes(),b'unmanaged replacement')
        self.assertEqual(p.read_json(self.inst/'.mts-pack.json'),current)
        self.assertTrue((self.game/'mods/fixture-new.jar').exists())

    def test_rollback_checks_entire_backup_before_changing_any_installed_file(self):
        self.sync();self.upgrade();current=self.sync('b'*40)
        before={name:(self.game/name).read_bytes() for name in current['files']}
        backup=self.root/'backups'/current['backup']
        (backup/'mods/fixture.jar').write_bytes(b'damaged backup')
        transactions=set((self.root/'backups').iterdir())
        with self.assertRaisesRegex(p.PackError,'Backup file hash mismatch'):p.rollback(self.root)
        self.assertEqual(set((self.root/'backups').iterdir()),transactions)
        self.assertEqual(p.read_json(self.inst/'.mts-pack.json'),current)
        self.assertFalse((self.root/'pending.json').exists())
        for name,data in before.items():self.assertEqual((self.game/name).read_bytes(),data)
        self.assertEqual(p.verify_installed(self.root),current)

    def test_partial_rollback_is_compensated_and_interrupted_rollback_recovers(self):
        previous=self.sync();personal=self.personal_files();entry=self.upgrade();current=self.sync('b'*40)
        original=p.atomic
        for interrupt_recovery in (False,True):
            with self.subTest(interrupt_recovery=interrupt_recovery):
                failed=False
                def failing(path,data):
                    nonlocal failed
                    if Path(path)==self.game/'mods/fixture.jar' and not failed:
                        failed=True;raise OSError('simulated rollback error after config and dependency changed')
                    if interrupt_recovery and failed and Path(path)==self.game/'config/example.toml':
                        raise OSError('simulated interrupted rollback compensation')
                    return original(path,data)
                with patch.object(p,'atomic',side_effect=failing):
                    with self.assertRaises(OSError):p.rollback(self.root)
                self.assertEqual((self.root/'pending.json').exists(),interrupt_recovery)
                if interrupt_recovery:
                    self.assertEqual((self.game/'config/example.toml').read_bytes(),b'initial')
                    self.assertFalse((self.game/'mods/dependency-2.0.jar').exists())
                self.assertEqual(p.verify_installed(self.root),current)
                self.assertFalse((self.root/'pending.json').exists())
                self.assertEqual((self.game/'config/example.toml').read_bytes(),b'upgraded')
                self.assertTrue((self.game/'mods/dependency-2.0.jar').exists())
                self.assertTrue((self.game/'mods'/entry['filename']).exists())
                self.assert_personal_files(personal)
        self.assertEqual(p.rollback(self.root),previous)
        self.assert_personal_files(personal)

    def test_failed_combined_update_restores_all_files_and_failed_recovery_resumes_before_launch(self):
        previous=self.sync();personal=self.personal_files();entry=self.upgrade()
        original=p.atomic
        for interrupt_recovery in (False,True):
            with self.subTest(interrupt_recovery=interrupt_recovery):
                failed=False
                def failing(path,data):
                    nonlocal failed
                    if Path(path)==self.inst/'mmc-pack.json' and not failed:
                        failed=True;raise OSError('simulated disk error after managed files changed')
                    if interrupt_recovery and failed and Path(path)==self.game/'config/example.toml':
                        raise OSError('simulated interrupted recovery')
                    return original(path,data)
                with patch.object(p,'atomic',side_effect=failing):
                    with self.assertRaises(OSError):self.sync('b'*40)
                self.assertEqual((self.root/'pending.json').exists(),interrupt_recovery)
                if interrupt_recovery:self.assertTrue((self.game/'mods'/entry['filename']).exists())
                self.assertEqual(p.verify_installed(self.root),previous)
                self.assertFalse((self.root/'pending.json').exists())
                self.assertFalse((self.game/'mods'/entry['filename']).exists())
                self.assertFalse((self.game/'mods/dependency-2.0.jar').exists())
                self.assert_personal_files(personal)

    def test_server_only_addon_is_not_fetched_or_owned_by_client(self):
        entry=self.upgrade(side='server')
        def fetch(url):
            self.assertNotEqual(url,entry['url']);return self.blobs[url]
        record=p.sync(self.root,self.source,'a'*40,fetch)
        self.assertEqual(record['first_party'],[])
        self.assertNotIn('mods/'+entry['filename'],record['files'])
        p.verify_installed(self.root)


if __name__=='__main__':unittest.main()
