"""Stage only the previously audited immutable Veil JAR for an isolated client."""
import hashlib
import io
import json
import os
import tempfile
import tomllib
import zipfile
from pathlib import Path
from audit_shader_candidates import fetch

ROOT=Path(__file__).resolve().parents[1]


def prepare(root=ROOT):
    root=Path(root).resolve()
    pin=json.loads((root/"addon/veil-test.lock.json").read_text())
    if (pin.get("schema")!=1 or pin.get("scope")!="disposable lighting client only; not managed delivery"
            or pin.get("minecraft")!="1.21.1" or pin.get("neoforge")!="21.1.259"
            or pin.get("filename")!="veil-neoforge-1.21.1-4.5.2.jar"
            or pin.get("url")!="https://cdn.modrinth.com/data/3KUWeVhG/versions/IpGnlNgK/veil-neoforge-1.21.1-4.5.2.jar"
            or pin.get("size")!=3402614
            or pin.get("sha256")!="e372d963f6b9162b68a5e4caeabde7e7ffbdf9ddaf03ebdf7ec47997e9718d66"):
        raise ValueError("Unexpected reviewed Veil pin")
    target=root/"addon/.veil-test-libs"
    if target.resolve()!=target:raise ValueError("Linked Veil staging directory")
    target.mkdir(parents=True,exist_ok=True)
    path=target/pin["filename"]
    if path.is_symlink():raise ValueError("Linked Veil test file")
    raw=path.read_bytes() if path.is_file() and path.stat().st_size==pin["size"] else b""
    if len(raw)!=pin["size"] or hashlib.sha256(raw).hexdigest()!=pin["sha256"]:
        raw=fetch(pin["url"],pin["size"],"cdn.modrinth.com")
    if len(raw)!=pin["size"] or any(hashlib.new(k,raw).hexdigest()!=pin[k] for k in ("sha1","sha256","sha512")):
        raise ValueError("Veil test artifact digest mismatch")
    with zipfile.ZipFile(io.BytesIO(raw)) as archive:
        name="META-INF/neoforge.mods.toml"
        if archive.namelist().count(name)!=1 or archive.getinfo(name).file_size>128*1024:
            raise ValueError("Invalid Veil metadata")
        meta=tomllib.loads(archive.read(name).decode("utf-8"))
        mods=[m for m in meta.get("mods",[]) if m.get("modId")=="veil" and m.get("version")=="4.5.2"]
        if len(mods)!=1:raise ValueError("Unexpected Veil identity")
    with tempfile.NamedTemporaryFile(dir=target,delete=False) as stream:
        temporary=Path(stream.name);stream.write(raw)
    try:os.replace(temporary,path)
    finally:temporary.unlink(missing_ok=True)
    print("Staged original audited Veil JAR:",pin["sha256"])
    return path


if __name__=="__main__":prepare()
