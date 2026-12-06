(function checkRf1ConditionalPair(B,G,M){
"use strict";
let checks=0;const groups={};const evidence={};
function ok(v,g,m){checks++;groups[g]=(groups[g]||0)+1;if(!v)throw Error(g+": "+m);}
function stable(x){if(Array.isArray(x))return x.map(stable);if(x&&typeof x==="object")return Object.fromEntries(Object.keys(x).sort().map(k=>[k,stable(x[k])]));return x;}
function same(a,b){return JSON.stringify(stable(a))===JSON.stringify(stable(b));}
function id(t){return G.identity(t);}
function one(t,s,g){ok(t.indexOf(s)>=0&&t.indexOf(s)===t.lastIndexOf(s),g,"unique "+s.slice(0,70));return t.indexOf(s);}
function pyDict(t,name){
 const start=one(t,name+" = {\n","copies")+name.length+3,end=t.indexOf("\n}",start);
 ok(end>start,"copies",name+" end");const raw=t.slice(start,end+2), out={};
 const lines=raw.slice(2,-2).split("\n").filter(x=>x.trim());
 for(const line of lines){const m=/^    ("(?:[^"\\]|\\.)+"): (.*?)(?:,)?$/.exec(line);ok(!!m,"copies",name+" scalar line");const key=JSON.parse(m[1]);ok(!Object.prototype.hasOwnProperty.call(out,key),"copies",name+" duplicate");let tok=m[2];if(tok.endsWith(","))tok=tok.slice(0,-1);let v;
 if(tok==="None")v=null;else if(tok==="True")v=true;else if(tok==="False")v=false;else if(/^"(?:[^"\\]|\\.)*"$/.test(tok))v=JSON.parse(tok);else{ok(/^-?(0|[1-9][0-9]*)$/.test(tok),"copies",name+" numeric syntax");v=Number(tok);ok(Number.isSafeInteger(v),"copies",name+" exact int");}out[key]=v;}
 return out;
}
function jsJson(t,name){const m=new RegExp("^const "+name+"=(.*);$","m").exec(t);ok(!!m,"copies",name+" literal");return JSON.parse(m[1]);}
function replay(start,edits,reverse,g){
 let text=start;const es=reverse?[...edits].reverse():edits;
 for(const e of es){const before=reverse?e.after:e.before,after=reverse?e.before:e.after;ok(Number.isInteger(e.at)&&e.at>=0&&text.slice(e.at,e.at+before.length)===before,g,e.label);text=text.slice(0,e.at)+after+text.slice(e.at+before.length);}
 return text;
}
for(const [k,v]of Object.entries(M.inputs)){ok(typeof B[k]==="string","identity",k+" supplied");ok(same(id(B[k]),v),"identity",k+" whole identity");}
const D=JSON.parse(B.derivation),R=JSON.parse(B.registration_delta),binding=JSON.parse(B.binding),contract=JSON.parse(B.contract),reg=JSON.parse(B.registration),union=JSON.parse(B.source_union),peer=JSON.parse(B.composition_peer);
ok(D.files.length===4&&R.files.length===4,"indexed","four roles");
const expectedRoles=["producer","workflow","spec","decoder"];ok(same(D.files.map(x=>x.role),expectedRoles)&&same(R.files.map(x=>x.role),expectedRoles),"indexed","role order");
const spanRows=[];
for(const f of D.files){ok(same(id(B["base_"+f.role]),f.before)&&same(id(B[f.role]),f.after),"indexed",f.role+" endpoints");ok(replay(B["base_"+f.role],f.edits,false,"indexed")===B[f.role],"indexed",f.role+" complete forward");ok(replay(B[f.role],f.edits,true,"indexed")===B["base_"+f.role],"indexed",f.role+" complete reverse");spanRows.push({role:f.role,spans:f.edits.length});}
ok(same(spanRows.map(x=>x.spans),[6,7,1,3]),"indexed","17 spans");
const registrationRows=[];
for(const f of R.files){const before=replay(B[f.role],f.edits,true,"registration_delta");ok(same(id(before),f.before)&&same(id(B[f.role]),f.after),"registration_delta",f.role+" endpoints");ok(replay(before,f.edits,false,"registration_delta")===B[f.role],"registration_delta",f.role+" complete forward");registrationRows.push({role:f.role,spans:f.edits.length,reconstructed_initial:id(before)});}
ok(same(registrationRows.map(x=>x.spans),[4,6,3,1]),"registration_delta","14 spans");
function lines(s){return s.match(/[^\n]*\n|[^\n]+$/g)||[];}
const pl=lines(B.patch),patchFiles=[];let i=0;
while(i<pl.length){const a=/^--- a\/(.+)\n$/.exec(pl[i++]);ok(!!a,"unified","old header");const z=/^\+\+\+ b\/(.+)\n$/.exec(pl[i++]);ok(!!z&&z[1]===a[1],"unified","new header");const hunks=[];
 while(i<pl.length&&!pl[i].startsWith("--- a/")){const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)\n$/.exec(pl[i++]);ok(!!m,"unified","hunk header");const old=[],fresh=[];while(i<pl.length&&!pl[i].startsWith("@@ ")&&!pl[i].startsWith("--- a/")){const l=pl[i++];ok([" ","+","-"].includes(l[0]),"unified","hunk row prefix");if(l[0]!=="+" )old.push(l.slice(1));if(l[0]!=="-")fresh.push(l.slice(1));}
 const h={oldStart:Number(m[1]),oldCount:m[2]===undefined?1:Number(m[2]),newStart:Number(m[3]),newCount:m[4]===undefined?1:Number(m[4]),old,fresh};ok(h.old.length===h.oldCount&&h.fresh.length===h.newCount,"unified","declared line counts");hunks.push(h);}
 patchFiles.push({path:a[1],hunks});
}
function patchApply(text,hunks,reverse){const ls=lines(text),out=[];let pos=0;for(const h of hunks){const count=reverse?h.newCount:h.oldCount,start=(reverse?h.newStart:h.oldStart)-(count===0?0:1),want=reverse?h.fresh:h.old,put=reverse?h.old:h.fresh;ok(start>=pos&&ls.slice(start,start+want.length).join("")===want.join(""),"unified","exact hunk range");out.push(...ls.slice(pos,start),...put);pos=start+want.length;}out.push(...ls.slice(pos));return out.join("");}
ok(patchFiles.length===4,"unified","four complete files");const patchRows=[];
for(const f of D.files){const pf=patchFiles.find(x=>x.path===f.path);ok(!!pf,"unified",f.role+" path");ok(patchApply(B["base_"+f.role],pf.hunks,false)===B[f.role],"unified",f.role+" forward");ok(patchApply(B[f.role],pf.hunks,true)===B["base_"+f.role],"unified",f.role+" reverse");patchRows.push({role:f.role,hunks:pf.hunks.length});}
ok(patchRows.reduce((s,x)=>s+x.hunks,0)===16,"unified","16 hunks");
const spec=JSON.parse(B.spec),fixed=pyDict(B.producer,"FIXED"),pythonPins=pyDict(B.producer,"CANONICAL_SOURCES"),canonical=jsJson(B.decoder,"CANONICAL"),oldCanonical=jsJson(B.base_decoder,"CANONICAL");
ok(Object.keys(fixed).length===25,"copies","all25 FIXED fields");
const typedFields=[];
for(const[k,v]of Object.entries(fixed)){ok(Object.prototype.hasOwnProperty.call(spec,k)&&v===spec[k]&&(v===null?"null":typeof v)===(spec[k]===null?"null":typeof spec[k]),"copies","FIXED exact value/type "+k);typedFields.push({key:k,python_type:v===null?"NoneType":typeof v==="boolean"?"bool":typeof v==="number"?"int":"str",value:v});}
ok(same(jsJson(B.decoder,"FIXED_SPEC"),spec),"copies","complete decoder spec");
const env=/^      TERMINAL_SPEC_JSON: >-\n        (.*)\n/m.exec(B.workflow);ok(!!env&&same(JSON.parse(env[1]),spec),"copies","complete embedded spec");
const embed=B.producer.split("\n").slice(0,-1).map(l=>"          "+l).join("\n")+"\n";ok(B.producer.endsWith("\n"),"copies","producer finalLF");const ep=one(B.workflow,embed,"copies");ok(B.workflow.slice(ep+embed.length).startsWith("      - name: Retain complete original journey ZIP"),"copies","whole embedded producer boundary");
const suffix=B.decoder.slice(one(B.decoder,"const SELECTED=","transport"));const oldSuffix=B.base_decoder.slice(one(B.base_decoder,"const SELECTED=","transport"));
ok(suffix===oldSuffix&&id(suffix).size_bytes===24192,"transport","full24192 SELECTED through footer exact");evidence.decoder_suffix=id(suffix);
const limitLine=B.decoder.split("\n").find(l=>l.startsWith("const LIMITS="));ok(limitLine===B.base_decoder.split("\n").find(l=>l.startsWith("const LIMITS=")),"transport","all decoder limits exact");
const validation=B.producer.slice(one(B.producer,"def validate_spec():","transport"),B.producer.indexOf("\ndef git("));
ok(validation===B.base_producer.slice(B.base_producer.indexOf("def validate_spec():"),B.base_producer.indexOf("\ndef git(")),"transport","complete validation exact");evidence.python_validation=id(validation);
const stableGuards=[
'r.original_job_conclusion==="failure"',
'scope.original_job==="failure"',
'r.kind==="original_failed_journey_movement_chunk_report_custody_only"',
'kind:"verified_original_failed_journey_movement_report_transport"',
'parsed.kind==="verified_original_failed_journey_movement_report_transport"',
'summary.failure_status_matches===(report.status==="failed")',
's.ready===true&&same(s,{...FIXED_SPEC,ready:true})'
];for(const s of stableGuards)ok(B.decoder.includes(s),"future_outcome",s);
ok(spec.ready===false&&contract.ready===false&&contract.selected===false,"pending","all preparation gates false");
const pending=["run_conclusion","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256","original_full_job_log","terminal_metadata_blob","artifact_metadata_blob"];
for(const k of pending)ok(spec[k]===null,"pending",k+" remains null");
ok(B.workflow.includes("for key in ('run_id', 'run_attempt', 'job_id', 'artifact_id', 'artifact_bytes'):")&&B.workflow.includes("assert type(spec.get(key)) is int and spec[key] > 0")&&B.workflow.includes("assert isinstance(spec.get('artifact_sha256'), str)"),"pending","readyonly cannot satisfy positive artifact guards");
ok(!B.workflow.includes("\n    if: false")&&!B.workflow.includes("\n    if: true"),"pending","no inherited job-if toggle");
ok(reg.source.commit===spec.source_commit&&reg.source.tree===spec.source_tree&&same(reg.source.ordered_parents,[spec.source_parent])&&reg.source.branch===spec.source_branch&&reg.source.workflow===spec.source_workflow,"registration","exact source");
ok(reg.run.id===spec.run_id&&reg.run.run_attempt===spec.run_attempt&&reg.run.head_sha===spec.event_head&&reg.run.event===spec.source_event&&reg.run.path===spec.source_workflow&&reg.run.head_branch===spec.source_branch,"registration","exact run");
const jobs=reg.jobs.jobs.filter(j=>j.id===spec.job_id);ok(jobs.length===1,"registration","one exact job");const job=jobs[0];ok(job.name===spec.job_name&&job.run_id===spec.run_id&&job.run_attempt===spec.run_attempt&&job.head_sha===spec.event_head,"registration","exact job");
ok(spec.source_commit===spec.event_head&&spec.source_commit===spec.helper_parent&&spec.source_role==="push_head"&&spec.run_terminal_required===true,"registration","push and helper roles");
ok(same(id(B.registration),binding.actual_registration)&&same(id(B.registration),D.registration)&&same(id(B.registration),R.registration),"registration","receipt links");
ok(Object.keys(canonical).length===42&&Object.keys(oldCanonical).length===39&&Object.keys(pythonPins).length===42,"sources","42 current39 old");
ok(same(canonical,binding.canonical),"sources","complete author binding");
const unchanged=[],updated=[],added=[];
for(const[path,v]of Object.entries(canonical)){ok(pythonPins[path]===v.git_blob,"sources","producer/decoder pin "+path);ok(Number.isSafeInteger(v.bytes)&&v.bytes>0&&/^[a-f0-9]{40}$/.test(v.git_blob)&&/^[a-f0-9]{64}$/.test(v.sha256),"sources","typed identity "+path);if(!oldCanonical[path])added.push(path);else if(same(v,oldCanonical[path]))unchanged.push(path);else updated.push(path);}
ok(Object.keys(oldCanonical).every(k=>Object.hasOwn(canonical,k)),"sources","no removed pin");
ok(unchanged.length===34&&updated.length===5&&added.length===3,"sources","exact34+5+3");
const deltaPaths=[...updated,...added];ok(same([...deltaPaths].sort(),binding.source_delta.map(x=>x.path).sort()),"sources","eight declared changes");
for(const path of deltaPaths){const row=union.files.find(x=>x.path===path);ok(!!row&&row.mode==="100644"&&row.type==="blob"&&canonical[path].git_blob===row.sha&&canonical[path].bytes===row.size_bytes&&canonical[path].sha256===row.sha256,"sources","exact source union "+path);if(oldCanonical[path])ok(row.beforeSha===oldCanonical[path].git_blob,"sources","old source tuple "+path);}
ok(peer.verdict==="CLEAR_CONCRETE_TREE"&&peer.candidate===spec.source_commit&&peer.tree===spec.source_tree&&same(peer.ordered_parents,[spec.source_parent]),"sources","actual composition receipt");
ok(same(peer.source_union,id(B.source_union))&&same(binding.source_union,id(B.source_union))&&same(binding.source_composition_peer,id(B.composition_peer))&&same(reg.concrete_peer,id(B.composition_peer)),"sources","composition links");
ok(peer.counts.replacements===7&&peer.counts.additions===1&&peer.counts.deletions===0&&peer.counts.unchanged_parent_leaves===7533,"sources","exact source composition scope");
ok(canonical[spec.source_workflow]?.git_blob===union.wrapper.git_blob,"sources","actual source workflow pin");
for(const f of expectedRoles)ok(same(contract.artifacts[f],id(B[f])),"binding","final quartet "+f);
ok(same(contract.registration,id(B.registration))&&same(contract.binding,id(B.binding)),"binding","contract links");
evidence.full_spec=id(B.spec);evidence.full_producer_embedding={...id(B.producer),workflow_utf16_offset:ep};evidence.fixed_fields=typedFields;evidence.source_counts={prior:39,current:42,unchanged:34,updated:5,added:3};evidence.source_delta=deltaPaths.map(path=>({path,before:oldCanonical[path]||null,after:canonical[path]}));
return{schema:1,kind:"independent_rf1_registered_conditional_decoder_pairing_proof",verdict:"CONDITIONAL_CLEAR_PREPARATION_ONLY",ready:false,selected:false,checks,groups,indexed:spanRows,registration_delta:registrationRows,unified:patchRows,evidence,pending_fields:pending,source_binding_scope:"Exact 42 producer/decoder identities, 34 prior identities unchanged, eight deltas match the full source union and saved independent actual fc1 composition receipt. This peer does not repeat source body acquisition or large-tree reconstruction.",outcome_boundary:"Two failure-only comparisons and failed-custody protocol tags remain unchanged. Actual terminal outcome must be separately bound; success requires exact reviewed paired compatibility edits. failure_status_matches remains a factual Boolean, not an acceptance gate.",execution:{reader_producer:false,decoder_factory_or_report:false,original_or_copy:false,tree_or_ref:false,native:false}};
})
