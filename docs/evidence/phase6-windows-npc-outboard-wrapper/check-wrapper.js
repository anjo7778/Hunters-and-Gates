(function verifyWindowsOutboardWrapper(base,candidate,derivationRaw,H){
 const d=JSON.parse(derivationRaw),need=(x,c)=>{if(!x)throw Error(c);};
 need(H.blob(base)==="25ef397e4c47743ec66066e7ee2f51aa1b53093f","BASE");
 need(JSON.stringify(H.identity(base))===JSON.stringify(d.base)&&JSON.stringify(H.identity(candidate))===JSON.stringify(d.candidate)&&d.edits.length===3,"HASH_EDITS");
 const bj=base.indexOf("jobs:\n"),cj=candidate.indexOf("jobs:\n");need(bj>0&&cj>0&&base.slice(bj)===candidate.slice(cj),"WHOLE_JOB_EXACT");
 for(const e of d.edits)need(e.base_start+e.before.length<=bj&&e.candidate_start+e.after.length<=cj,"HEADER_ONLY");
 let f=base,r=candidate;for(let i=d.edits.length-1;i>=0;i--){const e=d.edits[i];need(f.slice(e.base_start,e.base_start+e.before.length)===e.before&&r.slice(e.candidate_start,e.candidate_start+e.after.length)===e.after,"LITERAL");f=f.slice(0,e.base_start)+e.after+f.slice(e.base_start+e.before.length);r=r.slice(0,e.candidate_start)+e.before+r.slice(e.candidate_start+e.after.length);}need(f===candidate&&r===base,"WHOLE_REVERSAL");
 need(candidate.startsWith("name: Phase 6 Windows native NPC outboard fixture\n"),"NAME");
 need(candidate.includes("branches: ['diagnostic/phase6-windows-npc-outboard-20261205']"),"BRANCH");
 need(candidate.includes("group: phase6-windows-npc-outboard-${{ github.ref }}\n  cancel-in-progress: false"),"CONCURRENCY");
 const steps=[...candidate.matchAll(/^      - (?:name: |uses: )(.+)$/gm)].map(m=>m[1]);need(steps.length===13,"ALL_13_STEPS");
 const job=base.slice(bj);need(H.utf8(job).length===8658,"EXACT_JOB_BYTES");
 return{schema:1,kind:"complete_original_windows_outboard_wrapper_static_proof",status:"passed",baseline:H.identity(base),candidate:H.identity(candidate),header_edits:3,full_forward_reverse:true,whole_jobs_block:H.identity(job),complete_job_bytes:8658,steps,original_commands_flags_permissions_limits_verifiers_collectors_uploads_byte_exact:true,scope:"Static source-text proof only; no YAML/PowerShell/native execution, source/ref mutation or original endpoint."};
})
