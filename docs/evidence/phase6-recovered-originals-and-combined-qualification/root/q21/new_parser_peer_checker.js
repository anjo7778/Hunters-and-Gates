function final21ParserIndependentPeer(input,H){
"use strict";
const checks=[],details={};
function ck(ok,name){if(!ok)throw new Error("FINAL21_PARSER_PEER:"+name);checks.push(name);}
function ident(raw,sha,name){const x=H.identity(raw);ck(x.git_blob===sha,name+":Git identity");return x;}
function eq(a,b){return JSON.stringify(a)===JSON.stringify(b);}
const fixed={
 producer:{before:"b374fad0495a0d0f21d2b159e6f771e65bae1123",after:"88f78fb911834bae4c2d89296c137b60fa1982fe"},
 workflow:{before:"27ee32e001b31b0b00d448fe63e7cc632be7ce1c",after:"5890e228a1cddc4fa5a89ef87f298dc112457b63"},
 specification:{before:"b714cbc19d98585f8da5529c114a0c9da3b493f8",after:"c78693590908187f398594c365eeb233b9eb4d49"},
 parser:{before:"0597ed27137b00a82cbf9babba13a37749328d29",after:"80467f1270c2bad5faee91e280a947956e5d5485"}};
const d=JSON.parse(input.derivation),artifacts={};
ident(input.derivation,"c633188bd8db54675d855408f8c7d37cb788f737","indexed derivation");
ident(input.patch,"97da563534791d151ecec26bf29b5510c9e475c0","unified patch");
ident(input.registry,"ebc8a00abc42b5f9161d833ebfd44dfaf820d5e7","current registry");
ident(input.binding,"77158b1674e1a0a82a0f285717992994f5e3434c","current source binding");
ck(d.artifacts.length===4,"exactly four artifacts");
let indexedCount=0;
for(const a of d.artifacts){
 const f=fixed[a.key],before=input.before[a.key],after=input.after[a.key];ck(!!f&&!artifacts[a.key],"fixed unique artifact "+a.key);
 const bi=ident(before,f.before,a.key+" baseline"),ai=ident(after,f.after,a.key+" candidate");
 ck(eq(bi,a.before)&&eq(ai,a.after),a.key+" declared full identities");
 ck(a.offset_unit==="UTF-16 string code units"||a.offset_unit==="UTF-16 code units"||/UTF.?16/.test(a.offset_unit),a.key+" declared offset unit");
 let out="",reverse="",cursor=0,shift=0,last=0;
 for(const [n,e]of a.edits.entries()){
  ck(e.index===n+1&&Number.isInteger(e.offset_utf16)&&e.offset_utf16-shift>=last,a.key+" indexed order "+n);
  const off=e.offset_utf16-shift;ck(before.slice(off,off+e.before.length)===e.before,a.key+" exact before span "+n);
  ck(after.slice(off+shift,off+shift+e.after.length)===e.after,a.key+" exact after span "+n);
  ck(before.slice(cursor,off)===after.slice(cursor+shift,off+shift),a.key+" untouched prefix segment "+n);
  out+=before.slice(cursor,off)+e.after;
  reverse+=after.slice(cursor+shift,off+shift)+e.before;
  cursor=off+e.before.length;shift+=e.after.length-e.before.length;last=cursor;indexedCount++;
 }
 out+=before.slice(cursor);reverse+=after.slice(cursor+shift);
 ck(out===after,a.key+" full indexed forward");ck(reverse===before,a.key+" full indexed reverse");
 artifacts[a.key]={path:a.path,before:bi,after:ai,indexed_spans:a.edits.length};
}
ck(indexedCount===12,"total twelve indexed spans");
const patchLines=input.patch.split("\n");ck(patchLines.pop()==="","patch trailing newline");
let i=0,hunkTotal=0;const patchFiles=[];
while(i<patchLines.length){
 const oldHeader=/^--- a\/(.+)$/.exec(patchLines[i++]);ck(!!oldHeader,"unified old header "+patchFiles.length);
 const newHeader=/^\+\+\+ b\/(.+)$/.exec(patchLines[i++]);ck(!!newHeader&&newHeader[1]===oldHeader[1],"unified new header "+patchFiles.length);
 const a=d.artifacts.find(x=>x.path===oldHeader[1]);ck(!!a&&!patchFiles.includes(a.key),"unified fixed path "+oldHeader[1]);patchFiles.push(a.key);
 const hunks=[];
 while(i<patchLines.length&&!patchLines[i].startsWith("--- a/")){
  const h=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(patchLines[i++]);ck(!!h,a.key+" unified hunk header "+hunks.length);
  const body=[];while(i<patchLines.length&&!patchLines[i].startsWith("@@ ")&&!patchLines[i].startsWith("--- a/")){ck(/^[ +\-]/.test(patchLines[i]),a.key+" valid hunk row "+i);body.push(patchLines[i++]);}
  const row={oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],body};
  ck(body.filter(x=>x[0]!=="+").length===row.oldCount&&body.filter(x=>x[0]!=="-").length===row.newCount,a.key+" unified hunk counts "+hunks.length);hunks.push(row);hunkTotal++;
 }
 function apply(raw,reverse){
  ck(raw.endsWith("\n"),a.key+" whole source newline "+reverse);const src=raw.slice(0,-1).split("\n"),out=[];let pos=0;
  for(const [hi,h]of hunks.entries()){
   const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount,target=start===0?0:start-1;
   ck(target>=pos&&target<=src.length,a.key+" unified offset "+reverse+"/"+hi);out.push(...src.slice(pos,target));pos=target;let consumed=0;
   for(const row of h.body){const t=reverse?(row[0]==="+"?"-":row[0]==="-"?"+":" "):row[0],text=row.slice(1);
    if(t!=="+" ){ck(src[pos]===text,a.key+" unified exact line "+reverse+"/"+hi+"/"+pos);pos++;consumed++;}
    if(t!=="-")out.push(text);
   }
   ck(consumed===count,a.key+" unified consumed "+reverse+"/"+hi);
  }
  out.push(...src.slice(pos));return out.join("\n")+"\n";
 }
 ck(apply(input.before[a.key],false)===input.after[a.key],a.key+" full unified forward");
 ck(apply(input.after[a.key],true)===input.before[a.key],a.key+" full unified reverse");
 artifacts[a.key].unified_hunks=hunks.length;
}
ck(patchFiles.length===4,"four full unified artifact reconstructions");
const p=input.after.parser,bp=input.before.parser,pd=d.artifacts.find(x=>x.key==="parser");
ck(pd.edits.length===3,"exactly three parser edits");
ck(pd.edits[0].before.includes("Writer "+fixed.producer.before)&&pd.edits[0].after===pd.edits[0].before.replace(fixed.producer.before,fixed.producer.after),"parser provenance-only edit");
ck(pd.edits[1].before==='  const WRITER_SCRIPT="'+fixed.producer.before+'";'&&pd.edits[1].after==='  const WRITER_SCRIPT="'+fixed.producer.after+'";',"parser writer constant-only edit");
const oldBranch="diagnostic/phase6-final21-evidence-reader-20261204",branch="diagnostic/phase6-combined157af-final21-originals-20261205";
ck(pd.edits[2].after===pd.edits[2].before.replace(oldBranch,branch)&&pd.edits[2].before.includes('need(spec.head_branch===')&&pd.edits[2].before.endsWith(',"SPEC_BRANCH");'),"parser branch-only predicate edit");
const normalizeParser=x=>x.replaceAll(fixed.producer.after,fixed.producer.before).replaceAll(branch,oldBranch);
ck(normalizeParser(p)===bp,"parser whole normalization identity");
const tailStart="  function classify(name,expected){";
ck(p.slice(p.indexOf(tailStart))===bp.slice(bp.indexOf(tailStart)),"whole classify-through-footer byte exact");
const parseStart="  function parseHostedLog(log,argument){",parseEnd="  function verifyGzipOriginal(frame,decoded){";
const parseBody=p.slice(p.indexOf(parseStart),p.indexOf(parseEnd));
ck(parseBody===bp.slice(bp.indexOf(parseStart),bp.indexOf(parseEnd)),"whole hosted-log framing/control body exact");
const funcs=[...p.matchAll(/^  function ([A-Za-z_$][\w$]*)\(/gm)].map(x=>({name:x[1],at:x.index}));
const preserved=[];
for(let k=0;k<funcs.length;k++){
 const a=funcs[k],end=k+1<funcs.length?funcs[k+1].at:p.indexOf("  return Object.freeze(",a.at);
 const code=p.slice(a.at,end);const oldAt=bp.indexOf("  function "+a.name+"(");let oldEnd;
 const next=k+1<funcs.length?"  function "+funcs[k+1].name+"(":"  return Object.freeze(";
 oldEnd=bp.indexOf(next,oldAt);
 if(a.name==="validateExpected"){ck(normalizeParser(code)===bp.slice(oldAt,oldEnd),"validateExpected exact except branch literal");}
 else{ck(code===bp.slice(oldAt,oldEnd),"complete unchanged JS definition "+a.name);preserved.push({name:a.name,...H.identity(code)});}
}
function constJson(raw,name){const mark="  const "+name+"=",at=raw.indexOf(mark);ck(at>=0,"JSON constant "+name);const stop=raw.indexOf(";\n",at);return JSON.parse(raw.slice(at+mark.length,stop));}
const lanes=constJson(p,"LANES"),limits=constJson(p,"WRITER_LIMITS");
ck(eq(lanes,constJson(bp,"LANES")),"whole canonical lane/name/role/PNG table unchanged");
ck(eq(limits,constJson(bp,"WRITER_LIMITS")),"whole writer limits unchanged");
const s=JSON.parse(input.after.specification),bs=JSON.parse(input.before.specification),r=JSON.parse(input.registry),binding=JSON.parse(input.binding);
ck(s.ready===false&&s.schema===1,"candidate remains ready false");
ck(s.repository==="anjo7778/Hunters-and-Gates"&&s.pull_request===206,"fixed repository PR");
ck(s.helper_branch===branch&&s.head_branch===bs.head_branch&&s.base_branch===bs.base_branch,"fixed helper and unchanged PR branches");
ck(s.case_inventory_review_blob==="458146b521f41b9875473efeef67863835265ef4","current case inventory identity");
ck(eq(s.limits,bs.limits)&&eq(s.limits,limits),"spec parser baseline all limits identical");
ck(r.rows.length===21&&s.lanes.length===21&&Object.keys(lanes).length===21,"exact 21 lane inventory");
const identities={head:r.head,merge:r.test_merge,base:r.base};
for(const role of Object.keys(identities))ck(s.source[role].commit===identities[role]&&s.source[role].commit===binding[role==="merge"?"test_merge":role],"source role "+role+" registry and binding");
ck(s.source.head.tree===s.source.merge.tree&&s.require_merge_tree_equals_head===true,"unchanged equal-tree requirement");
ck(r.source_binding==="77158b1674e1a0a82a0f285717992994f5e3434c"&&binding.run_events_all_pull_request===true&&binding.attempts_all1===true,"registry source binding event attempts");
const ids=new Set(),runs=new Set();let artifactCount=0;
for(const [n,l]of s.lanes.entries()){
 const row=r.rows.find(x=>x.lane===l.key),def=lanes[l.key],base=bs.lanes[n];
 ck(!!row&&!!def&&base.key===l.key,"lane identity "+l.key);
 ck(l.run_id===row.run_id&&l.job_id===row.job_id&&l.run_attempt===1&&!ids.has(l.job_id),"current run job attempt "+l.key);ids.add(l.job_id);runs.add(l.run_id);
 ck(def.job===row.job_name&&def.workflow===row.workflow&&def.role===row.checkout_role,"canonical exact name workflow checkout role "+l.key);
 ck(l.job_conclusion===null&&Object.values(l.original_log).every(x=>x===null),"terminal and original log remain pending "+l.key);
 ck(eq(l.original_log,base.original_log)&&eq(l.portable_png_members,base.portable_png_members)&&eq(l.portable_png_members,def.png_candidates),"log custody shape and PNG selection unchanged "+l.key);
 ck(l.artifacts.length===base.artifacts.length&&eq(l.artifacts.map(x=>x.name),row.artifact_names),"artifact slots names current "+l.key);
 const source=def.role==="no_checkout"?null:s.source[def.role==="head"||def.role==="head_and_base"?"head":"merge"].commit;
 ck(row.expected_checkout_source===source&&row.expected_base===(def.role==="head_and_base"?s.source.base.commit:null),"actual source role "+l.key);
 for(const [j,a]of l.artifacts.entries()){
  ck(a.name===def.artifact_names[j].replace("{source}",source).replace("{run}",String(l.run_id)),"source-derived artifact name "+l.key+"/"+j);
  ck(a.role===base.artifacts[j].role&&eq(a.bounds,base.artifacts[j].bounds),"archive role bounds unchanged "+l.key+"/"+j);
  ck(["state","id","bytes","sha256"].every(k=>a[k]===null),"artifact identity pending "+l.key+"/"+j);artifactCount++;
 }
}
ck(ids.size===21&&runs.size===8&&artifactCount===18,"21 unique jobs eight runs eighteen artifact slots");
const strippedSpec=x=>{const c=JSON.parse(JSON.stringify(x));delete c.source;delete c.case_inventory_review_blob;delete c.helper_branch;delete c.scope;for(const l of c.lanes){delete l.run_id;delete l.job_id;for(const a of l.artifacts)delete a.name;}return c;};
ck(eq(strippedSpec(s),strippedSpec(bs)),"all nonidentity specification fields unchanged");
const wf=input.after.workflow,pr=input.after.producer;
const specLine=wf.split("\n").find(x=>x.startsWith('        {"schema":'));ck(!!specLine&&eq(JSON.parse(specLine.trim()),s),"whole embedded specification exact");
const start=wf.indexOf('          """Read-only inspection of fixed original Phase6'),end=wf.indexOf("      - name: Preserve complete original ZIP custody",start);
ck(start>=0&&end>start,"embedded producer boundaries");
const embedded=wf.slice(start,end).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n");
ck(embedded===pr+"\n","complete embedded producer exact plus single workflow separator");
ck(pr.includes('require(spec.get("helper_branch") == "'+branch+'"')&&wf.includes("branches: ['"+branch+"']")&&wf.includes("github.ref == 'refs/heads/"+branch+"'"),"producer parser workflow exact helper branch pairing");
ck(wf.includes("retention-days: 90")&&wf.includes("timeout-minutes: 120")&&wf.includes("cancel-in-progress: false"),"unchanged retention timeout noncancelling concurrency");
ck(wf.includes("if spec.get('ready') is not True:")&&pr.includes('spec.get("ready") is True')&&p.includes('spec.ready===true'),"workflow producer parser all refuse unfilled spec");
ck(pr.includes('"/logs" not in path')&&pr.includes("original_actions_log_requests"),"no original Actions endpoint in reader transport");
ck(p.includes("original_zip_bytes_independently_verified_by_this_parser:false")&&p.includes("native_acceptance_granted:false,manual_visual_acceptance:false"),"transport acceptance limitations preserved");
new Function("return ("+p.trim().replace(/;$/,"")+")");ck(true,"parser syntax only compiled without factory invocation");
details.artifacts=artifacts;details.indexed_spans=indexedCount;details.unified_hunks=hunkTotal;
details.preserved_js_definitions=preserved;details.complete_classify_through_footer=H.identity(p.slice(p.indexOf(tailStart)));
details.complete_parseHostedLog_body=H.identity(parseBody);
details.fixed_lane_count=21;details.fixed_run_count=8;details.fixed_artifact_slots=18;
return{schema:1,kind:"independent_combined157af_final21_parser_pairing_static_proof",verdict:"CLEAR",check_count:checks.length,checks,details,execution:{parser_factory_invoked:false,parser_or_real_or_synthetic_log_invoked:false,producer_or_native_executed:false,original_endpoints_requested:0,refs_written:0},limits:["Static source/pairing preservation only; complete actual terminal, artifact and original-log metadata is intentionally pending.","Caller must bind eventual complete helper log to exact reviewed commit, actual terminal run/job and filled specification before any parse.","No independent rehash of all fifty canonical source bodies is claimed here; root's retained complete-tree peer and registry binding are inputs, with complementary producer/source review owned by native."]};
}
