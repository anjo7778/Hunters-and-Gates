(function reviewRetainedCoreProducer(I,G){
"use strict";
const checks=[];function ok(v,name){checks.push({name,pass:!!v});if(!v)throw Error(name);}const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const D=JSON.parse(I.derivation),S=JSON.parse(I.spec),F=JSON.parse(I.firstInspection),P=JSON.parse(I.sourcePlan),M=JSON.parse(I.copyMetadata),T=JSON.parse(I.terminal);
const primary=D.records.filter(r=>["producer","workflow","spec"].includes(r.role));
ok(primary.length===3,"three exact primary derivation records");
for(const r of primary){
 const before=I["base_"+r.role],after=I[r.role];
 ok(same(G.identity(before),r.before),r.role+" whole baseline identity");
 ok(same(G.identity(after),r.after),r.role+" whole candidate identity");
 let text=before;
 for(const [index,e] of r.sequential_utf16_edits.entries()){
  ok(Number.isInteger(e.start_utf16)&&e.start_utf16>=0,r.role+" span offset "+index);
  ok(text.slice(e.start_utf16,e.start_utf16+e.before.length)===e.before,r.role+" exact forward span "+index);
  text=text.slice(0,e.start_utf16)+e.after+text.slice(e.start_utf16+e.before.length);
 }
 ok(text===after,r.role+" whole forward result");
 for(const [index,e] of [...r.sequential_utf16_edits].reverse().entries()){
  ok(text.slice(e.start_utf16,e.start_utf16+e.after.length)===e.after,r.role+" exact reverse span "+index);
  text=text.slice(0,e.start_utf16)+e.before+text.slice(e.start_utf16+e.after.length);
 }
 ok(text===before,r.role+" whole reverse result");
}
function units(s){
 const starts=[...s.matchAll(/^(def\s+([A-Za-z_]\w*)\([^\n]*|class\s+([A-Za-z_]\w*)[^\n]*):\s*$/gm)],out={};
 for(const x of starts){const end=s.indexOf("\n",x.index),tail=s.slice(end+1),next=tail.match(/^\S/m);out[x[2]||x[3]]=s.slice(x.index,next?end+1+next.index:s.length);}
 return out;
}
const a=units(I.base_producer),b=units(I.producer);
ok(same(Object.keys(a),Object.keys(b)),"complete function/class roster preserved");
ok(same(Object.keys(a).filter(k=>a[k]!==b[k]),["main"]),"only main differs among complete functions/classes");
for(const k of Object.keys(a).filter(k=>k!=="main"))ok(a[k]===b[k]&&a[k].length>20,"complete inherited unit preserved "+k);
ok(I.producer.includes('MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024'),"all inherited archive ceilings");
ok(I.producer.includes('PORTABLE_TOTAL = 4 << 20'),"four MiB portable ceiling");
ok(I.producer.includes('download_original(outer_zip)')&&(I.producer.match(/download_original\(outer_zip\)/g)||[]).length===1,"one outer artifact download call site");
const apiPaths=[...b.main.matchAll(/\bapi\("([^"]+)"/g)].map(x=>x[1]);
ok(same(apiPaths,["/git/commits/","/git/commits/","/actions/runs/","/actions/jobs/","/actions/artifacts/"]),"exact five metadata API calls; no Actions log/retry endpoint");
ok(!I.producer.includes('/rerun')&&!I.producer.includes('runGameTestServer')&&!I.producer.includes('subprocess.run(["java"'),"no native runner or retry operation");
ok(I.producer.includes('and SPEC["artifact_id"] != SPEC["forbidden_original_artifact_id"]'),"spent original explicitly excluded");
ok(S.ready===false&&S.artifact_id===15927006543&&S.forbidden_original_artifact_id===15925202216,"exact pending outer and forbidden original");
ok(S.source_commit==="2f55bbd39bd1bc94c6801091b17ec2b9d2c8a619"&&S.helper_parent===S.source_commit,"sole successful custody parent");
ok(S.source_tree==="dbc761736a5849722f130fad26b00f6d31a50eb6"&&same(S.source_parents,["157af49f3f8073843c6bb5a89d70df3dc34ec2a5"]),"exact custody tree and sole source parent");
ok(S.run_id===47506073178&&S.job_id===145630525250&&S.run_attempt===1&&S.run_terminal_required===true,"exact successful custody run/job/attempt");
ok(S.source_event==="push"&&S.source_checkout_role==="custody_reader_push_head","distinct copy custody source role");
ok(S.helper_branch==="diagnostic/phase6-combined157af-core-absence-log-20261205","fixed fresh helper branch");
const originalSpec=JSON.parse(I.firstSpec);
ok(same(S.first_inspection_spec,originalSpec)&&originalSpec.source_event==="pull_request"&&originalSpec.source_checkout_role==="pull_request_test_merge","exact nested original PR spec");
ok(same(originalSpec.source_parents,["86bfb6838065cc5703cf5fb989d1bc70b76e7c15","157af49f3f8073843c6bb5a89d70df3dc34ec2a5"]),"ordered original merge parents");
const firstId=G.identity(I.firstInspection);
ok(same({bytes:firstId.size_bytes,sha256:firstId.sha256,git_blob:firstId.git_blob},S.retained_first_inspection_identity),"complete first receipt identity");
ok(F.kind==="original_failed_combined157af_core_custody_only"&&F.inspection_complete===true&&F.native_acceptance_granted===false,"original custody kind and scope");
ok(same(F.original_zip,S.retained_original_zip_identity),"exact original inner archive identity");
const selected=F.members.find(m=>m.name===S.retained_member_name);
ok(!!selected&&!selected.directory,"known exact native archive file member");
for(const k of ["bytes","sha256","git_blob"])ok(selected[k]===S.retained_member_identity[k],"exact selected original member "+k);
ok(S.retained_member_name==="gametest-without-society/logs/latest.log"&&S.retained_member_identity.bytes===9740984,"new fixed exact log selection");
ok(S.retained_member_identity.bytes<32*1024*1024,"exact log fits unchanged member/gzip ceiling");
const om=F.selected_original_exports.find(m=>m.name===S.retained_member_name);
ok(om.status==="portable_omitted"&&om.reason==="individual_export_bound"&&om.limit===8388608,"preserved first reader's omission; it is not modified");
const art=M.listing.artifacts.find(x=>x.id===S.artifact_id);
ok(!!art&&art.name===S.artifact_name&&art.size_in_bytes===S.artifact_bytes&&art.digest==="sha256:"+S.artifact_sha256&&!art.expired,"already saved retained-copy metadata identity");
ok(T.run.id===S.run_id&&T.run.head_sha===S.source_commit&&T.run.conclusion==="success"&&T.full_job_metadata.id===S.job_id&&T.full_job_metadata.conclusion==="success","successful saved custody terminal metadata");
ok(P.candidate_commit===S.source_commit&&P.candidate_tree===S.source_tree,"complete immutable source plan binding");
const pins=JSON.parse(I.producer.match(/^CANONICAL_SOURCES = (\{[\s\S]*?^\})/m)[1]);ok(Object.keys(pins).length===9,"nine source pins");
let sourceBytes=0;
for(const[path,sha]of Object.entries(pins)){const raw=I.sources[path],id=G.identity(raw),leaf=P.expected_leaves.find(x=>x.path===path);ok(id.git_blob===sha,"complete canonical source bytes "+path);ok(leaf?.sha===sha&&leaf.mode==="100644"&&leaf.type==="blob","actual immutable source tuple "+path);sourceBytes+=id.size_bytes;}
ok(sourceBytes===183181,"complete canonical source byte total");
const wfRec=primary.find(r=>r.role==="workflow"),embedded=wfRec.sequential_utf16_edits.find(e=>e.after.startsWith('          """Recover one pinned member'));
ok(!!embedded,"whole embedded script span exists");
ok(embedded.after.split("\n").map(l=>l.startsWith("          ")?l.slice(10):l).join("\n")+"\n"===I.producer,"embedded complete producer exact");
const inline=I.workflow.match(/      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/);
ok(!!inline&&same(JSON.parse(inline[1]),S),"whole workflow inline spec exact");
for(const token of ["contents: read","actions: read","cancel-in-progress: false","timeout-minutes: 15","retention-days: 90","if: always()"])ok(I.workflow.includes(token),"workflow preservation "+token);
ok(I.workflow.includes("branches: ['"+S.helper_branch+"']"),"workflow exact isolated branch");
ok(I.producer.indexOf('"original-first-inspection.json.gz"')<I.producer.indexOf('"original-core-without-society-latest.log.gz"')&&I.producer.indexOf('"original-core-without-society-latest.log.gz"')<I.producer.indexOf('"original-core-native.zip.gz"'),"first receipt and log precede optional binary ZIP");
ok(I.producer.includes('inner_members == first.get("members")'),"complete inner manifest equals first custody");
ok(I.producer.includes('sum(row["bytes"] for row in outer_members) + sum(item.file_size for item in entries) <= MAX_TOTAL'),"combined expansion checked before inner extraction");
ok(I.producer.includes('check_originals(outer_destination, outer_members)')&&I.producer.includes('check_originals(inner_destination, inner_members)'),"both complete extracted layers rechecked");
ok(I.producer.includes('source_proof() == source_rows'),"source cleanliness and identities rechecked");
return{schema:1,kind:"independent_root_retained_core_producer_review_proof",result:"CLEAR",checks_passed:checks.length,checks,primary_indexed_spans:primary.reduce((n,r)=>n+r.sequential_utf16_edits.length,0),unchanged_non_main_functions:15,unchanged_classes:2,canonical_source_count:9,canonical_source_bytes:sourceBytes,outer_artifact:S.artifact_id,forbidden_original_artifact:S.forbidden_original_artifact_id,exact_log_bytes:S.retained_member_identity.bytes,producer_execution:false,decoder_factory_execution:false,artifact_requests:0,native_acceptance:false};
})
