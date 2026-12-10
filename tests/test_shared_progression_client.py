"""Synthetic validator controls, never actual native-render qualification."""
from pathlib import Path
from copy import deepcopy
import hashlib
import json
import struct
import sys
import tempfile
import unittest
import zlib

sys.path.insert(0,str(Path(__file__).resolve().parents[1]/'tools'))
import verify_shared_progression_client as gate

def png(index):
    width,height=640,360
    row=b'\0'+b''.join(bytes((x%256,(x//2)%256,index)) for x in range(width))
    def chunk(kind,data):
        return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(data,zlib.crc32(kind))&0xffffffff)
    return (b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',struct.pack('>IIBBBBB',width,height,8,2,0,0,0))
            +chunk(b'IDAT',zlib.compress(row*height))+chunk(b'IEND',b''))

class SharedProgressionClientGateTests(unittest.TestCase):
    def setUp(self):
        self.temp=tempfile.TemporaryDirectory();self.addCleanup(self.temp.cleanup)
        self.directory=Path(self.temp.name);self.source='a'*40
        rows={};screenshots={}
        for index,level in enumerate(gate.LEVELS):
            name='shared_progression_status_'+str(level);data=png(index)
            (self.directory/(name+'.png')).write_bytes(data)
            rows[str(level)]={'level':level,'gui_scale':2,'native_window':gate.WINDOW,'draw_calls':3,
                'rendered_text':{field:('SP: 6000000003' if field=='points' else str(level)) for field in gate.FIELDS},
                'fitted_text':{field:{'text':('SP: 6000000003' if field=='points' else str(level)), 'glyph_pixels':100,'scale':.001,'width':.1,'maximum':.2} for field in gate.FIELDS},
                'points_before':gate.BANK,'points_after':gate.BANK-1,'perception_before':level,'perception_after':level+1,
                'native_mp_unchanged':True,'unrelated_progression_unchanged':True,'native_mp_before':123,'native_mp_after':123,
                'native_max_xp':16*level+8,'input':'actual native UIElement activation; no mouse-raycast claim','screenshot':name+'.png'}
            screenshots[name]={'filename':name+'.png','sha256':hashlib.sha256(data).hexdigest(),'render_frame':index+1,
                'gui_hidden':False,'width':640,'height':360,'gui_width':320,'gui_height':180}
        self.result={'status':'passed','source_commit':self.source,'shared_progression_hud':{'restored':True,'checkpoints':rows},'screenshots':screenshots}

    def verify(self,result=None):
        (self.directory/'result.json').write_text(json.dumps(result or self.result),encoding='utf-8')
        return gate.verify(self.directory,self.source)

    def test_complete_control_requires_all_native_checkpoint_fields_and_real_png_bytes(self):
        self.assertEqual(self.verify()['native_checkpoints'],8)

    def test_wrong_source_incomplete_rows_or_unrestored_state_cannot_pass(self):
        for defect in ['source','missing','restore','scale','draws','text']:
            with self.subTest(defect=defect):
                value=deepcopy(self.result);probe=value['shared_progression_hud'];row=probe['checkpoints']['1000000']
                if defect=='source': value['source_commit']='b'*40
                elif defect=='missing': probe['checkpoints'].pop('1000000')
                elif defect=='restore': probe['restored']=False
                elif defect=='scale': row['gui_scale']=1
                elif defect=='draws': row['draw_calls']=0
                else: row['rendered_text']['points']='SP: 2147483647'
                with self.assertRaises(ValueError): self.verify(value)

    def test_failed_native_debit_and_unrelated_resource_grants_are_rejected(self):
        for field,bad in [('points_after',gate.BANK),('perception_after',1000000),('native_mp_after',124),
                          ('native_max_xp',2147483647),('unrelated_progression_unchanged',False)]:
            with self.subTest(field=field):
                value=deepcopy(self.result);value['shared_progression_hud']['checkpoints']['1000000'][field]=bad
                with self.assertRaises(ValueError): self.verify(value)

    def test_focused_diagnosis_requires_explicit_scope_and_never_becomes_full_acceptance(self):
        value=deepcopy(self.result);value.update(status='focused_passed',verification_scope='focused_progression_hud')
        (self.directory/'result.json').write_text(json.dumps(value),encoding='utf-8')
        with self.assertRaises(ValueError): gate.verify(self.directory,self.source)
        self.assertEqual(gate.verify(self.directory,self.source,allow_diagnostic=True)['status'],'focused_passed')
        value['status']='passed'
        (self.directory/'result.json').write_text(json.dumps(value),encoding='utf-8')
        with self.assertRaises(ValueError): gate.verify(self.directory,self.source,allow_diagnostic=True)

    def test_actual_overflow_or_missing_glyph_observations_cannot_pass(self):
        for defect in ('missing','overflow','digits','nan'):
            with self.subTest(defect=defect):
                value=deepcopy(self.result);fits=value['shared_progression_hud']['checkpoints']['1000000']['fitted_text']
                if defect=='missing': fits.pop('points')
                elif defect=='overflow': fits['points'].update(scale=.01,width=1)
                elif defect=='digits': fits['points']['text']='SP: 2147483647'
                else: fits['points']['scale']=float('nan')
                with self.assertRaises(ValueError): self.verify(value)

    def test_corrupt_png_cannot_pass_with_an_updated_checksum(self):
        name='shared_progression_status_10';bad=b'not an actual framebuffer'
        (self.directory/(name+'.png')).write_bytes(bad)
        self.result['screenshots'][name]['sha256']=hashlib.sha256(bad).hexdigest()
        with self.assertRaises(ValueError): self.verify()

    def test_mismatched_framebuffer_geometry_or_hidden_gui_cannot_pass(self):
        for field,bad in [('gui_width',640),('gui_hidden',True),('render_frame',0),('filename','outside.png')]:
            with self.subTest(field=field):
                value=deepcopy(self.result);value['screenshots']['shared_progression_status_10'][field]=bad
                with self.assertRaises(ValueError): self.verify(value)

    def test_duplicate_json_evidence_fields_are_not_overwritten(self):
        path=self.directory/'result.json';path.write_text('{"status":"failed","status":"passed"}',encoding='utf-8')
        with self.assertRaisesRegex(ValueError,'Duplicate'): gate.verify(self.directory,self.source)

if __name__=='__main__': unittest.main()
