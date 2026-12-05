function verifyModernAsyncOriginalReader(H,I){
"use strict";
let checks=0;const ok=(v,m)=>{checks++;if(!v)throw Error(m);},eq=(a,b,m)=>ok(a===b,m);
const expected={
 producer:"b9986cad540290428010816872ecb997fa1be5d9",workflow:"c187a6f94c61a8fad18f4161ea6cc08980b026bb",
 spec:"a283539a9d169da0f93e1f3fc91cc4cbd57e0ab5",decoder:"42dbf4fcbbd9ec234f1cfdbd48aaef8d12b94abe",
 baseline_producer:"5d0b4adb18febf61031e665c933e535b796e9692",baseline_workflow:"5110c1bcb868cb27a0ac7a01cab78ea41e6abd74",
 baseline_spec:"04830e6f4f935c6ffd1975f95db5da8e5f5e133a",baseline_decoder:"b0095d200902a70c5073fee79535d9f596326a54",
 af6ec_producer:"088fa0316770782768d06378ab3ba1951c1ae1b0",derivation:"3ec7b1c1dd8f6e263a6539e083456ff0e4e138e8"
};
const ids={};for(const[k,sha]of Object.entries(expected)){ok(typeof I[k]==="string","input "+k);ids[k]=H.identity(I[k]);eq(ids[k].git_blob,sha,"immutable input "+k);}
const D=JSON.parse(I.derivation),S=JSON.parse(I.spec),paths={producer:"reader.py",workflow:".github/workflows/phase6-modern-async-originals.yml",spec:"fixed-original-spec.json",decoder:"transport-decoder.js"};
const fileProof=[];const spans={producer:15,workflow:10,spec:1,decoder:13};
eq(D.files.length,4,"four full artifacts");
for(const r of D.files){
 ok(Object.hasOwn(paths,r.name),"allowed artifact");eq(r.edits.length,spans[r.name],"exact span count "+r.name);
 const old=I["baseline_"+r.name],neo=I[r.name];eq(H.blob(old),r.before.git_blob,"indexed baseline "+r.name);eq(H.blob(neo),r.after.git_blob,"indexed candidate "+r.name);
 let v=old;
 for(const e of r.edits){ok(Number.isSafeInteger(e.index)&&e.index>=0,"indexed location");eq(v.slice(e.index,e.index+e.before.length),e.before,"indexed before "+r.name);v=v.slice(0,e.index)+e.after+v.slice(e.index+e.before.length);}
 eq(v,neo,"whole indexed forward "+r.name);
 for(const e of [...r.edits].reverse()){eq(v.slice(e.index,e.index+e.after.length),e.after,"indexed after "+r.name);v=v.slice(0,e.index)+e.before+v.slice(e.index+e.after.length);}
 eq(v,old,"whole indexed reverse "+r.name);
 fileProof.push({name:r.name,path:paths[r.name],before:H.identity(old),after:H.identity(neo),indexed_spans:r.edits.length,forward_exact:true,reverse_exact:true});
}
const lines=I.patch.split("\n");let i=0,hunks=0;const hunkByFile={};
while(i<lines.length){
 if(i===lines.length-1&&lines[i]==="")break;
 const d=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);ok(!!d,"unified file header");eq(d[1],d[2],"unified path");
 const name=Object.keys(paths).find(n=>paths[n]===d[1]);ok(!!name,"unified allowed artifact");
 eq(lines[i++],"--- a/"+d[1],"unified old header");eq(lines[i++],"+++ b/"+d[1],"unified new header");
 const hs=[];
 while(i<lines.length&&lines[i].startsWith("@@ ")){
  const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i++]);ok(!!h,"unified hunk header");const b=[];
  while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")&&!(i===lines.length-1&&lines[i]==="")){ok(/^[ +\-]/.test(lines[i]),"unified line");b.push(lines[i++]);}
  const old=b.filter(x=>x[0]!=="+").map(x=>x.slice(1)),neo=b.filter(x=>x[0]!=="-").map(x=>x.slice(1));
  eq(old.length,Number(h[2]),"old hunk count");eq(neo.length,Number(h[4]),"new hunk count");
  hs.push({oldStart:Number(h[1]),newStart:Number(h[3]),old,neo});
 }
 ok(hs.length>0,"nonempty unified file");hunkByFile[name]=hs.length;hunks+=hs.length;
 for(const reverse of [false,true]){
  let rows=(reverse?I[name]:I["baseline_"+name]).split("\n"),delta=0;
  for(const h of hs){
   const old=reverse?h.neo:h.old,neo=reverse?h.old:h.neo,at=(reverse?h.newStart:h.oldStart)-(old.length?1:0)+delta;
   eq(rows.slice(at,at+old.length).join("\n"),old.join("\n"),"whole exact hunk context "+name);
   rows.splice(at,old.length,...neo);delta+=neo.length-old.length;
  }
  eq(rows.join("\n"),reverse?I["baseline_"+name]:I[name],"whole unified "+(reverse?"reverse":"forward")+" "+name);
 }
}
eq(Object.keys(hunkByFile).length,4,"four unified files");eq(hunks,27,"27 full unified hunks");
function pyBlocks(t){const ls=t.match(/^.*(?:\n|$)/gm).filter(Boolean),out={};for(let n=0;n<ls.length;n++){const m=/^def (\w+)\(/.exec(ls[n]);if(!m)continue;let e=n+1;while(e<ls.length&&(/^\s/.test(ls[e])||ls[e].trim()===""))e++;out[m[1]]=ls.slice(n,e).join("");n=e-1;}return out;}
const pb=pyBlocks(I.baseline_producer),pn=pyBlocks(I.producer),pa=pyBlocks(I.af6ec_producer);
const shared=["require","unique","invalid_constant","decode","identity","write_json","read_bounded","api","git","source_proof","download_original","inspect_zip","check_originals","export_frames"];
const preservedPython=[];
for(const name of shared){eq(pn[name],pb[name],"direct inherited routine "+name);eq(pn[name],pa[name],"af6ec inherited routine "+name);preservedPython.push({name,identity:H.identity(pn[name])});}
function noRedirect(t){const a=t.indexOf("class NoRedirect("),b=t.indexOf("\nOPENER =",a);ok(a>=0&&b>a,"NoRedirect bounds");return t.slice(a,b);}
eq(noRedirect(I.producer),noRedirect(I.baseline_producer),"NoRedirect class unchanged");
eq(noRedirect(I.producer),noRedirect(I.af6ec_producer),"NoRedirect matches af6ec");
eq(pn.validate_spec.replace("Fixed original Modern async diagnostic specification differs","Fixed original native-modern absence specification differs"),pb.validate_spec,"validate_spec label only");
const embedded=t=>t.trimEnd().split("\n").map(l=>"          "+l).join("\n");
eq(I.workflow.split(embedded(I.producer)).length,2,"one exact full producer embedding");
eq(I.baseline_workflow.split(embedded(I.baseline_producer)).length,2,"one exact baseline embedding");
const embeddedSpec=JSON.parse(/^        (\{"schema":1,.*\})$/m.exec(I.workflow)[1]);
eq(JSON.stringify(embeddedSpec),JSON.stringify(S),"workflow and saved spec exact");
const decoderSpec=JSON.parse(/^const FIXED_SPEC=(.*);$/m.exec(I.decoder)[1]);
eq(JSON.stringify(decoderSpec),JSON.stringify(S),"decoder fixed spec exact");
function pyJson(text){let out="",quoted=false,escaped=false;for(let n=0;n<text.length;n++){const c=text[n];if(quoted){out+=c;if(escaped)escaped=false;else if(c==="\\")escaped=true;else if(c==='"')quoted=false;continue;}if(c==='"'){quoted=true;out+=c;continue;}let hit=false;for(const [a,b]of [["True","true"],["False","false"],["None","null"]])if(text.slice(n,n+a.length)===a&&!/\w/.test(text[n+a.length]||"")){out+=b;n+=a.length-1;hit=true;break;}if(!hit)out+=c;}return JSON.parse(out);}
const fixed=pyJson(/^FIXED = (\{[\s\S]*?^\})/m.exec(I.producer)[1]),noReady={...S};delete noReady.ready;
eq(JSON.stringify(fixed),JSON.stringify(noReady),"all fixed Python spec values");
eq(S.ready,false,"pending runtime guard");
eq(S.source_commit,"d21626fbcd48edea0596330955e480b6d56af0f5","fixed source");
eq(S.source_tree,"ea792b2aea6e8f422dd05c167fe636976e3e2888","fixed source tree");
eq(S.source_checkout_role,"diagnostic_push_head","push source role");eq(S.event_head,S.source_commit,"push executed head");
eq(JSON.stringify(S.source_parents),JSON.stringify(["d285f20293a1d60d08a8604749ab5467f4c59d6c"]),"source sole D285 parent");
eq(S.helper_parent,S.source_commit,"helper sole D216 parent");
eq(S.run_id,47478037348,"original run");eq(S.job_id,145542068938,"original job");eq(S.run_attempt,1,"original attempt");
eq(S.artifact_id,15915677722,"one fixed original artifact");eq(S.artifact_bytes,41858,"exact original archive bytes");eq(S.artifact_sha256,"aae69a09faff107a7dac5a268a02e856aa9ee5cbb5bc493b378a1f070b399242","exact original archive digest");
ok(S.run_terminal_required===true&&S.run_conclusion==="failure"&&S.job_conclusion==="failure","terminal failures retained");
ok(S.original_full_job_log.endpoint_consumed===true&&S.original_full_job_log.retry_allowed===false&&S.original_full_job_log.state==="retrieval_failed"&&S.original_full_job_log.git_blob===null,"spent unavailable original log remains explicit");
const term=JSON.parse(I.terminal),job=term.jobs.jobs.find(x=>x.id===S.job_id),commit=JSON.parse(I.source_commit);
eq(term.run.id,S.run_id,"saved run binding");eq(term.run.head_sha,S.source_commit,"saved event head");eq(term.run.event,"push","saved push event");
eq(commit.sha,S.source_commit,"fresh commit binding");eq(commit.tree.sha,S.source_tree,"fresh tree binding");eq(JSON.stringify(commit.parents.map(x=>x.sha)),JSON.stringify(S.source_parents),"fresh source parent binding");
eq(S.required_job_steps.length,6,"six exact observed step requirements");
for(const required of S.required_job_steps){const f=job.steps.filter(x=>x.number===required.number);eq(f.length,1,"unique required step");for(const[k,v]of Object.entries(required))eq(f[0][k],v,"saved actual step "+required.number+" "+k);}
const sources=JSON.parse(/^const CANONICAL=(.*);$/m.exec(I.decoder)[1]),sourceHashes=pyJson(/^CANONICAL_SOURCES = (\{[\s\S]*?^\})/m.exec(I.producer)[1]);
eq(Object.keys(sources).length,18,"18 canonical source inputs");eq(Object.keys(sourceHashes).length,18,"18 Python source pins");
const bound=I.source_bindings.flatMap(x=>x.selected);eq(bound.length,18,"18 fresh exact-ref metadata pins");
for(const[p,id]of Object.entries(sources)){eq(sourceHashes[p],id.git_blob,"Python/decoder canonical hash");const row=bound.find(x=>x.path===p);ok(!!row,"fresh actual source pin "+p);eq(row.sha,id.git_blob,"fresh source blob");eq(row.size,id.bytes,"fresh source size");}
const decoderSelected=JSON.parse(/^const SELECTED=(.*);$/m.exec(I.decoder)[1]);
const pySelected=/^SELECTED = \(([\s\S]*?)^\)/m.exec(I.producer)[1].trim().split("\n").map(x=>JSON.parse("["+x.trim().slice(1,-2)+"]"));
eq(JSON.stringify(pySelected),JSON.stringify(decoderSelected),"all exact fixed selector tuples");
eq(decoderSelected.length,16,"16 fixed complete originals");eq(new Set(decoderSelected.map(x=>x[0])).size,16,"unique original paths");eq(new Set(decoderSelected.map(x=>x[1])).size,16,"unique export names");
for(const x of decoderSelected){ok(x[4].startsWith("utf8_"),"explicit text role");ok(x[2]<=8*1024*1024,"unchanged per-export upper ceiling");if(x[0].endsWith("-async-readiness.json"))eq(x[2],32768,"original async writer cap");if(x[0].endsWith("-landmark-failure-observation.json"))eq(x[2],131072,"original landmark failure writer cap");}
eq(/^const LIMITS=.*;$/m.exec(I.decoder)[0],/^const LIMITS=.*;$/m.exec(I.baseline_decoder)[0],"all strict parser bounds unchanged");
eq(/^MAX_ZIP.*$/m.exec(I.producer)[0],/^MAX_ZIP.*$/m.exec(I.baseline_producer)[0],"all archive profile bounds unchanged");
eq(/^PORTABLE_TOTAL.*$/m.exec(I.producer)[0],"PORTABLE_TOTAL = 4 << 20","portable aggregate unchanged");
function jsBlock(t,name){
 const start=t.indexOf("function "+name+"(");ok(start>=0,"JS function exists "+name);const open=t.indexOf("{",start);let state="code",depth=0;
 for(let n=open;n<t.length;n++){const c=t[n],d=t[n+1];if(state==="line"){if(c==="\n")state="code";continue;}if(state==="block"){if(c==="*"&&d==="/"){state="code";n++;}continue;}if(state!=="code"){if(c==="\\")n++;else if(c===state)state="code";continue;}if(c==="/"&&d==="/"){state="line";n++;continue;}if(c==="/"&&d==="*"){state="block";n++;continue;}if(c==="'"||c==='"'||c==="`"){state=c;continue;}if(c==="{")depth++;if(c==="}"&&--depth===0)return t.slice(start,n+1);}
 throw Error("unterminated JS "+name);
}
const jsNames=["need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","originalText"],preservedJs=[];
for(const name of jsNames){const a=jsBlock(I.baseline_decoder,name),b=jsBlock(I.decoder,name);eq(a,b,"complete inherited JS "+name);preservedJs.push({name,identity:H.identity(b)});}
const from=' const lines=log.split("\\n");',to=' return {schema:1,kind:';
const framePart=t=>{const a=t.indexOf(from),b=t.indexOf(to,a);ok(a>=0&&b>a,"framing bounds");return t.slice(a,b);};
eq(framePart(I.decoder),framePart(I.baseline_decoder),"whole strict framing/member loop unchanged");
new Function("return ("+I.decoder+")");
ok(I.producer.includes('for required in SPEC["required_job_steps"]:'),"producer step checks");
ok(I.decoder.includes("for(const required of s.required_job_steps)"),"decoder independent step checks");
ok(I.producer.includes('"unselected_regular_members": sorted(')&&I.decoder.includes('"EXACT_UNSELECTED_REGULAR_MEMBER_ACCOUNTING"'),"explicit unmatched actual members bound");
eq((I.producer.match(/download_original\(OUT \/ "original\.zip"\)/g)||[]).length,1,"one original ZIP invocation");
ok(!/api\([^)\n]*\/logs/.test(I.producer),"no original log API invocation");
eq((I.producer.match(/subprocess\./g)||[]).length,1,"only inherited git subprocess");
ok(I.producer.includes('subprocess.check_output(["git", *args]'),"only read-only git process");
ok(I.workflow.includes("retention-days: 90")&&I.workflow.includes("if: always()")&&I.workflow.includes("path: modern-async-original-inspection/"),"complete original always retained");
ok(!I.workflow.includes("actions/setup-java")&&!I.workflow.includes("run: ./gradlew"),"no Java/native workflow");
return {schema:1,kind:"fixed_D216_original_artifact_reader_author_preservation_proof",passed:true,checks,
files:fileProof,full_unified_hunks:hunks,hunks_by_file:hunkByFile,identities:ids,
inherited_python_routines:preservedPython,all_shared_routines_also_equal_af6ec:true,no_redirect_class_unchanged:true,
inherited_javascript_helpers:preservedJs,strict_framing_identity:H.identity(framePart(I.decoder)),
canonical_source_count:18,selected_complete_original_count:16,source_bindings:I.source_bindings,
source_scope:{actual_source:S.source_commit,tree:S.source_tree,sole_parent:S.source_parents[0],helper_parent:S.helper_parent,original_run:S.run_id,job:S.job_id,artifact:S.artifact_id,original_job_log_permanently_spent:true},
portable_and_archive_caps_unchanged:true,ready:false,decoder_function_expression_parse_only:true,decoder_factory_executed:false,
limits:["Pure text/hash/JSON and V8 syntax preparation; no Python/JVM/native execution.","No actual or synthetic hosted log was parsed by the decoder.","No original log, artifact, ZIP or native dependency was requested.","Member presence, actual file contents, failure identity and async cause remain unknown until the root-owned fixed original artifact is preserved."]};
}