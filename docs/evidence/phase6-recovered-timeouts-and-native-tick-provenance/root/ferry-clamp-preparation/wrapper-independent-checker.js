(function peerFloorClampWrapper(H,base,candidate,derivationText,contractText){
"use strict";
const checks=[]; const ok=(label,value)=>{if(!value)throw Error(label);checks.push(label);};
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const D=JSON.parse(derivationText),C=JSON.parse(contractText);
const branch="diagnostic/phase6-ferry-native-floor-clamp-observation-20261205";
const path=".github/workflows/phase6-ferry-native-floor-clamp-observation.yml";
const parent="f17427ed6250b529999c92a4d1f3759df0da42cc";
ok("full baseline Git identity",H.blob(base)==="8057afe49d5bb603e617de1fa3bef07c7e42ff2a");
ok("full candidate Git identity",H.blob(candidate)==="5edc59260b60c10c67cfd71adde8630f5ed07acc");
ok("baseline full declared identity",same(H.identity(base),D.baseline)&&same(D.baseline,C.baseline));
ok("candidate full declared identity",same(H.identity(candidate),D.candidate)&&same(D.candidate,C.workflow));
ok("all complete bodies are LF text",!base.includes("\r")&&!candidate.includes("\r"));
const bs=base.indexOf("\njobs:\n")+1,cs=candidate.indexOf("\njobs:\n")+1;
ok("single complete jobs key",bs>0&&cs>0&&base.indexOf("\njobs:\n",bs)===-1&&candidate.indexOf("\njobs:\n",cs)===-1);
const jobs=base.slice(bs);ok("entire jobs suffix exactly equal",jobs===candidate.slice(cs));
ok("whole jobs exact 2466 UTF8 bytes",H.utf8(jobs).length===2466);
ok("whole jobs Git identity",H.blob(jobs)==="0daf7b3b1bea5ad3c656ea30c1afe463d9a3b1d8");
ok("whole jobs complete supplied identities",same(H.identity(jobs),D.whole_jobs)&&same(D.whole_jobs,C.whole_jobs));
ok("exact three edits",D.edits.length===3&&same(D.edits.map(x=>x.label),["title","branch","concurrency"]));
let f=base;
for(const e of D.edits){
 ok("sequential index valid "+e.label,Number.isSafeInteger(e.index_utf16)&&e.index_utf16>=0);
 ok("header-only single-line span "+e.label,e.index_utf16+e.before.length<f.indexOf("\njobs:\n")+1&&!e.before.includes("\n")&&!e.after.includes("\n"));
 ok("exact unique old literal at sequential index "+e.label,f.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before&&f.indexOf(e.before)===f.lastIndexOf(e.before));
 f=f.slice(0,e.index_utf16)+e.after+f.slice(e.index_utf16+e.before.length);
}
ok("whole forward sequential reconstruction",f===candidate);
let r=candidate;
for(const e of [...D.edits].reverse()){
 ok("exact reverse literal at sequential index "+e.label,r.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);
 r=r.slice(0,e.index_utf16)+e.before+r.slice(e.index_utf16+e.after.length);
}
ok("whole reverse sequential reconstruction",r===base);
const bl=base.split("\n"),cl=candidate.split("\n");ok("same total line count",bl.length===cl.length);
const diff=[];for(let i=0;i<bl.length;i++)if(bl[i]!==cl[i])diff.push(i+1);
ok("only title branch concurrency lines changed",same(diff,[1,5,11]));
ok("fixed exact new title",cl[0]==="name: Phase 6 native ferry floor clamp observation");
ok("only requested push branch",cl[4]==="    branches: ['"+branch+"']");
ok("exact new concurrency group",cl[10]==="  group: phase6-ferry-native-floor-clamp-observation-"+"$"+"{{ github.ref }}");
ok("noncancelling concurrency",candidate.includes("  cancel-in-progress: false\n"));
ok("read-only workflow permissions",candidate.includes("permissions:\n  contents: read\n"));
ok("nine original declared steps",(jobs.match(/^      - (?:name:|uses:)/gm)||[]).length===9);
for(const [label,literal] of [
 ["45-minute original job","    timeout-minutes: 45\n"],
 ["35-minute native command","timeout --signal=TERM --kill-after=30s 35m "],
 ["complete runtime fetch","python tools/fetch_addon_dependencies.py --full-pack"],
 ["existing observer opt-in","JAVA_TOOL_OPTIONS: '-Dhuntersgates.ferryProtocolObservation=true'"],
 ["same seed/countries/size/regionals","-PmodernSeed=70 -PmodernCountries=8 -PmodernCountrySize=4096 -PmodernRegionals=3"],
 ["same ferry and original native pause","-PmodernFerrySmoke=true -PnativeClockPauseProbe=true"],
 ["strict original source and native pause verification",'--expected-source "$GITHUB_SHA" --expected-seed 70 --countries 8 --country-size 4096 --regionals 3 --require-clock-pause'],
 ["existing collector","python tools/verify_modern_smoke.py --collect-only"],
 ["complete evidence directory","path: addon/build/modern-test-world/modern-evidence/"],
 ["14-day retention","          retention-days: 14\n"],
 ["checkout credential nonpersistence","          persist-credentials: false\n"]
 ])ok(label,jobs.includes(literal));
ok("all four full action pins remain exact",(jobs.match(/^      - uses: .+@[0-9a-f]{40}/gm)||[]).length===4);
ok("only exact parent bound",D.base_commit===parent&&C.sole_parent===parent);
ok("exact branch bound",D.branch===branch&&C.proposed_branch===branch);
ok("exact path bound",D.candidate_path===path&&C.workflow_path===path);
ok("external contract stays ready false",C.ready===false&&!candidate.includes("ready:"));
for(const k of ["source_manifest","source_map","source_peer","wrapper_peer","candidate_commit","candidate_tree","full_tree_peer","run_id","job_id","original_log_budget"])ok("pending "+k,C[k]===null);
ok("root exclusively owns log",C.original_log_owner==="/root"&&C.original_zip_budget===0);
return{schema:1,kind:"independent_header_only_ferry_floor_clamp_wrapper_proof",passed:true,checks_passed:checks.length,checks,baseline:H.identity(base),candidate:H.identity(candidate),derivation:H.identity(derivationText),pending_contract:H.identity(contractText),whole_jobs:H.identity(jobs),changed_lines:diff,indexed_edits:3,declared_steps:9,sole_parent:parent,proposed_branch:branch,workflow_path:path,scope:"Exact immutable wrapper text and external pending contract only. No source approval, actual concrete tree, native run, acceptance, ref or original acquisition is inferred."};
})