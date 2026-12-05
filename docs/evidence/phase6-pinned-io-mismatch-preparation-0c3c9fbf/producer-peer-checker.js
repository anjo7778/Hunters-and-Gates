(function review(input,G){
"use strict";const checks=[];function need(ok,name,detail){checks.push({name,passed:!!ok,...(detail===undefined?{}:{detail})});if(!ok)throw new Error(name);}const J=JSON.parse;
const src=input.candidate,base=input.baseline,wf=input.workflow,spec=J(input.spec),d=J(input.derivation),metadata=J(input.metadata),prior=J(input.original_inspection);
const pairs={producer:["baseline","candidate"],workflow:["base_workflow","workflow"],spec:["base_spec","spec"]},reconstruction=[];
need(d.files.length===3,"exact three artifact derivation records");
for(const f of d.files){const keys=pairs[f.name];need(!!keys,"known derivation file");const a=input[keys[0]],b=input[keys[1]];
 need(JSON.stringify(G.identity(a))===JSON.stringify(f.baseline)&&JSON.stringify(G.identity(b))===JSON.stringify(f.candidate),"full "+f.name+" input identities");
 let out=a;for(const [i,e]of f.edits.entries()){need(Number.isInteger(e.index)&&e.index>=0&&out.slice(e.index,e.index+e.before.length)===e.before,f.name+" indexed before "+i);out=out.slice(0,e.index)+e.after+out.slice(e.index+e.before.length);}
 need(out===b,f.name+" entire forward");
 let rev=b;for(const [i,e]of f.edits.slice().reverse().entries()){need(rev.slice(e.index,e.index+e.after.length)===e.after,f.name+" indexed reverse span "+i);rev=rev.slice(0,e.index)+e.before+rev.slice(e.index+e.after.length);}
 need(rev===a,f.name+" entire reverse");reconstruction.push({name:f.name,spans:f.edits.length,forward:true,reverse:true});
}
const names=["require","unique","invalid_constant","decode","identity","write_json","read_bounded","api","validate_spec","git","source_proof","download_original","inspect_zip","check_originals","export_frames","saved_receipt"];
function definition(source,name){const marker="def "+name+"(";const start=source.indexOf(marker);need(start>=0&&(start===0||source[start-1]==="\n"),"definition "+name);const lineEnd=source.indexOf("\n",start);let end=lineEnd+1;while(end<source.length){const n=source.indexOf("\n",end),stop=n<0?source.length:n;const line=source.slice(end,stop);if(line&&line[0]!==" "&&line[0]!=="\t")break;end=stop+1;}return source.slice(start,end).replace(/\n+$/,"\n");}
const shared=names.map(name=>{const a=definition(base,name),b=definition(src,name);need(a===b,"whole shared "+name);return{name,...G.identity(b)};});
const redirect=source=>source.slice(source.indexOf("class NoRedirect("),source.indexOf("def api("));
need(redirect(src)===redirect(base),"complete NoRedirect and OPENER block");
function pyjson(text){let out="",quoted=false,escaped=false;for(let i=0;i<text.length;){const c=text[i];if(quoted){out+=c;i++;if(escaped)escaped=false;else if(c==="\\")escaped=true;else if(c==='"')quoted=false;continue;}if(c==='"'){quoted=true;out+=c;i++;continue;}const m=/^(True|False|None)\b/.exec(text.slice(i));if(m){out+=({True:"true",False:"false",None:"null"})[m[1]];i+=m[1].length;}else{out+=c;i++;}}return J(out);}
const fixed=pyjson(src.slice(src.indexOf("FIXED = ")+8,src.indexOf("\ndef validate_spec():")).trim());
const noReady={...spec};delete noReady.ready;need(JSON.stringify(fixed)===JSON.stringify(noReady),"full FIXED equals spec without ready");
need(spec.ready===false&&spec.repository==="anjo7778/Hunters-and-Gates","pending spec unlaunchable");
const wlines=wf.split("\n"),specAt=wlines.indexOf("      TERMINAL_SPEC_JSON: >-");need(specAt>=0,"single YAML spec marker");
need(JSON.stringify(J(wlines[specAt+1].trim()))===JSON.stringify(spec),"whole workflow spec embedding");
const scriptStart=wlines.findIndex(x=>x==="          "+src.split("\n")[0]),scriptEnd=wlines.findIndex((x,i)=>i>scriptStart&&x.startsWith("      - name: Retain untouched"));
need(scriptStart>0&&scriptEnd>scriptStart,"full Python literal span");
const embedded=wlines.slice(scriptStart,scriptEnd).map(x=>{need(x===""||x.startsWith("          "),"literal indentation");return x===""?"":x.slice(10);}).join("\n").replace(/\n*$/,"\n");
need(embedded===src,"complete YAML literal-clip Python equality");
need(wf.includes("if: always()")&&wf.includes("retention-days: 90")&&wf.includes("path: io-source-mismatch-originals/"),"always-upload entire output 90 days");
need(wf.includes("persist-credentials: false")&&wf.includes("timeout-minutes: 15"),"isolated checkout credentials and bounded workflow");
const outer=metadata.artifact_metadata.artifacts;need(outer.length===1,"single saved artifact metadata");
const artifact=outer[0];need(artifact.id===spec.artifact_id&&artifact.name===spec.artifact_name&&artifact.size_in_bytes===spec.artifact_bytes&&artifact.digest==="sha256:"+spec.artifact_sha256&&!artifact.expired,"fixed artifact actual size hash identity");
need(artifact.workflow_run.id===spec.run_id&&artifact.workflow_run.head_sha===spec.source_commit&&artifact.workflow_run.head_branch===spec.source_branch,"artifact original push binding");
for(const k of ["source_commit","source_tree","source_branch","source_workflow","run_id","job_id","job_name","run_conclusion","job_conclusion"])need(metadata[k]===spec[k],"saved metadata "+k);
need(metadata.attempt===spec.run_attempt&&metadata.event===spec.source_event,"attempt and event");
need(metadata.ordered_parents.length===1&&metadata.ordered_parents[0]===spec.source_parent,"saved ordered source parent");
const commit=J(input.source_commit_api);
need(commit.sha===spec.source_commit&&commit.tree.sha===spec.source_tree&&commit.parents.length===1&&commit.parents[0].sha===spec.source_parent,"fresh source commit tree and sole parent");
need(spec.helper_parent===spec.source_commit&&spec.tested_source_commit===spec.source_parent,"distinct reader and materialization checkout lineage");
const expected=(row)=>({size_bytes:row.bytes,sha256:row.sha256,git_blob:row.git_blob});
need(JSON.stringify(G.identity(input.original_inspection))===JSON.stringify(expected(spec.expected_receipt)),"complete saved original receipt identity");
need(prior.schema===1&&prior.kind==="pinned_native_io_java_source_inspection"&&prior.status==="inspection_error"&&prior.source_binding_verified===true&&prior.sources.length===0,"original inspection failure not promoted");
need(prior.source_commit===spec.tested_source_commit&&prior.helper_commit===spec.source_commit&&prior.run_id===String(spec.run_id)&&prior.run_attempt===String(spec.run_attempt)&&prior.job===spec.job_name,"saved receipt source and execution binding");
need(prior.error_message==="Materialized archive differs from exact historical primary input","exact observed mismatch error");
need(JSON.stringify(prior.fixed_spec.archive)===JSON.stringify(spec.historical_archive),"historical full archive requirement unchanged");
const mat=prior.materialization;need(mat.return_code===0&&mat.timed_out===false&&mat.overflow===false&&mat.reader_error===null&&mat.eof===true&&mat.process_stopped===true&&mat.reader_stopped===true,"completed dependency process remains separate from pin failure");
need(JSON.stringify(mat.log)===JSON.stringify({...{bytes:spec.expected_process_log.bytes,sha256:spec.expected_process_log.sha256,git_blob:spec.expected_process_log.git_blob},retained_path:spec.expected_process_log.path}),"exact retained process log identity");
need(JSON.stringify(prior.materialized_archive)===JSON.stringify({bytes:spec.expected_inner_archive.bytes,sha256:spec.expected_inner_archive.sha256,git_blob:spec.expected_inner_archive.git_blob,retained_path:spec.expected_inner_archive.path,verified_against_historical_pin:false}),"exact retained mismatching inner archive identity");
need(spec.expected_inner_archive.sha256!==spec.historical_archive.sha256&&spec.historical_archive_recovered===false,"historical archive remains unrecovered and unequal");
const union=new Map;let overlaps=0,totalRows=0;const inventories=[];
for(const decl of spec.historical_inventories){
 const key=decl.git_blob==="9802633f7589a5c25e6c204ed46d1a2194202cfb"?"inventory_landmark":"inventory_readiness",text=input[key],id=G.identity(text),obj=J(text);
 need(JSON.stringify(id)===JSON.stringify(expected(decl)),"complete historical inventory identity "+key);
 const rows=obj[decl.array];need(Array.isArray(rows)&&rows.length===decl.count,"historical inventory row count "+key);
 need((decl.array==="pinned_source_files"?obj.pinned_archive.sha256:obj.archive_sha256)===spec.historical_archive.sha256,"inventory same historical archive "+key);
 if(decl.array==="pinned_source_files")need(obj.pinned_archive.bytes===spec.historical_archive.bytes&&obj.pinned_archive.actual_archive_sha256_independently_checked===true,"historical inventory original archive check declaration");
 const own=new Set;
 rows.forEach((r,index)=>{const member=r[decl.path_key],bytes=r[decl.bytes_key],sha256=r.sha256;need(typeof member==="string"&&member.endsWith(".java")&&!own.has(member)&&Number.isInteger(bytes)&&bytes>0&&bytes<=spec.limits.inner_member&&/^[0-9a-f]{64}$/.test(sha256),"valid exact historical pin "+member);own.add(member);totalRows++;
 if(union.has(member)){const old=union.get(member);need(old.bytes===bytes&&old.sha256===sha256,"overlapping complete pin agrees "+member);overlaps++;}else union.set(member,{member,bytes,sha256,provenance:[]});
 union.get(member).provenance.push({inventory:decl.git_blob,index});});inventories.push({path:decl.path,...id,rows:rows.length});
}
const pins=[...union.values()].sort((a,b)=>a.member<b.member?-1:a.member>b.member?1:0);
need(JSON.stringify(pins)===JSON.stringify(spec.historical_member_pins),"all ordered historical pins and provenance exact");
need(pins.length===31&&overlaps===6&&totalRows===37&&spec.historical_pin_union_count===31&&spec.historical_pin_overlap_count===6,"31 unique 6 overlapping pins");
const possibleMatchedBytes=pins.reduce((a,b)=>a+b.bytes,0);need(possibleMatchedBytes===488827&&possibleMatchedBytes<spec.limits.matched_source_total,"complete pinned output maximum below bound");
const canon=J(src.slice(src.indexOf("CANONICAL_SOURCES = ")+20,src.indexOf("\n\nclass InspectionError")).trim());
need(Object.keys(canon).length===3,"three fixed checkout sources");
need(canon[spec.source_workflow]===spec.source_workflow_git_blob&&G.identity(input.source_workflow).git_blob===spec.source_workflow_git_blob,"original helper workflow complete pin");
for(const x of spec.historical_inventories)need(canon[x.path]===x.git_blob,"inventory checked by source_proof");
need((src.match(/download_original\(OUT \/ "original\.zip"\)/g)||[]).length===1,"one download call site");
need((src.match(/\/actions\/artifacts\/" \+ str\(SPEC\["artifact_id"\]\) \+ "\/zip"/g)||[]).length===1,"one fixed ZIP endpoint");
need(!src.includes('"/logs"')&&(src.match(/subprocess\./g)||[]).length===1,"no original Actions log or new execution path");
need(src.indexOf("pins, provenance = historical_pins()")<src.indexOf('zip_identity = download_original('),"inventory identity and union before acquisition");
need(src.includes('require(receipt == prior, "Original inspection is not byte-identical to its saved complete Git copy")'),"archived original receipt raw equality");
need(src.includes('sum(row["bytes"] for row in outer_members) + declared <= MAX_TOTAL'),"combined expansion guard");
need(src.includes('selected_bytes[name] = raw')&&src.includes('facts["sha256"] == pin_names[name]["sha256"]')&&src.includes('facts["bytes"] == pin_names[name]["bytes"]'),"selected sources require full size and SHA");
need(src.includes('"historical_archive_matched": False, "historical_archive_recovered": False')&&src.includes('"native_acceptance_granted": False'),"success scope retains archive mismatch and no acceptance");
need(src.includes('retained_inner.write_bytes(inner_raw)')&&src.includes('require(identity(read_bounded(retained_inner, SPEC["limits"]["inner_archive"])) == inner_identity'),"untouched inner archive retained and posthashed");
need(src.includes('check_originals(destination, members)')&&src.includes('require(source_proof() == source_rows'),"all outer members posthashed and source rechecked");
need(src.includes('if name != "source-archive-member-manifest.json"')&&src.includes('"source-archive-member-manifest.json", manifest_raw, manifest_raw, "raw"'),"required originals first and full manifest last");
need(JSON.stringify(spec.limits)===JSON.stringify({inner_archive:16777216,inner_member:2097152,inner_expanded:268435456,inner_members:32768,manifest:8388608,matched_source_total:2097152,source_path_chars:512}),"exact frozen inner limits");
return{schema:1,kind:"independent_retained_mismatch_producer_static_proof",status:"clear",inputs:Object.fromEntries(Object.keys(input).map(k=>[k,G.identity(input[k])])),reconstruction,shared_functions:shared,no_redirect:G.identity(redirect(src)),workflow_embedding_exact:true,pending_spec:true,inventory_union:{rows:totalRows,unique:pins.length,overlaps,possible_matched_bytes:possibleMatchedBytes,inventories},checks,check_count:checks.length,limits:["Pure V8 source/text and saved-receipt checks; no Python, native/source materialization, archive download or decoder/factory execution.","Historical archive hash remains mismatched/unrecovered even if any/all 31 independently pinned members match.","Actual ZIP/member counts, compression metadata, comparison outcomes and portable omissions remain future observations.","Paired decoder and concrete candidate-tree review are separate."]};
})
