(function verifyF174ReaderRetarget(input,H){
"use strict";
let checks=0;
function need(x,label){checks++;if(!x)throw Error("F174_PEER_"+label);}
function eq(a,b){if(a===b)return true;if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const ka=Object.keys(a).sort(),kb=Object.keys(b).sort();return ka.length===kb.length&&ka.every((k,i)=>k===kb[i]&&eq(a[k],b[k]));}
function parsePatch(raw){
 const ls=raw.split("\n"),out=[];let i=0;
 while(i<ls.length){
  if(ls[i]===""){i++;continue;}
  need(ls[i].startsWith("--- a/"),"patch_old_header");const path=ls[i++].slice(6);
  need(ls[i++]==="+++ b/"+path,"patch_new_header");const f={path,hunks:[]};
  while(i<ls.length&&!ls[i].startsWith("--- a/")){
   if(ls[i]===""){i++;continue;}
   const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(ls[i++]);need(!!m,"hunk_header");
   const h={a:+m[1],ac:m[2]===undefined?1:+m[2],b:+m[3],bc:m[4]===undefined?1:+m[4],old:[],next:[]};
   while(i<ls.length&&!ls[i].startsWith("@@ ")&&!ls[i].startsWith("--- a/")){
    const s=ls[i];if(s===""){i++;break;}
    need([" ","-","+"].includes(s[0]),"hunk_prefix");
    if(s[0]!="+")h.old.push(s.slice(1));if(s[0]!="-")h.next.push(s.slice(1));i++;
   }
   need(h.old.length===h.ac&&h.next.length===h.bc,"hunk_counts");f.hunks.push(h);
  }out.push(f);
 }return out;
}
function apply(raw,hunks,reverse){
 need(raw.endsWith("\n"),"input_lf");const lines=raw.slice(0,-1).split("\n"),result=[];let cursor=0;
 for(const h of hunks){const start=(reverse?h.b:h.a)-1,old=reverse?h.next:h.old,next=reverse?h.old:h.next;
  need(start>=cursor,"ordered_hunks");result.push(...lines.slice(cursor,start));
  need(result.length===(reverse?h.a:h.b)-1,"output_hunk_coordinate");
  need(eq(lines.slice(start,start+old.length),old),"complete_hunk_context");result.push(...next);cursor=start+old.length;
 }return result.concat(lines.slice(cursor)).join("\n")+"\n";
}
const d=JSON.parse(input.derivation),patch=parsePatch(input.patch),rows=[];
const pathNames={"ferry-originals-reader.py":"producer","ferry-originals-workflow.yml":"workflow","ferry-originals-spec.json":"spec","ferry-originals-decoder.js":"decoder"};
let spans=0,hunks=0;
for(const f of d.files){
 const old=input["base"+f.name[0].toUpperCase()+f.name.slice(1)],current=input[f.name];
 need(eq(H.identity(old),f.before)&&eq(H.identity(current),f.after),"full_id_"+f.name);
 let forward=old;
 for(const e of f.edits){need(Number.isSafeInteger(e.index)&&e.index>=0,"index");need(forward.slice(e.index,e.index+e.before.length)===e.before,"indexed_before_"+f.name);forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);spans++;}
 need(forward===current,"full_indexed_forward_"+f.name);
 let reverse=current;for(const e of f.edits.slice().reverse()){need(reverse.slice(e.index,e.index+e.after.length)===e.after,"indexed_after_"+f.name);reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
 need(reverse===old,"full_indexed_reverse_"+f.name);
 const p=patch.find(x=>pathNames[x.path]===f.name);need(!!p,"patch_file_"+f.name);
 need(apply(old,p.hunks,false)===current,"unified_forward_"+f.name);need(apply(current,p.hunks,true)===old,"unified_reverse_"+f.name);
 hunks+=p.hunks.length;rows.push({name:f.name,baseline:H.identity(old),candidate:H.identity(current),indexed_spans:f.edits.length,unified_hunks:p.hunks.length,whole_forward_and_reverse:true});
}
need(spans===18&&hunks===15&&d.files.length===4&&patch.length===4,"declared_edit_counts");
const spec=JSON.parse(input.spec),baseSpec=JSON.parse(input.baseSpec),binding=JSON.parse(input.metadataBinding);
need(eq(Object.keys(spec).sort(),Object.keys(baseSpec).sort()),"same_spec_keys");
for(const k of Object.keys(spec))need(typeof spec[k]===typeof baseSpec[k],"same_spec_type_"+k);
need(spec.ready===false&&spec.source_role==="push_head"&&spec.source_event==="push"&&spec.source_commit===spec.event_head&&spec.helper_parent===spec.source_commit,"pending_push_roles");
need(spec.source_commit===binding.source_commit&&spec.source_tree===binding.source_tree&&eq([spec.source_parent],binding.ordered_parents),"binding_source");
need(spec.run_id===binding.original.run_id&&spec.job_id===binding.original.job_id&&spec.run_attempt===1,"binding_run_job");
need(spec.artifact_id===binding.original.artifact.id&&spec.artifact_name===binding.original.artifact.name&&spec.artifact_bytes===binding.original.artifact.size_in_bytes&&"sha256:"+spec.artifact_sha256===binding.original.artifact.digest,"binding_artifact");
need(eq(spec.original_full_job_log,binding.original.original_full_log),"saved_log_provenance");
need(binding.original.native_command_step===7&&binding.original.native_command_conclusion==="success"&&binding.original.strict_step===8&&binding.original.strict_conclusion==="failure","saved_step_facts");
function jsonConst(raw,name){const m=raw.match(new RegExp("^const "+name+"=(.+);$","m"));need(!!m,"const_"+name);return JSON.parse(m[1]);}
need(eq(jsonConst(input.decoder,"FIXED_SPEC"),spec),"decoder_spec");
const canonical=jsonConst(input.decoder,"CANONICAL"),oldCanonical=jsonConst(input.baseDecoder,"CANONICAL");
need(Object.keys(canonical).length===13,"canonical_count");
const pinText=input.producer.slice(input.producer.indexOf("CANONICAL_SOURCES = {")+"CANONICAL_SOURCES = ".length,input.producer.indexOf("\n}\n",input.producer.indexOf("CANONICAL_SOURCES = {"))+2);
const pins=JSON.parse(pinText);need(Object.keys(pins).length===13,"producer_pin_count");
for(const [p,id]of Object.entries(canonical)){need(pins[p]===id.git_blob,"producer_pin_"+p);const b=binding.canonical_source_rows.find(x=>x.path===p);need(!!b&&eq(id,{bytes:b.size_bytes,sha256:b.sha256,git_blob:b.git_blob}),"saved_row_"+p);}
const unchanged=Object.keys(canonical).filter(p=>eq(canonical[p],oldCanonical[p]));need(unchanged.length===11,"eleven_pins_unchanged");
const suffixMarker="const SELECTED=";
const suffix=input.decoder.slice(input.decoder.indexOf(suffixMarker)),oldSuffix=input.baseDecoder.slice(input.baseDecoder.indexOf(suffixMarker));
need(suffix===oldSuffix,"entire_executable_decoder_suffix");
const beforeFixed=input.decoder.slice(0,input.decoder.indexOf("const FIXED_SPEC=")).split("\n").slice(1).join("\n");
need(beforeFixed===input.baseDecoder.slice(0,input.baseDecoder.indexOf("const FIXED_SPEC=")).split("\n").slice(1).join("\n"),"decoder_prefix_except_comment");
const pyFirst=input.producer.split("\n")[0],embedStart=input.workflow.indexOf("          "+pyFirst),embedEnd=input.workflow.indexOf("      - name: Retain",embedStart);
need(embedStart>=0&&embedEnd>embedStart,"workflow_embed_bounds");
const embed=input.workflow.slice(embedStart,embedEnd).split("\n").map((s,i,a)=>i===a.length-1&&s===""?"":s.startsWith("          ")?s.slice(10):null);need(embed.every(s=>s!==null),"workflow_indent");
need(embed.join("\n")===input.producer,"complete_producer_embedding");
const wfSpec=input.workflow.match(/TERMINAL_SPEC_JSON: >-\n        (.+)\n/);need(!!wfSpec&&eq(JSON.parse(wfSpec[1]),spec),"workflow_spec");
need(input.workflow.includes("assert spec.get('ready') is True, 'UNFILLED_TEMPLATE_NOT_RUNNABLE'"),"fail_closed_pending");
need(input.workflow.includes("retention-days: 90")&&input.workflow.includes("persist-credentials: false"),"custody_and_checkout");
const selected=suffix.split("\n")[0];need(selected===oldSuffix.split("\n")[0],"selectors_unchanged");
need(input.producer.includes("Original native step7 command completion succeeded while strict step8 failed"),"actual_episode_scope");
return {schema:1,kind:"independent_f174_fixed_reader_static_preservation_proof",verdict:"CLEAR",checks,artifacts:rows,total_indexed_spans:spans,total_unified_hunks:hunks,unchanged_decoder_suffix:H.identity(suffix),unchanged_decoder_functions:(suffix.match(/^function /gm)||[]).length,source_pins:13,unchanged_source_pins:11,spec_and_workflow_and_producer_pairing:true,metadata_binding:H.identity(input.metadataBinding),derivation:H.identity(input.derivation),patch:H.identity(input.patch),no_candidate_factory_or_log_execution:true,scope:"Pure static reconstruction and source/receipt interpretation. The author saved metadata binding is rehashed; no new original endpoints, native run, ZIP acquisition, whole-source tree or runtime acceptance is claimed."};
})