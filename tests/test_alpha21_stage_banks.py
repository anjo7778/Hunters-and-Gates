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
from run_alpha2_shared_monarch import stage_banks


def field(kind, name, data):
    return struct.pack('>BH', kind, len(name)) + name.encode() + data


def compound(name, *items):
    return field(10, name, b''.join(items)+b'\0')


def uid(name, i):
    return field(11, name, struct.pack('>I', 4)+uuid.UUID(int=i).bytes)


class StageBankTests(unittest.TestCase):
    def read(self, *, receipt=7, xp=253.0, level=152, points=6, owner=1, amount=4928, early=False, duplicate=False, deposit=5085.0):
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
                data=gzip.compress(compound('',uid('UUID',1),compound('neoforge:attachments',stats),
                    compound('NeoForgeData',compound('PlayerPersisted',record))))
                if index==2:
                    (folder/'partial-bank.original.nbt').write_bytes(data)
                    console='HG_AUTHORITY_SETTLED_BANK PARTIAL '+hashlib.sha256(data).hexdigest()+'\n'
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
            return stage_banks(root,dict(identity='iron_body',actor=str(uuid.UUID(int=1)),returned_stages=stages),console)

    def test_exact_partial(self):
        self.assertEqual([0,0,4928],[record['award'] for record in self.read()])

    def test_wrong_stage_or_receipt(self):
        for case in (dict(receipt=5),dict(early=True),dict(duplicate=True),dict(deposit=5086.0),dict(owner=10),dict(amount=4000)):
            with self.subTest(case=case), self.assertRaises(ValueError):
                self.read(**case)

    def test_nonconservation(self):
        for case in (dict(xp=254),dict(xp=float('nan')),dict(points=9),dict(level=151),dict(xp=5181)):
            with self.subTest(case=case), self.assertRaises(ValueError):
                self.read(**case)
