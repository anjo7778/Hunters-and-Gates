(function verifyRetainedModernPair(input,H){
"use strict";
const EXPECTED={"producer":{"size_bytes":33139,"sha256":"ab40954c9c54c622313c2ff33dbcec85c664b494b3603dd23a2e6653bb69f366","git_blob":"7620305206c3cdf1b41968371682b06d4da72b66"},"workflow":{"size_bytes":46429,"sha256":"6b2e08f1ccfde095051faeb9d2a2c5cf90df8338ce933f0dd78cada215a78017","git_blob":"b2ef6345e01257a51de067f428eefdcc40af0373"},"spec":{"size_bytes":6050,"sha256":"8d7a34574b24a965f925d36a31785a64b19f56e0250c6c8dd9403fa0edbc5ac0","git_blob":"74670af55906888a273e8a23e9fbdab0494b6533"},"decoder":{"size_bytes":28998,"sha256":"dbdfaf96bac7615f7b8906bed003864519f48dd524f9067eddac4206cdf87baa","git_blob":"721e3143d776b6713fa7e2d28f64a6043204b542"},"baseProducer":{"size_bytes":29202,"sha256":"56b76551291f90c62de6e405878fa5aa95bdb725d5f36045b00cfcf45b4f2088","git_blob":"088fa0316770782768d06378ab3ba1951c1ae1b0"},"baseWorkflow":{"size_bytes":40296,"sha256":"b3a007113b9658fbd9989228f39ffa59a416ed797635441b59efafc45c72ed45","git_blob":"a23069f10d7adce564789a735d8cec1266312bc0"},"baseSpec":{"size_bytes":4036,"sha256":"43f451a18b7e1682acdde627c2ac3f356b557ead21ca2f6aa4fb9fcff2e86169","git_blob":"aaf63c4f84b6dda2fc899dd3d57ad4cc97d18667"},"baseDecoder":{"size_bytes":25221,"sha256":"31a4f10c83636578247505764214991dde58a26a268a04e3e9ea566af079edfb","git_blob":"69b1e4dae5a58295bbe305c28e277aacaa5cdddb"},"derivation":{"size_bytes":141736,"sha256":"35f2b43289da520496765f5e63c29811327e4ea682b00ae9b475e2905115258f","git_blob":"7f70f8faeca5e4f11a719fd9aa6cc8a460824d3e"},"patch":{"size_bytes":85283,"sha256":"edb85e01eba0f90500f6dbe3542f48f38d2b4120ee02b069268ef74cd1f9cf8b","git_blob":"2f7a5d1df061f0b3b17592adb85db98885c5d6e2"},"inspection":{"size_bytes":27652,"sha256":"4d1d306aaf724851c718d8ec8a98f63e9a0649210fc6b0190722e6317c125ccd","git_blob":"b18d8729855b853cd7c85818f4c15a29164caf85"},"recovery":{"size_bytes":5384,"sha256":"0d208fdcff1396ce29332953f9067d92c12d8d64bc01430e9551f2c719b56472","git_blob":"40ce76f69aa6172e2df2b54894212d3a3dbb3501"},"priorTerminal":{"size_bytes":18801,"sha256":"fd24da5c7c574f2abca24034a729862719c4016fc762f0ae5f721ab79ec036c4","git_blob":"7335565fef2f7ade0b5fbdd4b8b5239eb5f619e8"},"copyMetadata":{"size_bytes":1307,"sha256":"fb25b2e3e9688686a75ca5fdb9b60c32c4813ba46635ba8773d71dd9d5898046","git_blob":"8ef58dccf365cb412afc197f3e0dffa97dc1f601"},"custodyCommit":{"size_bytes":1226,"sha256":"4d7c62d0bfa7af5b7120309c0d2092c9a565b8e1b88c1cda131c077858a208eb","git_blob":"3e8e1bcb26306fc1b61e4a2dc3364c498ca3369a"},"custodyWorkflows":{"size_bytes":23319,"sha256":"8532b214b2d24fae80467573e7519a69f5dce9eed149a56ba9c3ca8a0535e993","git_blob":"6ac739d52f8c44b2a07783ea2afdc6d4bdea145a"},"source:.github/workflows/modern-world.yml":{"size_bytes":14277,"sha256":"461069ac83459ad3378db3846ccf2e9f6531428b5bfe6e1ab0fe608d09f23f4f","git_blob":"84b0c23d80a6663a253d389ebda7ca4f2ba0026d"},"source:.github/workflows/powers.yml":{"size_bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},"source:addon/build.gradle":{"size_bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29","git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3"},"source:tools/fetch_addon_dependencies.py":{"size_bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf","git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549"},"source:.github/workflows/phase6-combined157af-modern-originals.yml":{"size_bytes":38748,"sha256":"6b7874d1fd3fc1864a5cfde11a9d42e2a45f3116369b96916cf7d55bbb702300","git_blob":"05e1b1ad86a47bbf56d42d4b855af7d8f28e6574"},"source:addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArmamentGameTests.java":{"size_bytes":11146,"sha256":"f16b5252e6452251dec89537af7adbe22b978f83511292a3f83d780c8d38c9e8","git_blob":"8d4b4545f9ce509e5ad00f8d2c0017070882920a"},"source:addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalMasteryPlaythrough.java":{"size_bytes":7780,"sha256":"e8dd7dea8114363c70f2d9fecc5854790cdfa1ff2d83ea7f2098fa8effcd603d","git_blob":"d05eede9efab8818eb9575598444271dc5bc8de5"},"source:addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalCastFailureObservation.java":{"size_bytes":9771,"sha256":"41325330ef7fa3756372f809db81784523cd793523b47c25971a3d05999f2d15","git_blob":"79fbb873de8f9ac2d9eb601c8a9026edef743526"},"source:addon/src/gameTest/java/com/huntersandgates/test/NativeTransportRecoveryGameTests.java":{"size_bytes":22079,"sha256":"63942fd7de9855790fe440eef42ff9ce8380350d8c01fdcb98b2f541bf5ab948","git_blob":"68c6db612ee2082bc1242583c0fa08c8d2f5f9d6"},"source:addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityLifeGameTests.java":{"size_bytes":122134,"sha256":"5526e36b283c96b68fe099d1b9eba23c6c3261dc06f8eed3267ae83dada7426d","git_blob":"3fd349284d7d029f160065590dbb7ba5bca97f54"},"source:addon/src/gameTest/java/com/huntersandgates/test/NativeEntityReadinessFailureObservation.java":{"size_bytes":16009,"sha256":"8bee42fdc386ac905d6a366bd17703639fd94a5f6f5604a92c416d75dcdd478f","git_blob":"367b3b8e0e3cad05ef0c0b2660b44ba247c30d44"}};
const checks=[];function ok(name,b){if(!b)throw Error(name);checks.push(name);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const ka=Object.keys(a).sort(),kb=Object.keys(b).sort();return ka.length===kb.length&&ka.every((k,i)=>k===kb[i]&&same(a[k],b[k]));}
const doc=input.documents;
for(const[key,id]of Object.entries(EXPECTED)){ok(key+" complete text",typeof doc[key]==="string");const got=H.identity(doc[key]);for(const f of ["size_bytes","sha256","git_blob"])ok(key+" "+f,got[f]===id[f]);}
const originalDeriv=JSON.parse(doc.derivation),deriv={records:originalDeriv.files.map(r=>({role:r.name.split(".")[0],path:r.name,before:r.base,after:r.candidate,hunks:{"producer.py":11,"workflow.yml":14,"spec.json":2,"decoder.js":6}[r.name],sequential_utf16_edits:r.edits.map(e=>({...e,start_utf16:e.at}))}))},roles=["producer","workflow","spec","decoder"];ok("exact four artifacts",same(deriv.records.map(x=>x.role),roles));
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
ok("38 full indexed spans",spans===38);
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
ok("33 unified hunks",hunks===33);
function py(raw,name,kind="def"){const lines=raw.split("\n"),s=lines.findIndex(x=>x.startsWith(kind+" "+name+"(")||kind==="class"&&x.startsWith("class "+name+":"));ok("Python definition exists "+name,s>=0);let e=s+1;while(e<lines.length&&(lines[e]===""||/^\s/.test(lines[e])||lines[e].startsWith("#")))e++;while(e>s+1&&lines[e-1]==="")e--;return lines.slice(s,e).join("\n")+"\n";}
const pyNames=[...doc.baseProducer.matchAll(/^def (\w+)\(/gm)].map(x=>x[1]).filter(x=>x!=="main");
ok("15 non-main Python functions",pyNames.length===15);for(const n of pyNames)ok("unchanged complete Python "+n,py(doc.baseProducer,n)===py(doc.producer,n));ok("unchanged complete NoRedirect",py(doc.baseProducer,"NoRedirect","class")===py(doc.producer,"NoRedirect","class"));
function js(raw){const matches=[...raw.matchAll(/^function (\w+)\(/gm)];return Object.fromEntries(matches.map((m,n)=>[m[1],raw.slice(m.index,matches[n+1]?.index??raw.indexOf("return Object.freeze",m.index))]));}
const jb=js(doc.baseDecoder),ja=js(doc.decoder),unchanged=["fail","need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","manifest","memberIdentity","originalText"];
for(const n of unchanged)ok("unchanged complete JS section "+n,jb[n]===ja[n]);
function framing(raw){const a=raw.indexOf("function parseHostedLog("),b=raw.lastIndexOf("\n",raw.indexOf("return {schema:1,kind:",a))+1;ok("framing boundaries",a>=0&&b>a);return raw.slice(a,b);}
const fp=framing(doc.decoder);ok("full framing prefix exact",fp===framing(doc.baseDecoder));ok("full framing 3781 bytes",H.utf8(fp).length===3781);
const spec=JSON.parse(doc.spec),baseSpec=JSON.parse(doc.baseSpec),wfSpec=JSON.parse(doc.workflow.match(/^      TERMINAL_SPEC_JSON: >-\n        (.+)$/m)[1]),fixedSpec=JSON.parse(doc.decoder.match(/^const FIXED_SPEC=(.+);$/m)[1]);
ok("pending spec false",spec.ready===false);ok("complete workflow spec equality",same(wfSpec,spec));ok("complete decoder spec equality",same(fixedSpec,spec));
const pFixed=doc.producer.slice(doc.producer.indexOf("FIXED = ")+8,doc.producer.indexOf("\n\n",doc.producer.indexOf("FIXED = "))).replace(/: True([,\n])/g,": true$1").replace(/: False([,\n])/g,": false$1").replace(/: None([,\n])/g,": null$1");
const noReady={...spec};delete noReady.ready;ok("complete producer fixed spec equality",same(JSON.parse(pFixed),noReady));
const start=doc.workflow.indexOf("          "+doc.producer.split("\n")[0]),end=doc.workflow.indexOf("      - name: Retain complete custody ZIP",start);
const embedded=doc.workflow.slice(start,end).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n");
ok("entire embedded producer exact",embedded===doc.producer);

const selected=JSON.parse(doc.decoder.match(/^const SELECTED=(.+);$/m)[1]);
const ss=doc.producer.indexOf("SELECTED = (\n")+11,se=doc.producer.indexOf("\n)\n",ss)+2;
const tuple=doc.producer.slice(ss,se);
let converted="",quoted=false,escaped=false;
for(const c of tuple){if(quoted){converted+=c;if(escaped)escaped=false;else if(c==="\\")escaped=true;else if(c==='"')quoted=false;}else if(c==='"'){quoted=true;converted+=c;}else converted+=c==="("?"[":c===")"?"]":c;}
const selectedProducer=JSON.parse(converted.replace(/,\s*(?=\])/g,""));
ok("five paired complete selected tuples",same(selected,selectedProducer)&&selected.length===5);
ok("exact receipt and binary archive first",selected[0][0]==="inspection.json"&&selected[1][0]==="original.zip");
ok("three exact failure JSON names from fixed spec",same(selected.slice(2).map(x=>x[0]),spec.retained_members.map(x=>x.name))&&spec.retained_members.length===3);
ok("fixed selection limits unchanged",selected[0][2]===1048576&&selected[1][2]===33554432&&selected.slice(2).every(x=>x[2]===8388608));
ok("fixed selection roles and layers",selected[0][4]==="utf8_json"&&selected[0][5]==="outer"&&selected[1][4]==="binary_zip"&&selected[1][5]==="outer"&&selected.slice(2).every(x=>x[4]==="utf8_json"&&x[5]==="inner"));
ok("all fixed complete identities paired",same(selected.map(x=>x[6]),[spec.retained_first_inspection_identity,spec.retained_original_zip_identity,...spec.retained_members.map(x=>x.identity)]));
const canonical=JSON.parse(doc.decoder.match(/^const CANONICAL=(.+);$/m)[1]),pCanon=JSON.parse(doc.producer.slice(doc.producer.indexOf("CANONICAL_SOURCES = ")+20,doc.producer.indexOf("\n}\n",doc.producer.indexOf("CANONICAL_SOURCES = "))+2));
ok("eleven canonical paths",Object.keys(canonical).length===11&&Object.keys(pCanon).length===11);let sourceBytes=0;
for(const[path,id]of Object.entries(canonical)){ok("producer canonical "+path,pCanon[path]===id.git_blob);const got=H.identity(doc["source:"+path]);ok("whole canonical body "+path,got.git_blob===id.git_blob&&got.sha256===id.sha256&&got.size_bytes===id.bytes);sourceBytes+=got.size_bytes;}
ok("329165 canonical bytes",sourceBytes===329165);
const ins=JSON.parse(doc.inspection);
const identity=raw=>{const x=H.identity(raw);return{bytes:x.size_bytes,sha256:x.sha256,git_blob:x.git_blob};};
ok("exact complete first inspection identity",same(identity(doc.inspection),spec.retained_first_inspection_identity));
ok("actual first receipt kind",ins.kind==="original_failed_combined157af_native_modern_custody_only");
ok("first spec exactly preserved",same(ins.fixed_original_spec,spec.first_inspection_spec));
ok("first original ZIP identity preserved",same(ins.original_zip,spec.retained_original_zip_identity));
for(const selection of spec.retained_members){
 const m=ins.members.find(x=>x.name===selection.name);
 ok("existing regular original member "+selection.name,!!m&&!m.directory);
 ok("exact preexisting full member identity "+selection.name,same({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},selection.identity));
 ok("selected originals below unchanged member bound "+selection.name,m.bytes<=8388608);
}
ok("all three computed member IDs remain identity only",spec.retained_members.every(x=>!Object.values(EXPECTED).some(id=>id.git_blob===x.identity.git_blob)));
ok("new copy distinct from spent original",spec.artifact_id===15926916846&&spec.forbidden_original_artifact_id===15925531482&&spec.artifact_id!==spec.forbidden_original_artifact_id);
const term=JSON.parse(doc.priorTerminal),run=term.run,job=term.full_job_metadata,art=JSON.parse(doc.copyMetadata).listing.artifacts.find(x=>x.id===spec.artifact_id);
for(const[k,v]of Object.entries({id:spec.run_id,head_sha:spec.event_head,head_branch:spec.source_branch,event:"push",path:spec.source_workflow,run_attempt:1,status:"completed",conclusion:"success"}))ok("saved custody run "+k,run[k]===v);
for(const[k,v]of Object.entries({id:spec.job_id,run_id:spec.run_id,name:spec.job_name,head_sha:spec.event_head,run_attempt:1,status:"completed",conclusion:"success"}))ok("saved custody job "+k,job[k]===v);
for(const[k,v]of Object.entries({id:spec.artifact_id,name:spec.artifact_name,size_in_bytes:spec.artifact_bytes,digest:"sha256:"+spec.artifact_sha256,expired:false}))ok("saved retained-copy artifact "+k,art[k]===v);
ok("copy artifact linked to actual custody run",art.workflow_run.id===spec.run_id&&art.workflow_run.head_sha===spec.event_head&&art.workflow_run.head_branch===spec.source_branch);
const commit=JSON.parse(doc.custodyCommit),dirs=JSON.parse(doc.custodyWorkflows),wfPath=".github/workflows/phase6-combined157af-modern-originals.yml",wfRow=dirs.find(x=>x.path===wfPath);
ok("fresh custody commit/tree",commit.sha===spec.source_commit&&commit.tree.sha===spec.source_tree);
ok("fresh custody sole ordered parent",same(commit.parents.map(x=>x.sha),spec.source_parents)&&same(spec.source_parents,[spec.base_commit]));
ok("fresh custody workflow exact tuple",wfRow&&wfRow.sha===canonical[wfPath].git_blob&&wfRow.size===canonical[wfPath].bytes);
ok("native PR merge role remains separate",ins.source===spec.first_inspection_spec.source_commit&&ins.source_checkout_role==="pull_request_test_merge"&&same(ins.source_parents,spec.first_inspection_spec.source_parents));
const limits=doc.decoder.match(/^const LIMITS=(.+);$/m)[1],oldLimits=doc.baseDecoder.match(/^const LIMITS=(.+);$/m)[1];ok("all decoder bounds unchanged",limits===oldLimits);
const required=[
 ["decoder",'for(const selection of s.retained_members){const member=inner.members.get(selection.name);need(member&&same(memberIdentity(member),selection.identity)&&member.directory===false,"EXACT_FAILURE_INNER_MEMBER");}'],
 ["producer",'for selection in SPEC["retained_members"]:'],
 ["producer",'require(inner_members == first.get("members"), "Complete retained native member manifest differs from first custody")'],
 ["decoder","raw.length<=selection[2]"],["decoder","same(U.identityBytes(raw),frame.header.original)"],
 ["decoder",'row.reason==="compressed_export_bound"'],["decoder",'state:"aggregate_payload_omitted"'],
 ["decoder",'need(selected&&selected[4].startsWith("utf8_"),"TEXT_ROLE_REQUIRED_BINARY_EXCLUDED")'],
 ["decoder","No weapon or readiness cause, native success, verifier replay, original endpoint retry or Phase6 qualification is inferred."],
 ["producer","MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024"],
 ["producer","PORTABLE_TOTAL = 4 << 20"],
 ["producer",'require(gzip.decompress(payload) == raw, "Selected original compression is not lossless")'],
 ["producer",'summary_raw) <= 1 << 20'],["workflow","retention-days: 90"],["workflow","cancel-in-progress: false"],["workflow","UNFILLED_TEMPLATE_NOT_RUNNABLE"],
 ["decoder",'utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"'],["decoder",'gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"']
];
for(const[key,text]of required)ok("source gate "+text,doc[key].includes(text));
ok("one inherited fixed outer acquisition callsite",doc.producer.split("outer_identity = download_original(outer_zip)").length===2);
ok("original Actions log remains unavailable/spent",spec.first_inspection_spec.original_full_job_log.state==="retrieval_failed"&&spec.first_inspection_spec.original_full_job_log.retry_allowed===false&&spec.first_inspection_spec.original_full_job_log.git_blob===null);
return {schema:1,kind:"independent_retained_modern_failure_decoder_pairing_static_proof",checks_passed:checks.length,checks,source_artifacts:Object.fromEntries(roles.map(x=>[x,H.identity(doc[x])])),indexed_spans:spans,unified_hunks:hunks,unchanged_python_functions:pyNames,unchanged_js_sections:unchanged,complete_unchanged_framing_prefix:H.identity(fp),canonical_sources:Object.keys(canonical).length,canonical_source_bytes:sourceBytes,selected_complete_originals:selected,actual_factory_or_log_parses:0,original_endpoint_calls:0,native_execution:0,native_acceptance:false};
})
