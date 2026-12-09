import hashlib,json,sys,xml.etree.ElementTree as ET
from pathlib import Path
folder=Path("work")/sys.argv[1]
launch=json.loads((folder/"launch.json").read_text())
assert "test" in launch["command"],"No root JVM test task in this launch"
xml=sorted((folder/"jvm").glob("TEST-*.xml"));assert xml
counts={k:0 for k in ("tests","failures","errors","skipped")};files={}
for path in xml:
 raw=path.read_bytes();root=ET.fromstring(raw)
 for k in counts:counts[k]+=int(root.get(k,"0"))
 files[path.name]=hashlib.sha256(raw).hexdigest()
assert counts["tests"]==sum(len(list(ET.parse(p).iter("testcase"))) for p in xml)
assert not any(counts[k] for k in ("failures","errors","skipped")),counts
result=dict(status="pass",scope="root_jvm_results_only",source_commit=launch["source"],suites=len(xml),counts=counts,xml_sha256=files)
(folder/"jvm-independent-count.json").write_text(json.dumps(result,indent=2)+"\n",encoding="utf-8")
print(json.dumps({k:v for k,v in result.items() if k!="xml_sha256"}))
