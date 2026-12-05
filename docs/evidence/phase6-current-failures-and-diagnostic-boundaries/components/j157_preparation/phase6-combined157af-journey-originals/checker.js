function checkCurrentPrJourneyReader(H,input,inputManifestRaw){
"use strict";
const checks=[];function check(value,label){if(!value)throw Error("CURRENT_PR_JOURNEY_STATIC_"+label);checks.push(label);}
function same(a,b){return JSON.stringify(a)===JSON.stringify(b);}
check(H.blob(inputManifestRaw)==="658f3d316c7585a5d446d15542c1ca1a1e8e3dd5","authenticated_input_manifest");
const manifest=JSON.parse(inputManifestRaw);
for(const[k,id]of Object.entries(manifest.inputs)){check(typeof input[k]==="string","input_present_"+k);check(same(H.identity(input[k]),id),"input_full_identity_"+k);}
const deriv=JSON.parse(input.derivation),expectedEdits={producer:9,workflow:6,spec:1,decoder:5};
for(const file of deriv.files){const base=input["base."+file.name],candidate=input["candidate."+file.name];check(same(H.identity(base),file.base)&&same(H.identity(candidate),file.candidate),"derivation_id_"+file.name);check(file.edit_count===expectedEdits[file.name]&&file.edits.length===file.edit_count,"edit_count_"+file.name);let value=base;for(let i=0;i<file.edits.length;i++){const e=file.edits[i];check(value.slice(e.at,e.at+e.before.length)===e.before,"forward_span_"+file.name+"_"+i);value=value.slice(0,e.at)+e.after+value.slice(e.at+e.before.length);}check(value===candidate,"forward_whole_"+file.name);for(let i=file.edits.length-1;i>=0;i--){const e=file.edits[i];check(value.slice(e.at,e.at+e.after.length)===e.after,"reverse_span_"+file.name+"_"+i);value=value.slice(0,e.at)+e.before+value.slice(e.at+e.after.length);}check(value===base,"reverse_whole_"+file.name);}
const patchLines=input.patch.slice(0,-1).split("\n"),patches={};let pos=0;
while(pos<patchLines.length){const start=/^--- a\/(producer\.py|workflow\.yml|spec\.json|decoder\.js)$/.exec(patchLines[pos++]);check(!!start,"patch_file_header_"+pos);const file=start[1];check(patchLines[pos++]==="+++ b/"+file,"patch_new_header_"+file);const hs=[];while(pos<patchLines.length&&!patchLines[pos].startsWith("--- a/")){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(patchLines[pos++]);check(!!m,"patch_hunk_header_"+file+"_"+hs.length);const body=[];while(pos<patchLines.length&&!patchLines[pos].startsWith("@@ ")&&!patchLines[pos].startsWith("--- a/")){const line=patchLines[pos++];check(/^[ +\-]/.test(line),"patch_line_prefix_"+file+"_"+pos);body.push(line);}const old=body.filter(x=>x[0]!=="+").map(x=>x.slice(1)),next=body.filter(x=>x[0]!=="-").map(x=>x.slice(1));check(old.length===Number(m[2])&&next.length===Number(m[4]),"patch_hunk_counts_"+file+"_"+hs.length);hs.push({oldStart:Number(m[1]),oldCount:Number(m[2]),newStart:Number(m[3]),newCount:Number(m[4]),old,next});}patches[file]=hs;}
function apply(text,hs,reverse,name){check(text.endsWith("\n"),"patch_final_lf_"+name);const lines=text.slice(0,-1).split("\n"),out=[];let at=0;for(let i=0;i<hs.length;i++){const h=hs[i],before=reverse?h.next:h.old,after=reverse?h.old:h.next,count=reverse?h.newCount:h.oldCount,start=reverse?h.newStart:h.oldStart,index=count?start-1:start;check(index>=at&&same(lines.slice(index,index+count),before),"patch_exact_context_"+name+"_"+i);out.push(...lines.slice(at,index),...after);at=index+count;}out.push(...lines.slice(at));return out.join("\n")+"\n";}
const expectedHunks={producer:8,workflow:11,spec:1,decoder:3};
for(const[name,file]of Object.entries({producer:"producer.py",workflow:"workflow.yml",spec:"spec.json",decoder:"decoder.js"})){const hs=patches[file];check(hs.length===expectedHunks[name],"unified_hunk_count_"+name);check(apply(input["base."+name],hs,false,name)===input["candidate."+name],"unified_forward_whole_"+name);check(apply(input["candidate."+name],hs,true,name+"_reverse")===input["base."+name],"unified_reverse_whole_"+name);}
const p=input["candidate.producer"],bp=input["base.producer"],d=input["candidate.decoder"],bd=input["base.decoder"],w=input["candidate.workflow"],s=JSON.parse(input["candidate.spec"]);
const pyBlock=(text,name)=>{const a=text.split("\n"),re=new RegExp("^(?:def|class) "+name+"(?:\\(|:)"),start=a.findIndex(x=>re.test(x));if(start<0)throw Error("py declaration "+name);let end=start+1;while(end<a.length&&(a[end]===""||/^\s/.test(a[end])))end++;return a.slice(start,end).join("\n");};
const pyNames=[...bp.matchAll(/^(?:def|class) ([A-Za-z_]\w*)/gm)].map(m=>m[1]).filter(x=>x!=="main");
check(pyNames.length===19,"protected_python_definition_count");
for(const name of pyNames)check(pyBlock(bp,name)===pyBlock(p,name),"whole_python_definition_"+name);
const jsBlock=(text,name)=>{const start=text.indexOf("function "+name+"(");if(start<0)throw Error("js declaration "+name);let end=text.indexOf("\nfunction ",start+1);if(end<0)end=text.indexOf("\nreturn Object.freeze",start+1);return text.slice(start,end);};
const jsNames=[...bd.matchAll(/^function ([A-Za-z_]\w*)\(/gm)].map(m=>m[1]);check(jsNames.length===19,"js_named_segments");
for(const name of jsNames.filter(x=>x!=="validateReceipt"))check(jsBlock(d,name)===jsBlock(bd,name),"whole_js_segment_"+name);
const oldReceipt=bd.split("\n").find(x=>x.includes('"RECEIPT_SOURCE"')),prReceipt=input["pr_reference.decoder"].split("\n").find(x=>x.includes('"RECEIPT_SOURCE"'));
check(d.split("\n").filter(x=>x.includes('"RECEIPT_SOURCE"')).length===1&&d.includes(prReceipt),"reviewed_pr_receipt_binding_exact");
check(jsBlock(d,"validateReceipt").replace(prReceipt,oldReceipt).replace('"TERMINAL_PR_RUN_SCOPE"','"TERMINAL_PUSH_RUN_SCOPE"')===jsBlock(bd,"validateReceipt"),"validateReceipt_only_source_role_delta");
const prStart=x=>x.slice(x.indexOf('    original_commit = api('),x.indexOf('    run = api(',x.indexOf('    original_commit = api(')));
check(prStart(p)===prStart(input["pr_reference.producer"]),"reviewed_pr_producer_source_block_exact");
const parsePrefix=x=>x.slice(x.indexOf("function parseHostedLog("),x.indexOf(' return {schema:1,kind:"verified_original_failed_journey_movement_report_transport"'));
check(parsePrefix(d)===parsePrefix(bd),"complete_parse_and_receipt_validation_prefix");
check(H.utf8(parsePrefix(d)).length===3781,"complete_parse_prefix_bytes");
check(p.slice(p.indexOf("REPORT_LIMIT = "),p.indexOf("\ndef main():"))===bp.slice(bp.indexOf("REPORT_LIMIT = "),bp.indexOf("\ndef main():")),"whole_selection_binding_derived_export_framing_region_exact");
check(d.slice(d.indexOf("const LIMITS="),d.indexOf("\nconst FIXED_SPEC="))===bd.slice(bd.indexOf("const LIMITS="),bd.indexOf("\nconst FIXED_SPEC=")),"all_decoder_limits_unchanged");
check(p.includes("MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512")&&p.includes("PORTABLE_TOTAL = 4 << 20"),"all_producer_archive_and_portable_bounds");
const fixedLine=d.split("\n").find(x=>x.startsWith("const FIXED_SPEC="));check(same(JSON.parse(fixedLine.slice(17,-1)),s),"decoder_spec_exact");
const specLine=w.split("\n").find(x=>x.startsWith('        {"schema":'));check(same(JSON.parse(specLine.trim()),s),"workflow_spec_exact");
check(s.ready===false&&s.source_event==="pull_request"&&s.source_checkout_role==="pull_request_test_merge","fixed_readyfalse_pr");
check(s.source_commit==="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f"&&s.event_head==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5"&&s.base_commit==="86bfb6838065cc5703cf5fb989d1bc70b76e7c15","fixed_source_roles");
check(same(s.source_parents,[s.base_commit,s.event_head])&&s.helper_parent===s.event_head,"ordered_pr_parents_and_sole_helper_parent");
const f=p.slice(p.indexOf("FIXED = ")+8,p.indexOf("\n}\n",p.indexOf("FIXED = "))+2).replace(/: True(?=[,\n])/g,": true").replace(/: False(?=[,\n])/g,": false").replace(/: None(?=[,\n])/g,": null");const fobj=JSON.parse(f);
const expectedFixed={};for(const[k,v]of Object.entries(s))if(!["ready","original_full_job_log","terminal_metadata_blob","artifact_metadata_blob"].includes(k))expectedFixed[k]=v;check(same(fobj,expectedFixed),"producer_fixed_spec_exact");
check(p.includes('os.environ.get("GITHUB_EVENT_NAME") == "push"')&&p.includes('"refs/heads/" + SPEC["helper_branch"]'),"helper_event_remains_push");
check(w.includes("branches: ['"+s.helper_branch+"']")&&w.includes("cancel-in-progress: false"),"fixed_helper_branch_non_cancel");
const embedded=p.split("\n").slice(0,-1).map(x=>"          "+x).join("\n")+"\n";check(w.includes(embedded)&&w.indexOf(embedded)===w.lastIndexOf(embedded),"complete_embedded_producer_exact");
check(w.includes("retention-days: 90")&&w.includes("if: always()")&&w.includes("timeout-minutes: 15"),"retention_and_helper_timeout");
const canon=JSON.parse(d.split("\n").find(x=>x.startsWith("const CANONICAL=")).slice(16,-1));check(Object.keys(canon).length===21,"canonical_count");
const pyCanon=JSON.parse(p.slice(p.indexOf("CANONICAL_SOURCES = ")+20,p.indexOf("\n}\n",p.indexOf("CANONICAL_SOURCES = "))+2));check(same(pyCanon,Object.fromEntries(Object.entries(canon).map(([k,v])=>[k,v.git_blob]))),"producer_decoder_source_maps_exact");
let sourceBytes=0;const dirs=Object.keys(input).filter(k=>k.startsWith("directory.")).flatMap(k=>JSON.parse(input[k]));check(Object.keys(input).filter(k=>k.startsWith("directory.")).length===7,"seven_actual_narrow_directories");
for(const[path,id]of Object.entries(canon)){const body=input["source."+path],h=H.identity(body);check(h.git_blob===id.git_blob&&h.sha256===id.sha256&&h.size_bytes===id.bytes,"canonical_whole_body_"+path);const actual=dirs.filter(x=>x.path===path);check(actual.length===1&&actual[0].type==="file"&&actual[0].sha===id.git_blob&&actual[0].size===id.bytes,"actual_merge_directory_tuple_"+path);sourceBytes+=id.bytes;}
check(sourceBytes===525664,"whole_canonical_source_bytes");
check(canon[".github/workflows/powers.yml"]?.git_blob==="f66285dab3a0d8aa2d68dff32a2492df31d11fdb"&&!canon[".github/workflows/phase6-journey-vehicle-ticking-observation.yml"],"executed_caller_replaces_absent_diagnostic_wrapper");
const head=JSON.parse(input.head_commit),merge=JSON.parse(input.merge_commit);check(head.sha===s.event_head&&merge.sha===s.source_commit&&head.tree.sha===s.source_tree&&merge.tree.sha===s.source_tree,"actual_head_merge_equal_tree");check(same(merge.parents.map(x=>x.sha),s.source_parents),"actual_ordered_merge_parents");check(same(head.parents.map(x=>x.sha),["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"actual_original_head_parent");
const terminal=JSON.parse(input.terminal),run=terminal.run,job=terminal.full_job_metadata,artifact=JSON.parse(input.artifact).artifact,custody=JSON.parse(input.custody);
check(run.id===s.run_id&&run.head_sha===s.event_head&&run.event===s.source_event&&run.head_branch===s.source_branch&&run.path===s.source_workflow&&run.run_attempt===s.run_attempt,"actual_run_identity");
check(run.status==="completed"&&run.conclusion===s.run_conclusion&&s.run_terminal_required===true,"actual_terminal_shared_run");
check(run.pull_requests.some(x=>x.number===206&&x.head.sha===s.event_head&&x.base.sha===s.base_commit),"actual_run_pr_binding");
check(job.id===s.job_id&&job.run_id===s.run_id&&job.head_sha===s.event_head&&job.run_attempt===1&&job.name===s.job_name&&job.status==="completed"&&job.conclusion==="failure","actual_original_journey_job");
for(const[number,conclusion]of [[7,"failure"],[8,"skipped"],[9,"success"],[10,"success"]]){const found=job.steps.filter(x=>x.number===number);check(found.length===1&&found[0].status==="completed"&&found[0].conclusion===conclusion,"saved_step_metadata_"+number);}
check(!p.includes("for required in SPEC")&&!d.includes("required_job_steps"),"step_statuses_preserved_metadata_not_new_gate");
check(artifact.id===s.artifact_id&&artifact.name===s.artifact_name&&artifact.size_in_bytes===s.artifact_bytes&&artifact.digest==="sha256:"+s.artifact_sha256&&!artifact.expired,"actual_original_artifact_metadata");
check(artifact.workflow_run.id===s.run_id&&artifact.workflow_run.head_sha===s.event_head&&artifact.workflow_run.head_branch===s.source_branch,"actual_artifact_run_head_binding");
check(H.blob(input.terminal)===s.terminal_metadata_blob&&H.blob(input.artifact)===s.artifact_metadata_blob,"immutable_terminal_artifact_references");
check(H.blob(input.custody)===s.original_full_job_log.retrieval_receipt_blob&&custody.original_endpoint_request_count===1&&custody.leading_bom_preserved===true&&custody.analysis_before_preservation===false,"original_log_custody");
check(custody.direct_full_saved_blob_readback_verified===false&&custody.lossless_chunk_readback!==null,"whole_readback_limit_retained");
check(s.original_full_job_log.git_blob==="3d247c54022142eb176142462fa9a66d558c1e1a"&&s.original_full_job_log.bytes===5163158&&s.original_full_job_log.sha256==="c4c0640cf7272ff002f3a1027ba1f6991e02376106b197322a4fc47e9e82db8f","original_whole_log_identity");
const wf=input["source..github/workflows/modern-world.yml"],j=wf.slice(wf.indexOf("  rendered-journeys:"),wf.indexOf("  rendered-coastal-ferry:"));
check(!j.includes("journeyMovementChunkObservation")&&!j.includes("JAVA_TOOL_OPTIONS")&&j.includes("-PmodernSeed=24"),"canonical_job_no_diagnostic_optin");
check(!input["extra.build"].includes("journeyMovementChunkObservation"),"build_no_implicit_observer_property");
const helper=input["source.addon/src/clientTest/java/com/huntersandgates/test/client/JourneyMovementChunkObservation.java"];check(helper.includes('Boolean.getBoolean("huntersgates.journeyMovementChunkObservation")'),"helper_explicit_property_gate");
check(p.includes('"missing"')&&p.includes('"section_present": present')&&d.includes('"WHOLE_SECTION_PRESENCE_REPLAY"'),"honest_missing_whole_section_semantics");
check((p.match(/download_original\(OUT \/ "original\.zip"\)/g)||[]).length===1&&!p.includes("/logs"),"one_artifact_attempt_no_original_log_endpoint");
check(p.includes('zip_identity = download_original(OUT / "original.zip")  # Exactly one attempt; no retry loop.'),"single_download_custody_site");
new Function("return "+d);
return {schema:1,kind:"current_pr_journey_reader_static_preservation_proof",input_manifest:H.identity(inputManifestRaw),check_count:checks.length,checks,indexed_spans:21,unified_hunks:23,protected_python_definitions:19,protected_js_named_segments:18,parse_and_validation_prefix_bytes:3781,canonical_sources:21,canonical_source_bytes:sourceBytes,source_role:"pull_request_test_merge",run_terminal_bound:true,readiness:false,decoder_syntax_only:true,decoder_factory_invoked:false,actual_or_synthetic_hosted_log_parsed:false,producer_executed:false,original_or_artifact_requested:false,source_native_behavior_changed:false};
}
