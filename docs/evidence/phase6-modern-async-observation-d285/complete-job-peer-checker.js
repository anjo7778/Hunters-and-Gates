(function checkModernWrapper(input,H){
const checks=[];function ok(x,l){if(!x)throw Error(l);checks.push(l);}
ok(H.blob(input.workflow)==="b4ebbb4fcbd658996ecc7475de16a2426f205538","frozen wrapper identity");
ok(H.blob(input.canonical)==="84b0c23d80a6663a253d389ebda7ca4f2ba0026d","canonical workflow identity");
ok(H.blob(input.job)==="5576687b043138cd9c213d9ab2c78050632b6403","canonical job identity");
ok(input.canonical.includes(input.job),"whole original native job is in exact canonical workflow");
const marker="jobs:\n";ok(input.workflow.split(marker).length===2,"one jobs boundary");
const body=input.workflow.slice(input.workflow.indexOf(marker)+marker.length);
let current=input.job;
for(const e of input.author.edits){ok(current.slice(e.index,e.index+e.before.length)===e.before,"exact forward span");current=current.slice(0,e.index)+e.after+current.slice(e.index+e.before.length);}
ok(current===body,"entire candidate job reconstructed");
for(const e of input.author.edits.toReversed()){ok(current.slice(e.index,e.index+e.after.length)===e.after,"exact reverse span");current=current.slice(0,e.index)+e.before+current.slice(e.index+e.after.length);}
ok(current===input.job,"entire canonical job recovered");
ok((body.match(/^      - (?:name:|uses:)/gm)||[]).length===10,"all ten original steps");
const env="        env:\n          JAVA_TOOL_OPTIONS: '-Dhuntersgates.nativeAsyncReadinessObservation=true'\n";
ok(body.split(env).length===3&&body.replaceAll(env,"")===input.job,"only two runtime opt-in env mappings");
ok(!input.job.includes("JAVA_TOOL_OPTIONS"),"no replaced original JAVA_TOOL_OPTIONS");
ok(body.includes("timeout-minutes: 35"),"original 35 minute bound");
ok(input.workflow.includes("cancel-in-progress: false"),"noncancelling isolated concurrency");
ok(input.workflow.includes("diagnostic/phase6-native-async-readiness-observation-20261205"),"exact isolated branch");
ok(input.workflow.includes("permissions:\n  contents: read\n"),"read-only permissions");
return{schema:1,kind:"independent_complete_modern_wrapper_peer_proof",passed:true,checks:checks.length,labels:checks,wrapper:H.identity(input.workflow),canonical_workflow:H.identity(input.canonical),canonical_job:H.identity(input.job),candidate_job:H.identity(body),steps:10,changed_job_fields:2,scope:"Static exact original-copy proof only. No native/Gradle/Java/ref/original action."};
})