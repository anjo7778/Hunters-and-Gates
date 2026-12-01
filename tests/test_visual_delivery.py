"""Exercise the shared Studio schema-3 consumer and release preparation."""
import io
import json
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from unittest.mock import patch

from test_pack import fixture, p
sys.path.insert(0,str(Path(__file__).resolve().parents[1]/"tools"))
import prepare_visual_release as release


def visual_zip(namespace, resource, payload=b'fixture'):
    stream=io.BytesIO()
    with zipfile.ZipFile(stream,'w') as archive:
        archive.writestr('pack.mcmeta',json.dumps({'pack':{'pack_format':34,'description':'Fixture'}}))
        archive.writestr('pack.png',b'\x89PNG\r\n\x1a\nfixture')
        archive.writestr('assets/'+namespace+'/appearance/'+resource+'.json',payload)
    return stream.getvalue()


def pin(name, data, version='1.0.0'):
    tag='huntersgates-visuals-v'+version
    return {'repository':p.FIRST_PARTY_REPOSITORY,'filename':name,'version':version,'tag':tag,
            'url':'https://github.com/'+p.FIRST_PARTY_REPOSITORY+'/releases/download/'+tag+'/'+name,
            'size':len(data),'sha256':p.digest(data),'pack_format':34,'default_enabled':False}


class VisualDeliveryTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root=Path(self.temp.name).resolve()
        self.definition=self.root/'definition'
        self.storage=self.root/'studio'
        self.data=fixture(self.definition)
        self.lock=p.read_json(self.definition/'pack.lock.json')
        self.downloads={self.lock['mods'][0]['url']:self.data}
        self.instance=p.managed_instance(self.storage)
        self.game=self.instance/'.minecraft'
        self.filename='HG-Visual-Starter.zip'

    def sync(self,sha):
        return p.sync(self.storage,self.definition,sha,lambda url,limit=p.MAX_FILE:self.downloads[url])

    def update(self,version,payload):
        data=visual_zip('huntersgates','example',payload)
        entry=pin(self.filename,data,version)
        self.lock.update(schema=3,first_party=[],resource_packs=[entry])
        p.write_json(self.definition/'pack.lock.json',self.lock)
        self.downloads[entry['url']]=data
        return data

    def test_install_update_rollback_keeps_user_settings(self):
        old=self.sync('a'*40)
        options=self.game/'options.txt'
        options.write_bytes(b'personal options')
        custom=self.game/'resourcepacks/custom.zip'
        p.atomic(custom,b'personal pack')
        first=self.update('1.0.0',b'first')
        self.sync('b'*40)
        target=self.game/'resourcepacks'/self.filename
        self.assertEqual(target.read_bytes(),first)
        second=self.update('1.0.1',b'next')
        self.sync('c'*40)
        self.assertEqual(target.read_bytes(),second)
        p.rollback(self.storage)
        self.assertEqual(target.read_bytes(),first)
        p.verify_installed(self.storage)
        self.assertEqual(custom.read_bytes(),b'personal pack')
        self.assertEqual(options.read_bytes(),b'personal options')

    def test_invalid_opt_in_or_path_rejected(self):
        raw=visual_zip('huntersgates','example')
        good=pin(self.filename,raw)
        for change in ({'default_enabled':True},{'filename':'custom.zip'},
                       {'url':'https://example.com/file.zip'},{'sha256':'a'*63}):
            with self.subTest(change=change),self.assertRaises(p.PackError):
                p.visual_pins({'schema':3,'resource_packs':[dict(good,**change)]})
        with self.assertRaises(p.PackError):
            p.owned_path('resourcepacks/custom.zip')
        with self.assertRaises(p.PackError):
            p.visual_pins({'schema':2,'resource_packs':[good]})

    def test_release_recomputes_exact_full_index_and_rejects_tampering(self):
        bundle=self.root/'bundle'
        bundle.mkdir()
        for i,(name,namespace) in enumerate(release.index_packs.PROFILES['full'].items()):
            (bundle/name).write_bytes(visual_zip(namespace[0],str(i)))
        release.index_packs.write_index(bundle,'full')
        output=bundle/'resource-pack-pins.json'
        with patch.object(release.verify_client_smoke,'verify',return_value={'status':'passed'}) as verify:
            receipt=release.prepare(bundle,self.root/'evidence','1.0.0','a'*40,output)
            verify.assert_called_once_with(self.root/'evidence','a'*40,shader_mode='baseline')
            self.assertEqual(len(receipt['resource_packs']),9)
            self.assertTrue(all(not x['default_enabled'] for x in receipt['resource_packs']))
            (bundle/self.filename).write_bytes(visual_zip('huntersgates','changed'))
            with self.assertRaisesRegex(ValueError,'inventory'):
                release.prepare(bundle,self.root/'evidence','1.0.0','a'*40,output)


if __name__=='__main__':
    unittest.main()
