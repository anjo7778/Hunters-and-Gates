function checkCorrectedFinalC552Reader(H,I){
 "use strict";let checks=0;const labels=[];function ok(v,l){checks++;if(!v)throw Error("C552_FINAL:"+l);labels.push(l);}const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const D=JSON.parse(I.derivation),S=JSON.parse(I.current.spec),BS=JSON.parse(I.base.spec),T=JSON.parse(I.terminal),B=JSON.parse(I.sourceBinding),C=JSON.parse(I.custody),spent=JSON.parse(I.consumed);
 const pins={terminal:"19354f61514ee1c7577d092b3bf861e55dc0e500",sourceBinding:"7c7ec4765101139a3a89e4f312ce6c7ad0379648",custody:"9a9bf9a6803bd7c04e515ac540635430595d2122",consumed:"44b9edeb644daef5db224da0ec59cac1f927e89c"};
 for(const [k,sha]of Object.entries(pins))ok(H.identity(I[k]).git_blob===sha,"saved_actual_"+k);
 const roundtrips=[];
 for(const f of D.files){const b=I.base[f.role],a=I.current[f.role];ok(eq(H.identity(b),f.before),"before_identity_"+f.role);ok(eq(H.identity(a),f.after),"after_identity_"+f.role);let v=b;
  for(const e of f.spans){ok(v.slice(e.at,e.at+e.remove.length)===e.remove,"forward_"+f.role+"_"+e.label);v=v.slice(0,e.at)+e.insert+v.slice(e.at+e.remove.length);}ok(v===a,"whole_forward_"+f.role);
  for(const e of f.spans.slice().reverse()){ok(v.slice(e.at,e.at+e.insert.length)===e.insert,"reverse_"+f.role+"_"+e.label);v=v.slice(0,e.at)+e.remove+v.slice(e.at+e.insert.length);}ok(v===b,"whole_reverse_"+f.role);roundtrips.push({role:f.role,spans:f.spans.length,before:f.before,after:f.after});
 }
 ok(eq(roundtrips.map(x=>x.spans),[8,11,1,2]),"exact_twenty_two_spans");
 const run=T.run,jobs=T.jobs.jobs,artifacts=T.artifacts.artifacts;ok(jobs.length===1&&artifacts.length===1,"saved_metadata_unique");
 const job=jobs[0],artifact=artifacts[0];
 ok(run.id===47535042505&&run.run_attempt===1&&run.event==="push"&&run.status==="completed"&&run.conclusion==="failure","actual_run");
 ok(job.id===145720480230&&job.run_id===run.id&&job.run_attempt===1&&job.name==="rendered-journeys"&&job.status==="completed"&&job.conclusion==="failure","actual_job");
 for(const [k,value]of [["source_commit",run.head_sha],["event_head",run.head_sha],["source_branch",run.head_branch],["source_workflow",run.path],["run_id",run.id],["run_attempt",run.run_attempt],["run_conclusion",run.conclusion],["job_id",job.id],["job_name",job.name],["job_conclusion",job.conclusion]])ok(S[k]===value,"actual_spec_"+k);
 ok(S.source_commit==="c5526fa75a0f7e34846b0f512a47be13b93b1da6"&&S.source_tree==="6ecc300e4ea175bbc49881cb1e4c173f1090a40a"&&S.source_parent==="f205fd1c8b3f6332983616c77af81b6957345a85","fixed_source_roles");
 ok(B.candidate.sha===S.source_commit&&B.candidate.tree.sha===S.source_tree&&eq(B.candidate.parents.map(x=>x.sha),[S.source_parent]),"fresh_saved_source_parent");
 ok(S.helper_parent===S.source_commit&&S.ready===false&&S.source_role==="push_head"&&S.source_event==="push","helper_source_readiness");
 for(const [n,result]of [[7,"success"],[8,"failure"],[9,"success"],[10,"success"]])ok(job.steps.filter(x=>x.number===n&&x.status==="completed"&&x.conclusion===result).length===1,"actual_step_"+n);
 ok(artifact.id===15941385115&&artifact.size_in_bytes===12120467&&artifact.digest==="sha256:0f138931a08b637099d8a83ed08b974f5996dc00ec98dbfbdddf3da719ffb619"&&artifact.expired===false,"actual_artifact");
 ok(artifact.name==="huntersgates-modern-journeys-"+S.source_commit&&artifact.workflow_run.id===run.id&&artifact.workflow_run.head_sha===S.source_commit,"artifact_source_run");
 for(const [k,value]of [["artifact_id",artifact.id],["artifact_name",artifact.name],["artifact_bytes",artifact.size_in_bytes],["artifact_sha256",artifact.digest.slice(7)]])ok(S[k]===value,"artifact_spec_"+k);
 ok(S.terminal_metadata_blob===pins.terminal&&S.artifact_metadata_blob===pins.terminal,"full_terminal_and_embedded_artifact_metadata");
 ok(C.owner==="/root"&&C.run_id===run.id&&C.job_id===job.id&&C.whole_body_unmodified===true&&C.full_readback_exact===true&&C.original_endpoint_requests===1&&C.retry_allowed===false,"root_whole_log_custody");
 ok(C.original.git_blob==="fbb46beca5c37e9879c70b1130155f97d9e577e1"&&C.original.size_bytes===2925358&&C.original.sha256==="36b16c40b30e7a120b248118fe947d111005f5d2910d08ea8a19837ca663e873","original_log_declared_identity");
 ok(S.original_full_job_log.git_blob===C.original.git_blob&&S.original_full_job_log.bytes===C.original.size_bytes&&S.original_full_job_log.sha256===C.original.sha256&&S.original_full_job_log.retrieval_receipt_blob===pins.custody,"spec_log_custody");
 ok(spent.budget_consumed===true&&spent.requests_already_issued_at_receipt===0&&spent.maximum_attempts===1&&spent.retry_allowed===false&&spent.run_id===run.id&&spent.job_id===job.id,"consumed_before_original_endpoint");
 const mutable=["run_conclusion","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256","original_full_job_log","terminal_metadata_blob","artifact_metadata_blob"];
 ok(eq(Object.keys(BS),Object.keys(S)),"spec_keys_unchanged");for(const k of Object.keys(BS))if(!mutable.includes(k))ok(eq(BS[k],S[k]),"unchanged_spec_"+k);
 ok(eq(Object.keys(BS.original_full_job_log),Object.keys(S.original_full_job_log)),"log_keys_unchanged");
 const compact=JSON.stringify(S),oldCompact=JSON.stringify(BS),W=I.current.workflow,P=I.current.producer,Dec=I.current.decoder;
 ok(W.includes("        "+compact+"\n")&&W.split(compact).length===2,"whole_workflow_fixed_spec");
 ok(Dec.includes("const FIXED_SPEC="+compact+";")&&Dec.split(compact).length===2,"whole_decoder_fixed_spec");

 function readFixed(text){
  const matches=[...text.matchAll(/^FIXED = \{\n([\s\S]*?)\n\}/gm)];ok(matches.length===1,"one_python_FIXED");
  const obj={},literals={};
  for(const line of matches[0][1].split("\n")){
   const m=/^    "([a-z0-9_]+)": (.+?)(?:,)?$/.exec(line);ok(!!m,"fixed_scalar_line");const key=m[1],raw=m[2];ok(!Object.prototype.hasOwnProperty.call(obj,key),"fixed_unique_"+key);
   let value;if(raw==="True")value=true;else if(raw==="False")value=false;else if(raw==="None")value=null;else{ok(/^"(?:[^"\\]|\\.)*"$/.test(raw)||/^-?(?:0|[1-9][0-9]*)$/.test(raw),"fixed_literal_type_"+key);value=JSON.parse(raw);}
   if(typeof value==="number")ok(Number.isSafeInteger(value),"fixed_safe_integer_"+key);obj[key]=value;literals[key]=raw;
  }return{obj,literals,raw:matches[0][0]};
 }
 const fixed=readFixed(P),baseFixed=readFixed(I.base.producer);
 const terminalKeys=["run_conclusion","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256"];
 ok(eq(Object.keys(fixed.obj),Object.keys(baseFixed.obj)),"fixed_keyset_preserved");
 for(const [key,value]of Object.entries(fixed.obj)){
  ok(value!==null,"no_unbound_fixed_"+key);
  ok(Object.prototype.hasOwnProperty.call(S,key)&&value===S[key]&&typeof value===typeof S[key],"every_fixed_value_and_type_matches_spec_"+key);
  if(terminalKeys.includes(key))ok(baseFixed.obj[key]===null,"prior_fixed_was_pending_"+key);
  else ok(eq(value,baseFixed.obj[key])&&fixed.literals[key]===baseFixed.literals[key],"other_fixed_literal_exact_"+key);
 }
 ok(terminalKeys.every(key=>Object.prototype.hasOwnProperty.call(fixed.obj,key)),"all_six_terminal_fixed_keys_bound");
 const correction=JSON.parse(I.correction),superseded=I.superseded;
 ok(correction.files.length===2&&eq(correction.files.map(f=>f.role),["producer","workflow"]),"exact_correction_scope");
 for(const f of correction.files){
  let value=superseded[f.role];ok(eq(H.identity(value),f.before)&&eq(H.identity(I.current[f.role]),f.after),"correction_identity_"+f.role);
  ok(f.spans.length===6,"six_constant_corrections_"+f.role);
  for(let i=0;i<f.spans.length;i++){const e=f.spans[i],key=terminalKeys[i];ok(e.label==="bind_python_FIXED_"+key&&e.remove.endsWith(JSON.stringify(key)+": None,")&&e.insert.endsWith(JSON.stringify(key)+": "+JSON.stringify(S[key])+","),"only_fixed_scalar_"+f.role+"_"+key);ok(value.slice(e.at,e.at+e.remove.length)===e.remove,"correction_forward_"+f.role+"_"+key);value=value.slice(0,e.at)+e.insert+value.slice(e.at+e.remove.length);}
  ok(value===I.current[f.role],"correction_full_forward_"+f.role);
  for(const e of f.spans.slice().reverse()){ok(value.slice(e.at,e.at+e.insert.length)===e.insert,"correction_reverse_"+f.role+"_"+e.label);value=value.slice(0,e.at)+e.remove+value.slice(e.at+e.insert.length);}ok(value===superseded[f.role],"correction_full_reverse_"+f.role);
 }
 ok(S.ready===false&&fixed.obj.run_conclusion==="failure"&&fixed.obj.job_conclusion==="failure","corrected_terminal_stays_ready_false");
 const indented=P.split("\n").map(line=>line?"          "+line:"          ").join("\n");
 const start=W.indexOf("          "+P.split("\n")[0]),end=W.indexOf("      - name: Retain complete original journey ZIP",start);
 ok(start>=0&&end>start,"whole_embedded_python_span");
 const embedded=W.slice(start,end).split("\n").slice(0,-1).map(line=>line.startsWith("          ")?line.slice(10):line).join("\n")+"\n";
 ok(embedded===P,"whole_embedded_python_exact");
 const fixedEnd=(text,sp)=>text.indexOf("const FIXED_SPEC="+sp+";")+("const FIXED_SPEC="+sp+";").length;
 const oldTail=I.base.decoder.slice(fixedEnd(I.base.decoder,oldCompact)),newTail=Dec.slice(fixedEnd(Dec,compact));ok(oldTail===newTail,"complete_post_fixed_decoder_tail_exact");
 const suffix=Dec.slice(Dec.indexOf("const SELECTED="));ok(suffix===I.base.decoder.slice(I.base.decoder.indexOf("const SELECTED=")),"selected_full_executable_footer_exact");
 ok(Dec.slice(Dec.indexOf("function parseHostedLog"))===I.base.decoder.slice(I.base.decoder.indexOf("function parseHostedLog")),"parser_footer_exact");
 ok((Dec.match(/original_job_conclusion==="failure"/g)||[]).length===1&&(Dec.match(/scope\.original_job==="failure"/g)||[]).length===1,"two_inherited_failure_guards");
 ok(Dec.includes('summary.failure_status_matches===(report.status==="failed")'),"truthful_summary_comparison_unchanged");
 ok(W.includes("assert spec.get('ready') is True")&&P.includes('SPEC.get("ready") is True'),"both_original_readiness_gates");
 const canonical=p=>p.slice(p.indexOf("CANONICAL_SOURCES = "),p.indexOf("\nSPEC = ",p.indexOf("CANONICAL_SOURCES = ")));
 ok(canonical(P)===canonical(I.base.producer),"all_source_pins_unchanged");const canonicalNames=[...canonical(P).matchAll(/^    "([^"]+)":/gm)].map(x=>x[1]);ok(canonicalNames.length===38,"same_38_pins");
 const starts=p=>[...p.matchAll(/^(def [^(]+\([^\n]*|class [^:\n]+:)/gm)].map(m=>({at:m.index,name:m[0]}));
 const funcs=starts(P),oldFuncs=starts(I.base.producer);ok(eq(funcs.map(x=>x.name),oldFuncs.map(x=>x.name)),"python_declarations_unchanged");
 const definition=(text,at)=>{const after=text.indexOf("\n",at)+1,match=/^[^\s#][^\n]*(?:\n|$)/m.exec(text.slice(after));return text.slice(at,match?after+match.index:text.length);};
 let exactDefs=0;for(let i=0;i<funcs.length;i++){if(funcs[i].name.startsWith("def main("))continue;const a=definition(P,funcs[i].at),b=definition(I.base.producer,oldFuncs[i].at);ok(a===b,"inherited_definition_"+funcs[i].name);exactDefs++;}
 ok(exactDefs===19,"nineteen_inherited_definitions");ok(D.files[0].spans.length===8&&D.files[0].spans.slice(0,2).every(e=>!e.remove.includes("\n")&&!e.insert.includes("\n"))&&D.files[0].spans.slice(2).every(e=>e.label.startsWith("bind_python_FIXED_")),"producer_two_prose_and_six_fixed_spans_only");
 ok(!W.includes("UNBOUND TERMINAL TEMPLATE")&&!P.includes("remain unbound in this preparation"),"stale_pending_prose_removed");
 return{schema:1,kind:"corrected_final_c5526_terminal_bound_reader_static_proof",checks,passed:labels,roundtrips,actual_input_identities:Object.fromEntries(Object.keys(pins).map(k=>[k,H.identity(I[k])])),fixed_spec:S,python_FIXED:fixed.obj,narrow_correction:correction.files.map(f=>({role:f.role,before:f.before,after:f.after,spans:f.spans.length})),unchanged:{post_fixed_decoder_tail:H.identity(newTail),selected_executable_footer:H.identity(suffix),parser_footer:H.identity(Dec.slice(Dec.indexOf("function parseHostedLog"))),canonical_sources:H.identity(canonical(P)),source_count:38,inherited_python_definitions:exactDefs},actions:{decoder_factory:false,log_parse:false,original_requests:0,archive_allocation:false,refs:false,native_runtime:false},scope:"Full pending-to-final reversals plus independent six-constant blocker correction, every Python FIXED scalar value/type matched to the actual spec, actual saved metadata/custody, and unchanged processing functions. Ready remains false. Report contents and cause remain unrecovered."};
}