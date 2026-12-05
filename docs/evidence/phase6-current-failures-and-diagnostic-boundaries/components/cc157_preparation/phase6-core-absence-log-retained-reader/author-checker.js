(function checkCoreAbsenceRetainedCopy(T,G){
"use strict";
let checks=0;const verified=[];
function ok(x,c){checks++;if(!x)throw new Error(c);}
function text(id){ok(typeof T[id]==="string","missing "+id);const v=T[id],i=G.identity(v);ok(i.git_blob===id,"hash "+id);verified.push(i);return v;}
function equal(a,b,c){ok(JSON.stringify(a)===JSON.stringify(b),c);}
function py(v,d=0){if(v===null)return"None";if(typeof v==="boolean")return v?"True":"False";if(typeof v==="number"||typeof v==="string")return JSON.stringify(v);const p="    ".repeat(d),q=p+"    ";if(Array.isArray(v))return v.length?"[\n"+v.map(x=>q+py(x,d+1)).join(",\n")+"\n"+p+"]":"[]";const es=Object.entries(v);return es.length?"{\n"+es.map(([k,x])=>q+JSON.stringify(k)+": "+py(x,d+1)).join(",\n")+"\n"+p+"}":"{}";}
function slice(s,a,b){const x=s.indexOf(a),y=s.indexOf(b,x+a.length);ok(x>=0&&y>x,"slice "+a);return s.slice(x,y);}
function pyfn(s,name){const m=new RegExp("^def "+name+"\\(","m").exec(s);ok(m,"py function "+name);const tail=s.slice(m.index),end=/\n(?=[^\n \t])/.exec(tail);return end?tail.slice(0,end.index+1):tail;}
function jsfn(s,name){const start=s.indexOf("function "+name+"(");ok(start>=0,"js function "+name);let end=s.indexOf("\nfunction ",start+9);if(end<0)end=s.indexOf("\nreturn Object.freeze(",start);ok(end>start,"js function end "+name);return s.slice(start,end);}
const derivation=JSON.parse(text("14e8fd4f256ecce7c812ef58d9bbbb4589d72c4c"));
ok(derivation.records.length===4,"four full files");
const roles={},reconstruction=[];
for(const record of derivation.records){
 const before=text(record.before.git_blob),after=text(record.after.git_blob);equal(G.identity(before),record.before,"base full identity");equal(G.identity(after),record.after,"final full identity");
 let f=before;
 for(const e of record.sequential_utf16_edits){ok(Number.isSafeInteger(e.start_utf16)&&e.start_utf16>=0,"edit offset");ok(f.slice(e.start_utf16,e.start_utf16+e.before.length)===e.before,"literal forward "+record.role+" "+e.label);f=f.slice(0,e.start_utf16)+e.after+f.slice(e.start_utf16+e.before.length);}
 ok(f===after,"full forward "+record.role);
 for(const e of record.sequential_utf16_edits.slice().reverse()){ok(f.slice(e.start_utf16,e.start_utf16+e.after.length)===e.after,"literal reverse "+record.role+" "+e.label);f=f.slice(0,e.start_utf16)+e.before+f.slice(e.start_utf16+e.after.length);}
 ok(f===before,"full reverse "+record.role);
 roles[record.role]={before,after,record};reconstruction.push({role:record.role,spans:record.sequential_utf16_edits.length,hunks:record.hunks,before:record.before,after:record.after});
}
equal(reconstruction.map(x=>x.spans),[9,10,1,15],"fixed edit counts");
const patch=text("61b2859290b124fe25981fa5b34b8163baf75dff");
const chunks=patch.split(/(?=^--- a\/)/m).filter(Boolean);ok(chunks.length===4,"four patch files");
function applyPatch(base,part,reverse){
 const original=base.slice(0,-1).split("\n"),lines=part.split("\n");ok(base.endsWith("\n"),"base LF");let at=0,result=[],hunks=0,i=2;
 while(i<lines.length-1){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i++]);ok(m,"unified header");const sourceStart=Number(m[reverse?3:1]),sourceCount=Number(m[reverse?4:2]),destStart=Number(m[reverse?1:3]),destCount=Number(m[reverse?2:4]);let os=0,ns=0;const start=sourceStart-(sourceCount?1:0);ok(start>=at,"hunk source ordering");result.push(...original.slice(at,start));at=start;ok(result.length===destStart-(destCount?1:0),"hunk dest ordering");
 while(i<lines.length-1&&!lines[i].startsWith("@@ ")){const line=lines[i++],op=line[0],value=line.slice(1);ok([" ","+","-"].includes(op),"unified line tag");const take=op===" "||op===(reverse?"+":"-"),put=op===" "||op===(reverse?"-":"+");if(take){ok(original[at]===value,"unified literal original");at++;os++;}if(put){result.push(value);ns++;}}
 ok(os===sourceCount&&ns===destCount,"hunk counts");hunks++;
 }
 result.push(...original.slice(at));return{value:result.join("\n")+"\n",hunks};
}
for(let i=0;i<chunks.length;i++){const r=derivation.records[i],f=roles[r.role];ok(chunks[i].startsWith("--- a/"+r.path+"\n+++ b/"+r.path+"\n"),"patch path");const forward=applyPatch(f.before,chunks[i],false),reverse=applyPatch(f.after,chunks[i],true);ok(forward.value===f.after&&reverse.value===f.before,"whole patch reversal "+r.role);ok(forward.hunks===r.hunks&&reverse.hunks===r.hunks,"patch hunk count");}
const p=roles.producer.after,d=roles.decoder.after,w=roles.workflow.after,s=JSON.parse(roles.spec.after);
ok(s.ready===false,"author ready false");ok(s.source_commit===s.event_head&&s.helper_parent===s.source_commit,"custody source roles");
equal(s.source_parents,[s.base_commit],"sole source parent");
ok(s.source_commit==="2f55bbd39bd1bc94c6801091b17ec2b9d2c8a619"&&s.base_commit==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5","fixed source lineage");
ok(s.artifact_id===15927006543&&s.forbidden_original_artifact_id===15925202216,"new copy versus spent original");
const fixed={...s};delete fixed.ready;
ok(slice(p,"FIXED = {","\ndef validate_spec():")==="FIXED = "+py(fixed)+"\n","entire Python FIXED");
const dSpec=JSON.parse(slice(d,"const FIXED_SPEC=","\nconst CANONICAL=").slice("const FIXED_SPEC=".length,-1));equal(dSpec,s,"complete decoder spec");
const scalar=w.split("\n").find(x=>x.startsWith("        {"));equal(JSON.parse(scalar.trim()),s,"complete workflow spec");
ok(w.includes("          assert spec.get('ready') is True, 'UNFILLED_TEMPLATE_NOT_RUNNABLE'"),"workflow pending guard");
const embedded=w.slice(w.indexOf('          """Recover one pinned member'),w.indexOf("      - name: Retain complete custody ZIP")).split("\n").filter((_,i,ar)=>i!==ar.length-1).map(x=>{ok(x.startsWith("          "),"embedded indent");return x.slice(10);}).join("\n")+"\n";
ok(embedded===p,"whole embedded producer");
ok(w.includes("branches: ['"+s.helper_branch+"']"),"helper branch");
const canonical=JSON.parse(slice(d,"const CANONICAL=","\nconst SELECTED=").slice("const CANONICAL=".length,-1));
const selected=JSON.parse(slice(d,"const SELECTED=","\nconst ORDER=").slice("const SELECTED=".length,-1));
ok(Object.keys(canonical).length===9&&selected.length===3,"exact pin/selection counts");
ok(slice(p,"CANONICAL_SOURCES = {","\n\nclass InspectionError")==="CANONICAL_SOURCES = "+py(Object.fromEntries(Object.entries(canonical).map(([path,id])=>[path,id.git_blob]))),"Python complete source constants");
ok(slice(p,"SELECTED = (","\n\ndef export_frames")==="SELECTED = (\n"+selected.map(x=>"    "+py(x,1)+",").join("\n")+"\n)","Python complete selections");
equal(selected.map(x=>x[1]),["original-first-inspection.json.gz","original-core-without-society-latest.log.gz","original-core-native.zip.gz"],"receipt/log/ZIP priority");
ok(selected[1][0]===s.retained_member_name&&selected[1][2]===9740984&&selected[1][4]==="utf8_text"&&selected[1][5]==="inner","exact new file-log bound/type/layer");
equal(selected[1][6],s.retained_member_identity,"exact fixed log identity");
ok(s.retained_member_identity.bytes===9740984&&s.retained_member_identity.git_blob==="ef2d89628bf3bb9ee319a8cea94f1f79bbea7fd9","known log identity only");
ok(selected[2][2]===33554432&&selected[2][4]==="binary_zip","unchanged binary bound");
const dirs={
 ".github/workflows":JSON.parse(text("502db989c94f0e29bcf932c5223abb617e1841f6")),
 "addon":JSON.parse(text("f1b2ddbce37bd2f96ff596945cdb9c636aefb009")),
 "tools":JSON.parse(text("a77075d00b838331f9ec4870b79768bce2628aed"))
};
let sourceBytes=0;
for(const[path,id]of Object.entries(canonical)){
 const body=text(id.git_blob),found=G.identity(body);equal({bytes:found.size_bytes,sha256:found.sha256,git_blob:found.git_blob},id,"full canonical body "+path);
 const dir=dirs[path.slice(0,path.lastIndexOf("/"))],entry=dir.find(x=>x.path===path);ok(entry&&entry.type==="file"&&entry.sha===id.git_blob&&entry.size===id.bytes,"actual narrow source tuple "+path);ok(entry.url.includes("ref="+s.source_commit),"actual narrow source ref "+path);sourceBytes+=id.bytes;
}
ok(sourceBytes===183181,"complete source byte total");
const commit=JSON.parse(text("73355d38fc821f5164a2663684c1263b1223e4db"));ok(commit.sha===s.source_commit&&commit.tree.sha===s.source_tree,"actual custody commit/tree");equal(commit.parents.map(x=>x.sha),s.source_parents,"actual ordered parent");
const firstRaw=text("9893ed06219efaa59eeb860bca31a454f7a34fd7"),first=JSON.parse(firstRaw),firstId=G.identity(firstRaw);
equal({bytes:firstId.size_bytes,sha256:firstId.sha256,git_blob:firstId.git_blob},s.retained_first_inspection_identity,"whole first receipt identity");
equal(first.fixed_original_spec,s.first_inspection_spec,"whole first fixed spec");
ok(first.kind==="original_failed_combined157af_core_custody_only"&&first.inspection_complete===true&&first.native_acceptance_granted===false,"first Core custody receipt");
ok(first.inspection_commit===s.source_commit&&first.original_job_conclusion==="failure","prior successful helper and failed native");
equal(first.original_zip,s.retained_original_zip_identity,"exact inner ZIP");
ok(first.members.length===262,"complete original manifest count");
const member=first.members.find(x=>x.name===s.retained_member_name);ok(member&&!member.directory,"fixed retained regular file");
equal({bytes:member.bytes,sha256:member.sha256,git_blob:member.git_blob},s.retained_member_identity,"first manifest full log identity");
const omitted=first.selected_original_exports.find(x=>x.name===s.retained_member_name);ok(omitted.limit===8388608&&omitted.status==="portable_omitted"&&omitted.reason==="individual_export_bound","original selection stays spent/unchanged");
ok(selected[1][2]>omitted.limit&&selected[1][2]<=33554432,"explicit exact new selector under old overall ceiling");
const metadata=JSON.parse(text("cf857192384b29cdbe29caf3739b128963017d89")),artifact=metadata.listing.artifacts.find(x=>x.id===s.artifact_id);
ok(artifact&&artifact.name===s.artifact_name&&artifact.size_in_bytes===s.artifact_bytes&&artifact.digest==="sha256:"+s.artifact_sha256&&!artifact.expired,"saved outer metadata");
ok(artifact.workflow_run.id===s.run_id&&artifact.workflow_run.head_sha===s.event_head&&artifact.workflow_run.head_branch===s.source_branch,"outer artifact source");
const terminal=JSON.parse(text("1dc3ca511ff3bdc61b81b80ae8e4b7f52581b684")),run=terminal.run,job=terminal.full_job_metadata;
ok(run.id===s.run_id&&run.head_sha===s.event_head&&run.head_branch===s.source_branch&&run.path===s.source_workflow&&run.event==="push"&&run.run_attempt===1&&run.status==="completed"&&run.conclusion==="success","saved successful custody run");
ok(job.id===s.job_id&&job.run_id===s.run_id&&job.name===s.job_name&&job.head_sha===s.event_head&&job.run_attempt===1&&job.status==="completed"&&job.conclusion==="success","saved successful custody job");
const recovery=JSON.parse(text(s.first_recovery_proof));ok(recovery.selected_originals_recovered===13&&recovery.selected_originals_not_exported.length===2&&recovery.portable_frame_omissions===0,"clarified first recovery scope");
const custody=JSON.parse(text("ec1e0d1eba9b43e2826ddfcbe967053cefc93120"));ok(custody.run_id===s.run_id&&custody.job_id===s.job_id&&custody.requests===1&&custody.full_Git_readback_exact===true&&custody.retry_allowed===false,"saved prior helper log custody");
const functions=["require","unique","invalid_constant","decode","identity","write_json","read_bounded","api","validate_spec","git","source_proof","download_original","inspect_zip","check_originals","export_frames"];
for(const name of functions)ok(pyfn(p,name)===pyfn(roles.producer.before,name),"unchanged Python "+name);
ok(slice(p,"class NoRedirect(","\nOPENER =")===slice(roles.producer.before,"class NoRedirect(","\nOPENER ="),"unchanged redirect policy");
const jsFunctions=["need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","manifest","memberIdentity","originalText"];
for(const name of jsFunctions)ok(jsfn(d,name)===jsfn(roles.decoder.before,name),"unchanged decoder "+name);
const framing=slice(d,"function parseHostedLog(",' return {schema:1,kind:');ok(framing===slice(roles.decoder.before,"function parseHostedLog(",' return {schema:1,kind:'),"whole framing/receipt-validation prefix");ok(G.identity(framing).size_bytes===3781,"framing size");
for(const needle of ["MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024","PORTABLE_TOTAL = 4 << 20",'require(inner_members == first.get("members")','sum(row["bytes"] for row in outer_members) + sum(item.file_size for item in entries) <= MAX_TOTAL','check_originals(outer_destination, outer_members)','check_originals(inner_destination, inner_members)','require(source_proof() == source_rows','payload = gzip.compress(raw, compresslevel=9, mtime=0)','require(gzip.decompress(payload) == raw'])ok(p.includes(needle),"retained producer gate "+needle);
ok((p.match(/download_original\(outer_zip\)/g)||[]).length===1,"single fixed download invocation");
ok((p.match(/subprocess\.check_output/g)||[]).length===1&&p.includes('subprocess.check_output(["git", *args]'),"Git-only subprocess");
for(const needle of ['utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"','gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"','LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,memberBytes:32*1024*1024,members:1024,zipBytes:128*1024*1024,expandedBytes:512*1024*1024})','"aggregate_payload_omitted"','"compressed_export_bound"','TEXT_ROLE_REQUIRED_BINARY_EXCLUDED'])ok(d.includes(needle),"unchanged strict transport "+needle);
for(const needle of ["timeout-minutes: 15","python-version: '3.12'","persist-credentials: false","fetch-depth: 1","retention-days: 90","if: always()","actions/setup-python@ece7cb06caefa5fff74198d8649806c4678c61a1","actions/checkout@d23441a48e516b6c34aea4fa41551a30e30af803","actions/upload-artifact@b7c566a772e6b6bfb58ed0dc250532a479d7789f"])ok(w.includes(needle),"unchanged workflow "+needle);
return{schema:1,kind:"static_retained_core_absence_log_author_proof",passed:true,checks,reconstruction,complete_source_pins:9,complete_source_bytes:sourceBytes,unchanged_python_functions:functions,unchanged_decoder_functions:jsFunctions,complete_framing_prefix:{start:"function parseHostedLog(",end_exclusive:" return {schema:1,kind:",bytes:3781},known_original_log_selection_bytes:9740984,original_selection_bytes:8388608,all_runtime_or_reader_factory_execution:false,original_endpoint_requests:0,retained_copy_endpoint_requests:0,ref_actions:0,limitations:["Pure text/hash and saved metadata proof only; hosted acquisition, gzip framing, original file contents and the failing conjunct remain unknown.","The selected original file log already reflects collector scrubbing/UTF-8 replacement; exact archived-byte preservation does not reverse prior losses.","Known original inner ZIP and log Git identities were computed by first custody; this checker does not claim those bodies have been recovered or directly Git-read.","Ready remains false; root owns fresh metadata, budget, concrete tree, ref and launch gates."]};
})
