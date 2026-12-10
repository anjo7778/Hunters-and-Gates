"""Replay real retained native results at the JavaExec completion boundary."""
import json
import hashlib
from pathlib import Path
import sys
import tempfile
import unittest
import zipfile

ROOT=Path(__file__).resolve().parents[1]
sys.path.insert(0,str(ROOT/'tools'))
import require_native_process_result as gate


class NativeProcessResultControls(unittest.TestCase):
    def population(self, destination, phase, failed=False):
        directory=ROOT/'docs/verification/regional-integrated-1de5f4d'
        archive=directory/('original-reports.zip' if failed else 'population08-and-components-original.zip')
        label='windows-population-07' if failed else 'windows-combined-population-08'
        with zipfile.ZipFile(archive) as z:
            for suffix in (f'population-{phase}.json',f'population-{phase}-stopped.json'):
                members=[n for n in z.namelist() if '/city-population-native-'+label+'/' in n and n.endswith('/'+suffix)]
                self.assertEqual(1,len(members))
                (destination/suffix).write_bytes(z.read(members[0]))
        return '35177547bbcf9e7c1e0fdf967465b0cbbe0cc57b' if failed else '1de5f4d486c270623fdb2b2b45b9b82193d82b6f'

    def test_actual_fresh_and_distinct_reopen_results_pass(self):
        for phase in ('fresh','reopen'):
            with self.subTest(phase=phase),tempfile.TemporaryDirectory() as d:
                path=Path(d); source=self.population(path,phase)
                self.assertEqual('process_verified',gate.verify(path,'population',phase,source)['status'])

    def test_original_failed_population_reopen_is_a_failed_task(self):
        with tempfile.TemporaryDirectory() as d:
            path=Path(d); source=self.population(path,'reopen',failed=True)
            with self.assertRaisesRegex(ValueError,'successful observations'):
                gate.verify(path,'population','reopen',source)

    def test_original_failed_regional_fresh_is_a_failed_task(self):
        path=ROOT/'docs/verification/regional-native-d2771e8'
        with self.assertRaisesRegex(ValueError,'successful observations'):
            gate.verify(path,'regional-food','fresh','d2771e8bb7e3565c53c030c968bd3891ae9be61a')

    def test_actual_metadata_diagnostic_cannot_be_promoted_to_gameplay(self):
        path=ROOT/'docs/verification/regional-metadata-04b4ef6'
        source='04b4ef6bdafc711b75fc1d99a669eee7041a55d7'
        self.assertEqual('diagnostic_verified',gate.verify(path,'regional-food','fresh',source,True)['status'])
        with self.assertRaises(OSError): gate.verify(path,'regional-food','fresh',source)
        with self.assertRaisesRegex(ValueError,'separate fresh'):
            gate.verify(path,'regional-food','reopen',source,True)

    def test_success_cannot_be_rebound_to_another_source_or_process(self):
        with tempfile.TemporaryDirectory() as d:
            path=Path(d); source=self.population(path,'reopen')
            with self.assertRaisesRegex(ValueError,'another source'):
                gate.verify(path,'population','reopen','f'*40)
            stopped=path/'population-reopen-stopped.json'
            row=json.loads(stopped.read_bytes());row['process_id']+=1
            stopped.write_text(json.dumps(row),encoding='utf-8')
            with self.assertRaisesRegex(ValueError,'different processes'):
                gate.verify(path,'population','reopen',source)

    def test_synthetic_daily_extension_requires_successful_native_return(self):
        # Detached protocol control only; the retained original report is
        # unchanged and this copy is never classified as native evidence.
        with tempfile.TemporaryDirectory() as d:
            path=Path(d);source=self.population(path,'fresh')
            report=path/'population-fresh.json';row=json.loads(report.read_bytes())
            row['daily_schedule']={'mode':'native_natural_daylight','daylight_cycle':True}
            report.write_text(json.dumps(row),encoding='utf-8')
            stopped=path/'population-fresh-stopped.json';receipt=json.loads(stopped.read_bytes())
            receipt['report_sha256']=hashlib.sha256(report.read_bytes()).hexdigest()
            stopped.write_text(json.dumps(receipt),encoding='utf-8')
            with self.assertRaisesRegex(ValueError,'successful original native'):
                gate.verify(path,'population','fresh',source)
            receipt['normal_stop_completed']=False;stopped.write_text(json.dumps(receipt),encoding='utf-8')
            with self.assertRaisesRegex(ValueError,'successful original native'):
                gate.verify(path,'population','fresh',source)
            receipt['normal_stop_completed']=True;stopped.write_text(json.dumps(receipt),encoding='utf-8')
            self.assertEqual('process_verified',gate.verify(path,'population','fresh',source)['status'])

    def test_changed_report_bytes_or_missing_normal_stop_fail(self):
        with tempfile.TemporaryDirectory() as d:
            path=Path(d); source=self.population(path,'fresh')
            report=path/'population-fresh.json';report.write_bytes(report.read_bytes()+b'\n')
            with self.assertRaisesRegex(ValueError,'bytes changed'):
                gate.verify(path,'population','fresh',source)
            (path/'population-fresh-stopped.json').unlink()
            with self.assertRaises(OSError): gate.verify(path,'population','fresh',source)


if __name__=='__main__': unittest.main()
