function independentModernD216DecoderPeer(H,I){
"use strict";
let checks=0;const ok=(x,msg)=>{checks++;if(!x)throw Error(msg);},eq=(a,b,m)=>ok(a===b,m);
const stable=x=>x===null||typeof x!=="object"?JSON.stringify(x):Array.isArray(x)?"["+x.map(stable).join(",")+"]":"{"+Object.keys(x).sort().map(k=>JSON.stringify(k)+":"+stable(x[k])).join(",")+"}";
const same=(a,b,m)=>eq(stable(a),stable(b),m);
const pins={
producer:"b9986cad540290428010816872ecb997fa1be5d9",workflow:"c187a6f94c61a8fad18f4161ea6cc08980b026bb",spec:"a283539a9d169da0f93e1f3fc91cc4cbd57e0ab5",decoder:"42dbf4fcbbd9ec234f1cfdbd48aaef8d12b94abe",
base_producer:"5d0b4adb18febf61031e665c933e535b796e9692",base_workflow:"5110c1bcb868cb27a0ac7a01cab78ea41e6abd74",base_spec:"04830e6f4f935c6ffd1975f95db5da8e5f5e133a",base_decoder:"b0095d200902a70c5073fee79535d9f596326a54",
derivation:"3ec7b1c1dd8f6e263a6539e083456ff0e4e138e8",patch:"dc289e14ae82e02dc7930cc75aad65f57a663141",terminal:"6f3f9537675bdd9c926bf7867cfc56ff1578f8b5",artifactMetadata:"d9d5bb4b50618dd05214221a1800e14556683503",selectorReview:"85480ad19d9a0b71c51cc47a25e104a9c39b0e3f"};
const input_ids={};for(const[k,sha]of Object.entries(pins)){ok(typeof I[k]==="string","input "+k);input_ids[k]=H.identity(I[k]);eq(input_ids[k].git_blob,sha,"input hash "+k);}
const D=JSON.parse(I.derivation),S=JSON.parse(I.spec),files={producer:"reader.py",workflow:".github/workflows/phase6-modern-async-originals.yml",spec:"fixed-original-spec.json",decoder:"transport-decoder.js"};
const counts={producer:15,workflow:10,spec:1,decoder:13},roundtrips=[];
eq(D.files.length,4,"four complete files");const names=new Set();
for(const f of D.files){
 ok(Object.hasOwn(files,f.name)&&!names.has(f.name),"unique indexed file");names.add(f.name);
 eq(f.edits.length,counts[f.name],"span count");same(H.identity(I["base_"+f.name]),f.before,"base identity");same(H.identity(I[f.name]),f.after,"new identity");
 let v=I["base_"+f.name];
 for(const e of f.edits){ok(Number.isSafeInteger(e.index)&&e.index>=0&&e.index<=v.length,"index bound");eq(v.slice(e.index,e.index+e.before.length),e.before,"exact indexed old");v=v.slice(0,e.index)+e.after+v.slice(e.index+e.before.length);}
 eq(v,I[f.name],"whole forward "+f.name);
 for(const e of [...f.edits].reverse()){eq(v.slice(e.index,e.index+e.after.length),e.after,"exact indexed new");v=v.slice(0,e.index)+e.before+v.slice(e.index+e.after.length);}
 eq(v,I["base_"+f.name],"whole reverse "+f.name);roundtrips.push({name:f.name,indexed_spans:f.edits.length,forward_exact:true,reverse_exact:true});
}
const pl=I.patch.split("\n");eq(pl.pop(),"","patch final LF");let pos=0;const unified=[];
while(pos<pl.length){
 const diff=pl[pos++],old=pl[pos++],neo=pl[pos++];ok(old.startsWith("--- a/")&&neo.startsWith("+++ b/"),"file patch headers");eq(old.slice(6),neo.slice(6),"same patch path");eq(diff,"diff --git a/"+old.slice(6)+" b/"+neo.slice(6),"diff file header");
 const name=Object.keys(files).find(k=>files[k]===old.slice(6));ok(name&&!unified.some(x=>x.name===name),"unique patch file");
 const hs=[];
 while(pos<pl.length&&!pl[pos].startsWith("diff --git ")){
  const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@$/.exec(pl[pos++]);ok(m,"hunk header");
  const h={a:+m[1],ac:m[2]===undefined?1:+m[2],b:+m[3],bc:m[4]===undefined?1:+m[4],lines:[]};
  while(pos<pl.length&&!pl[pos].startsWith("@@ ")&&!pl[pos].startsWith("diff --git ")){const l=pl[pos++];ok(/^[ +\-]/.test(l),"hunk line");h.lines.push(l);}
  eq(h.lines.filter(x=>x[0]!=="+").length,h.ac,"old hunk count");eq(h.lines.filter(x=>x[0]!=="-").length,h.bc,"new hunk count");hs.push(h);
 }
 const apply=(text,reverse)=>{const ls=text.split("\n"),out=[];let cur=0;for(const h of hs){const start=(reverse?h.b:h.a)-1;ok(start>=cur,"ordered hunks");out.push(...ls.slice(cur,start));cur=start;for(const l of h.lines){const op=reverse?(l[0]==="+"?"-":l[0]==="-"?"+":" "):l[0],body=l.slice(1);if(op!=="+"){eq(ls[cur++],body,"complete patch source line");}if(op!=="-")out.push(body);}}out.push(...ls.slice(cur));return out.join("\n");};
 eq(apply(I["base_"+name],false),I[name],"unified full forward "+name);eq(apply(I[name],true),I["base_"+name],"unified full reverse "+name);
 unified.push({name,hunks:hs.length,forward_exact:true,reverse_exact:true});
}
eq(unified.length,4,"four unified files");eq(unified.reduce((s,x)=>s+x.hunks,0),27,"27 hunks");
const constant=(raw,name)=>{const m=new RegExp("^const "+name+"=(.*);$","m").exec(raw);ok(m,"constant "+name);return JSON.parse(m[1]);};
same(constant(I.decoder,"FIXED_SPEC"),S,"decoder exact spec");
const pyfixed=I.producer.slice(I.producer.indexOf("FIXED = ")+8,I.producer.indexOf("\n\ndef validate_spec()"));
const fixed=JSON.parse(pyfixed.replace(/:\s*True(?=[,\n])/g,": true").replace(/:\s*False(?=[,\n])/g,": false").replace(/:\s*None(?=[,\n])/g,": null"));
same({...fixed,ready:false},S,"Python fixed contract");eq(S.ready,false,"still pending");eq(S.source_checkout_role,"diagnostic_push_head","source role");eq(S.source_commit,S.event_head,"push source");same(S.source_parents,[S.base_commit],"ordered sole parent");eq(S.helper_parent,S.source_commit,"helper parent");
const wm=/      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/.exec(I.workflow);ok(wm,"workflow spec");same(JSON.parse(wm[1]),S,"workflow exact spec");
const start=I.workflow.indexOf('          """Inspect'),end=I.workflow.indexOf("      - name: Retain complete original ZIP",start);ok(start>=0&&end>start,"embedding bounds");
const embedded=I.workflow.slice(start,end).split("\n").map((l,i,a)=>{if(i===a.length-1&&l==="")return "";ok(l.startsWith("          "),"producer indentation");return l.slice(10);}).join("\n");
eq(embedded,I.producer,"entire producer embedding");
const canonical=constant(I.decoder,"CANONICAL"),pycanon=JSON.parse(I.producer.slice(I.producer.indexOf("CANONICAL_SOURCES = ")+20,I.producer.indexOf("\n\nclass InspectionError")));
eq(Object.keys(canonical).length,18,"18 decoder source pins");same(Object.keys(canonical).sort(),Object.keys(pycanon).sort(),"exact canonical path closure");for(const[k,v]of Object.entries(canonical)){eq(v.git_blob,pycanon[k],"paired source pin "+k);ok(Number.isSafeInteger(v.bytes)&&v.bytes>0&&/^[a-f0-9]{64}$/.test(v.sha256),"source identity shape");}
const selected=constant(I.decoder,"SELECTED"),tuple=I.producer.slice(I.producer.indexOf("SELECTED = (\n")+13,I.producer.indexOf("\n)\n\ndef export_frames")).trim().split("\n").map(l=>JSON.parse(l.trim().replace(/^\(/,"[").replace(/\),?$/,"]")));
same(selected,tuple,"all sixteen names,roles,caps,content kinds paired");eq(selected.length,16,"selector count");
const extract=(s,name)=>{const a=s.indexOf("function "+name+"(");ok(a>=0,"function start "+name);const b=s.indexOf("\nfunction ",a+1),c=s.indexOf("\nreturn Object.freeze",a+1);const stop=b<0?c:c<0?b:Math.min(b,c);ok(stop>a,"function end "+name);return s.slice(a,stop);};
const preserved=[];
for(const name of ["need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","originalText"]){const before=extract(I.base_decoder,name),after=extract(I.decoder,name);eq(after,before,"unchanged full helper "+name);preserved.push({name,identity:H.identity(after)});}
const frame=s=>s.slice(s.indexOf("function parseHostedLog("),s.indexOf(' const receipt=U.strictJson',s.indexOf("function parseHostedLog(")));
eq(frame(I.decoder),frame(I.base_decoder),"entire framing and control loop unchanged");ok(frame(I.decoder).length>3000,"complete frame span");
const limits=s=>s.split("\n").find(l=>l.startsWith("const LIMITS="));eq(limits(I.decoder),limits(I.base_decoder),"all transport/archive caps unchanged");
for(const literal of ['utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"','gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"','int(e.inspectionRun,1,Number.MAX_SAFE_INTEGER','int(e.inspectionJob,1,Number.MAX_SAFE_INTEGER','same(U.identityBytes(logBytes),expected.readerLog)','const raw=decodeGzipBounded(rawFrame(frame),frame.header.original);','raw.length<=selection[2]','same(U.identityBytes(raw),frame.header.original)','EXACT_EXPORT_ORDER_AND_ACCOUNTING','EXACT_UNSELECTED_REGULAR_MEMBER_ACCOUNTING','original_zip_bytes_independently_verified_by_this_parser:false'])ok(I.decoder.includes(literal),"strict semantic source clause "+literal);
const T=JSON.parse(I.terminal),jobs=Array.isArray(T.jobs)?T.jobs:(T.jobs.jobs||[]),j=jobs.find(x=>x.id===S.job_id);ok(j,"saved exact job");eq(T.run.id,S.run_id,"saved run");eq(T.run.head_sha,S.event_head,"saved head");eq(T.run.conclusion,"failure","run failure");eq(j.conclusion,"failure","job failure");eq(T.run.run_attempt,S.run_attempt,"saved run attempt");eq(j.run_id,S.run_id,"saved job run binding");
for(const step of S.required_job_steps){const x=j.steps.filter(x=>x.number===step.number);eq(x.length,1,"unique required step");for(const[k,v]of Object.entries(step))same(x[0][k],v,"saved terminal step "+step.number+" "+k);}
const A=JSON.parse(I.artifactMetadata).artifacts;eq(A.length,1,"one metadata artifact");const a=A[0];eq(a.id,S.artifact_id,"artifact id");eq(a.name,S.artifact_name,"artifact name");eq(a.size_in_bytes,S.artifact_bytes,"artifact bytes");eq(a.digest,"sha256:"+S.artifact_sha256,"artifact digest");eq(a.workflow_run.id,S.run_id,"artifact run");eq(a.workflow_run.head_sha,S.event_head,"artifact head");
eq(S.original_full_job_log.original_request_count,1,"one spent original log");eq(S.original_full_job_log.endpoint_consumed,true,"spent log");eq(S.original_full_job_log.retry_allowed,false,"no original retry");
for(const fragment of ["if: always()","retention-days: 90","persist-credentials: false","contents: read","actions: read","UNFILLED_TEMPLATE_NOT_RUNNABLE"])ok(I.workflow.includes(fragment),"workflow preservation "+fragment);
return {schema:1,kind:"independent_static_modern_d216_decoder_pairing_proof",checks_passed:checks,inputs:input_ids,indexed_roundtrips:roundtrips,unified_roundtrips:unified,unchanged_complete_helpers:preserved,framing_control_prefix:H.identity(frame(I.decoder)),paired_source_pins:canonical,paired_selectors:selected,saved_terminal_and_artifact_metadata_exact:true,ready:false,parser_factory_invoked:false,accepted_log_or_native_execution:false,original_endpoint_requests:0,scope:"Static whole-source reconstruction and decoder/source/transport pairing only; no actual or synthetic framed log parsed."};
}
