(function reviewWrapper(H, base, candidate, derivationText, patch, contractText) {
"use strict";
const checks=[]; const check=(n,v)=>{if(!v)throw Error(n);checks.push(n);};
const D=JSON.parse(derivationText), C=JSON.parse(contractText);
check("baseline identity",JSON.stringify(H.identity(base))===JSON.stringify(D.baseline));
check("candidate identity",JSON.stringify(H.identity(candidate))===JSON.stringify(D.result));
check("three edits",D.edits.length===3);
let f=base;
for(const [i,e] of D.edits.entries()){check("forward span "+i,f.slice(e.index,e.index+e.before.length)===e.before);f=f.slice(0,e.index)+e.after+f.slice(e.index+e.before.length);}
check("complete indexed forward",f===candidate);
let b=candidate;
for(const [i,e] of [...D.edits].reverse().entries()){check("reverse span "+i,b.slice(e.index,e.index+e.after.length)===e.after);b=b.slice(0,e.index)+e.before+b.slice(e.index+e.after.length);}
check("complete indexed reverse",b===base);
function applyUnified(src, reverse){
 const L=src.split("\n"),P=patch.split("\n"), out=[];let cursor=0,hunks=0;
 for(let i=2;i<P.length;i++){
  if(!P[i])continue;
  const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(P[i]);check("hunk header "+reverse+" "+i,!!m);
  const oldStart=+(reverse?m[3]:m[1])-1, oldCount=+(reverse?(m[4]??1):(m[2]??1)),newCount=+(reverse?(m[2]??1):(m[4]??1));
  check("hunk order "+reverse+" "+i,oldStart>=cursor);out.push(...L.slice(cursor,oldStart));cursor=oldStart;
  let used=0,added=0;
  for(i++;i<P.length&&!P[i].startsWith("@@ ");i++){
   if(P[i]===""&&i===P.length-1)break;
   let op=P[i][0],s=P[i].slice(1);if(reverse){if(op==="+")op="-";else if(op==="-")op="+";}
   check("valid patch operation "+reverse+" "+i,op===" "||op==="+"||op==="-");
   if(op!=="+" ){check("patch original line "+reverse+" "+i,L[cursor]===s);cursor++;used++;}
   if(op!=="-"){out.push(s);added++;}
  }
  check("hunk counts "+reverse+" "+hunks,used===oldCount&&added===newCount);hunks++;i--;
 }
 out.push(...L.slice(cursor));check("one hunk "+reverse,hunks===1);return out.join("\n");
}
check("complete unified forward",applyUnified(base,false)===candidate);
check("complete unified reverse",applyUnified(candidate,true)===base);
const bj=base.indexOf("\njobs:\n")+1,cj=candidate.indexOf("\njobs:\n")+1;
check("unique jobs",bj>0&&cj>0&&base.indexOf("\njobs:\n",bj)===-1&&candidate.indexOf("\njobs:\n",cj)===-1);
const jobs=candidate.slice(cj);check("whole jobs exact",jobs===base.slice(bj));
check("complete jobs identity",JSON.stringify(H.identity(jobs))===JSON.stringify(C.complete_jobs));
check("complete jobs bytes",H.identity(jobs).size_bytes===2038);
check("nine declared steps",(jobs.match(/^      - /gm)||[]).length===9);
check("unchanged optin",jobs.includes("JAVA_TOOL_OPTIONS: '-Dhuntersgates.journeyMovementChunkObservation=true'"));
check("noncancelling",candidate.includes("  cancel-in-progress: false\n"));
check("branch",candidate.includes("branches: ['"+C.proposed_branch+"']"));
check("workflow identity",JSON.stringify(H.identity(candidate))===JSON.stringify(C.workflow));
check("sole parent",C.sole_parent==="286959d27d47b25adcb912190cd5af2ab163de9c");
check("pending ready false",C.ready===false);
for(const k of ["source_map","source_manifest","source_review","wrapper_peer","candidate_commit","candidate_tree","full_tree_peer","run_id","job_id","original_log"])check("pending "+k,C[k]===null);
return {schema:1,kind:"independent_journey_vehicle_wrapper_static_proof",checks_passed:checks.length,checks,baseline:H.identity(base),candidate:H.identity(candidate),derivation:H.identity(derivationText),patch:H.identity(patch),contract:H.identity(contractText),complete_jobs:H.identity(jobs),indexed_spans:3,unified_hunks:1,declared_steps:9,scope:"Static exact-copy review only; no workflow execution or source/launch/runtime clearance."};
})