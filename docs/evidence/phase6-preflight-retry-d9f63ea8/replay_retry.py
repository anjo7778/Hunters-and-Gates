import ast,hashlib,json,subprocess,sys,zipfile,xml.etree.ElementTree as ET
from pathlib import Path
sys.dont_write_bytecode=True
ROOT=Path("/home/agent/phase6-final-code")
SOURCE="d9f63ea8931cc8e4d7614caf3db3be11f8bd1c36"
sys.path.insert(0,str(ROOT/"tools"))
import verify_god_acquisition as god
import verify_npc_aegis_acquisition as npc
import verify_phase6_workshop_preflight as preflight
helper=Path("/workspace/scratch/0cdc2a3b60e1/phase6-preflight-originals-d9/review_originals.py")
data=helper.read_bytes()
assert hashlib.sha1(b"blob "+str(len(data)).encode()+b"\0"+data).hexdigest()=="66edd777391de7c2e82b90845e2205ad4a7333d8"
parsed=ast.parse(data)
definitions=[node for node in parsed.body if isinstance(node,ast.FunctionDef) and node.name in {"digest","replay_acquisition"}]
assert len(definitions)==2
namespace={"ROOT":ROOT,"SOURCE":SOURCE,"Path":Path,"hashlib":hashlib,"json":json,"god":god,"npc":npc}
exec(compile(ast.Module(body=definitions,type_ignores=[]),str(helper),"exec"),namespace)
replay=namespace["replay_acquisition"]; digest=namespace["digest"]
god.assert_clean_source(ROOT,SOURCE)
originals=Path("/home/agent/phase6-ci-preflight-d9-attempt2/originals")
aliases=originals.parent/"verifier-input-aliases"
expected=preflight.methods(ROOT); assert len(expected)==55
native=preflight.verify_report(originals/"native.xml",expected)
hosted=json.loads((originals/"result.json").read_bytes())
assert hosted["source_commit"]==SOURCE
assert native["status"]=="pass" and native["passed"]==55
assert all(hosted[key]==value for key,value in native.items())
parsed_xml=ET.fromstring((originals/"native.xml").read_bytes())
cases=list(parsed_xml.iter("testcase"))
assert len(cases)==55 and len({(c.get("classname"),c.get("name")) for c in cases})==55
assert not any(list(parsed_xml.iter(tag)) for tag in ("failure","error","skipped"))
npc_review=replay(originals/"npc-aegis-acquisition","npc",aliases)
player_review=replay(originals/"god-acquisition","god",aliases)
old=Path("/workspace/scratch/0cdc2a3b60e1/phase6-preflight-originals-d9/linux-15785076880.original.zip")
with zipfile.ZipFile(old) as z:
    fresh={name:z.read(name+"/fresh-world.marker")!=(originals/name/"fresh-world.marker").read_bytes() for name in ("god-acquisition","npc-aegis-acquisition")}
assert all(fresh.values())
receipt={
"schema":1,"kind":"independent_strict_data_replay_of_the_single_unchanged_linux_retry",
"source_commit":SOURCE,"source_tree":subprocess.check_output(["git","rev-parse","HEAD^{tree}"],cwd=ROOT,text=True).strip(),
"run_id":47227833447,"run_attempt":2,"job_id":144720936795,"artifact_id":15789856473,
"archive_sha256":"65355fe916d9eb64cffe10fe00d949af556df83dad102678ad7891813d74cc5c",
"data_replay_helper_blob":"66edd777391de7c2e82b90845e2205ad4a7333d8",
"verifier_source_sha256":{name:digest(ROOT/"tools"/name) for name in ("verify_god_acquisition.py","verify_npc_aegis_acquisition.py","verify_phase6_workshop_preflight.py")},
"native":native,"native_report_sha256":digest(originals/"native.xml"),"native_unique_cases":len(cases),
"player":player_review,"npc":npc_review,"fresh_markers_differ_from_first_attempt":fresh,
"whole_job_outcome":"success",
"scope":"Exact original retry data replay through unchanged d9 verifiers; no new native execution, source/timer change or additional rerun. Original attempt1 Linux failure remains preserved separately.",
"compiled_byte_limit":"Every declared source file was rehashed against clean d9. Original hosted verification covers its compiled workspace; those class bytes are not retained in this artifact and were not independently rehashed here."
}
durable=Path("/workspace/scratch/0cdc2a3b60e1/phase6-preflight-retry-d9")
text=json.dumps(receipt,indent=2)+"\n"
(durable/"original-data-replay-review.json").write_text(text)
print(json.dumps({"receipt":str(durable/"original-data-replay-review.json"),"sha256":hashlib.sha256(text.encode()).hexdigest(),"native":native,"player":player_review,"npc":npc_review,"fresh_markers":fresh},indent=2))
