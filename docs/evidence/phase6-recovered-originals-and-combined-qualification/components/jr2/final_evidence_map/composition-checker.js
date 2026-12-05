(function verifyEd600EvidenceComposition(H,files,bodies){
"use strict";
const root="docs/evidence/phase6-journey-vehicle-ticking-originals/",seen=new Set(),checks=[],ok=(n,c)=>{if(!c)throw Error(n);checks.push(n);};let bytes=0;
for(const [i,row]of files.entries()){
 ok("evidence path "+i,row.path.startsWith(root)&&!row.path.split("/").includes("..")&&!seen.has(row.path));seen.add(row.path);
 ok("regular immutable blob "+i,row.mode==="100644"&&row.type==="blob"&&/^[0-9a-f]{40}$/.test(row.sha));
 ok("body available "+i,typeof bodies[row.path]==="string");const id=H.identity(bodies[row.path]);ok("complete body identity "+i,id.git_blob===row.sha&&id.size_bytes===row.size_bytes&&id.sha256===row.sha256);bytes+=id.size_bytes;
}
return{schema:1,kind:"ed600_journey_reader_evidence_payload_composition",result:"PASS",scope:"This proof covers the explicitly supplied payload rows before this proof, the final handoff and map are appended; self-inclusion is intentionally excluded.",paths:files.length,bytes,unique_paths:seen.size,checks:checks.length,all_bodies_complete_rehashed:true,code:Object.fromEntries(["reader.py","reader-workflow.yml","fixed-spec.json","decoder.js"].map(p=>[p,files.find(x=>x.path===root+p)?.sha])),native_acceptance_granted:false,original_requests:0,rows:files};
})
