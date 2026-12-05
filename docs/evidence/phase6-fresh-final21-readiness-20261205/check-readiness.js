function reviewFinal21Readiness(H, inputs) {
  const checks=[];
  function ok(label, value) { if(!value) throw new Error(label); checks.push(label); }
  function equal(label,a,b) { ok(label,JSON.stringify(a)===JSON.stringify(b)); }
  const t=JSON.parse(inputs.template),old=JSON.parse(inputs.registration),terminal=JSON.parse(inputs.terminal),source=JSON.parse(inputs.sourceBinding),oldSpec=JSON.parse(inputs.oldSpec),fill=JSON.parse(inputs.oldFill);
  const head=JSON.parse(inputs.headDirectory),merge=JSON.parse(inputs.mergeDirectory),pr=JSON.parse(inputs.pr);
  const ids={registration:"add302ed1819ede5f85766d1ca69187e4eb357ed",terminal:"a45357e71e3ef730a79acb64b44a68c4346240aa",sourceBinding:"5a720f92bd5f5e2dd89919490c4e7ae6f88350b9",oldSpec:"b714cbc19d98585f8da5529c114a0c9da3b493f8",oldFill:"c30f0b58ff930b7712cea81c9cd7c7ca0fd7976d"};
  for(const [key,id] of Object.entries(ids))equal("input "+key,H.blob(inputs[key]),id);
  equal("old required count",old.required_checks,21);equal("terminal count",terminal.rows.length,21);
  equal("old names",old.rows.map(x=>x.job_name).sort(),terminal.rows.map(x=>x.name).sort());
  equal("old terminal statuses",terminal.rows.map(x=>x.status),Array(21).fill("completed"));
  equal("old successes",terminal.rows.filter(x=>x.conclusion==="success").length,16);
  equal("old failures",terminal.rows.filter(x=>x.conclusion==="failure").length,5);
  equal("old event/head/base",terminal.runs.map(x=>[x.event,x.attempt,x.head_sha,x.pull_requests[0].base.sha]),Array.from({length:8},()=>["pull_request",1,terminal.head,terminal.base]));
  equal("old bound ordered parents",source.ordered_test_merge_parents,[terminal.base,terminal.head]);
  equal("observed PR binding",[pr.head.sha,pr.base.sha,pr.merge_commit_sha],[terminal.head,terminal.base,terminal.test_merge]);
  equal("template observed PR binding",[t.observed_current_PR.head,t.observed_current_PR.base,t.observed_current_PR.test_merge],[pr.head.sha,pr.base.sha,pr.merge_commit_sha]);
  equal("same current full workflow path map",head.map(x=>[x.path,x.sha,x.size]).sort(),merge.map(x=>[x.path,x.sha,x.size]).sort());
  equal("current workflow entries",head.length,19);
  equal("template current all19",t.current_all19_workflow_leaves,head.map(x=>({path:x.path,git_blob:x.sha,size_bytes:x.size})));
  equal("twelve full bodies",t.canonical_workflows.length,12);
  const refs=[];
  for(const w of t.canonical_workflows) {
    const name=w.path.split("/").pop(),raw=inputs.bodies[name],h=head.find(x=>x.path===w.path),m=merge.find(x=>x.path===w.path);
    ok("full body "+name,typeof raw==="string"&&raw.length>0);
    const id=H.identity(raw);equal("body Git "+name,id.git_blob,w.git_blob);equal("body bytes "+name,id.size_bytes,w.size_bytes);equal("body SHA "+name,id.sha256,w.sha256);
    equal("actual head leaf "+name,h.sha,w.git_blob);equal("actual merge leaf "+name,m.sha,w.git_blob);
    equal("template leaves "+name,[w.current_head_leaf,w.current_test_merge_leaf],[w.git_blob,w.git_blob]);
    ok("no stale source SHA "+name,![terminal.head,terminal.base,terminal.test_merge].some(x=>raw.includes(x)));
    ok("no diagnostic opt-in "+name,!/huntersgates\.[A-Za-z0-9.]+/.test(raw));
    refs.push({path:w.path,...id});
  }
  function body(n){return inputs.bodies[n];}
  function count(s,re){return [...s.matchAll(re)].length;}
  function jobs(n){const s=body(n),at=s.indexOf("\njobs:\n");ok("jobs boundary "+n,at>=0);return [...s.slice(at+7).matchAll(/^  ([a-z0-9-]+):$/gm)].map(x=>x[1]);}
  equal("powers jobs",jobs("powers.yml"),["native-staff","client-smoke","city-smoke","modern-smoke","build-and-test","publish-prerelease"]);
  equal("reusable paths", [...body("powers.yml").matchAll(/^    uses: (\.\/\.github\/workflows\/[^\n]+)$/gm)].map(x=>x[1]),["./.github/workflows/wukong-staff-port.yml","./.github/workflows/client.yml","./.github/workflows/city-client.yml","./.github/workflows/modern-world.yml"]);
  equal("staff jobs",jobs("wukong-staff-port.yml"),["native-staff-candidate"]);
  equal("client jobs",jobs("client.yml"),["rendered-client"]);
  equal("city jobs",jobs("city-client.yml"),["rendered-cities","independent-city-orders","city-disabled-order-control"]);
  equal("modern jobs",jobs("modern-world.yml"),["native-modern","rendered-journeys","rendered-coastal-ferry","independent-modern-orders"]);
  ok("city exact seeds",body("city-client.yml").includes("        seed: [3, 23]\n"));
  ok("modern exact seeds",body("modern-world.yml").includes("        seed: [24, 29]\n"));
  for(const n of ["city-client.yml","modern-world.yml","phase6-workshop-restart.yml"])ok("matrix no fail-fast "+n,body(n).includes("      fail-fast: false\n"));
  for(const n of ["wukong-staff-port.yml","client.yml","city-client.yml","modern-world.yml"])ok("reusable workflow_call "+n,body(n).includes("  workflow_call:\n"));
  const release="if: github.event_name == 'push' && github.repository == 'anjo7778/Hunters-and-Gates' && startsWith(github.ref, 'refs/heads/release/huntersgates-v')";
  ok("release-only exclusion",body("powers.yml").includes(release));
  equal("preflight jobs",jobs("phase6-workshop-preflight.yml"),["exact-workshop-preflight","windows-workshop-qualification"]);
  equal("restart jobs",jobs("phase6-workshop-restart.yml"),["native-process-restart"]);
  const gate="if: github.event.pull_request.head.repo.full_name == github.repository && startsWith(github.head_ref, 'integration/phase6-')";
  equal("two preflight gates",body("phase6-workshop-preflight.yml").split(gate).length-1,2);
  equal("restart gate",body("phase6-workshop-restart.yml").split(gate).length-1,1);
  equal("two head preflight refs",count(body("phase6-workshop-preflight.yml"),/^\s+ref: \$\{\{ github\.event\.pull_request\.head\.sha \}\}$/gm),2);
  equal("head restart ref",count(body("phase6-workshop-restart.yml"),/^\s+ref: \$\{\{ github\.event\.pull_request\.head\.sha \}\}$/gm),1);
  ok("restart Linux pair",body("phase6-workshop-restart.yml").includes("- runner: ubuntu-latest\n            provider: Linux"));
  ok("restart Windows pair",body("phase6-workshop-restart.yml").includes("- runner: windows-latest\n            provider: Windows"));
  for(const [n,j] of [["compatibility.yml","compatibility"],["currency-candidate.yml","currency-trial"],["history-rules.yml","history-rules"],["delivery-smoke.yml","upgrade"],["curios-dependency-audit.yml","audit"]])equal("single job "+n,jobs(n),[j]);
  ok("delivery head/source",body("delivery-smoke.yml").includes("ref: \${{ github.event.pull_request.head.sha }}\n          path: candidate"));
  ok("delivery base/source",body("delivery-smoke.yml").includes("ref: \${{ github.event.pull_request.base.sha }}\n          path: previous"));
  ok("Curios no checkout",!body("curios-dependency-audit.yml").includes("actions/checkout"));
  for(const n of ["currency-candidate.yml","history-rules.yml","delivery-smoke.yml","curios-dependency-audit.yml"])ok("common narrow filter "+n,body(n).includes("      - 'docs/evidence/phase6-native-closeout-source-review/**'\n"));
  const roleCount={};for(const x of old.rows)roleCount[x.checkout_role]=(roleCount[x.checkout_role]||0)+1;
  equal("roles",roleCount,{merge:15,head:4,head_and_base:1,no_checkout:1});
  equal("template roles",t.expected_totals.roles,roleCount);
  equal("template required21",t.required_jobs.length,21);
  equal("unique lane count",new Set(t.required_jobs.map(x=>x.lane)).size,21);
  equal("unique job name count",new Set(t.required_jobs.map(x=>x.job_name)).size,21);
  for(let k=0;k<21;k++) {
    const x=t.required_jobs[k],o=old.rows[k],slot=oldSpec.lanes.find(y=>y.key===x.lane);
    equal("lane "+k,x.lane,o.lane);equal("job name "+k,x.job_name,o.job_name);equal("source role "+k,x.checkout_role,o.checkout_role);
    equal("future job unset "+k,x.fresh_binding,null);
    equal("artifact templates "+k,x.required_artifacts,slot.artifacts.map(a=>({role:a.role,name_template:a.name.replaceAll(terminal.test_merge,"{test_merge}").replaceAll(terminal.head,"{head}").replaceAll(String(o.run_id),"{run_id}")})));
    equal("bounds reuse ref "+k,x.bounds_source,{spec:ids.oldSpec,lane:x.lane});
    const run=t.required_run_groups.find(y=>y.key===x.run_group);equal("job run path "+k,run.workflow,o.workflow);
  }
  equal("eight run groups",t.required_run_groups.length,8);
  equal("eight unique paths",new Set(t.required_run_groups.map(x=>x.workflow)).size,8);
  equal("run cardinalities",t.required_run_groups.map(x=>x.expected_required_jobs),[12,2,2,1,1,1,1,1]);
  for(const x of t.required_run_groups){equal("fresh run unset "+x.key,x.fresh_binding,null);equal("PR only "+x.key,x.expected_event,"pull_request");equal("first attempt "+x.key,x.expected_first_attempt,1);equal("group members "+x.key,t.required_jobs.filter(y=>y.run_group===x.key).length,x.expected_required_jobs);}
  equal("18 artifact slots",t.required_jobs.reduce((a,x)=>a+x.required_artifacts.length,0),18);
  equal("17 producing lanes",t.required_jobs.filter(x=>x.required_artifacts.length).length,17);
  equal("four log-only names",t.required_jobs.filter(x=>!x.required_artifacts.length).map(x=>x.lane),["currency","history","delivery","curios"]);
  equal("inherited portable limits",t.unchanged_reader_limits,oldSpec.limits);
  equal("old equality is true",oldSpec.require_merge_tree_equals_head,true);
  equal("old case inventory is pending",oldSpec.case_inventory_review_blob,null);
  equal("old artifact slot count",fill.artifact_contract.slots,18);
  for(const key of ["head","base","test_merge"]){ok("future commit unset "+key,t.future_source[key].commit===null);ok("future tree unset "+key,t.future_source[key].tree===null);}
  equal("future ordered parents unset",t.future_source.test_merge.ordered_parents,null);
  for(const [key,value] of Object.entries(t.future_source))if(!["head","base","test_merge"].includes(key))equal("future source binding unset "+key,value,null);
  for(const [key,value] of Object.entries(t.fresh_run_binding_fields))equal("run field null "+key,value,null);
  for(const [key,value] of Object.entries(t.fresh_job_binding_fields))equal("job field null "+key,value,null);
  for(const [key,value] of Object.entries(t.future_final_reader))equal("reader field null "+key,value,null);
  for(const [key,value] of Object.entries(t.actions_taken))equal("no action "+key,value,false);
  equal("readiness false",t.ready,false);equal("preparation only",t.prepared_only,true);
  equal("closed old budget",t.historical_qualification.original_log_budget_scope.state,"spent_final_no_retry");
  equal("no new budget",t.historical_qualification.original_log_budget_scope.new_budget_granted,false);
  ok("no old source in future rows",![terminal.head,terminal.test_merge,terminal.base].some(x=>JSON.stringify(t.required_jobs).includes(x)));
  const selected=[];
  function span(name,start,end,purpose){
    const raw=body(name),lines=raw.split("\n"),literal=lines.slice(start-1,end).join("\n"),prefix=lines.slice(0,start-1).join("\n")+(start>1?"\n":"");
    selected.push({path:".github/workflows/"+name,source_blob:H.blob(raw),start_line:start,end_line:end,utf8_start:H.utf8(prefix).length,utf8_bytes:H.utf8(literal).length,literal_sha256:H.identity(literal).sha256,literal,purpose});
  }
  span("powers.yml",3,77,"Triggers, concurrency and four reusable invocations");
  span("powers.yml",243,245,"Release-only publication is outside the 21 qualifying PR jobs");
  span("city-client.yml",62,70,"Two exact city seeds");
  span("modern-world.yml",204,210,"Two exact modern seeds");
  span("phase6-workshop-preflight.yml",26,36,"Same-repository branch gate and explicit head source");
  span("phase6-workshop-preflight.yml",168,182,"Second explicit head lane");
  span("phase6-workshop-restart.yml",20,40,"Two platform entries and explicit head source");
  span("delivery-smoke.yml",2,31,"Path filter and distinct head/base checkout");
  span("currency-candidate.yml",2,9,"Narrow currency trigger");
  span("history-rules.yml",2,11,"Narrow history trigger");
  span("curios-dependency-audit.yml",1,31,"Narrow trigger, no checkout and fixed official JAR-only audit");
  return {schema:1,kind:"fresh_final21_readiness_static_proof",passed:true,checks:checks.length,template:H.identity(inputs.template),durable_input_identities:Object.fromEntries(Object.entries(ids).map(([k,v])=>[k,H.identity(inputs[k])])),current_metadata_identities:{pr:H.identity(inputs.pr),head_directory:H.identity(inputs.headDirectory),merge_directory:H.identity(inputs.mergeDirectory),scope:"API full response identities verified in this review; these three computed Git identities are not claims of separately uploaded blob availability."},canonical_workflows:refs,totals:t.expected_totals,selected_source_spans:selected,old_reader_limits_unchanged:true,old_originals_closed_by_root_instruction:true,future_fields_unfilled:true,scope:"Pure text/hash review of frozen sources and previously recorded actual metadata. No original endpoints, runtime, parser factory or source mutation; no final combined source or qualification outcome exists in this template.",check_labels:checks};
}
