/* Source/metadata comparisons only; does not execute Python or an original acquisition. */
(function reviewRetainedIoLogInputs(I,G){
"use strict";const need=(x,c)=>{if(!x)throw Error("IO_READER_PEER_"+c);};
const {baseline,script,workflow,baselineWorkflow,specText,receiptText,metadataText,terminalText,commitText,directoryText,sourceWorkflow}=I;
const spec=JSON.parse(specText),receipt=JSON.parse(receiptText),meta=JSON.parse(metadataText),term=JSON.parse(terminalText),co=JSON.parse(commitText),directory=JSON.parse(directoryText);
function def(text,name){const lines=text.split("\n"),a=lines.findIndex(l=>l.startsWith("def "+name+"("));need(a>=0,"FUNCTION_"+name);let b=a+1;while(b<lines.length&&(!lines[b]||/^\s/.test(lines[b])))b++;while(b>a&&lines[b-1]==="")b--;return lines.slice(a,b).join("\n")+"\n";}
const names=["require","unique","invalid_constant","decode","identity","write_json","read_bounded","api","git","source_proof","download_original","inspect_zip","check_originals","export_frames"];
const helpers=names.map(name=>{const a=def(baseline,name);need(a===def(script,name),"UNCHANGED_"+name);return {name,...G.identity(a)};});
const nr=t=>t.slice(t.indexOf("class NoRedirect"),t.indexOf("def api("));need(nr(baseline)===nr(script),"NO_REDIRECT");
const embedded=script.split("\n").slice(0,-1).map(x=>"          "+x).join("\n")+"\n";need(workflow.split(embedded).length===2,"SCRIPT_EMBEDDING");
const ws=JSON.parse(workflow.split("\n").find(x=>x.trim().startsWith('{"schema":')));need(JSON.stringify(ws)===JSON.stringify(spec),"SPEC_EMBEDDING");
const fixed=JSON.parse(script.slice(script.indexOf("FIXED = ")+8,script.indexOf("\ndef validate_spec")).trim()),want={...spec};delete want.ready;need(JSON.stringify(fixed)===JSON.stringify(want),"FIXED");
need(spec.ready===false,"PENDING");
need(baseline.split("\n").find(x=>x.startsWith("MAX_ZIP"))===script.split("\n").find(x=>x.startsWith("MAX_ZIP")),"ARCHIVE_CAPS");
const id=G.identity(receiptText);need(id.size_bytes===spec.expected_receipt.bytes&&id.sha256===spec.expected_receipt.sha256&&id.git_blob===spec.expected_receipt.git_blob,"RECEIPT_ID");
const log={bytes:spec.expected_process_log.bytes,sha256:spec.expected_process_log.sha256,git_blob:spec.expected_process_log.git_blob,retained_path:spec.expected_process_log.path};need(JSON.stringify(receipt.materialization.log)===JSON.stringify(log),"LOG_ID");
need(receipt.status==="inspection_error"&&receipt.source_binding_verified===true&&receipt.source_commit===spec.tested_source_commit&&receipt.helper_commit===spec.source_commit&&receipt.run_id===String(spec.run_id)&&receipt.run_attempt===String(spec.run_attempt)&&receipt.job===spec.job_name&&receipt.materialization.return_code===1&&receipt.materialization.process_stopped===true&&receipt.materialization.reader_stopped===true,"PRIOR_RECEIPT");
const a=meta.artifacts.find(x=>x.id===spec.artifact_id);need(a&&a.name===spec.artifact_name&&a.size_in_bytes===spec.artifact_bytes&&a.digest==="sha256:"+spec.artifact_sha256&&a.workflow_run.id===spec.run_id&&a.workflow_run.head_sha===spec.source_commit&&a.workflow_run.head_branch===spec.source_branch&&a.expired===false,"ARTIFACT_BINDING");
need(term.run.id===spec.run_id&&term.run.run_attempt===spec.run_attempt&&term.run.head_sha===spec.source_commit&&term.run.event===spec.source_event&&term.run.status==="completed"&&term.run.conclusion==="failure"&&term.run.path===spec.source_workflow&&term.run.head_branch===spec.source_branch&&term.job.id===spec.job_id&&term.job.run_id===spec.run_id&&term.job.name===spec.job_name&&term.job.status==="completed"&&term.job.conclusion==="failure","TERMINAL_BINDING");
const f=directory.find(x=>x.path===spec.source_workflow);need(co.sha===spec.source_commit&&co.tree.sha===spec.source_tree&&co.parents.length===1&&co.parents[0].sha===spec.source_parent&&f.sha===spec.source_workflow_git_blob&&G.identity(sourceWorkflow).git_blob===f.sha&&G.identity(sourceWorkflow).size_bytes===f.size,"FRESH_SOURCE_BINDING");
need((script.match(/download_original\(OUT \/ "original\.zip"\)/g)||[]).length===1&&(script.match(/\/zip"/g)||[]).length===1,"ONE_ZIP");
need(script.includes('require(receipt == prior, "Original receipt is not byte-identical')&&script.includes('blob = api("/git/blobs/" + pin["git_blob"])'),"GIT_RECEIPT_EQUALITY");
const actions=[...workflow.matchAll(/uses: ([^\n]+)/g)].map(x=>x[1]),oldActions=[...baselineWorkflow.matchAll(/uses: ([^\n]+)/g)].map(x=>x[1]);need(JSON.stringify(actions)===JSON.stringify(oldActions),"ACTION_PINS");
return {schema:1,kind:"independent_retained_io_process_log_producer_source_proof",status:"source_and_saved_binding_checks_pass",
 producer:G.identity(script),workflow:G.identity(workflow),spec:G.identity(specText),baseline:G.identity(baseline),
 whole_producer_embedding_exact:true,workflow_spec_and_fixed_dictionary_exact:true,complete_unchanged_functions:helpers,no_redirect_and_opener:G.identity(nr(script)),archive_bounds_unchanged:true,action_pins:actions,
 source:{commit:co.sha,tree:co.tree.sha,ordered_parents:co.parents.map(x=>x.sha),actual_workflow_leaf:{path:f.path,sha:f.sha,size:f.size}},
 saved_bindings:{receipt:G.identity(receiptText),metadata:G.identity(metadataText),terminal:G.identity(terminalText),source_workflow:G.identity(sourceWorkflow)},
 required_process_log_identity:log,one_fixed_zip_call:true,distinct_actions_log_request:false,receipt_raw_equality_before_selected_acceptance:true,
 original_state:{status:receipt.status,return_code:receipt.materialization.return_code,process_stopped:receipt.materialization.process_stopped,reader_stopped:receipt.materialization.reader_stopped},
 ready:false,original_requests:0,python_or_native_execution:false,decoder_execution:false,ref_actions:false,
 scope:"Full producer/workflow read and exact inherited-routine/source/metadata comparisons. This checker does not execute the producer, acquire any original or infer the dependency failure cause. Paired decoder and concrete candidate tree remain separate."};
})
