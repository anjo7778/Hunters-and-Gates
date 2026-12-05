(function verifyRetainedCorePair(input,H){
"use strict";
const EXPECTED={"producer":{"size_bytes":30429,"sha256":"f39f3d6105d897111488911b0c726cb8bb735b77b550b6e69be5510fc0ad25e8","git_blob":"2da14360a3f6dc6f89012c7b0d191f36b692754c"},"workflow":{"size_bytes":41960,"sha256":"171ff7517df1a310a26f822f54f0fb70a485abb50d01e847e5e244e1dee4ca4e","git_blob":"5b26813d44e15a363b6bd12f35808a08c275f4af"},"spec":{"size_bytes":4100,"sha256":"6924e03eab7023d27b080f5f9d2e618c24f7b916131cb83feb370671cdea326e","git_blob":"4e8471cadf88150fde418ec11aa9b41d48929ddf"},"decoder":{"size_bytes":26125,"sha256":"16cc3a4329f5935f22ab9c8a36a7bb7131ac9608e174758423cc2a75265c06dd","git_blob":"e72a639de82282d5cb7a5df418905aa8010754f1"},"baseProducer":{"size_bytes":29202,"sha256":"56b76551291f90c62de6e405878fa5aa95bdb725d5f36045b00cfcf45b4f2088","git_blob":"088fa0316770782768d06378ab3ba1951c1ae1b0"},"baseWorkflow":{"size_bytes":40296,"sha256":"b3a007113b9658fbd9989228f39ffa59a416ed797635441b59efafc45c72ed45","git_blob":"a23069f10d7adce564789a735d8cec1266312bc0"},"baseSpec":{"size_bytes":4036,"sha256":"43f451a18b7e1682acdde627c2ac3f356b557ead21ca2f6aa4fb9fcff2e86169","git_blob":"aaf63c4f84b6dda2fc899dd3d57ad4cc97d18667"},"baseDecoder":{"size_bytes":25221,"sha256":"31a4f10c83636578247505764214991dde58a26a268a04e3e9ea566af079edfb","git_blob":"69b1e4dae5a58295bbe305c28e277aacaa5cdddb"},"derivation":{"size_bytes":127976,"sha256":"b0a8adcd110ccac5e171bdb0cd098e6dac5d854ac7a351462491568e4e5ae520","git_blob":"14e8fd4f256ecce7c812ef58d9bbbb4589d72c4c"},"patch":{"size_bytes":73994,"sha256":"2fefa3ea092c94c6fb5d1c6da664260ce0de69a06388f80c71ceffdd51545c10","git_blob":"61b2859290b124fe25981fa5b34b8163baf75dff"},"priorTerminal":{"size_bytes":18752,"sha256":"ba140fb66e3af43b4f2a318382e8257c2ce628bb95fd172429aa8a7bbc09f0c6","git_blob":"1dc3ca511ff3bdc61b81b80ae8e4b7f52581b684"},"copyMetadata":{"size_bytes":1310,"sha256":"5acd28033da9720fd73fa9a5a07c4c0d152495ae43f26f9e4fdc897de3aae96a","git_blob":"cf857192384b29cdbe29caf3739b128963017d89"},"custodyCommit":{"size_bytes":1224,"sha256":"5441ec8de5ce620839a617881f3911add9d52802a22534941de6b2c073a584f5","git_blob":"73355d38fc821f5164a2663684c1263b1223e4db"},"custodyWorkflows":{"size_bytes":23305,"sha256":"1316f8a517eab56bf3877cd46be6ab4cb09bfd821547b98832fc782416926d46","git_blob":"502db989c94f0e29bcf932c5223abb617e1841f6"},"authorBinding":{"size_bytes":7774,"sha256":"d7c939932ec034b3f3a83bee678c34de5db0db0bb4222026126bdfef2b75faf5","git_blob":"842bb34460fcb6c18000ffe62fc33ecf38c5fb35"},"contract":{"size_bytes":2654,"sha256":"9ce51ac5aa21670046703398508f41c2b15c3a5b963b60cba23fd56803585001","git_blob":"43a4c4a76ff3c00b0e6c81b643f56ab2804a70c6"},"inspection":{"size_bytes":112937,"sha256":"303ab3d31f0d0e701f4545081fa2a28353e6fd7abc90489cf561d9f16a043021","git_blob":"9893ed06219efaa59eeb860bca31a454f7a34fd7"},"recovery":{"size_bytes":3493,"sha256":"237970345bf1d18c38c4472819b78041203df77ca8b90b04da8368dc780cef1a","git_blob":"76f5665d4af4c784512d502c78c91d0d4be2eea3"},"source:.github/workflows/powers.yml":{"size_bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},"source:addon/build.gradle":{"size_bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29","git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3"},"source:tools/fetch_addon_dependencies.py":{"size_bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf","git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549"},"source:tools/collect_addon_results.py":{"size_bytes":10550,"sha256":"ca24316a95807048c72524dc6c8b667d96d0f858a1e6bd32a87e9aba2d049925","git_blob":"51bfa843c00751b05250c4a5889e7e6470ee90e6"},"source:tools/compatibility.py":{"size_bytes":7475,"sha256":"b8145f755da03524b0d30846dd9c30f1d89467fad4e2f3b3a972d8d211c9ce9d","git_blob":"a0b8837c2bd983e88f77b5c51f0abb7febec9206"},"source:tools/family_evidence.py":{"size_bytes":4892,"sha256":"e5fc3f20ac4336be4c6615ebf976b52819a262244b4b83b0e89f4b0c4320b266","git_blob":"66226773f280865247c120dda8bdcb38a4597a50"},"source:tools/verify_god_acquisition.py":{"size_bytes":15558,"sha256":"cf3ca2fe6f66ebb198f3aba72004bfca197e7e70a23ebbb345d53d2de64f247f","git_blob":"405dbc355ed605e84317968eeff733f3a09c7e4b"},"source:tools/verify_npc_aegis_acquisition.py":{"size_bytes":24023,"sha256":"3c5622e40c4df6acd510a554e04f32d168eb72d6e8252ea25733685a8dd3fb94","git_blob":"fe7cf6a43dd9e29648e745dc4b0d015e19034b1c"},"source:.github/workflows/phase6-combined157af-core-originals.yml":{"size_bytes":33462,"sha256":"2a297fbd87b8fa7e349e26d6ebadc6f6ec19c238896a5f17a70a9fe0ce0410d0","git_blob":"6e20aeccde92fb9b820b9e3b46da2b82709727a9"}};
const checks=[];function ok(name,b){if(!b)throw Error(name);checks.push(name);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const ka=Object.keys(a).sort(),kb=Object.keys(b).sort();return ka.length===kb.length&&ka.every((k,i)=>k===kb[i]&&same(a[k],b[k]));}
const doc=input.documents;
for(const[key,id]of Object.entries(EXPECTED)){ok(key+" complete text",typeof doc[key]==="string");const got=H.identity(doc[key]);for(const f of ["size_bytes","sha256","git_blob"])ok(key+" "+f,got[f]===id[f]);}
const deriv=JSON.parse(doc.derivation),roles=["producer","workflow","spec","decoder"];ok("exact four artifacts",same(deriv.records.map(x=>x.role),roles));
let spans=0;
for(const r of deriv.records){
 const before=doc["base"+r.role[0].toUpperCase()+r.role.slice(1)],after=doc[r.role];
 ok(r.role+" derivation before ID",same(H.identity(before),r.before));ok(r.role+" derivation after ID",same(H.identity(after),r.after));
 let s=before;
 for(const[i,e]of r.sequential_utf16_edits.entries()){ok(r.role+" forward span "+i,s.slice(e.start_utf16,e.start_utf16+e.before.length)===e.before);s=s.slice(0,e.start_utf16)+e.after+s.slice(e.start_utf16+e.before.length);spans++;}
 ok(r.role+" full forward",s===after);
 for(const[i,e]of [...r.sequential_utf16_edits].reverse().entries()){ok(r.role+" reverse span "+i,s.slice(e.start_utf16,e.start_utf16+e.after.length)===e.after);s=s.slice(0,e.start_utf16)+e.before+s.slice(e.start_utf16+e.after.length);}
 ok(r.role+" full reverse",s===before);
}
ok("35 full indexed spans",spans===35);
const patchLines=doc.patch.split("\n");if(patchLines.at(-1)==="")patchLines.pop();let i=0;const patches=[];
while(i<patchLines.length){
 const old=/^--- a\/(.+)$/.exec(patchLines[i++]),next=/^\+\+\+ b\/(.+)$/.exec(patchLines[i++]);ok("patch file header "+patches.length,!!old&&!!next&&old[1]===next[1]);
 const rec={path:old[1],hunks:[]};
 while(i<patchLines.length&&!patchLines[i].startsWith("--- ")){
  const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(patchLines[i++]);ok(rec.path+" hunk header "+rec.hunks.length,!!m);
  const h={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],before:[],after:[]};
  while(i<patchLines.length&&!patchLines[i].startsWith("@@ ")&&!patchLines[i].startsWith("--- ")){
   const line=patchLines[i++],tag=line[0];ok(rec.path+" patch row "+i,tag===" "||tag==="+"||tag==="-");
   if(tag!="+")h.before.push(line.slice(1));if(tag!=="-")h.after.push(line.slice(1));
  }
  ok(rec.path+" hunk old count "+rec.hunks.length,h.before.length===h.oldCount);ok(rec.path+" hunk new count "+rec.hunks.length,h.after.length===h.newCount);rec.hunks.push(h);
 }
 patches.push(rec);
}
ok("four unique patch paths",patches.length===4&&new Set(patches.map(x=>x.path)).size===4);
function apply(raw,rec,reverse){
 ok(rec.path+" original terminal LF",raw.endsWith("\n"));const lines=raw.slice(0,-1).split("\n"),out=[];let cursor=0;
 for(const[n,h]of rec.hunks.entries()){const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount,needle=reverse?h.after:h.before,replacement=reverse?h.before:h.after,pos=count===0?start:start-1;ok(rec.path+" "+reverse+" nonoverlap "+n,pos>=cursor);ok(rec.path+" "+reverse+" hunk exact "+n,same(lines.slice(pos,pos+count),needle));out.push(...lines.slice(cursor,pos),...replacement);cursor=pos+count;}
 return [...out,...lines.slice(cursor)].join("\n")+"\n";
}
let hunks=0;
for(const r of deriv.records){const p=patches.find(x=>x.path===r.path);ok(r.role+" patch present",!!p&&p.hunks.length===r.hunks);hunks+=p.hunks.length;const base=doc["base"+r.role[0].toUpperCase()+r.role.slice(1)];ok(r.role+" unified full forward",apply(base,p,false)===doc[r.role]);ok(r.role+" unified full reverse",apply(doc[r.role],p,true)===base);}
ok("31 unified hunks",hunks===31);
function py(raw,name,kind="def"){const lines=raw.split("\n"),s=lines.findIndex(x=>x.startsWith(kind+" "+name+"(")||kind==="class"&&x.startsWith("class "+name+":"));ok("Python definition exists "+name,s>=0);let e=s+1;while(e<lines.length&&(lines[e]===""||/^\s/.test(lines[e])||lines[e].startsWith("#")))e++;while(e>s+1&&lines[e-1]==="")e--;return lines.slice(s,e).join("\n")+"\n";}
const pyNames=[...doc.baseProducer.matchAll(/^def (\w+)\(/gm)].map(x=>x[1]).filter(x=>x!=="main");
ok("15 non-main Python functions",pyNames.length===15);for(const n of pyNames)ok("unchanged complete Python "+n,py(doc.baseProducer,n)===py(doc.producer,n));ok("unchanged complete NoRedirect",py(doc.baseProducer,"NoRedirect","class")===py(doc.producer,"NoRedirect","class"));
function js(raw){const matches=[...raw.matchAll(/^function (\w+)\(/gm)];return Object.fromEntries(matches.map((m,n)=>[m[1],raw.slice(m.index,matches[n+1]?.index??raw.indexOf("return Object.freeze",m.index))]));}
const jb=js(doc.baseDecoder),ja=js(doc.decoder),unchanged=["need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","manifest","memberIdentity","originalText"];
for(const n of unchanged)ok("unchanged complete JS section "+n,jb[n]===ja[n]);
function framing(raw){const a=raw.indexOf("function parseHostedLog("),b=raw.lastIndexOf("\n",raw.indexOf("return {schema:1,kind:",a))+1;ok("framing boundaries",a>=0&&b>a);return raw.slice(a,b);}
const fp=framing(doc.decoder);ok("full framing prefix exact",fp===framing(doc.baseDecoder));ok("full framing 3781 bytes",H.utf8(fp).length===3781);
const spec=JSON.parse(doc.spec),baseSpec=JSON.parse(doc.baseSpec),wfSpec=JSON.parse(doc.workflow.match(/^      TERMINAL_SPEC_JSON: >-\n        (.+)$/m)[1]),fixedSpec=JSON.parse(doc.decoder.match(/^const FIXED_SPEC=(.+);$/m)[1]);
ok("pending spec false",spec.ready===false);ok("complete workflow spec equality",same(wfSpec,spec));ok("complete decoder spec equality",same(fixedSpec,spec));
const pFixed=doc.producer.slice(doc.producer.indexOf("FIXED = ")+8,doc.producer.indexOf("\n\n",doc.producer.indexOf("FIXED = "))).replace(/: True([,\n])/g,": true$1").replace(/: False([,\n])/g,": false$1").replace(/: None([,\n])/g,": null$1");
const noReady={...spec};delete noReady.ready;ok("complete producer fixed spec equality",same(JSON.parse(pFixed),noReady));
const start=doc.workflow.indexOf('          """Recover one pinned'),end=doc.workflow.indexOf("      - name: Retain complete custody ZIP",start);
const embedded=doc.workflow.slice(start,end).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n");
ok("entire embedded producer exact",embedded===doc.producer);
const selected=JSON.parse(doc.decoder.match(/^const SELECTED=(.+);$/m)[1]),ss=doc.producer.indexOf("SELECTED = (\n")+13,se=doc.producer.indexOf("\n)\n",ss),ps=JSON.parse("["+doc.producer.slice(ss,se).replace(/,\s*$/,"")+"]");
ok("complete three selected tuples paired",same(selected,ps)&&selected.length===3);
ok("exact order receipt log binary",same(selected.map(x=>x[0]),["inspection.json","gametest-without-society/logs/latest.log","original.zip"]));
ok("receipt limit 1MiB",selected[0][2]===1048576);ok("explicit new exact selected log bound",selected[1][2]===9740984&&selected[1][2]===spec.retained_member_identity.bytes);ok("binary ZIP remains 32MiB",selected[2][2]===33554432&&selected[2][4]==="binary_zip");
ok("complete selected identities match spec",same(selected.map(x=>x[6]),[spec.retained_first_inspection_identity,spec.retained_member_identity,spec.retained_original_zip_identity]));
const canonical=JSON.parse(doc.decoder.match(/^const CANONICAL=(.+);$/m)[1]),pCanon=JSON.parse(doc.producer.slice(doc.producer.indexOf("CANONICAL_SOURCES = ")+20,doc.producer.indexOf("\n}\n",doc.producer.indexOf("CANONICAL_SOURCES = "))+2));
ok("nine canonical paths",Object.keys(canonical).length===9&&Object.keys(pCanon).length===9);let sourceBytes=0;
for(const[path,id]of Object.entries(canonical)){ok("producer canonical "+path,pCanon[path]===id.git_blob);const got=H.identity(doc["source:"+path]);ok("whole canonical body "+path,got.git_blob===id.git_blob&&got.sha256===id.sha256&&got.size_bytes===id.bytes);sourceBytes+=got.size_bytes;}
ok("183181 canonical bytes",sourceBytes===183181);
const ins=JSON.parse(doc.inspection),recovery=JSON.parse(doc.recovery);
ok("exact first inspection identity",same({bytes:H.identity(doc.inspection).size_bytes,sha256:H.identity(doc.inspection).sha256,git_blob:H.identity(doc.inspection).git_blob},spec.retained_first_inspection_identity));
ok("first spec exactly replayed",same(ins.fixed_original_spec,spec.first_inspection_spec));
ok("first original ZIP ID exactly retained",same(ins.original_zip,spec.retained_original_zip_identity));
const member=ins.members.find(x=>x.name===spec.retained_member_name);ok("existing member full identity",!!member&&!member.directory&&same({bytes:member.bytes,sha256:member.sha256,git_blob:member.git_blob},spec.retained_member_identity));
const previous=ins.selected_original_exports.find(x=>x.name===spec.retained_member_name);ok("prior 8MiB omission not rewritten",previous.limit===8388608&&previous.status==="portable_omitted"&&previous.reason==="individual_export_bound");
ok("new copy distinct from original",spec.artifact_id===15927006543&&spec.forbidden_original_artifact_id===15925202216&&spec.artifact_id!==spec.forbidden_original_artifact_id);
const term=JSON.parse(doc.priorTerminal),run=term.run,job=term.full_job_metadata,art=JSON.parse(doc.copyMetadata).listing.artifacts.find(x=>x.id===spec.artifact_id);
for(const[k,v]of Object.entries({id:spec.run_id,head_sha:spec.event_head,head_branch:spec.source_branch,event:"push",path:spec.source_workflow,run_attempt:1,status:"completed",conclusion:"success"}))ok("saved custody run "+k,run[k]===v);
for(const[k,v]of Object.entries({id:spec.job_id,run_id:spec.run_id,name:spec.job_name,head_sha:spec.event_head,run_attempt:1,status:"completed",conclusion:"success"}))ok("saved custody job "+k,job[k]===v);
for(const[k,v]of Object.entries({id:spec.artifact_id,name:spec.artifact_name,size_in_bytes:spec.artifact_bytes,digest:"sha256:"+spec.artifact_sha256,expired:false}))ok("saved copy artifact "+k,art[k]===v);
ok("copy artifact run linked",art.workflow_run.id===spec.run_id&&art.workflow_run.head_sha===spec.event_head&&art.workflow_run.head_branch===spec.source_branch);
const commit=JSON.parse(doc.custodyCommit),dirs=JSON.parse(doc.custodyWorkflows),wfPath=".github/workflows/phase6-combined157af-core-originals.yml",wfRow=dirs.find(x=>x.path===wfPath);
ok("fresh custody commit/tree",commit.sha===spec.source_commit&&commit.tree.sha===spec.source_tree);
ok("fresh custody sole ordered parent",same(commit.parents.map(x=>x.sha),spec.source_parents)&&same(spec.source_parents,[spec.base_commit]));
ok("fresh custody workflow exact tuple",wfRow&&wfRow.sha===canonical[wfPath].git_blob&&wfRow.size===canonical[wfPath].bytes);
const limits=doc.decoder.match(/^const LIMITS=(.+);$/m)[1],oldLimits=doc.baseDecoder.match(/^const LIMITS=(.+);$/m)[1];ok("all decoder limits unchanged",limits===oldLimits);
const required=[
["decoder","raw.length<=selection[2]"],["decoder",'need(selection&&frame.header.payload_format==="gzip"'],["decoder","same(U.identityBytes(raw),frame.header.original)"],["decoder",'row.reason==="compressed_export_bound"'],["decoder",'state:"aggregate_payload_omitted"'],["decoder",'need(selected&&selected[4].startsWith("utf8_"),"TEXT_ROLE_REQUIRED_BINARY_EXCLUDED")'],["decoder","The original native Core job remains failed."],
["producer","MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024"],["producer","PORTABLE_TOTAL = 4 << 20"],["producer",'require(gzip.decompress(payload) == raw, "Selected original compression is not lossless")'],["producer",'summary_raw) <= 1 << 20'],["workflow","retention-days: 90"],["workflow","cancel-in-progress: false"],["workflow","UNFILLED_TEMPLATE_NOT_RUNNABLE"]
];for(const[key,text]of required)ok("source gate "+text,doc[key].includes(text));
ok("no new original endpoint calls in main",doc.producer.split("outer_identity = download_original(outer_zip)").length===2);
ok("original public log remains failed/spent",spec.first_inspection_spec.original_full_job_log.state==="retrieval_failed"&&spec.first_inspection_spec.original_full_job_log.retry_allowed===false&&spec.first_inspection_spec.original_full_job_log.git_blob===null);
const contract=JSON.parse(doc.contract);ok("external contract pending",contract.ready===false&&contract.concrete_candidate_commit===null&&contract.helper_run===null&&contract.helper_log_custody===null&&contract.retained_copy_budget_allocation===null&&contract.native_acceptance===false);
for(const role of roles)ok("contract code "+role,same(contract.code[role],H.identity(doc[role])));
return {schema:1,kind:"independent_retained_core_absence_log_pairing_static_proof",checks_passed:checks.length,checks,source_artifacts:Object.fromEntries(roles.map(x=>[x,H.identity(doc[x])])),indexed_spans:spans,unified_hunks:hunks,unchanged_python_functions:pyNames,unchanged_js_sections:unchanged,complete_unchanged_framing_prefix:H.identity(fp),canonical_sources:Object.keys(canonical).length,canonical_source_bytes:sourceBytes,selected_complete_originals:selected,actual_factory_or_log_parses:0,original_endpoint_calls:0,native_execution:0,native_acceptance:false};
})
