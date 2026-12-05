function modern157DecoderIndependentPeer(input,H){
"use strict";
const checks=[],details={};
function ck(ok,name){if(!ok)throw new Error("MODERN157_DECODER_PEER:"+name);checks.push(name);}
function ident(raw,sha,name){const x=H.identity(raw);ck(x.git_blob===sha,name+":Git identity");return x;}
function eq(a,b){return JSON.stringify(a)===JSON.stringify(b);}
const fixed={"producer":{"before":"5d0b4adb18febf61031e665c933e535b796e9692","after":"46547b535e74c4be2539210117314ccf4bac7793"},"workflow":{"before":"5110c1bcb868cb27a0ac7a01cab78ea41e6abd74","after":"0a067a64fe43cbd8cdb081b7949d9750eaf35b5e"},"spec":{"before":"04830e6f4f935c6ffd1975f95db5da8e5f5e133a","after":"3d1368777c1374e1c5fe7e5137f99a532622acb1"},"decoder":{"before":"b0095d200902a70c5073fee79535d9f596326a54","after":"0f1f3a0d135b914cbe6cdb6792266ce612859dd4"}};
const d=JSON.parse(input.derivation),artifacts={};
ident(input.derivation,"e3d379181a50a6c71862584f9a98f1cd79bfa3b5","indexed derivation");
ident(input.patch,"8cdd38bbfbfcd4e311261da8412d82c6990d0ad6","unified patch");
ident(input.registry,"ebc8a00abc42b5f9161d833ebfd44dfaf820d5e7","current registry");
ident(input.binding,"77158b1674e1a0a82a0f285717992994f5e3434c","current source binding");
ck(d.artifacts.length===4,"exactly four artifacts");
let indexedCount=0;
for(const a of d.artifacts){
 const f=fixed[a.key],before=input.before[a.key],after=input.after[a.key];ck(!!f&&!artifacts[a.key],"fixed unique artifact "+a.key);
 const bi=ident(before,f.before,a.key+" baseline"),ai=ident(after,f.after,a.key+" candidate");
 ck(eq(bi,a.before)&&eq(ai,a.after),a.key+" declared full identities");
 ck(a.offset_unit==="UTF-16 string code units"||a.offset_unit==="UTF-16 code units"||/UTF.?16/.test(a.offset_unit),a.key+" declared offset unit");
 let out="",reverse="",cursor=0,shift=0,last=0;
 for(const [n,e]of a.edits.entries()){
  ck(e.index===n+1&&Number.isInteger(e.offset_utf16)&&e.offset_utf16-shift>=last,a.key+" indexed order "+n);
  const off=e.offset_utf16-shift;ck(before.slice(off,off+e.before.length)===e.before,a.key+" exact before span "+n);
  ck(after.slice(off+shift,off+shift+e.after.length)===e.after,a.key+" exact after span "+n);
  ck(before.slice(cursor,off)===after.slice(cursor+shift,off+shift),a.key+" untouched prefix segment "+n);
  out+=before.slice(cursor,off)+e.after;
  reverse+=after.slice(cursor+shift,off+shift)+e.before;
  cursor=off+e.before.length;shift+=e.after.length-e.before.length;last=cursor;indexedCount++;
 }
 out+=before.slice(cursor);reverse+=after.slice(cursor+shift);
 ck(out===after,a.key+" full indexed forward");ck(reverse===before,a.key+" full indexed reverse");
 artifacts[a.key]={path:a.path,before:bi,after:ai,indexed_spans:a.edits.length};
}
ck(indexedCount===30,"total thirty indexed spans");
const patchLines=input.patch.split("\n");ck(patchLines.pop()==="","patch trailing newline");
let i=0,hunkTotal=0;const patchFiles=[];
while(i<patchLines.length){
 const oldHeader=/^--- a\/(.+)$/.exec(patchLines[i++]);ck(!!oldHeader,"unified old header "+patchFiles.length);
 const newHeader=/^\+\+\+ b\/(.+)$/.exec(patchLines[i++]);ck(!!newHeader&&newHeader[1]===oldHeader[1],"unified new header "+patchFiles.length);
 const a=d.artifacts.find(x=>x.path===oldHeader[1]);ck(!!a&&!patchFiles.includes(a.key),"unified fixed path "+oldHeader[1]);patchFiles.push(a.key);
 const hunks=[];
 while(i<patchLines.length&&!patchLines[i].startsWith("--- a/")){
  const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(patchLines[i++]);ck(!!h,a.key+" unified hunk header "+hunks.length);
  const body=[];while(i<patchLines.length&&!patchLines[i].startsWith("@@ ")&&!patchLines[i].startsWith("--- a/")){ck(/^[ +\-]/.test(patchLines[i]),a.key+" valid hunk row "+i);body.push(patchLines[i++]);}
  const row={oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],body};
  ck(body.filter(x=>x[0]!=="+").length===row.oldCount&&body.filter(x=>x[0]!=="-").length===row.newCount,a.key+" unified hunk counts "+hunks.length);hunks.push(row);hunkTotal++;
 }
 function apply(raw,reverse){
  ck(raw.endsWith("\n"),a.key+" whole source newline "+reverse);const src=raw.slice(0,-1).split("\n"),out=[];let pos=0;
  for(const [hi,h]of hunks.entries()){
   const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount,target=start===0?0:start-1;
   ck(target>=pos&&target<=src.length,a.key+" unified offset "+reverse+"/"+hi);out.push(...src.slice(pos,target));pos=target;let consumed=0;
   for(const row of h.body){const t=reverse?(row[0]==="+"?"-":row[0]==="-"?"+":" "):row[0],text=row.slice(1);
    if(t!=="+" ){ck(src[pos]===text,a.key+" unified exact line "+reverse+"/"+hi+"/"+pos);pos++;consumed++;}
    if(t!=="-")out.push(text);
   }
   ck(consumed===count,a.key+" unified consumed "+reverse+"/"+hi);
  }
  out.push(...src.slice(pos));return out.join("\n")+"\n";
 }
 ck(apply(input.before[a.key],false)===input.after[a.key],a.key+" full unified forward");
 ck(apply(input.after[a.key],true)===input.before[a.key],a.key+" full unified reverse");
 artifacts[a.key].unified_hunks=hunks.length;
}
ck(patchFiles.length===4,"four full unified artifact reconstructions");

ck(hunkTotal===28,"total twenty-eight unified hunks");
const p=input.after.producer,bp=input.before.producer,w=input.after.workflow,dec=input.after.decoder,bd=input.before.decoder;
const spec=JSON.parse(input.after.spec);
function cjson(raw,name){const m=new RegExp("^const "+name+"=(.+);$","m").exec(raw);ck(!!m,"constant "+name+" present");return JSON.parse(m[1]);}
function pyJson(raw){return JSON.parse(raw.replace(/(:\s*)(True|False|None)(?=[,\n}])/g,(_,a,b)=>a+({True:"true",False:"false",None:"null"}[b])));}
const fSpec=cjson(dec,"FIXED_SPEC"),canonical=cjson(dec,"CANONICAL"),selected=cjson(dec,"SELECTED");
ck(eq(fSpec,spec),"decoder fixed spec equals exact pending spec");ck(spec.ready===false,"pending template ready false");
const pf=/FIXED = (\{[\s\S]*?\n\})\n\ndef validate_spec/.exec(p);ck(!!pf,"producer FIXED object boundary");
const expectedSpec={...spec};delete expectedSpec.ready;ck(eq(pyJson(pf[1]),expectedSpec),"producer FIXED equals all non-ready exact spec fields");
const pc=/CANONICAL_SOURCES = (\{[\s\S]*?\n\})\n\nclass InspectionError/.exec(p);ck(!!pc,"producer canonical boundary");
const producerPins=JSON.parse(pc[1]);ck(eq(Object.keys(producerPins),Object.keys(canonical)),"canonical ordered path pairing");ck(Object.keys(canonical).length===18,"exactly eighteen canonical source bodies");
const sb=/SELECTED = \(\n([\s\S]*?)\n\)\n\ndef export_frames/.exec(p);ck(!!sb,"producer SELECTED boundary");
const pSelected=sb[1].split("\n").map(line=>{const m=/^    \((.*)\),$/.exec(line);ck(!!m,"selected tuple syntax "+line.slice(0,60));return JSON.parse("["+m[1]+"]");});
ck(eq(pSelected,selected)&&selected.length===16,"all sixteen ordered selector tuples byte-derived and equal");
ck(new Set(selected.map(x=>x[0])).size===16&&new Set(selected.map(x=>x[1])).size===16,"all input and output paths unique");
for(const row of selected){ck(row.length===5&&Number.isSafeInteger(row[2])&&row[2]>0&&row[2]<=8*1024*1024,"fixed whole selection shape and original bound "+row[0]);ck(["utf8_xml","utf8_json","utf8_text"].includes(row[4])&&row[1].endsWith(".gz"),"typed whole gzip output "+row[0]);}

ck(eq(selected,cjson(input.reusedDecoder,"SELECTED")),"all sixteen selections exactly reused from reviewed D216 decoder");
ck(selected[0][0]==="full-native.xml"&&selected[1][0]==="source.json"&&selected[5][0]==="without-society.xml","full/absence/source fixed original ordering");
for(const row of selected.filter(x=>x[0].includes("async-readiness")))ck(row[2]===32768,"unchanged32KiB complete async original bound "+row[0]);
for(const row of selected.filter(x=>x[0].includes("landmark-failure-observation")))ck(row[2]===131072,"unchanged128KiB complete failure original bound "+row[0]);
const ws=/      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/.exec(w);ck(!!ws&&eq(JSON.parse(ws[1]),spec),"workflow compact exact pending spec");
const start=w.indexOf("          "+p.split("\n")[0]),end=w.indexOf("      - name: Retain complete original ZIP",start);ck(start>0&&end>start,"complete embedded producer boundaries");
const embedded=w.slice(start,end).replace(/^ {10}/gm,"");ck(embedded===p,"complete producer embedded byte-for-byte with only indentation");
ck(w.includes("retention-days: 90")&&w.includes("cancel-in-progress: false")&&w.includes("timeout-minutes: 15"),"unchanged helper retention noncancellation and time limit");
ck(w.includes("assert spec.get('ready') is True")&&p.includes('SPEC.get("ready") is True'),"both producer and workflow pending gates present");
const dc=d.artifacts.find(x=>x.key==="decoder");ck(dc.edits.length===11,"exactly eleven decoder metadata selector label and reused check spans");

const normalPairs=[
["/* Pure V8 fixed combined157af native-modern original transport decoder. No I/O or native execution.","/* Pure V8 fixed native-modern absence original transport decoder. No I/O or native execution."],
["createCombinedModernReceiptDecoder","createModernAbsenceReceiptDecoder"],
['"MODERN_CURRENT_FRAME_"','"MODERN_ABSENCE_FRAME_"'],
['"original_failed_combined157af_native_modern_custody_only"','"original_failed_native_modern_absence_custody_only"'],
['"verified_original_failed_combined157af_native_modern_transport"','"verified_original_failed_native_modern_absence_transport"']];
for(const n of [8,9]){const e=dc.edits.find(x=>x.index===n),added=e.after.slice(0,e.after.length-e.before.length);ck(e.after.endsWith(e.before)&&input.reusedDecoder.includes(added),"exact added decoder block copied from D216 "+n);}
function stripAdded(raw){for(const n of [8,9]){const e=dc.edits.find(x=>x.index===n);raw=raw.replace(e.after,e.before);}return raw;}
let normalized=stripAdded(dec);for(const [n,o]of normalPairs)normalized=normalized.split(n).join(o);
for(const key of ["FIXED_SPEC","CANONICAL","SELECTED"]){const oldLine=new RegExp("^const "+key+"=.+;$","m").exec(bd)[0];normalized=normalized.replace(new RegExp("^const "+key+"=.+;$","m"),oldLine);}
ck(normalized===bd,"entire decoder identical after exact metadata/selector/label substitutions and two proven D216 reused checks");
const fn=[...dec.matchAll(/^function (\w+)\(/gm)].map(x=>({name:x[1],at:x.index}));const unchanged=[];
for(let n=0;n<fn.length;n++){const x=fn[n],next=n+1<fn.length?"function "+fn[n+1].name+"(":"return Object.freeze(";const end=dec.indexOf(next,x.at+1),oa=bd.indexOf("function "+x.name+"("),oe=bd.indexOf(next,oa+1);ck(end>x.at&&oa>=0&&oe>oa,"complete JS definition boundaries "+x.name);const cur=dec.slice(x.at,end),old=bd.slice(oa,oe);if(["fail","validateReceipt","parseHostedLog","originalBytes"].includes(x.name)){let norm=stripAdded(cur);for(const [a,b]of normalPairs)norm=norm.split(a).join(b);ck(norm===old,"complete JS function exact except paired labels/reused checks "+x.name);}else{ck(cur===old,"complete unchanged JS function "+x.name);unchanged.push({name:x.name,...H.identity(cur)});}}
ck(unchanged.length===11,"eleven complete JS functions byte-identical");
const fs="function parseHostedLog(log,expected){",fe=" return {schema:1,kind:";const framing=dec.slice(dec.indexOf(fs),dec.indexOf(fe,dec.indexOf(fs)));
ck(framing===bd.slice(bd.indexOf(fs),bd.indexOf(fe,bd.indexOf(fs))),"complete parseHostedLog framing through receipt validation exact");ck(H.identity(framing).size_bytes===3781,"exact framing and receipt-validation span is 3781 bytes");
const limitLine=dec.split("\n").find(x=>x.startsWith("const LIMITS="));ck(limitLine===bd.split("\n").find(x=>x.startsWith("const LIMITS=")),"all decoder size and line limits byte-identical");
for(const literal of ["logBytes:16*1024*1024","logLines:150000","headerChars:16384","payloadTotal:4*1024*1024","summaryBytes:1024*1024","memberBytes:32*1024*1024","members:1024","zipBytes:128*1024*1024","expandedBytes:512*1024*1024"])ck(limitLine.includes(literal),"unchanged bound "+literal);
ck(p.includes("MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024")&&p.includes("PORTABLE_TOTAL = 4 << 20"),"producer exact archive and aggregate limits");
ck(dec.includes('utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"')&&dec.includes('gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"'),"unchanged strict utility and gzip dependency identity");

const pyNames=[...p.matchAll(/^def (\w+)\(/gm)].map(x=>x[1]),pyPreserved=[];
const producerEdits=d.artifacts.find(x=>x.key==="producer").edits;
for(const name of pyNames.filter(x=>x!=="main")){
 const rex=new RegExp("^def "+name+"\\([\\s\\S]*?(?=\\n(?:def |class |[A-Z][A-Z_]*\\s*=|try:)|$)","m");
 const a=rex.exec(p),b=rex.exec(bp);ck(!!a&&!!b,"complete Python definition boundaries "+name);
 let norm=a[0];if(name==="validate_spec"){const e=producerEdits.find(x=>x.index===6);norm=norm.replace(e.after,e.before);}
 ck(norm===b[0],"complete inherited Python function exact or diagnostic-label-only "+name);
 pyPreserved.push({name,unchanged:a[0]===b[0],identity:H.identity(a[0])});
}
const noRedir=/class NoRedirect[\s\S]*?\n\nOPENER/.exec(p)[0];ck(noRedir===/class NoRedirect[\s\S]*?\n\nOPENER/.exec(bp)[0],"whole NoRedirect class exact");
const mainAt=p.indexOf("def main():"),oldMainAt=bp.indexOf("def main():");const main=p.slice(mainAt),oldMain=bp.slice(oldMainAt);let mainNorm=main;
for(const e of producerEdits.filter(e=>e.offset_utf16>=mainAt).slice().reverse()){const at=e.offset_utf16-mainAt;ck(mainNorm.slice(at,at+e.after.length)===e.after,"main reverse metadata span "+e.index);mainNorm=mainNorm.slice(0,at)+e.before+mainNorm.slice(at+e.after.length);}
ck(mainNorm===oldMain,"whole producer main exact except enumerated labels and scope prose");
const dirs=[...JSON.parse(input.workflowDirectory),...JSON.parse(input.addonDirectory),...JSON.parse(input.toolsDirectory),...JSON.parse(input.testDirectory),...JSON.parse(input.mixinDirectory),...JSON.parse(input.metadataDirectory),...JSON.parse(input.resourcesDirectory)];let sourceBytes=0;
for(const [path,id]of Object.entries(canonical)){
 const raw=input.sources[path],actual=H.identity(raw);ck(actual.git_blob===id.git_blob&&actual.sha256===id.sha256&&actual.size_bytes===id.bytes,"complete independently fetched source identity "+path);ck(producerPins[path]===id.git_blob,"producer decoder source pin equality "+path);const rows=dirs.filter(x=>x.path===path);ck(rows.length===1&&rows[0].sha===id.git_blob&&rows[0].size===id.bytes&&rows[0].type==="file","actual merge narrow-directory source binding "+path);sourceBytes+=id.bytes;
}
const term=JSON.parse(input.terminal),run=term.full_run_metadata,job=term.full_job_metadata,artRecord=JSON.parse(input.artifactListing),artifact=artRecord.artifact,failure=JSON.parse(input.originalLogFailure);
ident(input.terminal,"440b6db779759dae1f9ab435ceebffe9bd2d9347","saved full native-modern terminal metadata");ident(input.artifactListing,"7169269e1676b5e8b7acacc37fba04b1eabfd117","saved actual artifact metadata");ident(input.originalLogFailure,"5ca2c6a565d00d6f5a74ab603b602ee2a8af320e","saved permanently failed original-log custody");
ck(run.id===spec.run_id&&run.event===spec.source_event&&run.head_sha===spec.event_head&&run.run_attempt===spec.run_attempt&&run.path===spec.source_workflow,"run source event head attempt workflow exact");
ck(run.pull_requests.length===1&&run.pull_requests[0].number===spec.pull_request&&run.pull_requests[0].head.sha===spec.event_head&&run.pull_requests[0].base.sha===spec.base_commit,"PR head and base exact");
ck(job.id===spec.job_id&&job.run_id===spec.run_id&&job.name===spec.job_name&&job.status==="completed"&&job.conclusion===spec.job_conclusion&&job.head_sha===spec.event_head,"terminal original native-modern job exact");
ck(spec.run_terminal_required===false&&run.status==="in_progress"&&run.conclusion===null,"shared run was still active; only selected job terminal required");
ck(spec.required_job_steps.length===6,"exact six current original step requirements");for(const required of spec.required_job_steps){const matches=job.steps.filter(x=>x.number===required.number);ck(matches.length===1&&Object.entries(required).every(([k,v])=>matches[0][k]===v),"saved exact required job step "+required.number);}ck(spec.required_job_steps[0].number===6&&spec.required_job_steps[0].conclusion==="failure"&&spec.required_job_steps.slice(1,4).every(x=>x.conclusion==="skipped")&&spec.required_job_steps.slice(4).every(x=>x.conclusion==="success"),"full-native failure versus skipped absence and retained custody");
ck(artifact.id===spec.artifact_id&&artifact.name===spec.artifact_name&&artifact.size_in_bytes===spec.artifact_bytes&&artifact.digest==="sha256:"+spec.artifact_sha256&&artifact.expired===false,"actual original artifact full identity");ck(artifact.workflow_run.id===spec.run_id&&artifact.workflow_run.head_sha===spec.event_head&&artifact.workflow_run.head_branch===spec.source_branch,"artifact original event source binding");
ck(failure.run_id===spec.run_id&&failure.job_id===spec.job_id&&failure.original_log_available===false&&failure.original_request_count===1&&failure.budget_state==="SPENT_PERMANENTLY"&&failure.retry_or_alternate_original===false,"failed original log is permanently consumed and unavailable");
ck(spec.original_full_job_log.git_blob===null&&spec.original_full_job_log.bytes===null&&spec.original_full_job_log.sha256===null&&spec.original_full_job_log.retrieval_receipt_blob===H.blob(input.originalLogFailure),"no error bytes misclassified as original log");
const registry=JSON.parse(input.registry),binding=JSON.parse(input.binding),row=registry.rows.find(x=>x.lane==="native-modern");
ck(row.run_id===spec.run_id&&row.job_id===spec.job_id&&row.expected_checkout_source===spec.source_commit,"registered exact native-modern source and job");
ck(binding.head===spec.event_head&&binding.test_merge===spec.source_commit&&binding.base===spec.base_commit&&binding.head_and_merge_tree===spec.source_tree&&eq(binding.ordered_test_merge_parents,spec.source_parents),"authenticated source role ordered merge and tree");

const modern=input.sources[".github/workflows/modern-world.yml"],powers=input.sources[".github/workflows/powers.yml"],plugin=input.sources["addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncReadinessPlugin.java"],helper=input.sources["addon/src/gameTest/java/com/huntersandgates/test/NativeAsyncReadinessObservation.java"];
ck(!modern.includes("huntersgates.nativeAsyncReadinessObservation")&&!powers.includes("huntersgates.nativeAsyncReadinessObservation"),"canonical reusable job and parent set no async-readiness opt-in");
ck(plugin.includes('Boolean.getBoolean("huntersgates.nativeAsyncReadinessObservation")')&&helper.includes('PROPERTY="huntersgates.nativeAsyncReadinessObservation"')&&helper.includes('if(!Boolean.getBoolean(PROPERTY)'),"actual optional helper/plugin require the property");
ck(modern.includes("modern-native-evidence/source.json")&&modern.includes("modern-native-evidence/full-native.xml")&&modern.includes("modern-native-evidence/without-society.xml"),"canonical native source/full/absence collector paths");
ck(helper.includes('profile+"-"+scope.kind+"-async-readiness.json"')&&helper.includes('32768'),"actual original async writer path and32KiB limit");
ck(failure.consumed_marker===spec.original_full_job_log.consumed_receipt_blob&&spec.original_full_job_log.consumed_receipt_blob===H.blob(input.consumed),"spec binds exact permanently consumed pre-call receipt");
for(const n of [8,10]){const e=producerEdits.find(x=>x.index===n),added=e.after.slice(0,e.after.length-e.before.length);ck(e.after.endsWith(e.before)&&input.reusedProducer.includes(added),"exact added producer check/manifest accounting copied from D216 "+n);}
ident(input.reusedProducer,"b9986cad540290428010816872ecb997fa1be5d9","reviewed D216 producer");
ident(input.reusedDecoder,"42dbf4fcbbd9ec234f1cfdbd48aaef8d12b94abe","reviewed D216 decoder");
return {schema:1,kind:"independent_modern157af_decoder_source_pairing_static_proof",result:"CLEAR",check_count:checks.length,
 artifacts,indexed_spans:indexedCount,unified_hunks:hunkTotal,complete_unchanged_js:unchanged,framing_prefix:H.identity(framing),python_definitions:pyPreserved,
 canonical_count:18,canonical_bytes:sourceBytes,selected_count:16,canonical,selected,source_role:{head:spec.event_head,test_merge:spec.source_commit,base:spec.base_commit,ordered_merge_parents:spec.source_parents,tree:spec.source_tree},
 metadata:{terminal:H.identity(input.terminal),artifact_listing:H.identity(input.artifactListing),original_log_failure:H.identity(input.originalLogFailure)},
 decoder_factory_or_parser_executed:false,actual_or_synthetic_log_parsed:false,original_requests:0,native_execution:false,ref_writes:0,
 scope:"Static complete source and exact saved-metadata review only. The ready=false template remains unlaunched; actual helper metadata, source tree, one-shot allocation and full saved-log custody are later gates.",checks};
}
