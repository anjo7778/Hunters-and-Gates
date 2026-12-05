async function preserveRootOriginal({prefix,custodyKey}){
 const save=eval("("+load("p6.save_src")+")");
 const run=load(prefix+".terminal_run_object"),job=load(prefix+".terminal_job_object"),c=load("phase6.custody"),entry=c[custodyKey];
 for(const k of ["terminal","terminal_tree_binding","registration"])if(!load(prefix+"."+k)?.readback_exact)throw Error("Missing saved gate "+k);
 if(run?.status!=="completed"||job?.status!=="completed"||entry?.run_id!==run.id||entry?.job_id!==job.id||entry?.commit!==run.head_sha||!c.pending_root_logs.includes(job.id)||c.root_original_job_logs_consumed.includes(job.id))throw Error("Exclusive terminal log budget/source gate");
 const at=(await tools.clock__curr_time({})).current_time;
 await save(prefix+".log_intent",JSON.stringify({schema:1,kind:"root-exclusive-original-job-log-intent",at_utc:at,owner:"/root",run_id:run.id,job_id:job.id,source:entry.commit,terminal:load(prefix+".terminal").identity,source_binding:load(prefix+".terminal_tree_binding").identity,registration:load(prefix+".registration").identity,maximum_attempts:1,retry_allowed:false,preserve_complete_untouched_body_before_analysis:true},null,2)+"\n");
 await save(prefix+".log_consumed",JSON.stringify({schema:1,kind:"root-original-job-log-budget-consumed-before-endpoint",at_utc:at,owner:"/root",run_id:run.id,job_id:job.id,budget_consumed:true,requests_already_issued_at_receipt:0,maximum_attempts:1,retry_allowed:false,intent:load(prefix+".log_intent").identity},null,2)+"\n");
 c.root_original_job_logs_consumed.push(job.id);c.pending_root_logs=c.pending_root_logs.filter(x=>x!==job.id);
 Object.assign(entry,{terminal:load(prefix+".terminal").sha,source_tree_binding:load(prefix+".terminal_tree_binding").sha,log_intent:load(prefix+".log_intent").sha,log_consumed:load(prefix+".log_consumed").sha,original_log_status:"budget_consumed_before_endpoint"});store("phase6.custody",c);
 await save(prefix+".log_consumed_custody",JSON.stringify(c,null,2)+"\n");
 notify({prefix,intent:load(prefix+".log_intent").sha,consumed:load(prefix+".log_consumed").sha,custody:load(prefix+".log_consumed_custody").sha,logsConsumed:c.root_original_job_logs_consumed.length,job:job.id});
 const response=await tools.mcp__codex_apps__github_fetch_workflow_job_logs({repo_full_name:"anjo7778/Hunters-and-Gates",job_id:job.id});store(prefix+".original_log_response",response);
 const raw=response?.structuredContent?.content;
 const timestamped=typeof raw==="string"&&/^\uFEFF?\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d+)?Z /.test(raw);
 store(prefix+".original_log_classification",{kind:timestamped?"candidate_original_timestamped_job_log":"tool_error_or_non_timestamped_text_not_a_job_log",native_analysis:false});
 if(timestamped){
  if(raw.length>4500000){store(prefix+".original_log_raw_pending_chunks",raw);Object.assign(entry,{original_log_status:"retrieved_requires_chunked_preservation",original_log_chars:raw.length});store("phase6.custody",c);await save(prefix+".large_log_pending_custody",JSON.stringify(c,null,2)+"\n");notify({prefix,largeBodyRequiresChunks:true,chars:raw.length,custody:load(prefix+".large_log_pending_custody").sha});return}
  await save(prefix+".original_log",raw);
  await save(prefix+".original_log_custody",JSON.stringify({schema:1,kind:"complete-original-job-log-preservation",owner:"/root",run_id:run.id,job_id:job.id,original:load(prefix+".original_log").identity,whole_body_unmodified:true,full_readback_exact:true,original_endpoint_requests:1,retry_allowed:false,intent:load(prefix+".log_intent").identity,consumed:load(prefix+".log_consumed").identity,pre_request_custody:load(prefix+".log_consumed_custody").identity,terminal:load(prefix+".terminal").identity,source_binding:load(prefix+".terminal_tree_binding").identity,no_native_analysis_yet:true},null,2)+"\n");
  Object.assign(entry,{original_log_status:"complete_saved_and_exact_readback",original_log:load(prefix+".original_log").sha,original_log_custody:load(prefix+".original_log_custody").sha});
  notify({prefix,original:load(prefix+".original_log").identity,custody:load(prefix+".original_log_custody").sha});
 }else{
  await save(prefix+".original_log_error_envelope",JSON.stringify(response,null,2)+"\n");
  await save(prefix+".original_log_failure",JSON.stringify({schema:1,kind:"original-job-log-retrieval-failed-spent",run_id:run.id,job_id:job.id,classification:load(prefix+".original_log_classification"),envelope:load(prefix+".original_log_error_envelope").identity,intent:load(prefix+".log_intent").identity,consumed:load(prefix+".log_consumed").identity,endpoint_requests:1,retry_allowed:false},null,2)+"\n");
  Object.assign(entry,{original_log_status:"retrieval_failed_unavailable",original_log_failure:load(prefix+".original_log_failure").sha});notify({prefix,failure:load(prefix+".original_log_failure").sha});
 }
 store("phase6.custody",c);await save(prefix+".post_log_custody",JSON.stringify(c,null,2)+"\n");return{prefix,custody:load(prefix+".post_log_custody").sha,consumed:c.root_original_job_logs_consumed.length,pending:c.pending_root_logs};
}
