function verifyIoDefaultSourcePreparation(input,H){
"use strict";
const need=(v,m)=>{if(!v)throw new Error("IO_DEFAULT_PROOF_"+m);};
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const parts=t=>t.match(/[^\n]*\n|[^\n]+$/g)||[];
const pins={
script:["6d3e201b6c59dd141047a47525228288115194ec","b1e482ec5c6bded9c36d428b1fb5d021356fe64b"],
workflow:["05bd75a4caecca844960f3425ce82340753d9953","d7f0aa955cff83111ecb2ef7a138545c7de0cfe2"],
spec:["1afce68ab6bba9e4eaf4c75d4052ea4ffb97c83f","bb587102b39908d6a51b48300af45eddf918a360"],
decoder:["d715c89627b60b4e6d380bc906836080c3f60518","f8f34e73b462ae0c22df5e5101201f2d377f444a"]
};
need(H.blob(input.actual_failure_log)==="c61b2cdd815f782d2cc43c6a05a0ba1b2a6b1f98","ACTUAL_LOG");
need(H.blob(input.actual_inspection)==="eef6fd902d66d3bd3f9423e8bdcb11343f9b236e","ACTUAL_INSPECTION");
need(input.actual_failure_log.includes("Duplicate key gameSourcesWithNeoForge")&&input.actual_failure_log.includes("/pinned-io-source-project/build/moddev/artifacts/neoforge-21.1.259-sources.jar"),"ACTUAL_DEFAULT_DIAGNOSTIC");
const d=JSON.parse(input.derivation);
need(d.schema===1&&d.files.length===4&&H.blob(input.derivation)==="4206142946e914b51021ace88367fa73c87f0fd4","DERIVATION");
need(H.blob(input.patch)==="95feebc961724c68118acbe15c4fed3ca2847969","PATCH");
function applyEdits(text,edits,reverse){
 let result=text,shift=0;
 for(const e of edits){
   const at=(reverse?e.after_offset_utf16:e.before_offset_utf16)+shift;
   const old=reverse?e.new:e.old,next=reverse?e.old:e.new;
   need(result.slice(at,at+old.length)===old,"INDEXED_OLD_SPAN");
   result=result.slice(0,at)+next+result.slice(at+old.length);shift+=next.length-old.length;
 }
 return result;
}
function parsePatch(text){
 const p=parts(text),out=new Map();let i=0;
 while(i<p.length){
  const head=/^diff --git a\/(\S+) b\/(\S+)\n$/.exec(p[i++]);need(head&&head[1]===head[2]&&!out.has(head[1]),"PATCH_FILE");
  need(p[i++]==="--- a/"+head[1]+"\n"&&p[i++]==="+++ b/"+head[1]+"\n","PATCH_PATH");
  const hunks=[];
  while(i<p.length&&!p[i].startsWith("diff --git ")){
   const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@\n$/.exec(p[i++]);need(h,"HUNK_HEADER");
   const lines=[];while(i<p.length&&!p[i].startsWith("@@ ")&&!p[i].startsWith("diff --git ")){need(" +-".includes(p[i][0]),"HUNK_LINE");lines.push(p[i++]);}
   hunks.push({oldStart:+h[1],oldCount:+h[2],newStart:+h[3],newCount:+h[4],lines});
  }
  out.set(head[1],hunks);
 }
 return out;
}
function applyPatch(text,hunks,reverse){
 const source=parts(text),result=[];let at=0;
 for(const h of hunks){
   const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount;
   const targetStart=reverse?h.oldStart:h.newStart,targetCount=reverse?h.oldCount:h.newCount;
   const target=count?start-1:start;need(target>=at&&target<=source.length,"HUNK_POSITION");
   result.push(...source.slice(at,target));at=target;
   need(result.length===(targetCount?targetStart-1:targetStart),"HUNK_TARGET_POSITION");
   let used=0,made=0;
   for(const raw of h.lines){
     let sign=raw[0];if(reverse)sign=sign==="+"?"-":sign==="-"?"+":sign;
     const value=raw.slice(1);
     if(sign!="+"){need(source[at]===value,"EXACT_CONTEXT");at++;used++;}
     if(sign!="-"){result.push(value);made++;}
   }
   need(used===count&&made===targetCount,"HUNK_COUNTS");
 }
 result.push(...source.slice(at));return result.join("");
}
const patchFiles=parsePatch(input.patch),rows=[];
for(const f of d.files){
 need(Object.hasOwn(pins,f.name),"FILE_NAME");const pair=input.files[f.name];
 need(H.blob(pair.base)===pins[f.name][0]&&H.blob(pair.output)===pins[f.name][1],"PINNED_SOURCE");
 need(same(H.identity(pair.base),f.base)&&same(H.identity(pair.output),f.output),"ALL_IDENTITIES");
 need(applyEdits(pair.base,f.edits,false)===pair.output&&applyEdits(pair.output,f.edits,true)===pair.base,"FULL_INDEXED_ROUNDTRIP");
 const hunks=patchFiles.get(f.path);need(hunks?.length===f.hunks,"HUNK_INVENTORY");
 need(applyPatch(pair.base,hunks,false)===pair.output&&applyPatch(pair.output,hunks,true)===pair.base,"FULL_PATCH_ROUNDTRIP");
 rows.push({name:f.name,base:f.base,output:f.output,indexed_spans:f.edits.length,unified_hunks:f.hunks,forward_exact:true,reverse_exact:true});
}
need(patchFiles.size===4,"PATCH_FILE_COUNT");
const oldSpec=JSON.parse(input.files.spec.base),spec=JSON.parse(input.files.spec.output);
const restored=JSON.parse(input.files.spec.output);restored.helper_branch=oldSpec.helper_branch;
restored.materialization.project_files[1]=oldSpec.materialization.project_files[1];
restored.materialization.result=oldSpec.materialization.result;
need(same(restored,oldSpec),"ONLY_BRANCH_MINI_PROJECT_AND_RESULT_FIELDS");
const oldBuild=oldSpec.materialization.project_files[1],build=spec.materialization.project_files[1];
const removed="    additionalMinecraftArtifacts.put('gameSourcesWithNeoForge', project.file('build/pinned-sources/sourcesWithNeoForge.zip'))\n";
need(oldBuild.text.split(removed).length===2&&oldBuild.text.replace(removed,"")===build.text&&oldBuild.text.length-build.text.length===126,"ONLY_DUPLICATE_REQUEST_REMOVED");
need(spec.materialization.result==="build/moddev/artifacts/neoforge-21.1.259-sources.jar","EXACT_DEFAULT_RESULT");
const actual=JSON.parse(input.actual_inspection);need(same(actual.fixed_spec,{...oldSpec,ready:true})&&actual.materialization.return_code===1&&actual.sources.length===0,"FAILED_PRIOR_SOURCE_SCOPE");
need(same(H.identity(build.text),{size_bytes:build.size_bytes,sha256:build.sha256,git_blob:build.git_blob}),"MINI_BUILD_IDENTITY");
need(spec.ready===false&&spec.members.length===20&&spec.members.filter(x=>x.expected!==null).length===10,"FIXED_PENDING_MEMBERS");
need(same(spec.archive,oldSpec.archive)&&same(spec.limits,oldSpec.limits)&&same(spec.members,oldSpec.members)&&same(spec.source_pins,oldSpec.source_pins),"ARCHIVE_MEMBERS_CAPS_PINS_UNCHANGED");
const scriptEdits=d.files.find(f=>f.name==="script").edits;
need(scriptEdits.length===2,"TWO_FIXED_PATH_LINES");
const changes=input.producer_changes;
let restoredScript=input.files.script.output;
for(const [from,to] of [[changes.newGuard,changes.oldGuard],[changes.newParents,changes.oldParents]]){
 need(restoredScript.split(from).length===2,"FIXED_SCRIPT_SPAN");restoredScript=restoredScript.replace(from,to);
}
need(restoredScript===input.files.script.base,"FIXED_PATH_AND_FULL_PARENT_CHAIN_ONLY");
need(changes.newParents==="(generated, generated.parent, generated.parent.parent, generated.parent.parent.parent)","ALL_DEFAULT_PATH_COMPONENTS_NO_SYMLINK");
function pythonBlocks(text){
 const lines=parts(text),starts=[];for(let i=0;i<lines.length;i++)if(/^(def|class) /.test(lines[i]))starts.push(i);
 return Object.fromEntries(starts.map((at,j)=>[lines[at].match(/^(?:def|class) (\w+)/)[1],lines.slice(at,starts[j+1]??lines.length).join("")]));
}
const pa=pythonBlocks(input.files.script.base),pb=pythonBlocks(input.files.script.output);
need(same(Object.keys(pa),Object.keys(pb)),"PYTHON_DECLARATIONS");
const exactPython=Object.keys(pa).filter(n=>n!=="materialize_sources");for(const n of exactPython)need(pa[n]===pb[n],"UNCHANGED_PYTHON_"+n);
function stripWorkflow(w,sp,p){
 const body=parts(p).map(l=>"          "+l).join("");need(w.includes(body)&&w.indexOf(body)===w.lastIndexOf(body),"FULL_PYTHON_EMBEDDING");
 const line="        "+JSON.stringify(sp)+"\n";need(w.includes(line)&&w.indexOf(line)===w.lastIndexOf(line),"FULL_SPEC_EMBEDDING");
 return w.replace(body,"<EXACT_PRODUCER>\n").replace(line,"<EXACT_SPEC>\n");
}
let newWorkflow=stripWorkflow(input.files.workflow.output,spec,input.files.script.output);
newWorkflow=newWorkflow.replace("name: Phase 6 exact pinned I/O default source recovery","name: Phase 6 exact pinned I/O source result recovery").replace("diagnostic/phase6-pinned-io-default-source-20261205","diagnostic/phase6-pinned-io-source-result-20261205").replace("group: phase6-pinned-io-default-source-","group: phase6-pinned-io-source-result-");
need(newWorkflow===stripWorkflow(input.files.workflow.base,oldSpec,input.files.script.base),"COMPLETE_WORKFLOW_PRESERVATION");
function between(s,a,b){const i=s.indexOf(a);need(i>=0,"SPAN_START");const j=s.indexOf(b,i+a.length);need(j>=0,"SPAN_END");return s.slice(i,j);}
const oldDecoder=input.files.decoder.base,newDecoder=input.files.decoder.output;
const fixedLine=newDecoder.split("\n").find(l=>l.startsWith("const PENDING_SPEC = "));
need(fixedLine==="const PENDING_SPEC = "+JSON.stringify(spec)+";","DECODER_FIXED_SPEC");
need(between(oldDecoder,"const STAMP=","function bindHeader(")===between(newDecoder,"const STAMP=","function bindHeader("),"STRICT_HELPER_DECLARATIONS");
need(between(oldDecoder,'  if(Object.hasOwn(report,"source_binding_verified"))','  const logEntry=')===between(newDecoder,'  if(Object.hasOwn(report,"source_binding_verified"))','  const logEntry='),"HOSTED_SOURCE_ARCHIVE_PROCESS_GATES");
need(between(oldDecoder,"  for(let i=0;i<lines.length;i++){","  const report=parseJson")===between(newDecoder,"  for(let i=0;i<lines.length;i++){","  const report=parseJson"),"FULL_FRAMING_LOOP");
need(between(oldDecoder,"function sourceText(frame){","return Object.freeze")===between(newDecoder,"function sourceText(frame){","return Object.freeze"),"JAVA_TEXT_ACCESSOR");
const substitutions=input.decoder_substitutions;need(substitutions.length===4,"FOUR_DECODER_BINDINGS");
let decoderRestored=newDecoder;for(const e of substitutions.slice().reverse()){need(decoderRestored.split(e.new).length===2,"UNIQUE_DECODER_BINDING");decoderRestored=decoderRestored.replace(e.new,e.old);}
need(decoderRestored===oldDecoder,"COMPLETE_DECODER_LOGIC_UNCHANGED");
new Function("return ("+newDecoder+")"); // syntax only, no parser factory or log invocation
return {schema:1,kind:"io_default_source_static_preservation_proof",files:rows,all_forward_reverse_exact:true,
actual_duplicate_error_bound_to_saved_log:true,only_duplicate_mini_request_removed:true,default_result_path_bound_to_actual_log:true,one_deeper_no_symlink_chain:true,known_member_pins:10,selected_members:20,source_pins:8,
unchanged_python_declarations:exactPython,full_workflow_other_than_three_header_fields_and_exact_embeds:true,
decoder_all_logic_exact_except_four_identity_label_spans:true,decoder_framing_and_strict_helpers_exact:true,decoder_hosted_archive_materialization_gates_exact:true,
decoder_syntax_compiled_only:true,no_factory_or_hosted_log_or_native_execution:true,
scope:"Exact source reconstruction and literal preservation only. Actual dependency materialization, archive/member equality, future process-log capture and source recovery remain pending."};
}
