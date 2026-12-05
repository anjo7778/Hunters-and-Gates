function checkC5526TerminalReaderFill(I,G){
"use strict";
const checks=[];function ok(v,n){if(!v)throw Error("C5526_FINAL_FILL:"+n);checks.push(n);}
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const d=JSON.parse(I.derivation),t=JSON.parse(I.terminal),source=JSON.parse(I.sourceBinding),c=JSON.parse(I.custody);
for(const [k,sha] of Object.entries({derivation:"53c36dfd1a686721717a909d7b4b971c8a21fdc6",terminal:"19354f61514ee1c7577d092b3bf861e55dc0e500",sourceBinding:"7c7ec4765101139a3a89e4f312ce6c7ad0379648",custody:"9a9bf9a6803bd7c04e515ac540635430595d2122"}))ok(G.identity(I[k]).git_blob===sha,"complete_input_"+k);
const reconstruction=[];
for(const f of d.files){
 const before=I.before[f.role],after=I.after[f.role];
 ok(same(G.identity(before),f.before),f.role+"_before_identity");
 ok(same(G.identity(after),f.after),f.role+"_after_identity");
 let current=before;
 for(const [i,e]of f.spans.entries()){ok(current.slice(e.at,e.at+e.remove.length)===e.remove,f.role+"_forward_span_"+i);current=current.slice(0,e.at)+e.insert+current.slice(e.at+e.remove.length);}
 ok(current===after,f.role+"_whole_forward");
 current=after;
 for(let i=f.spans.length-1;i>=0;i--){const e=f.spans[i];ok(current.slice(e.at,e.at+e.insert.length)===e.insert,f.role+"_reverse_span_"+i);current=current.slice(0,e.at)+e.remove+current.slice(e.at+e.insert.length);}
 ok(current===before,f.role+"_whole_reverse");
 reconstruction.push({role:f.role,spans:f.spans.length,forward:true,reverse:true});
}
ok(same(reconstruction.map(x=>[x.role,x.spans]),[["producer",2],["workflow",5],["spec",1],["decoder",2]]),"exact_ten_edit_scope");
const dec=I.after.decoder,old=I.before.decoder,w=I.after.workflow,prod=I.after.producer,s=JSON.parse(I.after.spec),bs=JSON.parse(I.before.spec);
const suffix=dec.slice(dec.indexOf("const CANONICAL=")),oldSuffix=old.slice(old.indexOf("const CANONICAL="));
ok(dec.indexOf("const CANONICAL=")>0&&suffix===oldSuffix,"whole_CANONICAL_through_footer_exact");
const selected=dec.slice(dec.indexOf("const SELECTED="));
ok(dec.indexOf("const SELECTED=")>0&&selected===old.slice(old.indexOf("const SELECTED=")),"whole_SELECTED_through_footer_exact");
ok(same(JSON.parse(dec.match(/const FIXED_SPEC=(\{[^\n]*\});/)[1]),s),"standalone_decoder_spec_exact");
ok(same(JSON.parse(w.match(/TERMINAL_SPEC_JSON: >-\n        ([^\n]+)/)[1]),s),"workflow_spec_exact");
const start=w.indexOf('          """Inspect fixed c5526'),end=w.indexOf("      - name: Retain complete original journey ZIP");
ok(start>=0&&end>start,"whole_producer_embedding_boundaries");
const lines=w.slice(start,end).split("\n");ok(lines.pop()===""&&lines.every(x=>x.startsWith("          ")),"whole_producer_indentation");
const embedded=lines.map(x=>x.slice(10)).join("\n")+"\n";ok(embedded===prod,"complete_embedded_producer_exact");
const allowed=new Set(["run_conclusion","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256","original_full_job_log","terminal_metadata_blob","artifact_metadata_blob"]);
ok(same(Object.keys(s),Object.keys(bs)),"spec_keys_unchanged");
for(const k of Object.keys(s))if(!allowed.has(k))ok(same(s[k],bs[k]),"unmodified_spec_"+k);
ok(s.ready===false,"ready_false");
ok(t.jobs.total_count===1&&t.artifacts.total_count===1,"terminal_single_job_and_archive_metadata");
const r=t.run,j=t.jobs.jobs[0],a=t.artifacts.artifacts[0];
for(const[k,v]of Object.entries({source_commit:r.head_sha,source_tree:r.head_commit.tree_id,event_head:r.head_sha,source_event:r.event,source_branch:r.head_branch,source_workflow:r.path,run_id:r.id,run_attempt:r.run_attempt,run_conclusion:r.conclusion,job_id:j.id,job_name:j.name,job_conclusion:j.conclusion,artifact_id:a.id,artifact_name:a.name,artifact_bytes:a.size_in_bytes,artifact_sha256:a.digest.slice(7)}))ok(s[k]===v,"actual_metadata_"+k);
ok(r.status==="completed"&&j.status==="completed"&&j.run_id===r.id&&j.head_sha===r.head_sha&&j.run_attempt===r.run_attempt,"terminal_source_attempt");
ok(a.expired===false&&a.workflow_run.id===r.id&&a.workflow_run.head_sha===r.head_sha&&a.workflow_run.head_branch===r.head_branch,"archive_source_and_expiry");
ok(source.candidate.sha===s.source_commit&&source.candidate.tree.sha===s.source_tree&&same(source.candidate.parents.map(x=>x.sha),[s.source_parent]),"commit_tree_sole_parent");
ok(c.run_id===s.run_id&&c.job_id===s.job_id&&c.whole_body_unmodified===true&&c.full_readback_exact===true&&c.original_endpoint_requests===1&&c.retry_allowed===false,"saved_original_custody");
ok(s.original_full_job_log.git_blob===c.original.git_blob&&s.original_full_job_log.bytes===c.original.size_bytes&&s.original_full_job_log.sha256===c.original.sha256&&s.original_full_job_log.retrieval_receipt_blob===G.identity(I.custody).git_blob,"saved_log_identity_binding");
ok(s.terminal_metadata_blob===G.identity(I.terminal).git_blob&&s.artifact_metadata_blob===G.identity(I.terminal).git_blob,"same_receipt_contains_actual_artifact_listing");
for(const[number,result]of [[7,"success"],[8,"failure"],[9,"success"],[10,"success"]])ok(j.steps.find(x=>x.number===number)?.conclusion===result,"actual_step_"+number);
ok(dec.includes('r.original_job_conclusion==="failure"')&&dec.includes('scope.original_job==="failure"')&&s.job_conclusion==="failure","inherited_failure_guards_match_actual_outcome");
ok(dec.includes('summary.failure_status_matches===(report.status==="failed")'),"truthful_report_status_comparison_unchanged");
ok(!/^\s+if:\s*false\s*$/m.test(w)&&w.includes("assert spec.get('ready') is True"),"sole_spec_ready_gate");
return{schema:1,kind:"c5526_terminal_fill_independent_static_proof",passed:true,check_count:checks.length,checks,reconstruction,preserved:{CANONICAL_through_footer:G.identity(suffix),SELECTED_through_footer:G.identity(selected),embedded_producer:G.identity(embedded)},factory_invocations:0,report_inputs:0,original_requests:0};
}
