function checkModern529Reader(H,I){
"use strict";
let checks=0;const groups={},blocks=[],sources=[],spans=[];
function ok(g,n,v){checks++;groups[g]=(groups[g]||0)+1;if(!v)throw Error(g+": "+n);}
function same(a,b){return JSON.stringify(a)===JSON.stringify(b);}
function count(s,x){return s.split(x).length-1;}
function section(s,a,b){const p=s.indexOf(a);ok("structure","start "+a,p>=0);const q=s.indexOf(b,p+a.length);ok("structure","end "+b,q>p);return s.slice(p+a.length,q);}
const D=JSON.parse(I.derivation),spec=JSON.parse(I.spec),B=JSON.parse(I.sourceBinding),contract=JSON.parse(I.contract);
ok("scope","four artifacts",D.artifacts.length===4);
let totalEdits=0;
for(const a of D.artifacts){
 const base=I["base_"+a.key],next=I[a.key];
 ok("identity","base "+a.key,same(H.identity(base),a.baseline));
 ok("identity","candidate "+a.key,same(H.identity(next),a.candidate));
 let v=base;
 for(const e of a.edits){totalEdits++;ok("indexed","before "+a.key,v.slice(e.index_utf16,e.index_utf16+e.before.length)===e.before);v=v.slice(0,e.index_utf16)+e.after+v.slice(e.index_utf16+e.before.length);}
 ok("indexed","complete forward "+a.key,v===next);
 for(const e of [...a.edits].reverse()){ok("indexed","after "+a.key,v.slice(e.index_utf16,e.index_utf16+e.after.length)===e.after);v=v.slice(0,e.index_utf16)+e.before+v.slice(e.index_utf16+e.after.length);}
 ok("indexed","complete reverse "+a.key,v===base);
}
ok("indexed","fourteen edits",totalEdits===14);
const sections=I.patch.split(/(?=^diff --git )/m).filter(Boolean),paths=["fixed-spec.json","reader.py","decoder.js","reader-workflow.yml"],keys=["spec","producer","decoder","workflow"];let totalHunks=0;
ok("unified","four sections",sections.length===4);
for(let si=0;si<sections.length;si++){
 const rows=sections[si].split("\n"),hunks=[];
 ok("unified","exact path",rows[0]==="diff --git a/"+paths[si]+" b/"+paths[si]);
 for(let i=0;i<rows.length;i++){
  if(!rows[i].startsWith("@@"))continue;const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(rows[i]);ok("unified","header",!!m);const h={a:+m[1],an:+m[2],b:+m[3],bn:+m[4],rows:[]};
  for(i++;i<rows.length&&!rows[i].startsWith("@@");i++){if(i===rows.length-1&&rows[i]==="")break;ok("unified","opcode",/^[ +-]/.test(rows[i]));h.rows.push(rows[i]);}i--;hunks.push(h);
 }
 totalHunks+=hunks.length;
 for(const reverse of [false,true]){
  const base=I[(reverse?"":"base_")+keys[si]],wanted=I[(reverse?"base_":"")+keys[si]],lines=base.split("\n"),out=[];ok("unified","final LF",lines.pop()==="");let cursor=0;
  for(const h of hunks){
   const at=(reverse?h.b:h.a)-1;ok("unified","ordered",at>=cursor&&at<=lines.length);out.push(...lines.slice(cursor,at));cursor=at;let used=0,made=0;
   for(const row of h.rows){let op=row[0];if(reverse&&op!==" ")op=op==="+"?"-":"+";const text=row.slice(1);if(op!=="+"){ok("unified","literal input",lines[cursor]===text);cursor++;used++;}if(op!=="-"){out.push(text);made++;}}
   ok("unified","count",used===(reverse?h.bn:h.an)&&made===(reverse?h.an:h.bn));
  }out.push(...lines.slice(cursor));ok("unified","whole "+keys[si]+"/"+reverse,out.join("\n")+"\n"===wanted);
 }
}
ok("unified","nineteen hunks",totalHunks===19);
function pyDefinitions(raw){
 const lines=raw.match(/[^\n]*\n|[^\n]+$/g)||[],offsets=[];let o=0;
 for(const s of lines){offsets.push(o);o+=s.length;}
 const out=[];
 for(let i=0;i<lines.length;i++){
  const m=/^(def|class) ([A-Za-z_]\w*)[(:]/.exec(lines[i]);if(!m)continue;let e=i+1;
  while(e<lines.length&&(!/^\S/.test(lines[e])||/^\s*$/.test(lines[e])||/^#/.test(lines[e])))e++;
  let stop=e;while(stop>i+1&&/^\s*$/.test(lines[stop-1]))stop--;
  out.push({kind:m[1],name:m[2],text:raw.slice(offsets[i],stop===lines.length?raw.length:offsets[stop])});
 }return out;
}
const defs=pyDefinitions(I.base_producer),nextDefs=pyDefinitions(I.producer);
for(const a of defs){
 const b=nextDefs.find(x=>x.kind===a.kind&&x.name===a.name);ok("preservation","definition exists "+a.name,!!b);
 if(a.name==="main"){
  let body=b.text;const edits=D.artifacts.find(x=>x.key==="producer").edits.slice(3);
  for(const e of edits){ok("preservation","one scope phrase",count(body,e.after)===1);body=body.replace(e.after,e.before);}
  ok("preservation","whole main only two scope sentences",body===a.text);
 }else{ok("preservation","whole definition "+a.name,b.text===a.text);blocks.push({kind:a.kind,name:a.name,identity:H.identity(a.text)});}
}
ok("preservation","15 functions plus two classes",blocks.filter(x=>x.kind==="def").length===15&&blocks.filter(x=>x.kind==="class").length===2);
const selected=section(I.producer,"SELECTED = (\n","\n)\n"),oldSelected=section(I.base_producer,"SELECTED = (\n","\n)\n");
ok("preservation","entire sixteen-selector block",selected===oldSelected);
const selectors=[...selected.matchAll(/^\s*\("([^"]+)", "([^"]+)", (\d+), "([^"]+)", "([^"]+)"\),$/gm)].map(m=>({name:m[1],output:m[2],limit:+m[3],role:m[4],content_kind:m[5]}));
ok("selectors","sixteen exact regular paths",selectors.length===16&&new Set(selectors.map(x=>x.name)).size===16&&new Set(selectors.map(x=>x.output)).size===16);
const canonical=JSON.parse(section(I.producer,"CANONICAL_SOURCES = ","\n\nclass InspectionError"));
const fixedPy=section(I.producer,"FIXED = ","\n\ndef validate_spec");
const fixed=JSON.parse(fixedPy.replace(/:\s*True(?=\s*[,}])/g,": true").replace(/:\s*False(?=\s*[,}])/g,": false").replace(/:\s*None(?=\s*[,}])/g,": null"));
const expectedFixed={...spec};delete expectedFixed.ready;
ok("embedding","exact FIXED spec",same(fixed,expectedFixed));
ok("scope","ready false and only root release pending",spec.ready===false&&contract.ready===false&&Object.values(contract.pending).every(x=>x===null));
const scriptHeader="      - name: Preserve complete original Modern XML and async observations\n        shell: python {0}\n        env:\n          GH_TOKEN: ${{ github.token }}\n        run: |\n";
const script=section(I.workflow,scriptHeader,"      - name: Retain complete original ZIP and all selected original receipts\n").split("\n").filter((x,i,a)=>!(i===a.length-1&&x==="")).map(x=>{ok("embedding","script indent",x.startsWith("          "));return x.slice(10);}).join("\n")+"\n";
ok("embedding","complete producer exact",script===I.producer);
const embedded=section(I.workflow,"      TERMINAL_SPEC_JSON: >-\n        ","\n    steps:");
ok("embedding","external and embedded spec exact",same(JSON.parse(embedded),spec));
for(const t of ["contents: read","actions: read","cancel-in-progress: false","timeout-minutes: 15","persist-credentials: false","fetch-depth: 1","retention-days: 90","if: always()","path: modern-async-original-inspection/","name: phase6-original-modern-async-${{ github.run_id }}"])ok("workflow","fixed custody "+t,I.workflow.includes(t));
ok("workflow","helper branch",I.workflow.includes("branches: ['"+spec.helper_branch+"']"));
const commit=JSON.parse(I.actualCommit),root=JSON.parse(I.rootTree);
ok("source","actual source commit/tree/parent",commit.sha===spec.source_commit&&commit.tree.sha===spec.source_tree&&same(commit.parents.map(p=>p.sha),spec.source_parents));
ok("source","root prior complete tree binding",root.commit===commit.sha&&root.tree===commit.tree.sha&&same(root.ordered_parents,spec.source_parents));
ok("source","sole source versus sole helper roles",spec.source_parents.length===1&&spec.source_parents[0]===spec.base_commit&&spec.helper_parent===spec.source_commit&&spec.event_head===spec.source_commit&&spec.source_checkout_role==="diagnostic_push_head");
ok("source","19 canonical sources",Object.keys(canonical).length===19&&Object.keys(B.source_identities).length===19);
const actualRows=I.actualDirs.flat();
for(const [path,sha]of Object.entries(canonical)){
 const raw=I.sourceTexts[path],id=H.identity(raw),expected=B.source_identities[path],rows=actualRows.filter(x=>x.path===path);
 ok("source","whole source hash "+path,id.git_blob===sha&&expected.git_blob===sha&&expected.sha256===id.sha256&&expected.bytes===id.size_bytes);
 ok("source","actual narrow leaf "+path,rows.length===1&&rows[0].sha===sha&&rows[0].type==="file"&&rows[0].size===id.size_bytes);
 sources.push({path,...id});
}
for(const s of B.source_selected_path_spans){
 const raw=I.sourceTexts[s.path],lines=raw.split("\n"),text=lines.slice(s.start_line-1,s.end_line).join("\n")+"\n";
 ok("literal","complete selected span",text===s.text&&same(H.identity(text),s.text_identity));
 ok("literal","selected byte offsets",H.utf8(lines.slice(0,s.start_line-1).join("\n")+"\n").length===s.start_utf8_byte&&s.end_utf8_byte-s.start_utf8_byte===H.utf8(text).length);
 spans.push({path:s.path,start_line:s.start_line,end_line:s.end_line,start_utf8_byte:s.start_utf8_byte,end_utf8_byte:s.end_utf8_byte,identity:s.text_identity,meaning:s.meaning});
}
const term=JSON.parse(I.terminal),artifactReceipt=JSON.parse(I.artifact),failure=JSON.parse(I.logFailure),run=term.run,jobs=term.jobs.jobs.filter(x=>x.id===spec.job_id),arts=artifactReceipt.artifacts.artifacts.filter(x=>x.id===spec.artifact_id);
ok("metadata","saved terminal full identity",H.blob(I.terminal)===spec.terminal_metadata_blob);
ok("metadata","saved run",run.id===spec.run_id&&run.head_sha===spec.event_head&&run.head_branch===spec.source_branch&&run.event===spec.source_event&&run.path===spec.source_workflow&&run.run_attempt===spec.run_attempt&&run.status==="completed"&&run.conclusion===spec.run_conclusion);
ok("metadata","one actual job",jobs.length===1);
const job=jobs[0];
ok("metadata","saved job fields actually supplied",job.run_id===spec.run_id&&job.name===spec.job_name&&job.status==="completed"&&job.conclusion===spec.job_conclusion);
for(const r of spec.required_job_steps){const matched=job.steps.filter(x=>x.number===r.number);ok("metadata","original numbered step "+r.number,matched.length===1&&Object.entries(r).every(([k,v])=>matched[0][k]===v));}
ok("metadata","one exact artifact",arts.length===1);
const a=arts[0];
ok("metadata","artifact identity/source",a.name===spec.artifact_name&&a.size_in_bytes===spec.artifact_bytes&&a.digest==="sha256:"+spec.artifact_sha256&&a.workflow_run.id===spec.run_id&&a.workflow_run.head_sha===spec.event_head&&a.workflow_run.head_branch===spec.source_branch&&!a.expired);
ok("custody","saved no original bytes",failure.original_log_available===false&&failure.requests===1&&failure.budget_spent===true&&failure.retry_allowed===false&&failure.response_kind==="tool_error_text_not_a_job_log"&&failure.received_response.size_bytes===114);
ok("custody","spec keeps spent failure",spec.original_full_job_log.state==="retrieval_failed"&&spec.original_full_job_log.git_blob===null&&spec.original_full_job_log.bytes===null&&spec.original_full_job_log.sha256===null&&spec.original_full_job_log.endpoint_consumed&&spec.original_full_job_log.retry_allowed===false&&spec.original_full_job_log.retrieval_receipt_blob===H.blob(I.logFailure));
ok("custody","one original call site",count(I.producer,'download_original(OUT / "original.zip")')===1);
ok("custody","no original log endpoint",!I.producer.includes('"/logs"')&&!I.producer.includes("/attempts/")&&!I.producer.includes("/rerun"));
ok("custody","no verifier/native or normalization import",!I.producer.includes("import xml")&&!I.producer.includes("ElementTree")&&!I.producer.includes('"java"')&&!I.producer.includes('"gradlew"'));
const literals=[
'MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024',
'PORTABLE_TOTAL = 4 << 20','return None','target.open("xb")',
'count == SPEC["artifact_bytes"] and sha256.hexdigest() == SPEC["artifact_sha256"]',
'item.orig_filename == name','not item.flag_bits & 1','not stat.S_ISLNK(item.external_attr >> 16)',
'len(raw) == item.file_size','total <= MAX_TOTAL','identity(read_bounded(destination / row["name"], MAX_MEMBER))',
'payload = gzip.compress(raw, compresslevel=9, mtime=0)','gzip.decompress(payload) == raw',
'"individual_export_bound"','"compressed_export_bound"','"aggregate_4MiB_payload_budget"',
'"No exact regular member at the fixed original path"','"unselected_regular_members"',
'len(summary_raw) <= 1 << 20','items.insert(0, ("inspection.json", summary_raw, summary_raw, "raw"))',
'print("HG_RAIL_ORIGINAL_BASE64_END "','for required in SPEC["required_job_steps"]:'
];
for(const s of literals)ok("custody","retained literal "+s.slice(0,80),I.producer.includes(s));
return {schema:1,kind:"independent_modern529_reader_producer_source_custody_peer_proof",passed:true,checks,groups,indexed_spans:totalEdits,unified_hunks:totalHunks,unchanged_python_definitions:blocks,main_change_scope:"Only two truthful source/ancestry scope sentences, full original main body otherwise exact.",source_commit:spec.source_commit,source_tree:spec.source_tree,source_parents:spec.source_parents,helper_parent:spec.helper_parent,source_pins:sources,literal_spans:spans,selectors,input_bindings:{derivation:H.identity(I.derivation),patch:H.identity(I.patch),source_binding:H.identity(I.sourceBinding),contract:H.identity(I.contract),terminal:H.identity(I.terminal),artifact:H.identity(I.artifact),log_failure:H.identity(I.logFailure),actual_commit_response:H.identity(I.actualCommit),root_tree:H.identity(I.rootTree)},artifact:{id:a.id,bytes:a.size_in_bytes,sha256:spec.artifact_sha256},limits:["Static source/metadata/custody review only; no decoder factory, original artifact/log endpoint, native operation, verifier replay or ref action.","The paired decoder's exact full reversal is verified here; its deeper framing/semantic review is separately CI-owned.","Saved job summaries omit head_sha/run_attempt; saved run/source evidence binds those, and the frozen hosted reader independently requires exact full job fields before acquisition.","No native execution, case failure, archive member presence, pending-future linkage or final acceptance is inferred from terminal step status.","Future portable output can explicitly omit missing, individually oversized, compressed or aggregate-bound members. Whole original ZIP custody is a future hosted result, not a completed acquisition."]};
}
