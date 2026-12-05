function checkCoreProducerPeer(input,H) {
 const checks=[];function ok(v,n){checks.push({name:n,pass:!!v});if(!v)throw Error(n);}
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const D=JSON.parse(input.derivation), S=JSON.parse(input.spec), B=JSON.parse(input.base_spec), R=JSON.parse(input.registry);
 const actualKeys={producer:"producer",workflow:"workflow",spec:"spec"};
 for(const A of D.artifacts.filter(x=>actualKeys[x.key])){
  const key=actualKeys[A.key],before=input["base_"+key],after=input[key];
  ok(eq(H.identity(before),A.before),key+" complete baseline identity");
  ok(eq(H.identity(after),A.after),key+" complete final identity");
  let text=before;
  for(const [i,e] of A.edits.entries()){
   ok(e.index===i+1,key+" indexed ordinal "+(i+1));
   ok(text.slice(e.offset_utf16,e.offset_utf16+e.before.length)===e.before,key+" exact forward span "+e.index);
   text=text.slice(0,e.offset_utf16)+e.after+text.slice(e.offset_utf16+e.before.length);
  }
  ok(text===after,key+" entire indexed forward");
  for(const e of [...A.edits].reverse()){
   ok(text.slice(e.offset_utf16,e.offset_utf16+e.after.length)===e.after,key+" exact reverse span "+e.index);
   text=text.slice(0,e.offset_utf16)+e.before+text.slice(e.offset_utf16+e.after.length);
  }
  ok(text===before,key+" entire indexed reverse");
 }
 const lines=input.patch.split("\n"),sections=[];let part=null,hunk=null;
 for(let i=0;i<lines.length;i++){
  let m;if(lines[i].startsWith("--- a/")){part={path:lines[i].slice(6),hunks:[]};sections.push(part);hunk=null;}
  else if((m=lines[i].match(/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/))){hunk={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],rows:[]};part.hunks.push(hunk);}
  else if(hunk&&/^[ +\-]/.test(lines[i]))hunk.rows.push(lines[i]);
  else if(lines[i].startsWith("\\ No newline"))throw Error("unexpected no-newline patch marker");
 }
 function apply(raw,section,reverse){
  ok(raw.endsWith("\n"),section.path+" newline");
  const old=raw.slice(0,-1).split("\n"),out=[];let cursor=0;
  for(const [i,h] of section.hunks.entries()){
   const start=(reverse?h.newStart:h.oldStart)-1,rows=h.rows.map(r=>reverse?(r[0]==="+"?"-"+r.slice(1):r[0]==="-"?"+"+r.slice(1):r):r);
   ok(start>=cursor,section.path+" ordered hunk "+i+" reverse="+reverse);
   out.push(...old.slice(cursor,start));cursor=start;let seenOld=0,seenNew=0;
   for(const row of rows){if(row[0]!="+"){ok(old[cursor]===row.slice(1),section.path+" exact patch row "+cursor+" reverse="+reverse);cursor++;seenOld++;}
    if(row[0]!="-"){out.push(row.slice(1));seenNew++;}}
   ok(seenOld===(reverse?h.newCount:h.oldCount)&&seenNew===(reverse?h.oldCount:h.newCount),section.path+" hunk counts "+i+" reverse="+reverse);
  }out.push(...old.slice(cursor));return out.join("\n")+"\n";
 }
 for(const A of D.artifacts.filter(x=>actualKeys[x.key])){
  const key=actualKeys[A.key],section=sections.find(s=>s.path===A.path);ok(!!section,key+" unified section");
  ok(apply(input["base_"+key],section,false)===input[key],key+" entire unified forward");
  ok(apply(input[key],section,true)===input["base_"+key],key+" entire unified reverse");
 }
 const P=input.producer,PB=input.base_producer,W=input.workflow,binding=JSON.parse(input.binding);
 function block(raw,name){const start=raw.indexOf("def "+name+"(");ok(start>=0,"definition "+name);const next=raw.slice(start+1).search(/^(?:def |class |[A-Z_][A-Z_0-9]* =|if __name__|try:)/m);return raw.slice(start,next<0?raw.length:start+1+next);}
 const shared=[...PB.matchAll(/^def ([A-Za-z_]\w*)\(/gm)].map(m=>m[1]).filter(n=>!["validate_spec","main"].includes(n));
 for(const name of shared)ok(block(P,name)===block(PB,name),"whole inherited function "+name);
 const cls=(raw)=>raw.slice(raw.indexOf("class NoRedirect"),raw.indexOf("OPENER ="));
 ok(cls(P)===cls(PB),"whole NoRedirect class exact");
 function pyjson(raw){let q=false,escape=false,out="";for(let i=0;i<raw.length;i++){const c=raw[i];if(q){out+=c;if(escape)escape=false;else if(c==="\\")escape=true;else if(c==='"')q=false;continue;}if(c==='"'){q=true;out+=c;continue;}const m=raw.slice(i).match(/^(True|False|None)\b/);if(m){out+=({True:"true",False:"false",None:"null"})[m[1]];i+=m[1].length-1;}else out+=c;}return JSON.parse(out);}
 const fixed=pyjson(P.slice(P.indexOf("FIXED = ")+"FIXED = ".length,P.indexOf("\n\ndef validate_spec()")));
 const withoutReady={...S};delete withoutReady.ready;ok(eq(fixed,withoutReady),"whole FIXED equals pending spec except ready");
 const pins=JSON.parse(P.slice(P.indexOf("CANONICAL_SOURCES = ")+"CANONICAL_SOURCES = ".length,P.indexOf("\n\nclass InspectionError")));
 const tupleBlock=P.slice(P.indexOf("SELECTED = ("),P.indexOf("\ndef export_frames"));
 const selected=tupleBlock.split("\n").filter(l=>l.trim().startsWith("(")&&l.trim()!==")").map(l=>JSON.parse("["+l.trim().slice(1,-2)+"]"));
 ok(selected.length===15&&eq(selected,binding.selected),"fifteen exact source-grounded selector tuples");
 ok(!selected.some(x=>x[0]==="source.json"),"no invented root source record");
 ok(new Set(selected.map(x=>x[0])).size===15&&new Set(selected.map(x=>x[1])).size===15,"unique exact input/output selectors");
 for(const tuple of selected){ok(tuple.length===5&&tuple[2]>0&&tuple[2]<=8388608,"finite selected bound "+tuple[0]);}
 const start=W.indexOf("        run: |\n",W.indexOf("      - name: Preserve complete original core reports and source records\n"));
 const end=W.indexOf("      - name: Retain complete original ZIP and all selected original receipts",start);ok(start>=0&&end>start,"whole embedded producer boundaries");
 const rows=W.slice(start+"        run: |\n".length,end).slice(0,-1).split("\n");ok(rows.every(l=>l.startsWith("          ")),"whole embedded indentation");
 ok(rows.map(l=>l.slice(10)).join("\n")+"\n"===P,"whole embedded producer exact");
 const sm=W.match(/TERMINAL_SPEC_JSON: >-\n        (\{[^\n]+\})/);ok(!!sm&&eq(JSON.parse(sm[1]),S),"whole embedded pending spec");
 ok(S.ready===false&&S.source_checkout_role==="pull_request_test_merge"&&S.source_event==="pull_request"&&S.run_terminal_required===false,"readyfalse exact PR role and observational parent run");
 ok(S.source_commit===R.test_merge&&S.event_head===R.head&&S.base_commit===R.base&&S.source_tree===R.tree,"exact new source registry roles");
 ok(S.helper_parent===S.event_head&&eq(S.source_parents,[S.base_commit,S.event_head]),"helper sole head and original ordered merge");
 const row=R.rows.find(x=>x.lane==="core");ok(S.run_id===row.run_id&&S.job_id===row.job_id&&S.job_name===row.job_name&&S.run_attempt===1,"original allocated core run/job/name/attempt");
 ok(S.helper_branch==="diagnostic/phase6-combined157af-core-originals-20261205","distinct core helper branch");
 const meta=JSON.parse(input.artifact_metadata),a=meta.artifact,t=JSON.parse(input.terminal),j=t.full_job_metadata,run=t.full_run_metadata;
 ok(a.id===S.artifact_id&&a.name===S.artifact_name&&a.size_in_bytes===S.artifact_bytes&&a.digest==="sha256:"+S.artifact_sha256&&!a.expired,"saved exact original artifact identity");
 ok(a.workflow_run.id===S.run_id&&a.workflow_run.head_sha===S.event_head&&a.workflow_run.head_branch===S.source_branch,"artifact binds event head");
 ok(j.id===S.job_id&&j.run_id===S.run_id&&j.name===S.job_name&&j.head_sha===S.event_head&&j.run_attempt===S.run_attempt&&j.status==="completed"&&j.conclusion==="failure","saved terminal failed job binding");
 ok(run.id===S.run_id&&run.event===S.source_event&&run.path===S.source_workflow&&run.head_sha===S.event_head,"saved shared run source binding");
 const failed=j.steps.filter(x=>x.conclusion==="failure");ok(failed.length===1&&failed[0].number===21&&failed[0].name==="Verify player powers with optional Hunter Society absent","separate observed terminal step21 failure");
 ok(!P.includes('SPEC["required_job_steps"]'),"producer retains original steps without new numbered-step assertion");
 ok(eq(S.original_full_job_log,{state:"retrieval_failed",git_blob:null,bytes:null,sha256:null,original_request_count:1,endpoint_consumed:true,retry_allowed:false,retrieval_receipt_blob:"2b6cd4cb183e2e5a0b8ce1efc9961a5dc5e69379",scope:S.original_full_job_log.scope}),"spent full-job-log unavailable state");
 ok(H.blob(input.failed_log)===S.original_full_job_log.retrieval_receipt_blob,"exact consumed failed-log receipt");
 const actual=input.actual_commits;ok(actual.head.sha===S.event_head&&actual.merge.sha===S.source_commit&&actual.merge.tree.sha===S.source_tree&&actual.head.tree.sha===S.source_tree,"fresh actual head/merge equal tree");
 ok(eq(actual.merge.parents.map(x=>x.sha),S.source_parents)&&actual.base.sha===S.base_commit,"fresh ordered actual merge parents");
 ok(Object.keys(pins).length===8&&Object.keys(input.sources).length===8,"eight source bodies");
 for(const [path,raw]of Object.entries(input.sources)){const id=H.identity(raw),row=binding.canonical_source_rows.find(x=>x.path===path),tuple=input.path_tuples.find(x=>x.path===path);
 ok(id.git_blob===pins[path]&&row.git_blob===id.git_blob&&row.sha256===id.sha256&&row.size_bytes===id.size_bytes,"complete source identity "+path);
 ok(tuple?.sha===id.git_blob&&tuple?.size===id.size_bytes&&tuple?.type==="file","fresh actual source path "+path);}
 for(const span of binding.literal_source_spans){const row=binding.canonical_source_rows.find(x=>x.git_blob===span.source_blob),raw=input.sources[row.path];
 ok(raw.slice(span.start_utf16,span.end_utf16_exclusive)===span.text&&eq(H.identity(span.text),span.identity),"exact source span "+span.label);
 ok(raw.slice(0,span.start_utf16).split("\n").length===span.start_line,"exact source line "+span.label);}
 function between(raw,a,b){return raw.slice(raw.indexOf(a),raw.indexOf(b,raw.indexOf(a)));}
 ok(between(P,"    original_commit = api(","    # Only")===between(PB,"    original_commit = api(","    # Only"),"whole PR merge/head/helper checks exact");
 ok(between(P,'    require(run["id"]','    for name, value in')===between(PB,'    require(run["id"]','    for name, value in'),"whole run/job/artifact checks exact");
 ok(between(P,"    zip_identity = download_original","    summary = {")===between(PB,"    zip_identity = download_original","    summary = {"),"whole one-ZIP/selection/hash/postcheck loop exact");
 for(const marker of ['MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024','PORTABLE_TOTAL = 4 << 20','strict_replay": {"status": "not_requested", "executed": False'])ok(P.includes(marker),"unchanged bound/no-replay "+marker);
 for(const marker of ["timeout-minutes: 15","retention-days: 90","cancel-in-progress: false","persist-credentials: false"])ok(W.includes(marker),"preserved wrapper "+marker);
 ok(!/api\([^\n]*\/logs/.test(P),"no original Actions-log API invocation");
 return {schema:1,kind:"independent_current_core_producer_source_custody_peer",checks_passed:checks.length,checks,indexed_spans:22,shared_functions:shared.length,source_body_count:8,source_body_bytes:Object.values(input.sources).reduce((n,x)=>n+H.identity(x).size_bytes,0),selected_count:15,no_original_requests:true,no_native_or_factory_execution:true};
}
