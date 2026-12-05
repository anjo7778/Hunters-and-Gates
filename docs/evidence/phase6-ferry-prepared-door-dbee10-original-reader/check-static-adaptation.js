/* Pure V8 static metadata adaptation checker. No producer, decoder, parser or hosted behavior is executed.
Input {baseline:{producer,workflow,spec,decoder}, current:{...}, derivation, source_binding,
terminal, custody, artifact_binding}; each file is exact UTF-8 text. Hash helper G is pinned
28038afa3843be48e4a18ebed257a9790242d5a4. Throws on any failed static assertion. */
(function checkDbeeFerryReader(input,G) {
"use strict";
const checks=[];
function ok(condition,name,detail){if(!condition)throw Error(name);checks.push({name,pass:true,...(detail===undefined?{}:{detail})});}
function eq(a,b){return JSON.stringify(a)===JSON.stringify(b);}
function definitions(src){const lines=src.split("\n"),out={};for(let i=0;i<lines.length;i++){const m=lines[i].match(/^(?:def|class) ([A-Za-z_]\w*)/);if(!m)continue;let j=i+1;while(j<lines.length&&(lines[j]===""||/^\s/.test(lines[j])))j++;out[m[1]]=lines.slice(i,j).join("\n");}return out;}
function prefixedJson(src,prefix){const line=src.split("\n").find(x=>x.startsWith(prefix));ok(!!line,"found_"+prefix);return JSON.parse(line.slice(prefix.length,-1));}
function pyDict(src,label){const start=src.indexOf(label+" = {"),end=src.indexOf("\n}\n",start);ok(start>=0&&end>start,"python_dictionary_"+label);return JSON.parse(src.slice(start+(label+" = ").length,end+2).replace(/: True/g,": true").replace(/: False/g,": false"));}
const b=input.baseline,c=input.current,d=input.derivation;
for(const kind of ["producer","workflow","spec","decoder"]){
 const rec=d.records.find(x=>x.artifact===kind);
 ok(!!rec,"derivation_record_"+kind);
 ok(eq(G.identity(b[kind]),rec.baseline),"baseline_identity_"+kind);
 ok(eq(G.identity(c[kind]),rec.current),"current_identity_"+kind);
 let forward=b[kind];for(const e of rec.edits){ok(forward.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before,"forward_span_"+kind+"_"+checks.length);forward=forward.slice(0,e.index_utf16)+e.after+forward.slice(e.index_utf16+e.before.length);}
 let reverse=c[kind];for(const e of rec.edits.slice().reverse()){ok(reverse.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after,"reverse_span_"+kind+"_"+checks.length);reverse=reverse.slice(0,e.index_utf16)+e.before+reverse.slice(e.index_utf16+e.after.length);}
 ok(forward===c[kind]&&reverse===b[kind],"whole_roundtrip_"+kind);
}
const bd=definitions(b.producer),cd=definitions(c.producer);
ok(eq(Object.keys(bd),Object.keys(cd)),"complete_python_definition_names");
for(const [name,body] of Object.entries(bd))ok(body===cd[name],"whole_unchanged_python_"+name,G.identity(body));
ok(Object.keys(bd).length===20,"eighteen_functions_two_classes");
const start0=b.decoder.indexOf("const SELECTED="),start1=c.decoder.indexOf("const SELECTED=");
ok(start0>0&&start1>0&&b.decoder.slice(start0)===c.decoder.slice(start1),"complete_decoder_logic_suffix",G.identity(c.decoder.slice(start1)));
const spec=JSON.parse(c.spec),oldSpec=JSON.parse(b.spec);
ok(spec.ready===false,"ready_false");
ok(eq(Object.keys(spec),Object.keys(oldSpec)),"all_spec_fields_retained");
ok(eq(Object.keys(spec.original_full_job_log),Object.keys(oldSpec.original_full_job_log)),"all_log_provenance_fields_retained");
ok(spec.source_commit==="dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c"&&spec.event_head===spec.source_commit&&spec.helper_parent===spec.source_commit,"exact_original_and_helper_source");
ok(spec.source_tree==="4186f83a48a7523bc63bda990b9959c6bb7f53c4"&&spec.source_parent==="b0c9d0e12c1b2c04067f71e6339641b45fa64a17","exact_original_tree_parent");
ok(spec.source_event==="push"&&spec.source_role==="push_head"&&spec.source_branch==="diagnostic/phase6-ferry-prepared-door-retention-20261205"&&spec.source_workflow===".github/workflows/phase6-ferry-prepared-door-retention.yml","exact_original_push_role");
ok(spec.helper_branch==="diagnostic/phase6-ferry-prepared-door-originals-20261205","exact_new_helper_branch");
ok(spec.run_id===47471492426&&spec.job_id===145520865885&&spec.run_attempt===1&&spec.artifact_id===15912423851,"exact_original_allocation");
ok(spec.run_conclusion==="failure"&&spec.job_conclusion==="failure"&&spec.run_terminal_required===true,"actual_failure_preserved");
const fixed=Object.fromEntries(Object.entries(spec).filter(([k])=>k!=="ready"&&k!=="original_full_job_log"));
ok(eq(pyDict(c.producer,"FIXED"),fixed),"producer_exact_fixed_spec");
ok(eq(prefixedJson(c.decoder,"const FIXED_SPEC="),spec),"decoder_exact_spec");
const specLine=c.workflow.split("\n").find(x=>x.trim().startsWith('{"schema":1,'));
ok(!!specLine&&eq(JSON.parse(specLine.trim()),spec),"workflow_exact_spec");
const pythonIndented=c.producer.split("\n").slice(0,-1).map(x=>"          "+x).join("\n")+"\n";
ok(c.workflow.split(pythonIndented).length===2,"whole_python_embedded_once");
ok(c.workflow.includes("retention-days: 90")&&c.workflow.includes("if: always()")&&c.workflow.includes("path: ferry-prepared-door-originals/"),"always_upload_full_output_90days");
ok(c.producer.includes('OUT = Path("ferry-prepared-door-originals").resolve()')&&c.producer.includes('download_original(OUT / "original.zip")'),"original_zip_under_retained_output");
const pinMap=prefixedJson(c.decoder,"const CANONICAL="),pyPins=pyDict(c.producer,"CANONICAL_SOURCES");
ok(Object.keys(pinMap).length===13,"thirteen_source_pins");
ok(eq(Object.fromEntries(Object.entries(pinMap).map(([k,v])=>[k,v.git_blob])),pyPins),"producer_decoder_same_pins");
for(const row of input.source_binding.canonical_sources){const pin=pinMap[row.path];ok(!!pin&&pin.git_blob===row.git_blob&&pin.sha256===row.sha256&&pin.bytes===row.size_bytes&&row.actual_directory_pin.sha===row.git_blob&&row.actual_directory_pin.size===row.size_bytes&&row.actual_directory_pin.type==="file","source_pin_"+row.path);}
const oldPins=prefixedJson(b.decoder,"const CANONICAL=");
ok(Object.keys(pinMap).filter(k=>oldPins[k]&&eq(pinMap[k],oldPins[k])).length===11,"eleven_pins_unchanged");
const t=input.terminal,job=t.jobs.jobs.find(x=>x.id===spec.job_id);
ok(!!job&&t.run.id===spec.run_id&&t.run.head_sha===spec.event_head&&t.run.event===spec.source_event&&t.run.path===spec.source_workflow&&t.run.run_attempt===spec.run_attempt&&t.run.status==="completed"&&t.run.conclusion==="failure","saved_terminal_run_binding");
ok(job.run_id===spec.run_id&&job.name===spec.job_name&&job.status==="completed"&&job.conclusion==="failure","saved_terminal_job_listing_binding","The saved purpose-built listing omits head_sha and run_attempt; those bindings are established by its containing exact run. The unchanged hosted producer will check the complete job API independently.");
ok(job.steps.find(x=>x.number===7)?.conclusion==="failure"&&job.steps.find(x=>x.number===8)?.conclusion==="skipped","saved_native_failed_strict_skipped_not_new_decoder_gate");
ok(t.commit.sha===spec.source_commit&&t.commit.tree.sha===spec.source_tree&&eq(t.commit.parents.map(x=>x.sha),[spec.source_parent]),"saved_original_commit_binding");
const a=input.artifact_binding.artifact;
ok(a.id===spec.artifact_id&&a.name===spec.artifact_name&&a.size_in_bytes===spec.artifact_bytes&&a.digest==="sha256:"+spec.artifact_sha256&&!a.expired&&a.workflow_run.id===spec.run_id&&a.workflow_run.head_sha===spec.event_head&&a.workflow_run.head_branch===spec.source_branch,"saved_artifact_binding");
ok(input.artifact_binding.original_zip_requests===0&&input.artifact_binding.maximum===1&&input.artifact_binding.owner==="/root","unconsumed_zip_at_preparation");
ok(/^[0-9a-f]{40}$/.test(input.custody.budget_consumed||"")&&input.custody.requests===1&&input.custody.no_retry===true,"original_log_already_spent_do_not_request");
ok(spec.original_full_job_log.git_blob==="3da1cc5bfde22d3ac0cbfc8ebebfe35af8c35da7"&&spec.original_full_job_log.bytes===958959&&spec.original_full_job_log.sha256==="04426b4d6327200baa6468608cf20eebc7c93c1d857b689ebe4a81c1eb67b530"&&spec.original_full_job_log.retrieval_receipt_blob==="9994851d9c6d9b8a3f27c8142e648789e86b24e9","saved_original_log_provenance");
return {schema:1,kind:"fixed_dbee10_reader_static_adaptation_author_proof",checks,check_count:checks.length,source_ready:false,producer_or_decoder_executed:false,original_requests:0,scope:"Static exact bytes and saved metadata only; no accepted-log simulation, native execution, new runtime acceptance or helper tree clearance."};
})
