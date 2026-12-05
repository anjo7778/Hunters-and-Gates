import hashlib,importlib.util,json,os,subprocess,sys,tempfile,time,unittest
from pathlib import Path
ROOT=Path('/home/agent/phase6-postmerge-diagnostic')
COLLECTOR=ROOT/'diagnostics/phase6-postmerge/collect_context.py'
OUT=Path('/home/agent/phase6-postmerge-independent-review')
spec=importlib.util.spec_from_file_location('postmerge_collector',COLLECTOR)
m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
MARK=b'HG_NATIVE_FUEL_PRE_ADVANCE\n'
class Controls(unittest.TestCase):
 def setUp(self):
  self.tmp=tempfile.TemporaryDirectory(prefix='collector-control-',dir=OUT)
  self.d=Path(self.tmp.name);self.output=self.d/'output';self.output.mkdir()
 def tearDown(self):self.tmp.cleanup()
 def run_data(self,data):
  p=self.d/'input.log';p.write_bytes(data)
  t=time.monotonic();r=m.retain_stdout(p,self.output)
  self.assertLess(time.monotonic()-t,15)
  for name in ('native-stdout-tail.scrubbed.log','fuel-checkpoint-context.scrubbed.log'):
   self.assertTrue((self.output/name).is_file());(self.output/name).read_text(encoding='utf-8')
  self.assertLessEqual((self.output/'native-stdout-tail.scrubbed.log').stat().st_size,2*1024*1024)
  self.assertLessEqual((self.output/'fuel-checkpoint-context.scrubbed.log').stat().st_size,64*1024)
  return r
 def test_missing_and_symlink_do_not_read(self):
  self.assertEqual(m.retain_stdout(self.d/'missing',self.output)['status'],'missing_or_linked')
  p=self.d/'real';p.write_bytes(MARK);q=self.d/'link';q.symlink_to(p)
  self.assertEqual(m.retain_stdout(q,self.output)['status'],'missing_or_linked')
  self.assertFalse(list(self.output.iterdir()))
 def test_original_file_exact_bytes_and_eight_mib_boundary(self):
  data=b'\x00\xff\r\n'*(2*1024*1024)
  p=self.d/'original';p.write_bytes(data);target=self.output/'original'
  r=m.retain_file(p,target)
  self.assertEqual(r['status'],'original_bytes');self.assertEqual(target.read_bytes(),data)
  self.assertEqual(r['sha256'],hashlib.sha256(data).hexdigest())
  p.write_bytes(data+b'x')
  self.assertEqual(m.retain_file(p,self.output/'oversize')['status'],'exceeds_bound')
  self.assertFalse((self.output/'oversize').exists())
 def test_marker_context_and_actual_shared_scrub(self):
  r=self.run_data(MARK+b'{"phase":"INSERTED"}\npassword=example-secret\nuser@example.test 127.0.0.1 12345678-1234-1234-1234-123456789abc\n')
  text=(self.output/'fuel-checkpoint-context.scrubbed.log').read_text()
  for secret in ('example-secret','user@example.test','127.0.0.1','12345678-1234-1234-1234-123456789abc'):self.assertNotIn(secret,text)
  for marker in ('HG_NATIVE_FUEL_PRE_ADVANCE','INSERTED','[REDACTED]','[EMAIL]','[IP]','[UUID]'):self.assertIn(marker,text)
  self.assertEqual(r['matched_markers'],1);self.assertEqual(r['retained_blocks'],1)
 def test_marker_plus_only_sixty_four_following_lines(self):
  data=MARK+b''.join(('line-%03d\n'%i).encode() for i in range(1,67))
  r=self.run_data(data);text=(self.output/'fuel-checkpoint-context.scrubbed.log').read_text()
  self.assertIn('line-064\n',text);self.assertNotIn('line-065\n',text)
  self.assertEqual(r['retained_blocks'],1)
 def test_first_four_separate_marker_blocks_only(self):
  data=b''.join(MARK+('block-%d\n'%i).encode()+b'padding\n'*70 for i in range(1,6))
  r=self.run_data(data);text=(self.output/'fuel-checkpoint-context.scrubbed.log').read_text()
  self.assertEqual(r['matched_markers'],5);self.assertEqual(r['retained_blocks'],4)
  for i in range(1,5):self.assertIn('block-%d\n'%i,text)
  self.assertNotIn('block-5\n',text)
 def test_early_marker_survives_outside_tail(self):
  r=self.run_data(MARK+b'{"phase":"SETTLED"}\n'+b'ordinary native output\n'*110000)
  self.assertIn('SETTLED',(self.output/'fuel-checkpoint-context.scrubbed.log').read_text())
  self.assertNotIn('SETTLED',(self.output/'native-stdout-tail.scrubbed.log').read_text())
  self.assertEqual(r['matched_markers'],1)
 def test_two_mib_single_line_is_explicitly_omitted(self):
  r=self.run_data(b'x'*(2*1024*1024))
  self.assertEqual(r['tail_scrub']['omitted_overlong_lines'],1)
  text=(self.output/'native-stdout-tail.scrubbed.log').read_text()
  self.assertIn('2097152 retained characters; limit 1024',text)
  self.assertLess(len(text),200)
 def test_tail_character_boundary_and_utf8_safe_bounds(self):
  for n,omitted in ((1024,0),(1025,1)):
   out,info=m.scrub_bounded(b'x'*n+b'\n',4096)
   self.assertEqual(info['omitted_overlong_lines'],omitted)
   if not omitted:self.assertEqual(out,b'x'*n+b'\n')
  data=b'\xff'*80+b'\n'
  for tail in (False,True):
   out,info=m.scrub_bounded(data,31,tail=tail)
   self.assertLessEqual(len(out),31);out.decode('utf-8')
   self.assertTrue(info['final_bound_applied'])
 def test_invalid_utf8_cannot_expand_tail_beyond_two_mib(self):
  data=(b'\xff'*256+b'\n')*8161
  r=self.run_data(data)
  self.assertTrue(r['tail_scrub']['final_bound_applied'])
  self.assertEqual(r['tail_scrub']['omitted_overlong_lines'],0)
 def test_context_drops_oversized_lines_and_preserves_later_lines(self):
  r=self.run_data(MARK+b'x'*1025+b'\n'+b'after-overlong\n')
  text=(self.output/'fuel-checkpoint-context.scrubbed.log').read_text()
  self.assertNotIn('x'*1025,text);self.assertIn('after-overlong',text)
  self.assertEqual(r['omitted_long_context_lines'],1)
 def test_raw_and_scrubbed_context_bounds(self):
  data=b''.join(MARK+(b'\xff'*1000+b'\n')*64+b'gap\n'*6 for _ in range(4))
  r=self.run_data(data)
  self.assertLessEqual(r['original_context']['bytes'],65536)
  self.assertLessEqual(r['scrubbed_context']['bytes'],65536)
  self.assertTrue(r['context_scrub']['final_bound_applied'])
  self.assertEqual(r['retained_blocks'],4)
 def test_128_mib_scan_boundary_without_preloading_file(self):
  p=self.d/'input.log'
  with p.open('wb') as f:
   f.write(MARK+b'early-marker\n')
   f.seek(128*1024*1024)
   f.write(b'\n'+MARK+b'late-marker\n')
  t=time.monotonic();r=m.retain_stdout(p,self.output)
  self.assertLess(time.monotonic()-t,15)
  self.assertEqual(r['scanned_bytes'],128*1024*1024)
  self.assertTrue(r['scan_limit_reached'])
  self.assertEqual(r['matched_markers'],1)
  context=(self.output/'fuel-checkpoint-context.scrubbed.log').read_text()
  self.assertIn('early-marker',context);self.assertNotIn('late-marker',context)
  self.assertIn('late-marker',(self.output/'native-stdout-tail.scrubbed.log').read_text())
 def test_real_cli_records_exact_checkout_and_diagnostic_status(self):
  p=self.d/'input.log';p.write_bytes(MARK+b'{"phase":"INSERTED"}\n')
  head=subprocess.check_output(['git','rev-parse','HEAD'],cwd=ROOT,text=True).strip()
  for profile in ('city','modern'):
   output=self.d/profile
   completed=subprocess.run([sys.executable,str(COLLECTOR),'--profile',profile,'--stdout',str(p),'--output',str(output)],cwd=ROOT,env={**os.environ,'GITHUB_SHA':head},capture_output=True,text=True,timeout=15)
   self.assertEqual(completed.returncode,0,completed.stderr)
   report=json.loads((output/'retention.json').read_text())
   self.assertEqual(report['source_commit'],head);self.assertEqual(report['checkout_head'],head)
   self.assertEqual(report['profile'],profile)
   self.assertEqual(report['status'],'diagnostic_only_no_acceptance_granted')
   self.assertEqual(report['stdout']['matched_markers'],1)
if __name__=='__main__':
 start=time.monotonic()
 runner=unittest.TextTestRunner(verbosity=2)
 result=runner.run(unittest.defaultTestLoader.loadTestsFromTestCase(Controls))
 report={'kind':'synthetic_collector_controls_v1','collector_bytes':len(COLLECTOR.read_bytes()),'collector_sha256':hashlib.sha256(COLLECTOR.read_bytes()).hexdigest(),'synthetic':True,'tests':result.testsRun,'failures':len(result.failures),'errors':len(result.errors),'skipped':len(result.skipped),'duration_seconds':time.monotonic()-start,'native_runtime_executed':False,'cases':[x for x in unittest.defaultTestLoader.getTestCaseNames(Controls)]}
 (OUT/'collector-controls.json').write_text(json.dumps(report,indent=2)+'\n')
 print(json.dumps(report))
 sys.exit(not result.wasSuccessful())
