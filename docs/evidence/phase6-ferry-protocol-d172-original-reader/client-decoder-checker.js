(function verifyD172Decoder(input,H){
"use strict";
const ok=(v,m)=>{if(!v)throw new Error(m)},same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const identity=(s,e)=>{const a=H.identity(s);ok(a.git_blob===e.git_blob&&a.sha256===e.sha256&&a.size_bytes===e.size_bytes,"identity "+e.git_blob);return a;};
const {base,decoder,producer,workflow,spec,derivation,terminal,artifactApi,changedCanonicalSources}=input;
identity(base,derivation.base);identity(decoder,derivation.final);identity(producer,derivation.producer);identity(workflow,derivation.workflow);identity(spec,derivation.spec);
ok(derivation.edits.length===17,"17 exact edits");let built=base;
for(const e of derivation.edits){ok(Number.isSafeInteger(e.offset_utf16)&&built.slice(e.offset_utf16,e.offset_utf16+e.old.length)===e.old,"forward indexed "+e.label);built=built.slice(0,e.offset_utf16)+e.new+built.slice(e.offset_utf16+e.old.length);}
ok(built===decoder,"complete forward");let reversed=decoder;
for(const e of [...derivation.edits].reverse()){ok(reversed.slice(e.offset_utf16,e.offset_utf16+e.new.length)===e.new,"reverse indexed "+e.label);reversed=reversed.slice(0,e.offset_utf16)+e.old+reversed.slice(e.offset_utf16+e.new.length);}
ok(reversed===base,"complete reverse");
const constant=(raw,name)=>{const m=raw.match(new RegExp("^const "+name+"=(.*);$","m"));ok(m,"constant "+name);return JSON.parse(m[1]);};
const fixed=JSON.parse(spec);ok(same(constant(decoder,"FIXED_SPEC"),fixed)&&fixed.ready===false,"pending exact spec");
const envLine=workflow.split("\n").find(l=>l.startsWith("        {"));ok(envLine&&same(JSON.parse(envLine.trim()),fixed),"workflow spec");
const start=workflow.indexOf('          """'),end=workflow.indexOf("      - name: Retain",start);ok(start>=0&&end>start,"workflow script bounds");
const embedded=workflow.slice(start,end).split("\n").slice(0,-1).map(l=>{ok(l.startsWith("          "),"Python indentation");return l.slice(10);}).join("\n")+"\n";
ok(embedded===producer,"complete producer embedding");
const canonical=constant(decoder,"CANONICAL"),oldCanonical=constant(base,"CANONICAL"),pm=producer.match(/CANONICAL_SOURCES = (\{[\s\S]*?\n\})\n/);ok(pm,"producer source map");
const producerMap=JSON.parse(pm[1]);ok(Object.keys(canonical).length===12&&same(Object.keys(canonical).sort(),Object.keys(producerMap).sort()),"canonical12");
const changed=[];
for(const[path,v]of Object.entries(canonical)){ok(v.git_blob===producerMap[path],"paired source "+path);if(!same(v,oldCanonical[path])){const raw=changedCanonicalSources[v.git_blob],a=H.identity(raw);ok(a.git_blob===v.git_blob&&a.sha256===v.sha256&&a.size_bytes===v.bytes,"rehashed changed canonical");changed.push({path,...a});}}
ok(changed.length===5,"five fresh changed source bindings");
function fn(raw,name){const lines=raw.split("\n"),i=lines.findIndex(l=>l.startsWith("function "+name+"("));ok(i>=0,"function "+name);if(lines[i].endsWith("}"))return lines[i]+"\n";const j=lines.findIndex((l,n)=>n>i&&l==="}");ok(j>i,"function end");return lines.slice(i,j+1).join("\n")+"\n";}
const inherited=["need","obj","keys","int","same","checkId","rawFrame","pngFacts","validateExpected","reportBytesFromFrame","replayCaptureBinding"].map(name=>{const a=fn(base,name),b=fn(decoder,name);ok(a===b,"inherited "+name);return{name,...H.identity(a)};});
const control=s=>{const a=s.indexOf("function parseHostedLog("),b=s.indexOf(" return {schema:1,kind:",a);ok(a>=0&&b>a,"framing bounds");return s.slice(a,b);};
ok(control(base)===control(decoder),"complete framing control before result");
const limits=s=>s.split("\n").find(l=>l.startsWith("const LIMITS="));ok(limits(base)===limits(decoder),"unchanged caps");
ok(same(constant(decoder,"SELECTED"),[["result.json","original-result.json.gz",16777216,"original_report",null]]),"only original report selected");
const r=terminal.run,j=terminal.job,a=artifactApi.artifacts.find(x=>x.id===fixed.artifact_id);
ok(r.id===fixed.run_id&&r.run_attempt===fixed.run_attempt&&r.head_sha===fixed.event_head&&r.head_commit.tree_id===fixed.source_tree&&r.event===fixed.source_event&&r.path===fixed.source_workflow&&r.head_branch===fixed.source_branch&&r.status==="completed"&&r.conclusion==="failure","saved original run binding");
ok(j.id===fixed.job_id&&j.run_id===fixed.run_id&&j.name===fixed.job_name&&j.status==="completed"&&j.conclusion==="failure","saved original job binding");
ok(a&&a.name===fixed.artifact_name&&a.size_in_bytes===fixed.artifact_bytes&&a.digest==="sha256:"+fixed.artifact_sha256&&!a.expired&&a.workflow_run.id===fixed.run_id&&a.workflow_run.head_sha===fixed.event_head&&a.workflow_run.head_branch===fixed.source_branch,"saved artifact binding");
return {schema:1,kind:"independent_d172_decoder_static_reconstruction",base:H.identity(base),decoder:H.identity(decoder),producer:H.identity(producer),workflow:H.identity(workflow),spec:H.identity(spec),indexed_spans:17,full_forward:true,full_reverse:true,unchanged_named_helpers:inherited,unchanged_complete_framing_control:H.identity(control(decoder)),limits_unchanged:true,complete_embedding:true,exact_spec:true,canonical_count:12,unchanged_prior_canonical:7,independently_rehashed_changed_canonical:changed,original_metadata_bound:true,saved_native_step:j.steps.find(x=>x.number===7),saved_strict_step:j.steps.find(x=>x.number===8),native_step_scope:"These actual saved metadata values are independently checked here; the transport decoder preserves original_steps but does not impose a new step-status gate.",factory_invocations:0,accepted_or_synthetic_log_parses:0,original_requests:0,native_execution:false};
})