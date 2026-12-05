function checkFinal21ProducerPeer(input,H) {
 const checks=[];function ok(v,n){checks.push({name:n,pass:!!v});if(!v)throw Error(n);}
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const D=JSON.parse(input.derivation), S=JSON.parse(input.spec), B=JSON.parse(input.base_spec), R=JSON.parse(input.registry);
 const actualKeys={producer:"producer",workflow:"workflow",specification:"spec"};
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
 const P=input.producer,PB=input.base_producer,W=input.workflow;
 function constant(p,name){const m=p.match(new RegExp("^"+name+" = json\\.loads\\(r'''([\\s\\S]*?)'''\\)","m"));ok(!!m,name+" constant present");return {raw:m[0],value:JSON.parse(m[1])};}
 const LC=constant(P,"LANES"),C=constant(P,"CANONICAL"),limits=constant(P,"LIMITS"),acquisition=constant(P,"ACQUISITION");
 for(const name of ["LANES","CANONICAL","LIMITS","ACQUISITION"])ok(constant(P,name).raw===constant(PB,name).raw,name+" exact complete baseline constant");
 const defs=[...PB.matchAll(/^(?:def|class) ([A-Za-z_]\w*)[^\n]*\n/gm)];
 let preserved=0;
 for(const m of defs){if(m[1]==="validate_spec")continue;const next=PB.slice(m.index+m[0].length).search(/^(?:def |class |[A-Z_][A-Z_0-9]* =|if __name__)/m);
  const body=PB.slice(m.index,next<0?PB.length:m.index+m[0].length+next);
  ok(P.includes(body),"complete original declaration "+m[1]);preserved++;}
 const at=W.indexOf("      - name: Retain fixed original ZIPs and inspect unchanged evidence\n");ok(at>=0,"fixed producer step");
 const run=W.indexOf("        run: |\n",at), end=W.indexOf("      - name: Preserve complete original ZIP custody",run);ok(run>at&&end>run,"producer embedding boundaries");
 let embed=W.slice(run+"        run: |\n".length,end).split("\n");while(embed.length&&embed[embed.length-1]==="")embed.pop();
 const embedded=embed.map(l=>{ok(l.startsWith("          "),"producer indentation");return l.slice(10);}).join("\n")+"\n";
 ok(embedded===P+"\n","entire embedded producer plus exact one blank separator");
 const sm=W.match(/FINAL21_SPEC_JSON: >-\n([ \t]+)(\{[^\n]+\})/);ok(!!sm,"embedded specification");ok(eq(JSON.parse(sm[2]),S),"entire embedded specification equals frozen spec");
 ok(S.ready===false&&S.repository==="anjo7778/Hunters-and-Gates"&&S.pull_request===206,"ready-false exact repository/PR");
 ok(S.head_branch===B.head_branch&&S.base_branch===B.base_branch&&S.require_merge_tree_equals_head===true,"original head/base branches and equal-tree rule");
 ok(eq(S.source.base,B.source.base),"base source unchanged");
 ok(S.helper_branch==="diagnostic/phase6-combined157af-final21-originals-20261205","only new fixed helper branch");
 ok(S.source.head.commit===R.head&&S.source.merge.commit===R.test_merge&&S.source.base.commit===R.base,"head/merge/base agree with original owner registry");
 ok(S.source.head.tree===S.source.merge.tree&&S.source.head.tree===R.tree,"source trees match actual registry");
 ok(S.lanes.length===21&&Object.keys(LC.value).length===21&&R.rows.length===21,"exact21 roster");
 const roles={};let slots=0;
 for(const [i,lane] of S.lanes.entries()){
  const old=B.lanes[i],def=LC.value[lane.key],row=R.rows.find(r=>r.lane===lane.key);
  ok(!!def&&!!row&&old.key===lane.key,lane.key+" same ordered lane");
  ok(lane.run_id===row.run_id&&lane.job_id===row.job_id&&lane.run_attempt===1,lane.key+" exact allocated run/job/attempt");
  ok(def.job===row.job_name&&def.workflow===row.workflow&&def.role===row.checkout_role,lane.key+" exact original name/workflow/role");
  const source=def.role==="merge"?S.source.merge.commit:(def.role==="head"||def.role==="head_and_base")?S.source.head.commit:null;
  ok(row.expected_checkout_source===source,lane.key+" actual checkout source role");
  ok(row.expected_base===(def.role==="head_and_base"?S.source.base.commit:null),lane.key+" expected base role");
  roles[def.role]=(roles[def.role]||0)+1;
  ok(lane.job_conclusion===null&&Object.values(lane.original_log).every(x=>x===null),lane.key+" terminal/log custody unfilled");
  ok(eq(lane.original_log,old.original_log)&&eq(lane.portable_png_members,old.portable_png_members),lane.key+" original log/PNG selectors preserved");
  ok(lane.artifacts.length===old.artifacts.length&&lane.artifacts.length===def.artifact_names.length,lane.key+" exact artifact slot count");
  for(const [j,a] of lane.artifacts.entries()){
   slots++;ok(a.name===def.artifact_names[j].replace("{source}",source).replace("{run}",String(lane.run_id)),lane.key+" artifact name "+j);
   ok(eq(a.bounds,old.artifacts[j].bounds)&&a.role===old.artifacts[j].role,lane.key+" unchanged bounds/role "+j);
   ok(["state","id","bytes","sha256"].every(k=>a[k]===null),lane.key+" unallocated artifact fields "+j);
  }
 }
 ok(slots===18,"eighteen fixed artifact slots");
 ok(eq(S.limits,B.limits)&&eq(S.limits,limits.value),"all limits exact");
 const fields=[];
 function diff(a,b,p){if(eq(a,b))return;if(a&&b&&typeof a==="object"&&typeof b==="object"&&Array.isArray(a)===Array.isArray(b)){for(const k of new Set([...Object.keys(a),...Object.keys(b)]))diff(a[k],b[k],p+(Array.isArray(a)?"["+k+"]":"."+k));}else fields.push(p);}
 diff(B,S,"spec");
 const allowed=/^spec\.(source\.(head|merge)\.(commit|tree)|case_inventory_review_blob|helper_branch|scope|lanes\[\d+\]\.(run_id|job_id|artifacts\[\d+\]\.name))$/;
 for(const f of fields)ok(allowed.test(f),"metadata-only spec delta "+f);
 for(const [role,commit] of Object.entries(input.actual_commits)){
  ok(commit.sha===S.source[role].commit&&commit.tree.sha===S.source[role].tree,"fresh actual "+role+" commit/tree");
 }
 ok(eq(input.actual_commits.merge.parents.map(x=>x.sha),[S.source.base.commit,S.source.head.commit]),"fresh ordered merge parents base/head");
 ok(eq(input.actual_commits.head.parents.map(x=>x.sha),["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"fresh head sole original parent");
 const tuples=input.actual_path_tuples;
 ok(Object.keys(C.value).length===50&&tuples.length===50,"fifty original source pins");
 for(const t of tuples)ok(t.type==="file"&&C.value[t.path]===t.sha,"fresh exact source path "+t.path);
 for(const q of ["cancel-in-progress: false","timeout-minutes: 120","retention-days: 90","compression-level: 0","persist-credentials: false"])ok(W.includes(q),"original wrapper "+q);
 for(const q of ['run["status"] == "completed"','run["event"] == "pull_request"','run["head_sha"] == head','job["status"] == "completed"'])ok(P.includes(q),"original metadata predicate "+q);
 ok(P.includes('and "/logs" not in path, "Forbidden API path"'),"original Actions log endpoint explicitly forbidden");
 return {schema:1,kind:"independent_static_final21_producer_preservation_peer",checks_passed:checks.length,checks,artifacts:["producer","workflow","specification"],indexed_spans:9,roles,artifact_slots:slots,source_pins:tuples.length,preserved_declarations:preserved,spec_changed_paths:fields,limitations:["Pure-text source comparison and fresh narrow source metadata only; no producer, replay, parser, native or original endpoint execution.","Paired decoder and future concrete helper tree/fill are separate.","ready=false does not allocate any original ZIP; root must retire this whole21 package if any overlapping original ZIP is separately allocated."]};
}
