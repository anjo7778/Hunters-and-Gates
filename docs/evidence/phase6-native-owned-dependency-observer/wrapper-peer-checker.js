(function(H,base,candidate,derivation,patch){
"use strict";const checks=[];const ok=(n,v)=>{if(!v)throw Error(n);checks.push(n);};
const d=JSON.parse(derivation).artifacts.find(x=>x.key==="workflow");ok("workflow derivation exists",!!d);
ok("baseline identity",JSON.stringify(H.identity(base))===JSON.stringify(d.baseline));ok("candidate identity",JSON.stringify(H.identity(candidate))===JSON.stringify(d.candidate));
ok("three edits",d.edits.length===3);let f=base;
for(const [i,e] of d.edits.entries()){ok("forward span "+i,f.slice(e.index_utf16,e.index_utf16+e.old.length)===e.old);f=f.slice(0,e.index_utf16)+e.new+f.slice(e.index_utf16+e.old.length);}
ok("full forward",f===candidate);let r=candidate;
for(const [i,e] of [...d.edits].reverse().entries()){ok("reverse span "+i,r.slice(e.index_utf16,e.index_utf16+e.new.length)===e.new);r=r.slice(0,e.index_utf16)+e.old+r.slice(e.index_utf16+e.new.length);}ok("full reverse",r===base);
const pl=patch.split("\n"),first=pl.findIndex(x=>x.startsWith("@@"));ok("one patch hunk",pl.filter(x=>x.startsWith("@@")).length===1);
function apply(src,reverse){const lines=src.split("\n"),m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@/.exec(pl[first]);ok("patch header "+reverse,!!m);let ix=+(reverse?m[3]:m[1])-1,read=0,write=0;const out=lines.slice(0,ix);for(let i=first+1;i<pl.length;i++){if(i===pl.length-1&&!pl[i])break;let op=pl[i][0],s=pl[i].slice(1);if(reverse){if(op==="+")op="-";else if(op==="-")op="+";}ok("operation "+reverse+" "+i,[" ","+","-"].includes(op));if(op!=="+"){ok("original patch line "+reverse+" "+i,lines[ix++]===s);read++;}if(op!=="-"){out.push(s);write++;}}ok("patch counts "+reverse,read===+(reverse?m[4]:m[2])&&write===+(reverse?m[2]:m[4]));out.push(...lines.slice(ix));return out.join("\n");}
ok("unified full forward",apply(base,false)===candidate);ok("unified full reverse",apply(candidate,true)===base);
const jobs=candidate.slice(candidate.indexOf("\njobs:\n")+1),oldJobs=base.slice(base.indexOf("\njobs:\n")+1);
ok("whole jobs exact",jobs===oldJobs);const id=H.identity(jobs);ok("jobs 7257",id.size_bytes===7257);ok("jobs Git",id.git_blob==="6b800ac282df75c0c1107a619b84a821da42ec89");
ok("ten declared steps",(jobs.match(/^      - /gm)||[]).length===10);ok("two original runtime optins",(jobs.match(/JAVA_TOOL_OPTIONS: '-Dhuntersgates.nativeAsyncReadinessObservation=true'/g)||[]).length===2);
ok("exact branch",candidate.includes("      - diagnostic/phase6-native-owned-dependency-observation-20261205\n"));
ok("noncancelling",candidate.includes("  cancel-in-progress: false\n"));
return{schema:1,kind:"independent_modern_owned_dependency_wrapper_static_proof",checks_passed:checks.length,checks,baseline:H.identity(base),candidate:H.identity(candidate),full_derivation:H.identity(derivation),workflow_patch:H.identity(patch),complete_jobs:id,indexed_spans:3,unified_hunks:1,declared_steps:10,scope:"Wrapper header/copy review only. No source, ABI, runtime, ref, or original endpoint work."};
})