(function () {
"use strict";
function verify(inputs,G){
 const checks=[]; function ok(name,value,details){checks.push({name,pass:!!value,...(details===undefined?{}:{details})});if(!value)throw Error("STATIC_PEER_FAILED: "+name);}
 function equal(a,b){return JSON.stringify(a)===JSON.stringify(b);}
 function pyObject(source,label){
  const a=source.indexOf(label+" = "); if(a<0)throw Error(label+" absent");let i=source.indexOf("{",a),end=i,depth=0,quote=null,escape=false;
  for(;end<source.length;end++){const c=source[end];if(quote){if(escape)escape=false;else if(c==="\\")escape=true;else if(c===quote)quote=null;}else if(c==='"'||c==="'")quote=c;else if(c==="{")depth++;else if(c==="}"&&--depth===0){end++;break;}}
  const raw=source.slice(i,end);let json="",q=null,esc=false;for(let k=0;k<raw.length;){const c=raw[k];if(q){json+=c;k++;if(esc)esc=false;else if(c==="\\")esc=true;else if(c===q)q=null;}else if(c==='"'){q=c;json+=c;k++;}else if(/[A-Za-z_]/.test(c)){let j=k+1;while(j<raw.length&&/[A-Za-z_]/.test(raw[j]))j++;const v=raw.slice(k,j);json+=({True:"true",False:"false",None:"null"})[v]||v;k=j;}else{json+=c;k++;}}return JSON.parse(json);
 }
 function definition(source,name,isClass=false){const re=new RegExp("^"+(isClass?"class ":"def ")+name+"\\b","m"),m=re.exec(source);if(!m)throw Error("missing "+name);let n=source.indexOf("\n",m.index)+1,end=source.length;while(n<source.length){let z=source.indexOf("\n",n);if(z<0)z=source.length;const line=source.slice(n,z);if(line.length&&line.trim().length&&!/^\s/.test(line)){end=n;break;}n=z+1;}return source.slice(m.index,end);}
 const d=JSON.parse(inputs.derivation);
 const reconstructed=[];
 for(const f of d.files){
  const base=inputs["base_"+f.name],current=inputs[f.name];ok(f.name+" base identity",equal(G.identity(base),f.before));ok(f.name+" candidate identity",equal(G.identity(current),f.after));
  let s=base;for(let i=0;i<f.edits.length;i++){const e=f.edits[i];ok(f.name+" indexed before "+i,s.slice(e.index,e.index+e.before.length)===e.before);s=s.slice(0,e.index)+e.after+s.slice(e.index+e.before.length);}ok(f.name+" full forward",s===current);
  for(let i=f.edits.length-1;i>=0;i--){const e=f.edits[i];ok(f.name+" indexed after "+i,s.slice(e.index,e.index+e.after.length)===e.after);s=s.slice(0,e.index)+e.before+s.slice(e.index+e.after.length);}ok(f.name+" full reverse",s===base);reconstructed.push({name:f.name,spans:f.edits.length,before:f.before,after:f.after});
 }
 ok("exact three artifact derivation",equal(reconstructed.map(x=>[x.name,x.spans]),[["producer",15],["workflow",10],["spec",1]]));
 const names=["require","unique","invalid_constant","decode","identity","write_json","read_bounded","api","git","source_proof","download_original","inspect_zip","check_originals","export_frames"];
 const shared=[];for(const name of names){const a=definition(inputs.base_producer,name),b=definition(inputs.producer,name);ok("complete inherited Python "+name,a===b);shared.push({name,...G.identity(b)});}const nr=definition(inputs.producer,"NoRedirect",true);ok("complete inherited NoRedirect",nr===definition(inputs.base_producer,"NoRedirect",true));shared.push({name:"NoRedirect",...G.identity(nr)});
 const spec=JSON.parse(inputs.spec),wf=inputs.workflow,prod=inputs.producer;
 ok("unlaunched ready false",spec.ready===false);
 const env=wf.match(/^        (\{"schema":1,"ready":false,.*\})$/m);ok("embedded spec found",!!env);ok("embedded complete spec",equal(JSON.parse(env[1]),spec));
 const a=wf.indexOf("          "+prod.split("\n")[0]),b=wf.indexOf("      - name: Retain complete original ZIP",a);ok("embedded source boundaries",a>=0&&b>a);
 const embedded=wf.slice(a,b).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n");ok("entire embedded Python exact",embedded===prod);
 const fixed=pyObject(prod,"FIXED"),expected={...spec};delete expected.ready;ok("full fixed spec equality",equal(fixed,expected));
 const canonical=pyObject(prod,"CANONICAL_SOURCES");ok("eighteen pinned sources",Object.keys(canonical).length===18);
 const c=inputs.actual_commit;ok("actual source commit",c.sha===spec.source_commit);ok("actual source tree",c.tree.sha===spec.source_tree);ok("actual sole ordered source parent",equal(c.parents.map(x=>x.sha),spec.source_parents));ok("source push role",spec.source_checkout_role==="diagnostic_push_head"&&spec.source_event==="push"&&spec.event_head===spec.source_commit&&spec.helper_parent===spec.source_commit);
 const sourceRows=[];for(const [path,sha] of Object.entries(canonical)){const value=inputs.source_texts[sha],id=G.identity(value);ok("whole source rehash "+path,id.git_blob===sha);const actual=inputs.actual_entries[path];ok("actual source path "+path,actual&&actual.path===path&&actual.sha===sha&&actual.type==="file");sourceRows.push({path,...id});}
 const terminal=JSON.parse(inputs.terminal),run=terminal.run,jobs=terminal.jobs.jobs,j=jobs.find(x=>x.id===spec.job_id);ok("single saved exact job",jobs.filter(x=>x.id===spec.job_id).length===1);
 for(const [key,value]of Object.entries({id:spec.run_id,head_sha:spec.source_commit,event:"push",head_branch:spec.source_branch,path:spec.source_workflow,run_attempt:1,status:"completed",conclusion:"failure"}))ok("saved run "+key,run[key]===value);
 for(const [key,value]of Object.entries({id:spec.job_id,run_id:spec.run_id,name:spec.job_name,status:"completed",conclusion:"failure"}))ok("saved job "+key,j[key]===value);
 for(const r of spec.required_job_steps){const rr=j.steps.filter(x=>x.number===r.number);ok("saved exact step "+r.number,rr.length===1&&Object.entries(r).every(([k,v])=>rr[0][k]===v));}
 const art=JSON.parse(inputs.artifact_metadata).artifacts.filter(x=>x.id===spec.artifact_id);ok("single saved exact artifact",art.length===1);
 for(const [key,value]of Object.entries({id:spec.artifact_id,name:spec.artifact_name,size_in_bytes:spec.artifact_bytes,digest:"sha256:"+spec.artifact_sha256,expired:false}))ok("saved artifact "+key,art[0][key]===value);
 for(const [key,value]of Object.entries({id:spec.run_id,head_sha:spec.source_commit,head_branch:spec.source_branch}))ok("saved artifact run "+key,art[0].workflow_run[key]===value);
 const loss=JSON.parse(inputs.log_failure);ok("permanently consumed original log",loss.original_requests===1&&loss.no_retry===true&&loss.no_alternate_original===true&&loss.original_body_saved===false&&loss.run_id===spec.run_id&&loss.job_id===spec.job_id&&loss.consumed===spec.original_full_job_log.consumed_receipt_blob);
 ok("no invented log original",spec.original_full_job_log.state==="retrieval_failed"&&spec.original_full_job_log.git_blob===null&&spec.original_full_job_log.endpoint_consumed===true&&spec.original_full_job_log.retry_allowed===false);
 const selectedText=prod.slice(prod.indexOf("SELECTED = ("),prod.indexOf("\ndef export_frames"));
 const rows=[...selectedText.matchAll(/^\s*\("([^"]+)", "([^"]+)", (\d+), "([^"]+)", "([^"]+)"\),$/gm)].map(m=>({name:m[1],output:m[2],limit:Number(m[3]),role:m[4],content_kind:m[5]}));
 const expectedNames=["full-native.xml","source.json","full-landmark-async-readiness.json","full-cold_signal-async-readiness.json","full-landmark-failure-observation.json","without-society.xml","without-society-landmark-async-readiness.json","without-society-cold_signal-async-readiness.json","without-society-landmark-failure-observation.json","full-terrain-cost.json","full-coarse-survey-cost.json","without-society-terrain-cost.json","without-society-coarse-survey-cost.json","full-weapon-funds-observations.log","without-society-weapon-funds-observations.log","weapon-funds-retention.json"];
 ok("all sixteen exact whole selectors",equal(rows.map(x=>x.name),expectedNames));ok("selectors unique",new Set(rows.map(x=>x.name)).size===16&&new Set(rows.map(x=>x.output)).size===16);
 const async=inputs.source_texts["59d7a30842d3322d06ce0ea763815a80081d99d2"],landmark=inputs.source_texts["76945f869378d096109fae6f1a0b21c89fe42b10"],originalWf=inputs.source_texts["b4ebbb4fcbd658996ecc7475de16a2426f205538"];
 for(const text of ['case "gametest-world" -> "full";','case "gametest-without-society" -> "without-society";','cwd.getParent().resolve("modern-native-evidence")','profile+"-"+scope.kind+"-async-readiness.json"',"bytes.length>32768"])ok("actual async writer "+text,async.includes(text));
 for(const text of ['MAX_BYTES = 128 * 1024','profile + "-landmark-failure-observation.json"','cwd.getParent().resolve("modern-native-evidence")'])ok("actual landmark writer "+text,landmark.includes(text));
 for(const r of rows){if(r.name.includes("async-readiness"))ok(r.name+" writer cap",r.limit===32768);else if(r.name.includes("landmark-failure"))ok(r.name+" writer cap",r.limit===131072);}
 for(const name of ["full-native.xml","without-society.xml","source.json","terrain-cost.json","coarse-survey-cost.json","weapon-funds-observations.log","weapon-funds-retention.json"])ok("canonical collector output "+name,originalWf.includes(name));
 ok("whole-directory original upload",originalWf.includes("path: addon/build/modern-native-evidence/"));
 for(const literal of ["MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024","PORTABLE_TOTAL = 4 << 20"])ok("unchanged cap "+literal,prod.includes(literal)&&inputs.base_producer.includes(literal));
 ok("one fixed original ZIP call in main",(definition(prod,"main").match(/download_original\(/g)||[]).length===1);
 for(const literal of ['gzip.compress(raw, compresslevel=9, mtime=0)','require(gzip.decompress(payload) == raw','check_originals(destination, members)','require(source_proof() == source_rows','"native_acceptance_granted": False','"strict_replay": {"status": "not_requested"','"unselected_regular_members":'])ok("whole custody semantics "+literal,prod.includes(literal));
 for(const literal of ["if: always()","retention-days: 90","persist-credentials: false","contents: read","actions: read"])ok("wrapper safety/custody "+literal,wf.includes(literal));
 return {schema:1,kind:"independent_d216_modern_reader_static_proof",checks_passed:checks.length,checks,reconstructed,shared_complete_definitions:shared,canonical_source_whole_rehashes:sourceRows,selected_original_paths:rows,limits:["Static text/hash preservation and saved metadata binding only. No Python/decoder factory/native execution or original endpoint.","Saved job metadata lacks some direct job endpoint fields; the hosted producer separately requires head_sha and run_attempt from its fresh direct job API.","No original archive presence, failure case, cause, diagnostic content or native acceptance is asserted."]};
}
return {verify};
})()