import base64
import hashlib
import json
from pathlib import Path
import struct
import unittest
import zlib

ROOT=Path(__file__).resolve().parents[1]
ASSETS=ROOT/"addon/src/main/resources/assets/huntersgates"

class SlimeRigPayloadTests(unittest.TestCase):
    def test_original_mesh_clip_payload(self):
        rig=ASSETS/"meshes/bestiary/green_slime"
        compressed=b"".join(base64.b64decode(json.loads((rig/f"part_{i}.json").read_text())["data"],validate=True) for i in range(4))
        self.assertEqual(len(compressed),18008)
        self.assertEqual(hashlib.sha256(compressed).hexdigest(),"5362277cc252ae3c84315b1999878b0b618dee84ef2f26d3b94b0587e62c5d96")
        raw=zlib.decompress(compressed)
        self.assertEqual(len(raw),33293)
        self.assertEqual(hashlib.sha256(raw).hexdigest(),"754da9ea1495f53bcb8a25dc61c950d53e1aa702c0a7c8114b4de224d564ead1")
        vertices,indices=struct.unpack_from("<HH",raw)
        self.assertEqual((vertices,indices),(803,4560))
        for i in range(vertices):
            v=struct.unpack_from("<3h3b2H4B4B",raw,4+21*i)
            self.assertTrue(all(j<4 for j in v[8:12]))
            self.assertEqual(sum(v[12:16]),255)
        offset=4+21*vertices
        self.assertTrue(all(i<vertices for i in struct.unpack_from("<"+"H"*indices,raw,offset)))
        offset+=indices*2
        for frames in (41,10,9,7,9):
            self.assertEqual(struct.unpack_from("<H",raw,offset)[0],frames)
            offset+=2+frames*4*12*2
        self.assertEqual(offset,len(raw))
        self.assertEqual(hashlib.sha256((ASSETS/"textures/entity/bestiary/green_slime.png").read_bytes()).hexdigest(),
                         "df160c995a7140049b259c8b9974130f498a577f1e50312b1e7bed17b2f44927")
