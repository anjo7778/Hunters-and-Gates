(function checkFerryObservationWrapper(input,H){
"use strict";const need=(x,m)=>{if(!x)throw new Error(m);};
need(H.blob(input.canonical)==="84b0c23d80a6663a253d389ebda7ca4f2ba0026d","canonical pin");
need(H.blob(input.baseline)==="15b56c27214cbf29422b76db056f6e30f3aeb1d5","baseline pin");
need(H.blob(input.candidate)==="9b8a6f34bc890bb306acdef27892d7a396cfe91f","candidate pin");
let forward=input.baseline;for(const e of input.edits){need(forward.slice(e.index,e.index+e.before.length)===e.before,"forward "+e.label);forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);}
need(forward===input.candidate,"entire forward");
let reverse=input.candidate;for(const e of input.edits.slice().reverse()){need(reverse.slice(e.index,e.index+e.after.length)===e.after,"reverse "+e.label);reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
need(reverse===input.baseline,"entire reverse");
const start=input.canonical.indexOf("  rendered-coastal-ferry:\n"),end=input.canonical.indexOf("\n  independent-modern-orders:",start);need(start>=0&&end>start,"canonical job boundaries");
const canonicalJob=input.canonical.slice(start,end+1),candidateJob=input.candidate.slice(input.candidate.indexOf("  rendered-coastal-ferry:\n"));
const added="        env:\n          JAVA_TOOL_OPTIONS: '-Dhuntersgates.ferryProtocolObservation=true'\n";
need(candidateJob.split(added).length===2&&candidateJob.replace(added,"")===canonicalJob,"whole canonical job after sole runtime env removal");
need(input.baseline.slice(input.baseline.indexOf("  rendered-coastal-ferry:\n"))===canonicalJob,"previous wrapper exact original job");
need((candidateJob.match(/^      - (?:uses|name):/gm)||[]).length===9,"all nine steps");
need((input.candidate.match(/JAVA_TOOL_OPTIONS/g)||[]).length===1&&input.candidate.includes("        working-directory: addon\n"+added+"        run: timeout"),"runtime-only option");
for(const literal of ["timeout-minutes: 45","--kill-after=30s 35m","-PmodernSeed=70","-PmodernCountrySize=4096","-PnativeClockPauseProbe=true","--require-clock-pause","retention-days: 14","cancel-in-progress: false"])need(input.candidate.includes(literal),"preserved "+literal);
need(input.candidate.includes("branches: ['diagnostic/phase6-ferry-protocol-observation-20261204']"),"exact branch");
return{schema:1,kind:"complete_ferry_observation_wrapper_preservation",baseline:H.identity(input.baseline),candidate:H.identity(input.candidate),canonical_workflow:H.identity(input.canonical),whole_canonical_job:H.identity(canonicalJob),edits:input.edits.length,full_forward_exact:true,full_reverse_exact:true,complete_nine_step_job_after_runtime_env_removal_exact:true,source_scope:"Only standalone name/branch/concurrency and the sole original runtime-step JAVA_TOOL_OPTIONS mapping differ. No command, action pin, timer, seed, country geometry, strict verifier, pause/reopen, collector or artifact retention change.",execution_scope:"Pure V8 source-byte checks only; no YAML/Python/native workflow, original request or ref action."};
})