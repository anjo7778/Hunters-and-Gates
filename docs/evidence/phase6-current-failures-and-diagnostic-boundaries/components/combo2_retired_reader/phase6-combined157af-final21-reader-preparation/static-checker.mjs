function auditCombined157afFinal21(inputs,bodies,G){
 "use strict";
 const checks=[],need=(ok,label)=>{checks.push({label,pass:!!ok});if(!ok)throw new Error("STATIC_CHECK_FAILED: "+label);};
 const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b),get=id=>{const s=bodies[id.git_blob];need(typeof s==="string","complete body "+id.git_blob);need(same(G.identity(s),id),"full UTF-8 identity "+id.git_blob);return s;};
 const unique=(s,a,b,label)=>{const i=s.indexOf(a);need(i>=0&&s.indexOf(a,i+1)<0,label+" exact one span");return s.slice(0,i)+b+s.slice(i+a.length);};
 const src={};for(const[k,v]of Object.entries(inputs.artifacts))src[k]={before:get(v.before),after:get(v.after)};
 const derivation=JSON.parse(get(inputs.derivation)),patch=get(inputs.patch),binding=JSON.parse(get(inputs.source_binding)),registry=JSON.parse(get(inputs.registry)),registeredSource=JSON.parse(get(inputs.original_source_binding));
 const caseReview=JSON.parse(get(inputs.case_inventory)),launchReview=JSON.parse(get(inputs.launch_inventory)),spacing=JSON.parse(get(inputs.spacing_delta)),caseInputs=JSON.parse(get(inputs.case_source_inputs));
 need(derivation.artifacts.length===4,"four artifact full derivation");
 const expectedEdits={producer:1,workflow:7,specification:1,parser:3};
 for(const a of derivation.artifacts){
  need(same(a.before,inputs.artifacts[a.key].before)&&same(a.after,inputs.artifacts[a.key].after),"derivation identities "+a.key);
  need(a.edits.length===expectedEdits[a.key],"bounded exact edit count "+a.key);
  let t=src[a.key].before;
  for(const e of a.edits){need(t.slice(e.offset_utf16,e.offset_utf16+e.before.length)===e.before,"forward indexed span "+a.key+"/"+e.index);t=t.slice(0,e.offset_utf16)+e.after+t.slice(e.offset_utf16+e.before.length);}
  need(t===src[a.key].after,"whole indexed forward "+a.key);
  for(const e of a.edits.slice().reverse()){need(t.slice(e.offset_utf16,e.offset_utf16+e.after.length)===e.after,"reverse indexed span "+a.key+"/"+e.index);t=t.slice(0,e.offset_utf16)+e.before+t.slice(e.offset_utf16+e.after.length);}
  need(t===src[a.key].before,"whole indexed reverse "+a.key);
 }
 function parsePatch(text){
  need(text.endsWith("\n"),"patch final LF");const lines=text.slice(0,-1).split("\n"),files=[];let i=0;
  while(i<lines.length){need(lines[i].startsWith("--- a/"),"patch before header");const path=lines[i++].slice(6);need(lines[i++]==="+++ b/"+path,"patch paired path");
   const h=[];while(i<lines.length&&lines[i].startsWith("@@ ")){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i++]);need(!!m,"full hunk header");
    const x={oldStart:+m[1],oldCount:+m[2],newStart:+m[3],newCount:+m[4],lines:[]};let old=0,now=0;
    while(old<x.oldCount||now<x.newCount){const l=lines[i++];need(typeof l==="string"&&" +-".includes(l[0]),"hunk line prefix");x.lines.push(l);if(l[0]!=="+")old++;if(l[0]!=="-")now++;need(old<=x.oldCount&&now<=x.newCount,"hunk complete accounting");}h.push(x);
   }files.push({path,hunks:h});
  }return files;
 }
 function applyPatch(text,file,reverse){
  need(text.endsWith("\n"),"source final LF "+file.path);const a=text.slice(0,-1).split("\n"),out=[];let at=0;
  for(const h of file.hunks){const start=(reverse?h.newStart:h.oldStart)-1;need(start>=at,"hunk ordering "+file.path);out.push(...a.slice(at,start));at=start;
   for(const line of h.lines){let tag=line[0];if(reverse)tag=tag==="+"?"-":tag==="-"?"+":tag;const body=line.slice(1);if(tag!="+"){need(a[at]===body,"literal hunk context "+file.path+":"+at);at++;}if(tag!=="-")out.push(body);}
  }out.push(...a.slice(at));return out.join("\n")+"\n";
 }
 const patches=parsePatch(patch);need(patches.length===4,"four complete unified files");
 for(const a of derivation.artifacts){const p=patches.find(x=>x.path===a.path);need(!!p,"unified path "+a.key);need(applyPatch(src[a.key].before,p,false)===src[a.key].after,"whole unified forward "+a.key);need(applyPatch(src[a.key].after,p,true)===src[a.key].before,"whole unified reverse "+a.key);}
 const oldBranch="diagnostic/phase6-final21-evidence-reader-20261204",branch="diagnostic/phase6-combined157af-final21-originals-20261205";
 need(inputs.expected_helper.branch===branch&&inputs.expected_helper.path===".github/workflows/phase6-combined157af-final21-originals.yml","new helper exact path and branch");
 need(unique(src.producer.before,'"'+oldBranch+'"','"'+branch+'"',"producer branch")===src.producer.after,"producer sole literal change no operation change");
 let expectedParser=src.parser.before;
 const oldWriter=inputs.artifacts.producer.before.git_blob,newWriter=inputs.artifacts.producer.after.git_blob;
 expectedParser=unique(expectedParser," * Writer "+oldWriter+"; export_frames parent1352beef unchanged."," * Writer "+newWriter+"; export_frames parent1352beef unchanged.","parser provenance");
 expectedParser=unique(expectedParser,'  const WRITER_SCRIPT="'+oldWriter+'";','  const WRITER_SCRIPT="'+newWriter+'";',"parser writer identity");
 expectedParser=unique(expectedParser,'spec.helper_branch==="'+oldBranch+'"','spec.helper_branch==="'+branch+'"',"parser strict branch comparison");
 need(expectedParser===src.parser.after,"parser only three fixed literals and no executable operation change");
 function pyJson(s,name){const marker=name+" = json.loads(r'''",i=s.indexOf(marker);need(i>=0&&s.indexOf(marker,i+1)<0,"Python JSON constant "+name);const a=i+marker.length,b=s.indexOf("''')",a);need(b>a,"complete Python JSON end "+name);return JSON.parse(s.slice(a,b));}
 const canonical=pyJson(src.producer.after,"CANONICAL"),lanes=pyJson(src.producer.after,"LANES"),limits=pyJson(src.producer.after,"LIMITS");
 for(const name of ["CANONICAL","LANES","LIMITS"])need(same(pyJson(src.producer.before,name),pyJson(src.producer.after,name)),"complete unchanged producer constant "+name);
 const parserLaneLine=src.parser.after.split("\n").find(x=>x.startsWith("  const LANES="));
 const parserLanes=JSON.parse(parserLaneLine.slice("  const LANES=".length,-1));need(same(lanes,parserLanes),"full paired lane definitions and PNG candidates");
 const spec=JSON.parse(src.specification.after),oldSpec=JSON.parse(src.specification.before),head="157af49f3f8073843c6bb5a89d70df3dc34ec2a5",merge="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f",base="86bfb6838065cc5703cf5fb989d1bc70b76e7c15",tree="ca4794a21569a009b603cb62645822dd3f20840b";
 need(spec.ready===false&&spec.schema===1&&spec.repository==="anjo7778/Hunters-and-Gates"&&spec.pull_request===206,"fixed unready repository/PR");
 need(spec.head_branch===oldSpec.head_branch&&spec.head_branch==="integration/phase6-native-closeout-20261204"&&spec.base_branch==="main"&&spec.helper_branch===branch,"head branch preserved new helper isolated");
 need(spec.case_inventory_review_blob===inputs.case_inventory.git_blob,"fresh exact source case review");
 need(spec.source.head.commit===head&&spec.source.merge.commit===merge&&spec.source.base.commit===base&&spec.source.head.tree===tree&&spec.source.merge.tree===tree,"exact current head/merge/base roles");
 need(spec.require_merge_tree_equals_head===true,"equal-tree requirement unchanged");
 need(same(binding.source.merge.parents.map(x=>x.sha),[base,head]),"fresh actual merge ordered parents");
 need(same(binding.source.head.parents.map(x=>x.sha),["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"]),"fresh actual head sole parent");
 for(const role of ["head","merge","base"])need(binding.source[role].sha===spec.source[role].commit&&binding.source[role].tree.sha===spec.source[role].tree,"fresh actual commit/tree "+role);
 need(registry.head===head&&registry.test_merge===merge&&registry.base===base&&registry.tree===tree,"exact new allocation source");
 need(registeredSource.head===head&&registeredSource.test_merge===merge&&registeredSource.base===base&&registeredSource.head_and_merge_tree===tree,"root source binding exact");
 need(same(registeredSource.ordered_test_merge_parents,[base,head])&&registeredSource.run_events_all_pull_request===true&&registeredSource.attempts_all1===true,"root source/event roles");
 need(caseReview.candidate.commit===head&&caseReview.candidate.tree===tree&&caseReview.status==="clear_static_source_inventory","current case inventory candidate clear");
 need(caseReview.native_acceptance_granted===false&&caseReview.ready===false,"case review grants no native acceptance");
 need(caseReview.static_validation.checks===662&&caseReview.static_validation.new_registered_testcases===0,"fresh 662-check unchanged registration decision");
 need(caseInputs.observed_candidate.commit===head&&caseInputs.observed_candidate.tree===tree,"exact same immutable source path inputs");
 need(same(caseReview.expected_original_XML_records.map(x=>x.expected_records),[951,1011,595,1111,681,1052,5,1]),"unchanged expected raw XML record counts");
 need(caseReview.expected_original_XML_records.every(x=>x.actual_new_qualification_records===null&&x.actual_failures_errors_skips_disabled===null),"no fabricated actual XML result");
 const normalizedLaunch=JSON.stringify(launchReview).replace("exactly157af49","exactly 157af49").replace("with treeca479","with tree ca479");need(normalizedLaunch===JSON.stringify(caseReview),"launch inventory differs only two recorded prose spaces");
 need(inputs.spacing_delta.git_blob==="32dc2db3beff9da745e8911ed792ee150ab00620"&&spacing!==null,"exact immutable readability delta retained");
 const roles={},runs=new Set(),jobs=new Set(),runGroups={},artifactNames=[];
 const restored=JSON.parse(JSON.stringify(spec));restored.source=oldSpec.source;restored.case_inventory_review_blob=oldSpec.case_inventory_review_blob;restored.helper_branch=oldSpec.helper_branch;restored.scope=oldSpec.scope;
 need(spec.lanes.length===21&&Object.keys(lanes).length===21&&registry.rows.length===21,"exact21 lanes");
 for(let i=0;i<spec.lanes.length;i++){
  const l=spec.lanes[i],old=oldSpec.lanes[i],r=registry.rows.find(x=>x.lane===l.key),d=lanes[l.key];
  need(l.key===old.key&&!!r&&!!d,"ordered lane identity "+l.key);need(l.run_id===r.run_id&&l.job_id===r.job_id&&l.run_attempt===1,"actual registry ID tuple "+l.key);
  need(l.job_conclusion===null&&Object.values(l.original_log).every(v=>v===null),"pending terminal/log custody "+l.key);
  need(!jobs.has(l.job_id),"distinct new job "+l.key);jobs.add(l.job_id);runs.add(l.run_id);runGroups[l.run_id]=(runGroups[l.run_id]||0)+1;
  need(d.job===r.job_name&&d.workflow===r.workflow&&d.role===r.checkout_role,"canonical workflow/name/checkout role "+l.key);roles[d.role]=(roles[d.role]||0)+1;
  need(same(l.portable_png_members,old.portable_png_members)&&same(l.portable_png_members,d.png_candidates),"unchanged PNG selectors "+l.key);need(l.artifacts.length===old.artifacts.length&&l.artifacts.length===r.artifact_names.length,"unchanged artifact slots "+l.key);
  l.artifacts.forEach((a,k)=>{
   need(a.role===old.artifacts[k].role&&same(a.bounds,old.artifacts[k].bounds),"unchanged exact per-artifact custody bounds "+l.key+"/"+k);need(a.name===r.artifact_names[k],"new expected artifact name "+l.key+"/"+k);
   need(["state","id","bytes","sha256"].every(n=>a[n]===null),"pending artifact identity/state "+l.key+"/"+k);
   const execution=d.role==="merge"?merge:d.role==="head"||d.role==="head_and_base"?head:null;need(a.name===d.artifact_names[k].replace("{source}",execution).replace("{run}",String(l.run_id)),"exact role-derived artifact name "+l.key+"/"+k);artifactNames.push(a.name);restored.lanes[i].artifacts[k].name=old.artifacts[k].name;
  });
  restored.lanes[i].run_id=old.run_id;restored.lanes[i].run_attempt=old.run_attempt;restored.lanes[i].job_id=old.job_id;
 }
 need(runs.size===8&&jobs.size===21&&artifactNames.length===18,"eight runs21 jobs18 artifact slots");need(same(roles,{merge:15,head:4,head_and_base:1,no_checkout:1}),"all original source-role cardinalities");need(Object.values(runGroups).sort((a,b)=>a-b).join(",")==="1,1,1,1,1,2,2,12","canonical eight-run grouping");
 need(same(restored,oldSpec),"whole spec only exact source/registry/case/scope metadata");need(same(spec.limits,oldSpec.limits)&&same(spec.limits,limits),"all processing/export limits exact");
 need(inputs.expected_helper.ready===false&&binding.expected_new_helper.ready===false,"helper unready");for(const k of ["commit","tree","run_id","job_id","attempt","artifact_allocations","original_log_allocation"])need(binding.expected_new_helper[k]===null,"unallocated helper field "+k);need(binding.expected_new_helper.sole_parent===head,"sole new helper parent");
 need(Object.keys(canonical).length===50&&inputs.canonical.length===50,"all50 canonical pins");let canonicalBytes=0,workflowCount=0;
 for(const row of inputs.canonical){
  const t=get({size_bytes:row.size_bytes,sha256:row.sha256,git_blob:row.git_blob});need(canonical[row.path]===row.git_blob,"producer canonical pin "+row.path);
  const selected=caseInputs.actual_selected_candidate_tuples.filter(x=>x.path===row.path);need(selected.length===1&&selected[0].sha===row.git_blob,"actual immutable head path "+row.path);
  const b=binding.actual_path_bindings.filter(x=>x.path===row.path);need(b.length===1&&b[0].sha===row.git_blob&&b[0].actual===row.git_blob&&b[0].match===true,"matching body/path binding "+row.path);
  canonicalBytes+=row.size_bytes;if(row.path.startsWith(".github/workflows/")){workflowCount++;need(!t.includes("nativeAsyncReadinessObservation=true")&&!t.includes("nativeMovementObservation=true")&&!t.includes("npcCoreTargetAssignments=true"),"no diagnostic opt-in added to canonical workflow "+row.path);}
 }
 need(workflowCount===12&&canonicalBytes===1130870,"twelve complete canonical workflow bodies and full source closure size");
 function pyDefs(s){const lines=s.split("\n"),found={};for(let i=0;i<lines.length;i++){const m=/^def ([A-Za-z_]\w*)\(/.exec(lines[i]);if(m){let j=i+1;while(j<lines.length&&(lines[j]===""||/^[ \t#]/.test(lines[j])))j++;found[m[1]]=lines.slice(i,j).join("\n");}}return found;}
 const p0=pyDefs(src.producer.before),p1=pyDefs(src.producer.after);need(same(Object.keys(p0),Object.keys(p1)),"same complete Python function set");let unchangedPython=0;
 for(const n of Object.keys(p0)){if(n==="validate_spec")need(unique(p0[n],'"'+oldBranch+'"','"'+branch+'"',"validate_spec branch")===p1[n],"complete validate_spec sole literal retarget");else{need(p0[n]===p1[n],"complete unchanged Python function "+n);unchangedPython++;}}
 function jsSections(s){const starts=[...s.matchAll(/^ {0,2}function ([A-Za-z_]\w*)\(/gm)],out={};for(let i=0;i<starts.length;i++){let end=i+1<starts.length?starts[i+1].index:s.length;const after=s.slice(starts[i].index,end),decl=after.search(/\n  const [A-Z_]/);if(decl>=0)end=starts[i].index+decl+1;out[starts[i][1]]=s.slice(starts[i].index,end);}return out;}
 const j0=jsSections(src.parser.before),j1=jsSections(src.parser.after);need(same(Object.keys(j0),Object.keys(j1)),"same complete parser function-section set");let unchangedJS=0;
 for(const n of Object.keys(j0)){if(n==="validateExpected")need(unique(j0[n],'spec.helper_branch==="'+oldBranch+'"','spec.helper_branch==="'+branch+'"',"validateExpected branch")===j1[n],"complete parser expected validation sole literal");else{need(j0[n]===j1[n],"complete unchanged parser function section "+n);unchangedJS++;}}
 for(const name of ["source_proof","original_metadata","artifact_metadata","download_original","inspect_zip","check_originals","replay_worker","original_log","run_replay","inspect_lane","export_frames","main"])need(p0[name]===p1[name],"critical full processing preservation "+name);
 need(src.parser.before.slice(src.parser.before.indexOf("  function classify("))===src.parser.after.slice(src.parser.after.indexOf("  function classify(")),"full classify-through-footer parser suffix exact");
 const env=src.workflow.after.split("\n").filter(l=>l.startsWith('        {"schema":1,'));need(env.length===1,"sole embedded spec scalar");need(same(JSON.parse(env[0].slice(8)),spec),"whole compact/pretty spec JSON identical");
 function embedded(s){const a=s.indexOf('          """Read-only inspection of fixed original Phase6'),b=s.indexOf("      - name: Preserve complete original ZIP custody and inspection receipts\n",a);need(a>=0&&b>a,"exact embedded Python boundary");const block=s.slice(a,b).split("\n").map(l=>l.startsWith("          ")?l.slice(10):l).join("\n");need(block.endsWith("\n\n"),"unchanged workflow separator LF");return block.slice(0,-1);}
 need(embedded(src.workflow.before)===src.producer.before&&embedded(src.workflow.after)===src.producer.after,"complete embedded original and new producers exact");
 const oldEnv=src.workflow.before.split("\n").find(l=>l.startsWith('        {"schema":1,'));let restoredWF=src.workflow.after;
 const metadata=[
 ["name: Phase 6 combined157af final21 original evidence inspection","name: Phase 6 fixed final21 original evidence inspection"],
 ["# UNLAUNCHED ready=false: source/run/job IDs are fixed; terminal/artifact/log custody remains pending.","# UNLAUNCHED TEMPLATE: actual source/run/job/artifact/log identities remain null."],
 ["    branches: ['"+branch+"']","    branches: ['"+oldBranch+"']"],
 ["  group: phase6-combined157af-final21-original-inspection-${{ github.ref }}","  group: phase6-final21-original-inspection-${{ github.ref }}"],
 ["    if: github.event_name == 'push' && github.ref == 'refs/heads/"+branch+"'","    if: github.event_name == 'push' && github.ref == 'refs/heads/"+oldBranch+"'"],
 [env[0],oldEnv],['              require(spec.get("helper_branch") == "'+branch+'",','              require(spec.get("helper_branch") == "'+oldBranch+'",']];
 for(const[a,b]of metadata)restoredWF=unique(restoredWF,a,b,"workflow exact allowed metadata reversal");need(restoredWF===src.workflow.before,"whole workflow has no other delta");
 for(const marker of ["timeout-minutes: 120","retention-days: 90","compression-level: 0","cancel-in-progress: false","actions/setup-python@ece7cb06caefa5fff74198d8649806c4678c61a1","actions/checkout@d23441a48e516b6c34aea4fa41551a30e30af803","actions/upload-artifact@b7c566a772e6b6bfb58ed0dc250532a479d7789f"])need(src.workflow.after.includes(marker),"unchanged workflow bound/pin "+marker);
 return {schema:1,kind:"combined157af_final21_reader_pure_text_static_proof",passed:true,checks:checks.length,details:checks,summary:{artifacts:4,indexed_spans:12,unified_hunks:patches.reduce((n,x)=>n+x.hunks.length,0),complete_unchanged_Python_functions:unchangedPython,complete_unchanged_JS_function_sections:unchangedJS,canonical_complete_bodies:50,canonical_body_bytes:canonicalBytes,canonical_workflow_bodies:12,actual_new_runs:8,actual_new_jobs:21,artifact_slots:18,ready:false,helper_commit:null,helper_run:null,artifact_budget:null,original_log_budget:null},scope:["Pure text/hash/JSON metadata checks only. No reader, parser factory, replay, native, original endpoint or ref action.","The complete compact workflow JSON and pretty standalone specification are semantically identical; formatting is intentionally different. The unchanged extra LF between the embedded Python body and following workflow step is excluded from the producer body comparison.","Current source case review and root's complete head/merge composition evidence are distinct from actual completed qualification results, which remain pending in this spec."]};
}
