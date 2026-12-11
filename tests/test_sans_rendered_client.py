"""Parser controls only. Generated PNGs are not gameplay/render evidence."""
from pathlib import Path
import importlib.util,struct,sys,tempfile,unittest,zlib

TOOLS=Path(__file__).resolve().parents[1]/'tools'
sys.path.insert(0,str(TOOLS))
import run_sans_rendered_client as rendered

def chunk(kind,data):return struct.pack('>I',len(data))+kind+data+struct.pack('>I',zlib.crc32(kind+data)&0xffffffff)

def fixture(width=1280,height=720,uniform=False):
    header=struct.pack('>IIBBBBB',width,height,8,2,0,0,0)
    row=(bytes(width*3) if uniform else bytes(i%251 for i in range(width*3)))
    return b'\x89PNG\r\n\x1a\n'+chunk(b'IHDR',header)+chunk(b'IDAT',zlib.compress((b'\0'+row)*height))+chunk(b'IEND',b'')

class OriginalRenderedPngControls(unittest.TestCase):
    def check(self,data,valid=False):
        with tempfile.TemporaryDirectory() as directory:
            path=Path(directory)/'parser-fixture.png';path.write_bytes(data)
            if valid:self.assertRegex(rendered.png(path),r'^[0-9a-f]{64}$')
            else:
                with self.assertRaises(ValueError):rendered.png(path)

    def test_bounded_complete_parser_fixture(self):self.check(fixture(),True)
    def test_old_small_window_does_not_qualify_gui2(self):self.check(fixture(960,540))
    def test_uniform_empty_frame_is_rejected(self):self.check(fixture(uniform=True))
    def test_truncated_native_pixels_are_rejected(self):self.check(fixture()[:-20])
    def test_modified_crc_is_rejected(self):
        data=bytearray(fixture());data[29]^=1;self.check(data)
    def test_trailing_content_is_rejected(self):self.check(fixture()+b'copied evidence')
    def test_duplicate_header_is_rejected(self):
        data=fixture();self.check(data[:33]+data[8:33]+data[33:])
    def test_oversized_inflate_is_rejected_without_expansion(self):
        data=fixture();header=data[:33];pixels=zlib.compress(bytes(5*1024**2))
        self.check(header+chunk(b'IDAT',pixels)+chunk(b'IEND',b''))
    def test_empty_file_is_rejected(self):self.check(b'')
    def test_missing_file_is_rejected(self):
        with tempfile.TemporaryDirectory() as directory:
            with self.assertRaises(ValueError):rendered.png(Path(directory)/'absent.png')

if __name__=='__main__':unittest.main()
