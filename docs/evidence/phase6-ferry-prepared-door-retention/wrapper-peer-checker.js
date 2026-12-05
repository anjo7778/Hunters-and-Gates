function checkFerryWrapper(base,candidate,derive,contract,G){
 const checks=[];const need=(n,v)=>{checks.push({name:n,passed:!!v});if(!v)throw Error(n);};
 const d=JSON.parse(derive),c=JSON.parse(contract),bi=G.identity(base),ci=G.identity(candidate);
 need("base_hash",bi.git_blob==="45a413b108ce26512711380a5230b3a7716e48f5");need("candidate_hash",ci.git_blob==="fbab874036bc0a131130b3cd52b796264c9aba18");
 need("three_header_edits",d.edits.length===3);let s=base;for(const [i,e]of d.edits.entries()){need("forward_"+i,s.slice(e.index,e.index+e.before.length)===e.before);s=s.slice(0,e.index)+e.after+s.slice(e.index+e.before.length);}
 need("full_forward",s===candidate);for(let i=d.edits.length-1;i>=0;i--){const e=d.edits[i];need("reverse_"+i,s.slice(e.index,e.index+e.after.length)===e.after);s=s.slice(0,e.index)+e.before+s.slice(e.index+e.after.length);}need("full_reverse",s===base);
 const jobs=base.slice(base.indexOf("jobs:\n"));need("whole_jobs_exact",jobs===candidate.slice(candidate.indexOf("jobs:\n")));need("nine_original_steps",(jobs.match(/^      - (?:uses|name):/gm)||[]).length===9);
 need("header_only_change_positions",d.edits.every(e=>e.index<candidate.indexOf("jobs:\n")));
 need("pending_actuals",c.ready===false&&["actual_commit","actual_tree","actual_run_id","actual_run_attempt","actual_job_id","actual_artifact"].every(k=>c[k]===null));
 need("contract_exact_source_branch_path_parent",c.source_parent==="b0c9d0e12c1b2c04067f71e6339641b45fa64a17"&&c.source_role==="push_head"&&c.source_blob==="06401be5cef3dd683d76f5e42554ac73b7f3319e"&&c.push_branch==="diagnostic/phase6-ferry-prepared-door-retention-20261205"&&c.workflow_path===".github/workflows/phase6-ferry-prepared-door-retention.yml");
 need("contract_job_bytes",G.identity(jobs).size_bytes===2466&&G.identity(jobs).git_blob===c.whole_original_job.git_blob);
 need("original_bounds_and_flags",jobs.includes("timeout-minutes: 45")&&jobs.includes("--kill-after=30s 35m")&&jobs.includes("-PmodernSeed=70 -PmodernCountries=8 -PmodernCountrySize=4096 -PmodernRegionals=3")&&jobs.includes("-PnativeClockPauseProbe=true")&&jobs.includes("-Dhuntersgates.ferryProtocolObservation=true")&&jobs.includes("--require-clock-pause")&&jobs.includes("retention-days: 14"));
 return {schema:1,kind:"independent_complete_ferry_wrapper_copy_proof",inputs:{base:bi,candidate:ci,derivation:G.identity(derive),contract:G.identity(contract)},whole_job:G.identity(jobs),checks,scope:"Complete byte comparisons and static contract only; no YAML/runtime execution, refs, launch or original requests."};
}
