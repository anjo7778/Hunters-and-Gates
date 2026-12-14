"""Synthetic decoder negatives only. Never write into a Minecraft directory."""
import gzip
import hashlib
from pathlib import Path
import struct
import sys
import tempfile
import unittest
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / 'tools'))
import json
from unittest.mock import patch
from run_alpha2_shared_monarch import stage_banks, failed_stage_diagnostic


def field(kind, name, data):
    return struct.pack('>BH', kind, len(name)) + name.encode() + data


def compound(name, *items):
    return field(10, name, b''.join(items)+b'\0')


def uid(name, i):
    return field(11, name, struct.pack('>I', 4)+uuid.UUID(int=i).bytes)


class StageBankTests(unittest.TestCase):
    def read(self, *, receipt=7, xp=253.0, level=152, points=6, owner=1, amount=4928, early=False, duplicate=False, deposit=5085.0, failure=None, log_change=None):
        with tempfile.TemporaryDirectory() as temp:
            root=Path(temp).resolve()
            folder=root/'shared-monarch-evidence'/'iron_body'
            folder.mkdir(parents=True)
            stages=[]
            for index, kind in enumerate(('DISCOVERY', 'ATTUNEMENT', 'PARTIAL')):
                state=(level,xp,points) if index==2 else (150,157.0,0)
                stats=compound('sololeveling:player_variables',
                    *(field(6,k,struct.pack('>d',v)) for k,v in zip(('Level','Xp','SkillPoints'),state)))
                marker=compound('iron_body/PARTIAL',field(3,'schema',struct.pack('>i',1)),
                    uid('owner',owner),uid('attempt',6),uid('receipt',receipt),field(3,'xp',struct.pack('>i',amount)))
                record=compound('huntersgates:monarch_stage_xp_v1',marker) if index==2 or early else b''
                data=gzip.compress(compound('',uid('UUID',1),field(3,'Age',struct.pack('>i',index)),
                    compound('neoforge:attachments',stats),
                    compound('NeoForgeData',compound('PlayerPersisted',record))))
                if index==2:
                    (folder/'partial-bank.original.nbt').write_bytes(data)
                    payment=dict(actor=str(uuid.UUID(int=1)),attempt=str(uuid.UUID(int=6)),amount=4928,
                                 stage="PARTIAL",prior_level=150.,prior_points=0.,prior_xp=157.,
                                 level=152.,points=6.,xp=253.)
                    if isinstance(log_change,dict):
                        payment.update(log_change)
                    reward="HG_AUTHORITY_NATIVE_REWARD "+json.dumps(payment)+"\n"
                    bank="HG_AUTHORITY_SETTLED_BANK PARTIAL "+hashlib.sha256(data).hexdigest()+"\n"
                    console=reward+bank
                    if log_change=="missing":console=bank
                    if log_change=="repeated":console=reward+console
                    if log_change=="reversed":console=bank+reward
                    if log_change=="keys":console=console.replace('{"actor":','{"amount":4928,"actor":')
                    if log_change=="trailing":console+="HG_AUTHORITY_SETTLED_BANK PARTIAL bad\n"
                    if duplicate:
                        console+=console
                    pending=compound('sololeveling:player_variables',
                        *(field(6,k,struct.pack('>d',v)) for k,v in zip(('Level','Xp','SkillPoints'),(150,deposit,0))))
                    data=gzip.compress(compound('',uid('UUID',1),compound('neoforge:attachments',pending),
                        compound('NeoForgeData',compound('PlayerPersisted',record))))
                (folder/(kind.lower()+'-player.original.nbt')).write_bytes(data)
                stages.append(dict(kind=kind,attempt=str(uuid.UUID(int=index*2+2)),
                                   player_sha256=hashlib.sha256(data).hexdigest(),
                                   **{'return':str(uuid.UUID(int=index*2+3))}))
            if failure is not None:
                for stage in stages:
                    stem=stage['kind'].lower()
                    world=folder/(stem+'-world.original.nbt')
                    world.write_bytes(stem.encode())
                    stage.update(world_file=world.relative_to(root).as_posix(),
                                 world_sha256=hashlib.sha256(world.read_bytes()).hexdigest(),
                                 player_file=(folder/(stem+'-player.original.nbt')).relative_to(root).as_posix())
                row=dict(identity='iron_body',schema=1,status='failed',combined_journey_qualified=False,
                         scope='diagnostic_only_original_return_checkpoints',starting={'level':150},
                         actor=str(uuid.UUID(int=1)),returned_stages=stages,completed_return_checkpoints=3)
                if failure=='repeated':
                    first=folder/'discovery-world.original.nbt'
                    world.write_bytes(first.read_bytes())
                    stages[-1]['world_sha256']=stages[0]['world_sha256']
                elif failure=='world':
                    world.write_bytes(b'changed')
                elif failure=='path':
                    stages[0]['world_file']='../discovery-world.original.nbt'
                elif isinstance(failure,dict):
                    row.update(failure)
                (folder/'journey.failure.original.json').write_text(json.dumps(row),encoding='utf-8')
                log=root/'console.original.log'
                log.write_text(console,encoding='utf-8')
                with patch('run_alpha2_shared_monarch.profile',return_value={'start':{'level':150}}):
                    return failed_stage_diagnostic(root,'iron_body',log)
            return stage_banks(root,dict(identity='iron_body',actor=str(uuid.UUID(int=1)),returned_stages=stages),console)

    def test_exact_partial(self):
        self.assertEqual([0,0,4928],[record['award'] for record in self.read()])

    def test_native_payment_log_and_original_banks_must_agree(self):
        for change in ("missing","repeated","reversed","keys","trailing",
                       dict(actor=str(uuid.UUID(int=2))),dict(attempt=str(uuid.UUID(int=4))),
                       dict(stage="COMPLETE"),dict(amount=4929),dict(prior_level=151),
                       dict(prior_xp=157.25),dict(prior_points=False),dict(level=153),
                       dict(xp=253.01),dict(points=9),dict(other=0)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.read(log_change=change)

    def test_wrong_stage_or_receipt(self):
        for case in (dict(receipt=5),dict(early=True),dict(duplicate=True),dict(deposit=5086.0),dict(owner=10),dict(amount=4000)):
            with self.subTest(case=case), self.assertRaises(ValueError):
                self.read(**case)

    def test_nonconservation(self):
        for case in (dict(xp=254),dict(xp=float('nan')),dict(points=9),dict(level=151),dict(xp=5181)):
            with self.subTest(case=case), self.assertRaises(ValueError):
                self.read(**case)

    def test_failed_returns_are_diagnostics_only(self):
        report=self.read(failure={})
        self.assertIs(report['combined_journey_qualified'],False)
        self.assertEqual([0,0,4928],[item['award'] for item in report['returned_banks']])
        for change in ('world','path','repeated',{'status':'passed'},{'combined_journey_qualified':True},
                       {'completed_return_checkpoints':2},{'identity':'creation'},{'starting':{}}):
            with self.subTest(change=change), self.assertRaises(ValueError):
                self.read(failure=change)
        with self.assertRaises(ValueError):
            self.read(failure={},duplicate=True)
