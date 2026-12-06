#!/usr/bin/env python3
"""Saved-only IS1 evidence checker. No network, native execution, or source edits."""
from pathlib import Path
from decimal import Decimal, ROUND_FLOOR, ROUND_CEILING
import hashlib, json, re, sys
import xml.etree.ElementTree as ET

SOURCE="3371ba1754a2d1dfe01f49381279204d39e3bffa"
TREE="4dce9249178b32010c0ea2117b10b4e50dde9817"
PARENT="e210d901071405b682af9888d9efe6c5acc4f430"
CASE="nativetournamentreturnmovesonlyaftersectiontraversal"
MESSAGE="The saved native return destination is already loaded, unobstructed, dry and supported for the actual actor bounds"
ROOT=Path(sys.argv[1] if len(sys.argv)>1 else Path(__file__).parent)
manifest=json.loads((ROOT/"inputs.json").read_bytes())
checks=[]
def check(name, value):
    if not value: raise AssertionError(name)
    checks.append(name)
def identity(b):
    return {"size_bytes":len(b),"sha256":hashlib.sha256(b).hexdigest(),
            "git_blob":hashlib.sha1(b"blob "+str(len(b)).encode()+b"\0"+b).hexdigest()}
records={}; raw={}; text={}
check("fixed source/run/job/artifact binding",
      (manifest["source_commit"],manifest["source_tree"],manifest["sole_parent"],
       manifest["run_id"],manifest["job_id"],manifest["artifact_id"])==
      (SOURCE,TREE,PARENT,47619282411,145986451486,15974424761))
check("nineteen unique saved input roles",len(manifest["inputs"])==19 and len({r["name"] for r in manifest["inputs"]})==19)
for r in manifest["inputs"]:
    name=r["name"]; b=(ROOT/r["file"]).read_bytes()
    check(name+" exact size/SHA256/Git identity",identity(b)=={k:r[k] for k in ("size_bytes","sha256","git_blob")})
    check(name+" complete saved readback declaration",r["full_readback"] is True)
    t=b.decode("utf-8")
    check(name+" strict UTF8 roundtrip",t.encode("utf-8")==b)
    records[name]=r; raw[name]=b; text[name]=t
obj={name:json.loads(b) for name,b in raw.items() if records[name]["file"].endswith(".json")}
custody=obj["custody"]
check("root original custody exact source",custody["head"]==SOURCE and custody["tree"]==TREE)
check("root original custody exact artifact/job/run",(custody["artifact_id"],custody["run_id"],custody["job_id"])==(15974424761,47619282411,145986451486))
check("root all-archive CRC declaration",custody["all265_archive_members_CRC_verified_before_interpretation"] is True)
for name in ("full_xml","without_xml","collection","full_snapshot","without_snapshot","result"):
    r=records[name]; c=[v for v in custody["preserved"] if v["path"]==r["original_member"]]
    check(name+" matches whole original member custody",len(c)==1 and all(c[0][k]==r[k] for k in ("git_blob","sha256","size_bytes")) and c[0]["complete_original"] is True and c[0]["full_readback"] is True)
check("original job-log budget spent without retry",obj["log_failure"]["endpoint_requests"]==1 and obj["log_failure"]["retry_allowed"] is False and obj["log_failure"]["kind"]=="original-job-log-retrieval-failed-spent")
binding=obj["source_binding"]
check("actual immutable source and sole parent",binding["commit"]==SOURCE and binding["tree"]==TREE and binding["ordered_parents"]==[PARENT])
check("actual push attempt one",binding["event"]=="push" and binding["attempt"]==1)
check("actual source composition peer",binding["complete_actual_composition_peer"]["git_blob"]==records["composition_peer"]["git_blob"] and obj["composition_peer"]["status"]=="CLEAR_IS1_ACTUAL_COMPOSITION")
terminal=obj["terminal"]
check("both run and job terminal failure",terminal["status"]==terminal["job_status"]=="completed" and terminal["conclusion"]==terminal["job_conclusion"]=="failure")
responses=[json.loads(r["value"]["structuredContent"]["content"]) for r in terminal["responses"]]
run=next(r for r in responses if r.get("id")==47619282411)
jobs=next(r for r in responses if "jobs" in r)["jobs"]
job=next(j for j in jobs if j["id"]==145986451486)
check("full terminal metadata source matches",run["head_sha"]==job["head_sha"]==SOURCE and run["event"]=="push" and run["run_attempt"]==job["run_attempt"]==1)
steps={s["number"]:s for s in job["steps"]}
for n in (14,15,16,17,18,19,20,22,23,26):
    check("original step "+str(n)+" success",steps[n]["status"]=="completed" and steps[n]["conclusion"]=="success")
check("optional-Society-absent step21 failure",steps[21]["conclusion"]=="failure")
check("package/upload remain skipped",steps[24]["conclusion"]==steps[25]["conclusion"]=="skipped")

xml_facts={}; literal_spans=[]
def literal(name,start,end,label):
    b=raw[name][start:end]
    literal_spans.append({"input":name,"source_identity":identity(raw[name]),
                         "label":label,"start_utf8":start,"end_utf8":end,
                         "identity":identity(b),"text":b.decode("utf-8")})
for name,expected_count,expected_failed in (("full_xml",1011,0),("without_xml",595,1)):
    root=ET.fromstring(raw[name]); cases=root.findall(".//testcase")
    failed=[c for c in cases if c.findall("failure") or c.findall("error")]
    skipped=[c for c in cases if c.findall("skipped")]
    target=[c for c in cases if c.get("name")==CASE]
    check(name+" exact testcase count",len(cases)==expected_count)
    check(name+" exact failing count",len(failed)==expected_failed)
    check(name+" zero skipped",not skipped)
    check(name+" exactly one target case",len(target)==1)
    problems=[{"tag":e.tag,"attributes":dict(e.attrib),"text":e.text} for e in target[0] if e.tag in ("failure","error")]
    if expected_failed:
        check("only initial standability assertion failed",failed==target and len(problems)==1 and problems[0]["attributes"]["message"]=="(-4974929, -60, -4127923) "+MESSAGE)
    pattern=rb'<testcase\b[^>]*\bname="'+CASE.encode()+rb'"[^>]*(?:/>|>.*?</testcase>)'
    found=list(re.finditer(pattern,raw[name],re.S))
    check(name+" exact original target literal unique",len(found)==1)
    literal(name,found[0].start(),found[0].end(),"complete original target testcase")
    xml_facts[name]={"testcase_entries":len(cases),"distinct_class_name_pairs":len({(c.get("classname"),c.get("name")) for c in cases}),
                     "failed_entries":len(failed),"skipped_entries":len(skipped),
                     "target":dict(target[0].attrib),"target_problems":problems}
result=obj["result"]
check("result exact source",result["commit"]==SOURCE)
check("result full counts agree",result["native_integration"]=={"status":"pass","tests":1011,"failed":0,"skipped":0})
check("result absent counts agree",result["without_optional_society"]=={"status":"fail","tests":595,"failed":1,"skipped":0})
check("result unit summary",result["unit_tests"]=={"status":"pass","tests":951,"failed":0,"skipped":0})
check("later return sidecars absent",all(result["tournament_return_diagnostics"]["files"][p]["status"]=="missing" for p in ("full","without-society")))
collection=obj["collection"]
check("collector source and diagnostic-only scope",collection["source_commit"]==SOURCE and collection["acceptance"] is False)
expected_predicate_names=["server_level","finite_destination","body_below_min_height","body_above_max_height","body_outside_world_border","body_area_available","body_no_collision","body_loaded_and_unobstructed","floor_chunk_present","body_contains_liquid","floor_sturdy_up"]
snapshots={}; derived_geometry={}
for role,profile,value,write,view in (("full_snapshot","full",True,False,"37"),("without_snapshot","without-society",False,True,"19")):
    s=obj[role]; o=s["observation"]; predicates=o["original_predicates"]
    check(role+" original source/kind/bound",s["source_commit"]==SOURCE and s["kind"]=="read_only_tournament_initial_standability_v1" and s["original_test_timeout_ticks"]=="100")
    check(role+" complete normal invocation",o["original_call_returned"] is True and o["original_call_result"] is value and all(o[k] is True for k in ("standable_entered","standable_scope_ended","body_helper_entered","body_helper_scope_ended","translated_body_captured","feet_construction_captured_nonnull")))
    check(role+" no observer errors or saturation",o["observer_error"] is False and o["counter_saturated"] is False)
    check(role+" exact original support return",o["original_support_setBlock"]=={"captured_normal_return":True,"value":write})
    check(role+" exact predicate schema",list(predicates)==expected_predicate_names)
    values=[True,True,False,False,False,True,value,value,True,False,True]
    for i,key in enumerate(expected_predicate_names):
        want={"captured_normal_return":True,"value":values[i]} if value or i<8 else {"captured_normal_return":False,"value":None}
        check(role+" original predicate "+key,predicates[key]==want)
    check(role+" available body and no recorded neighbor fallback",o["original_body_chunk_returns"]=="1" and o["original_body_missing_chunks"]=="0" and o["first_missing_body_chunk"] is None and o["original_view_block_state_decisions"]==view and o["original_view_unavailable_neighbour_decisions"]=="0")
    check(role+" native coordinate strings retained",all(type(x) is str for key in ("original_start","original_destination") for x in s[key]) and all(type(x) is str for x in o["translated_body"]))
    check(role+" publication byte and UTF16 line caps",len(raw[role])<=8192 and max(len(line.encode("utf-16-le"))//2 for line in re.split(r"\r\n|\r|\n",text[role]))<=512)
    c=collection["files"][profile]
    check(role+" exact copied-original manifest",c["status"]=="copied_original" and c["complete_original_retained"] is True and c["byte_identical"] is True and c["original_bytes"]==c["copied_bytes"]==records[role]["size_bytes"] and c["sha256"]==records[role]["sha256"])
    snapshots[profile]=s
    start=list(map(Decimal,s["original_start"])); dest=list(map(Decimal,s["original_destination"])); body=list(map(Decimal,o["translated_body"]))
    check(role+" original ten-block horizontal destination",dest[0]-start[0]==-10 and dest[1:]==start[1:])
    def floor(v):return int(v.to_integral_value(rounding=ROUND_FLOOR))
    def last(v):return int(v.to_integral_value(rounding=ROUND_CEILING))-1
    chunks=[floor(body[0])//16,last(body[3])//16,floor(body[2])//16,last(body[5])//16]
    check(role+" derived one covered body chunk",chunks[0]==chunks[1] and chunks[2]==chunks[3])
    derived_geometry[profile]={"derived_from_original_decimal_strings_only":True,"start_chunk":[floor(start[0])//16,floor(start[2])//16],"body_chunk":[chunks[0],chunks[2]],"floor_cell_from_source_formula":[floor(dest[0]),floor(dest[1])-1,floor(dest[2])],"template_origin_rotation_and_blocker_unmeasured":True}
    literal(role,0,len(raw[role]),"whole original bounded operand snapshot")
check("source available-before-noCollision short circuit",re.search(r"BODY_AREA_AVAILABLE,\s*terrain\.areaAvailable\(box\)\)\s*&&.*?BODY_NO_COLLISION,\s*terrain\.noCollision\(context, box\)\)",text["combat"],re.S) is not None)
check("source false-body skips later guards",re.search(r"if\(!StandableObservation\.predicate\(observation, StandableObservation\.BODY_LOADED_AND_UNOBSTRUCTED,.*?\|\|!StandableObservation\.predicate\(observation, StandableObservation\.FLOOR_CHUNK_PRESENT,.*?\|\|StandableObservation\.predicate\(observation, StandableObservation\.BODY_CONTAINS_LIQUID,.*?return false;",text["targets"],re.S) is not None)
check("source native entity collision delegation","return level.getEntityCollisions(context, box);" in text["combat"])
check("source exact available-neighbor fallback","? Blocks.BARRIER.defaultBlockState() : chunk.getBlockState(position);" in text["combat"])
check("source support one cell only",text["fixture"].count("f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2)")==1)
check("source original floor restored","if (floor != null) level.setBlock(floor, oldFloor, 2);" in text["fixture"])
check("source initial assertion precedes return tag and witnesses",text["fixture"].index(MESSAGE)<text["fixture"].index('var saved = new CompoundTag(); saved.putString("dimension"')<text["fixture"].index("var witnesses = List.of(f.witness(), f.witness());"))
check("source source-binding publication","report.put(\"source_commit\", commit != null && commit.matches(\"[0-9a-f]{40}\") ? commit : null);" in text["fixture"])
check("source collision counter only original block decisions","trace.blockStateReturns = increment(trace, trace.blockStateReturns);" in text["helper"] and "if (value) trace.unavailableNeighbourReturns = increment(trace, trace.unavailableNeighbourReturns);" in text["helper"])
for name,a,b,label in (
 ("fixture",81,143,"whole original test chronology with passive taps"),
 ("fixture",315,358,"whole current fixture setup/cleanup"),
 ("targets",63,82,"original lazy standability chain"),
 ("combat",398,409,"original availability/noCollision lazy sequence"),
 ("combat",581,655,"whole LoadedTerrain current view"),
 ("helper",199,243,"original body and fallback observation accounting"),
 ("fixture",154,215,"bounded profile publication")):
    lines=text[name].splitlines(keepends=True); before="".join(lines[:a-1]).encode("utf-8"); part="".join(lines[a-1:b]).encode("utf-8")
    literal(name,len(before),len(before)+len(part),label)
check("independent CI collision interpretation matches",obj["ci_review"]["status"]=="COMPLETE_IS1_COLLISION_BOUNDARY_SOURCE_CHALLENGE" and obj["ci_review"]["source"]==SOURCE and obj["ci_review"]["actual_comparison"]["without"]["body_no_collision"] is False)
check("prior episode remains different source","initial_standability_failure_analysis" in obj["prior_analysis"]["kind"] and obj["prior_analysis"]["source"]["head"]==PARENT and obj["prior_analysis"]["repair_decision"]["selected"] is False)

proof={"schema":1,"status":"IS1_ACTUAL_INITIAL_COLLISION_BOUNDARY_VERIFIED",
       "checks":len(checks),"check_names":checks,"source_commit":SOURCE,"source_tree":TREE,"sole_parent":PARENT,
       "run_id":47619282411,"job_id":145986451486,"artifact_id":15974424761,
       "verified_inputs":{n:identity(b) for n,b in raw.items()},
       "xml":xml_facts,"unit_tests_reported_by_result":result["unit_tests"],
       "original_predicate_snapshots":snapshots,"derived_geometry":derived_geometry,
       "metadata_chronology":[steps[n] for n in (14,15,16,17,18,19,21,22,23,24,25,26)],
       "limits":["Original job log unavailable and permanently spent; this proof uses preserved archive members and complete terminal metadata.",
                 "Archive-wide CRC/safe-name verification is attributed to root custody; this checker independently verifies only the six selected original text bodies.",
                 "The native noCollision branch is isolated, but no blocker, collision-shape identity or complete native default-method traversal is retained.",
                 "Floor/liquid/sturdy are not evaluated after this normal false-body result; their missing captures are not false values.",
                 "Captured positions are exact strings. The assertion coordinate prefix is not treated as a proven template origin.",
                 "This episode does not establish the original CA2 failed constituent or a Society dependency cause.",
                 "No source change, native execution, original request, pose, bound or timer alteration is performed."]}
(ROOT/"proof.json").write_text(json.dumps(proof,indent=2,ensure_ascii=True)+"\n")
(ROOT/"literals.json").write_text(json.dumps({"schema":1,"kind":"IS1_original_and_source_exact_literal_spans","spans":literal_spans},indent=2,ensure_ascii=True)+"\n")
print(json.dumps({"status":proof["status"],"checks":len(checks),"proof":identity((ROOT/"proof.json").read_bytes()),"literals":identity((ROOT/"literals.json").read_bytes()),"xml":xml_facts},indent=2))
