/* Exact source/embedding/reversal audit only. Never invokes a reader factory or parses an accepted/synthetic log. */
(function verifyD172DecoderSources(input,G){
"use strict";
const require=(x,c)=>{if(!x)throw Error("D172_STATIC_"+c);};
const {baseline,decoder,derivation,producer,workflow,spec,canonical}=input;
for(const key of ["baseline","decoder","producer","workflow","spec"])require(typeof input[key]==="string",key+"_STRING");
const d=derivation;
require(G.identity(baseline).git_blob==="e358f5312531ae55e4c64d5bbf40e4b9d54e81b7","BASE");
require(G.identity(decoder).git_blob===d.final.git_blob&&G.identity(producer).git_blob===d.producer.git_blob&&G.identity(workflow).git_blob===d.workflow.git_blob&&G.identity(spec).git_blob===d.spec.git_blob,"BOUND_INPUTS");
let forward=baseline;
for(const e of d.edits){require(forward.slice(e.offset_utf16,e.offset_utf16+e.old.length)===e.old,"FORWARD_"+e.label);forward=forward.slice(0,e.offset_utf16)+e.new+forward.slice(e.offset_utf16+e.old.length);}
require(forward===decoder,"FORWARD_COMPLETE");
let reverse=decoder;
for(const e of d.edits.slice().reverse()){require(reverse.slice(e.offset_utf16,e.offset_utf16+e.new.length)===e.new,"REVERSE_"+e.label);reverse=reverse.slice(0,e.offset_utf16)+e.old+reverse.slice(e.offset_utf16+e.new.length);}
require(reverse===baseline,"REVERSE_COMPLETE");
function uniqueLine(s,needle){const rows=s.split("\n").filter(x=>x.includes(needle));require(rows.length===1,"LINE_"+needle);return rows[0];}
function block(s,start,end){const a=s.indexOf(start),b=s.indexOf(end,a+start.length);require(a>=0&&b>a,"BLOCK_"+start);return s.slice(a,b);}
function functionSpan(s,name){const a=s.indexOf("function "+name+"(");require(a>=0,"FUNCTION_"+name);const tail=s.slice(a+1),m=/^function /m.exec(tail);const b=m?a+1+m.index:s.indexOf("\nreturn Object.freeze(",a);require(b>a,"FUNCTION_END_"+name);return s.slice(a,b);}
const names=["need","obj","keys","int","same","checkId","rawFrame","pngFacts","validateExpected","reportBytesFromFrame","replayCaptureBinding"];
const helpers=names.map(name=>{const a=functionSpan(baseline,name),b=functionSpan(decoder,name);require(a===b,"UNCHANGED_"+name);return {name,...G.identity(a)};});
const framingStart=" const frames=new Map(),omissions=new Map(),observed=[];";
const framingEnd=" const receipt=U.strictJson(";
const frame=block(baseline,framingStart,framingEnd);
require(frame===block(decoder,framingStart,framingEnd),"COMPLETE_FRAMING_LOOP");
require(uniqueLine(baseline,"const LIMITS=")===uniqueLine(decoder,"const LIMITS="),"LIMITS_EXACT");
const fixed=JSON.parse(uniqueLine(decoder,"const FIXED_SPEC=").slice("const FIXED_SPEC=".length,-1));
require(JSON.stringify(fixed)===JSON.stringify(JSON.parse(spec))&&fixed.ready===false,"FIXED_SPEC");
const pins=JSON.parse(uniqueLine(decoder,"const CANONICAL=").slice("const CANONICAL=".length,-1));
require(JSON.stringify(pins)===JSON.stringify(canonical)&&Object.keys(pins).length===12,"CANONICAL12");
require(uniqueLine(decoder,"const SELECTED=")==='const SELECTED=[["result.json","original-result.json.gz",16777216,"original_report",null]];',"ONLY_ORIGINAL_REPORT");
require(uniqueLine(decoder,"const ORDER=")==='const ORDER=["inspection.json",...SELECTED.map(x=>x[1]),"derived-protocol-sections.json.gz"];',"ORDER");
require(producer.includes('document["section"] = original[key]')&&producer.includes('items.append(derived_item)')&&producer.includes('items.insert(0, ("inspection.json", summary_raw, summary_raw, "raw"))'),"WHOLE_SECTION_PRODUCER");
require(decoder.includes('checkId(derived.original,Number.MAX_SAFE_INTEGER,"DERIVED_DOCUMENT_ID");')&&decoder.includes('derived.reason==="derived_export_bound"')&&decoder.includes('derived.reason==="compressed_export_bound"'),"EXPLICIT_DERIVED_OMISSIONS");
require(decoder.includes('same(document.section,report[row.section_key])')&&decoder.includes('document.section_present===present'),"WHOLE_VALUE_REPLAY");
require(!decoder.includes("function pngDataUrl(")&&decoder.includes("derivedObserverBytes"),"API_SCOPE");
require(producer.endsWith("\n"),"PRODUCER_FINAL_NEWLINE");
const embedded=producer.split("\n").slice(0,-1).map(x=>"          "+x).join("\n")+"\n";
require(workflow.split(embedded).length-1===1,"WORKFLOW_EXACT_PRODUCER");
return {schema:1,kind:"d172_ferry_protocol_decoder_static_source_proof",status:"passed_exact_source_checks_only",
 baseline:G.identity(baseline),decoder:G.identity(decoder),producer:G.identity(producer),workflow:G.identity(workflow),spec:G.identity(spec),
 indexed_spans:d.edits.length,full_forward_exact:true,full_reverse_exact:true,unchanged_complete_named_functions:helpers,
 framing_control_flow:G.identity(frame),limits_unchanged:true,fixed_spec_exact:true,canonical_count:12,only_original_report_and_whole_derived_section:true,
 explicit_derived_bound_and_compressed_omissions:true,whole_value_replay_against_original_available_only:true,embedded_producer_exact:true,
 factory_invocations:0,accepted_or_synthetic_log_parses:0,original_requests:0,native_execution:false,
 scope:"Static source comparisons only. Actual helper execution, decoding of its saved original log, gzip integrity and report content remain future evidence. No native or release acceptance."};
})
