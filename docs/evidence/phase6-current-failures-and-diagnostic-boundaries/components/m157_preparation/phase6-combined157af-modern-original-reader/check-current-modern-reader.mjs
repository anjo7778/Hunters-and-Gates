function checkCurrentModernReader(input,H) {
 const checks=[];function ok(v,n){checks.push({name:n,pass:!!v});if(!v)throw Error(n);}
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const D=JSON.parse(input.derivation), S=JSON.parse(input.spec), B=JSON.parse(input.base_spec), R=JSON.parse(input.registry);
 const actualKeys={producer:"producer",workflow:"workflow",spec:"spec",decoder:"decoder"};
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
 const P=input.producer,PB=input.base_producer,W=input.workflow,J=input.decoder,JB=input.base_decoder,DP=input.d216_producer,DJ=input.d216_decoder,binding=JSON.parse(input.binding);
 function block(raw,name){const start=raw.indexOf("def "+name+"(");ok(start>=0,"definition "+name);const next=raw.slice(start+1).search(/^(?:def |class |[A-Z_][A-Z_0-9]* =|if __name__|try:)/m);return raw.slice(start,next<0?raw.length:start+1+next);}
 const shared=[...PB.matchAll(/^def ([A-Za-z_]\w*)\(/gm)].map(m=>m[1]).filter(n=>!["validate_spec","main"].includes(n));
 for(const name of shared)ok(block(P,name)===block(PB,name),"whole inherited Python function "+name);
 const cls=raw=>raw.slice(raw.indexOf("class NoRedirect"),raw.indexOf("OPENER ="));ok(cls(P)===cls(PB),"whole NoRedirect exact");
 ok(block(P,"validate_spec").replace("Fixed current native-modern original specification differs","Fixed original native-modern absence specification differs")===block(PB,"validate_spec"),"whole validate_spec label-only reversal");
 function pyjson(raw){let q=false,escape=false,out="";for(let i=0;i<raw.length;i++){const c=raw[i];if(q){out+=c;if(escape)escape=false;else if(c==="\\")escape=true;else if(c==='"')q=false;continue;}if(c==='"'){q=true;out+=c;continue;}const m=raw.slice(i).match(/^(True|False|None)\b/);if(m){out+=({True:"true",False:"false",None:"null"})[m[1]];i+=m[1].length-1;}else out+=c;}return JSON.parse(out);}
 const fixed=pyjson(P.slice(P.indexOf("FIXED = ")+"FIXED = ".length,P.indexOf("\n\ndef validate_spec()"))),withoutReady={...S};delete withoutReady.ready;ok(eq(fixed,withoutReady),"whole producer FIXED equals specification exceptready");
 ok(eq(JSON.parse(J.match(/^const FIXED_SPEC=(.*);$/m)[1]),S),"whole decoder fixed spec");
 const pins=JSON.parse(P.slice(P.indexOf("CANONICAL_SOURCES = ")+"CANONICAL_SOURCES = ".length,P.indexOf("\n\nclass InspectionError")));
 const selectedPython=raw=>raw.slice(raw.indexOf("SELECTED = ("),raw.indexOf("\ndef export_frames"));
 ok(selectedPython(P)===selectedPython(DP),"whole sixteen-selector block exact from reviewedD216");
 const selected=JSON.parse(J.match(/^const SELECTED=(.*);$/m)[1]),priorSelected=JSON.parse(DJ.match(/^const SELECTED=(.*);$/m)[1]);
 ok(eq(selected,priorSelected)&&selected.length===16,"whole decoder16 selectors exact from reviewedD216");
 const parsedPy=selectedPython(P).split("\n").filter(l=>l.trim().startsWith("(")&&l.trim()!==")").map(l=>JSON.parse("["+l.trim().slice(1,-2)+"]"));
 ok(eq(parsedPy,selected),"all producer/decoder tuple paths/outputs/caps/roles exact");
 function between(raw,a,b){const start=raw.indexOf(a);ok(start>=0,"span begin "+a);const end=raw.indexOf(b,start);ok(end>start,"span end "+b);return raw.slice(start,end);}
 ok(between(P,'    for required in SPEC["required_job_steps"]:','    require(artifact["id"]')===between(DP,'    for required in SPEC["required_job_steps"]:','    require(artifact["id"]'),"whole original step guard copied exactly");
 ok(between(J,' need(Array.isArray(r.original_steps)',' for(const k of ["all_member_crcs_checked"')===between(DJ,' need(Array.isArray(r.original_steps)',' for(const k of ["all_member_crcs_checked"'),"whole decoder original step guard copied exactly");
 ok(between(P,'               "unselected_regular_members":','               "archive_limits":')===between(DP,'               "unselected_regular_members":','               "archive_limits":'),"whole producer unselected accounting copied exactly");
 ok(between(J,' const selectedNames=new Set',' need(Array.isArray(r.canonical_collector_report_sources)')===between(DJ,' const selectedNames=new Set',' need(Array.isArray(r.canonical_collector_report_sources)'),"whole decoder unselected accounting copied exactly");
 const start=W.indexOf("        run: |\n",W.indexOf("      - name: Preserve complete original native-modern reports and profile records\n")),end=W.indexOf("      - name: Retain complete original ZIP and all selected original receipts",start);
 ok(start>=0&&end>start,"full workflow embedded producer boundaries");
 const rows=W.slice(start+"        run: |\n".length,end).slice(0,-1).split("\n");ok(rows.every(l=>l.startsWith("          ")),"complete producer indentation");ok(rows.map(l=>l.slice(10)).join("\n")+"\n"===P,"entire embedded producer exact");
 const sm=W.match(/TERMINAL_SPEC_JSON: >-\n        (\{[^\n]+\})/);ok(!!sm&&eq(JSON.parse(sm[1]),S),"entire workflow spec exact");
 ok(S.ready===false&&S.source_checkout_role==="pull_request_test_merge"&&S.source_event==="pull_request"&&S.run_terminal_required===false,"readyfalse PR original-source semantics");
 ok(S.source_commit===R.test_merge&&S.event_head===R.head&&S.base_commit===R.base&&S.source_tree===R.tree,"exact current registered head/merge/base/tree");
 ok(S.helper_parent===S.event_head&&eq(S.source_parents,[S.base_commit,S.event_head]),"helper sole head and original ordered merge");
 const lane=R.rows.find(x=>x.lane==="native-modern");ok(S.run_id===lane.run_id&&S.job_id===lane.job_id&&S.job_name===lane.job_name&&S.run_attempt===1,"exact current native-modern run/job/name/attempt");
 ok(S.helper_branch==="diagnostic/phase6-combined157af-modern-originals-20261205","distinct helper branch");
 const meta=JSON.parse(input.artifact_metadata),a=meta.artifact,t=JSON.parse(input.terminal),job=t.full_job_metadata,run=t.full_run_metadata;
 ok(a.id===15925531482&&a.id===S.artifact_id&&a.name===S.artifact_name&&a.size_in_bytes===S.artifact_bytes&&a.digest==="sha256:"+S.artifact_sha256&&!a.expired,"exact saved original artifact identity");
 ok(a.workflow_run.id===S.run_id&&a.workflow_run.head_sha===S.event_head&&a.workflow_run.head_branch===S.source_branch,"artifact actual event-head/run binding");
 ok(job.id===S.job_id&&job.run_id===S.run_id&&job.name===S.job_name&&job.head_sha===S.event_head&&job.run_attempt===S.run_attempt&&job.status==="completed"&&job.conclusion==="failure","exact failed terminal job");
 ok(run.id===S.run_id&&run.event===S.source_event&&run.path===S.source_workflow&&run.head_sha===S.event_head,"exact parent run source only");
 ok(eq(S.required_job_steps.map(x=>x.number),[6,7,8,9,10,11])&&eq(S.required_job_steps.map(x=>x.conclusion),["failure","skipped","skipped","skipped","success","success"]),"exact failed full/skipped absence/retained custody status set");
 for(const req of S.required_job_steps){const found=job.steps.filter(x=>x.number===req.number);ok(found.length===1&&Object.entries(req).every(([k,v])=>found[0][k]===v),"actual saved required step "+req.number);}
 ok(H.blob(input.terminal)===S.terminal_metadata_blob&&H.blob(input.artifact_metadata)===S.artifact_metadata_blob,"embedded saved metadata references exact");
 ok(H.blob(input.failed_log)===S.original_full_job_log.retrieval_receipt_blob&&S.original_full_job_log.consumed_receipt_blob==="99b8b1184ccda20bee92b61a6a51c137f4a532b5","exact failed original-log and spent allocation receipts");
 ok(S.original_full_job_log.state==="retrieval_failed"&&S.original_full_job_log.original_request_count===1&&S.original_full_job_log.endpoint_consumed===true&&S.original_full_job_log.retry_allowed===false&&S.original_full_job_log.git_blob===null&&S.original_full_job_log.bytes===null&&S.original_full_job_log.sha256===null,"spent unavailable original-log state");
 const actual=binding.actual_commits;ok(actual.head.sha===S.event_head&&actual.merge.sha===S.source_commit&&actual.head.tree.sha===S.source_tree&&actual.merge.tree.sha===S.source_tree&&actual.base.sha===S.base_commit,"actual commits agree source roles");
 ok(eq(actual.merge.parents.map(x=>x.sha),S.source_parents),"actual ordered merge parents");
 const canon=JSON.parse(J.match(/^const CANONICAL=(.*);$/m)[1]);ok(Object.keys(pins).length===18&&Object.keys(canon).length===18&&Object.keys(input.sources).length===18,"exact eighteen complete source pins");
 for(const[path,raw]of Object.entries(input.sources)){const id=H.identity(raw),tuple=binding.actual_source_path_tuples.find(x=>x.path===path),row=binding.canonical_source_rows.find(x=>x.path===path);
 ok(id.git_blob===pins[path]&&eq(canon[path],{bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob}),"complete producer/decoder source hash "+path);
 ok(tuple?.type==="file"&&tuple.git_blob===id.git_blob&&tuple.size_bytes===id.size_bytes&&eq({size_bytes:row.size_bytes,sha256:row.sha256,git_blob:row.git_blob},id),"actual source path and body identity "+path);}
 for(const span of binding.literal_source_spans){const raw=input.sources[span.path];ok(raw.slice(span.start_utf16,span.end_utf16_exclusive)===span.text&&eq(H.identity(span.text),span.identity),"literal source span "+span.label);ok(raw.slice(0,span.start_utf16).split("\n").length===span.start_line,"literal source line "+span.label);}
 const modern=input.sources[".github/workflows/modern-world.yml"],power=input.sources[".github/workflows/powers.yml"],helper=input.sources["addon/src/gameTest/java/com/huntersandgates/test/NativeAsyncReadinessObservation.java"],plugin=input.sources["addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncReadinessPlugin.java"];
 ok(!modern.includes("nativeAsyncReadinessObservation")&&!power.includes("nativeAsyncReadinessObservation"),"canonical workflows do not enable async property");
 ok(helper.includes('if(!Boolean.getBoolean(PROPERTY)||!("landmark".equals(kind)||"cold_signal".equals(kind)))return null;')&&plugin.includes('return Boolean.getBoolean("huntersgates.nativeAsyncReadinessObservation");'),"actual helper and plugin opt-in gates");
 ok(helper.includes('if(bytes.length>32768||json.lines().anyMatch(line->line.length()>512))'),"exact original async writer byte/line guard");
 const jsNames=["need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","originalText"];
 function jsBlock(raw,name){const start=raw.indexOf("function "+name+"(");ok(start>=0,"JS definition "+name);let rest=raw.slice(start+1),next=rest.search(/^(?:function |return Object\.freeze)/m);return raw.slice(start,next<0?raw.length:start+1+next);}
 for(const name of jsNames)ok(jsBlock(J,name)===jsBlock(JB,name),"whole strict JS helper "+name);
 const framing=between(J,"function parseHostedLog(log,expected){"," return {schema:1,kind:");
 ok(framing===between(JB,"function parseHostedLog(log,expected){"," return {schema:1,kind:"),"whole framing loop and receipt-validation prefix exact");
 ok(J.match(/^const LIMITS=.*;$/m)[0]===JB.match(/^const LIMITS=.*;$/m)[0],"whole decoder limits exact");
 ok(between(P,"    original_commit = api(","    # Only")===between(PB,"    original_commit = api(","    # Only"),"whole PR source/head/helper check exact");
 ok(between(P,'    require(run["id"]','    for required in SPEC["required_job_steps"]:')===between(PB,'    require(run["id"]','    require(artifact["id"]'),"whole parent-run/job original checks exact before copied step predicates");
 ok(between(P,'    require(artifact["id"]','    zip_identity = download_original')===between(PB,'    require(artifact["id"]','    zip_identity = download_original'),"whole artifact/API receipt checks exact");
 ok(between(P,"    zip_identity = download_original","    summary = {")===between(PB,"    zip_identity = download_original","    summary = {"),"whole one-ZIP/selection/lossless gzip/postcheck loop exact");
 for(const marker of ['MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024','PORTABLE_TOTAL = 4 << 20'])ok(P.includes(marker),"original producer bounds "+marker);
 for(const marker of ["timeout-minutes: 15","retention-days: 90","cancel-in-progress: false","persist-credentials: false"])ok(W.includes(marker),"original wrapper "+marker);
 ok(!/api\([^\n]*\/logs/.test(P)&&!P.includes('run["status"] == "completed"'),"no original Actions logs or parent-run terminal requirement");
 return {schema:1,kind:"current_modern_reader_author_static_proof",checks_passed:checks.length,checks,indexed_spans:30,unified_hunks:28,preserved_python_functions:shared.length,preserved_js_helpers:jsNames.length,framing_prefix_bytes:H.identity(framing).size_bytes,canonical_sources:18,complete_source_bytes:Object.values(input.sources).reduce((n,x)=>n+H.identity(x).size_bytes,0),selected_originals:16,no_producer_decoder_factory_or_native_execution:true,no_original_requests:true};
}
