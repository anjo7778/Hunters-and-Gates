/* Independent static decoder/source contract proof only. No factory, parser, log, native pipeline or original endpoint execution. */
(function verifyRetainedProcessDecoder(input,H){
"use strict";
const require=(ok,msg)=>{if(!ok)throw Error(msg);};
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const derivation=JSON.parse(input.derivation),row=derivation.files.find(x=>x.name==="decoder");
require(row&&row.edits.length===19,"nineteen decoder spans");
require(same(H.identity(input.before),row.base)&&same(H.identity(input.after),row.output),"full source identities");
function reconstruct(raw,reverse){
 let cursor=0,out="";
 for(const edit of row.edits){
  const at=reverse?edit.after_offset_utf16:edit.before_offset_utf16;
  const from=reverse?edit.new:edit.old,to=reverse?edit.old:edit.new;
  require(Number.isSafeInteger(at)&&at>=cursor&&raw.slice(at,at+from.length)===from,"exact original span");
  out+=raw.slice(cursor,at)+to;cursor=at+from.length;
 }
 return out+raw.slice(cursor);
}
require(reconstruct(input.before,false)===input.after&&reconstruct(input.after,true)===input.before,"whole forward and reverse");
function between(raw,start,end){
 const a=raw.indexOf(start);require(a>=0,"start marker "+start);
 const b=raw.indexOf(end,a+start.length);require(b>a,"end marker "+end);
 return raw.slice(a,b);
}
function declaration(raw,name){
 const start=raw.indexOf("function "+name+"(");require(start>=0,"function "+name);
 const end=raw.indexOf("\nfunction ",start+1);require(end>start,"next function "+name);
 return raw.slice(start,end);
}
const blocks=["need","obj","keys","int","same","checkId","rawFrame","validateExpected"].map(name=>{
 const a=declaration(input.before,name),b=declaration(input.after,name);require(a===b,"inherited declaration block "+name);
 return{name,...H.identity(b)};
});
const oldParse=between(input.before,"function parseHostedLog",' return {schema:1,kind:"verified_original_failed_ferry_binary_transport"');
const newParse=between(input.after,"function parseHostedLog",' return {schema:1,kind:"verified_original_failed_io_process_log_transport"');
require(oldParse===newParse&&H.utf8(newParse).length===3745,"complete frame parser prefix");
const inventoryStart=" need(Array.isArray(r.members)",oldInventory=between(input.before,inventoryStart," need(Array.isArray(r.canonical_collector_report_sources)"),newInventory=between(input.after,inventoryStart," need(Array.isArray(r.canonical_source_helper_workflow)");
require(oldInventory===newInventory,"member validation unchanged");
const spec=JSON.parse(input.spec);require(spec.ready===false,"unfilled gate");
const decoderSpec=JSON.parse(between(input.after,"const FIXED_SPEC=",";\nconst CANONICAL").slice("const FIXED_SPEC=".length));
require(same(spec,decoderSpec),"embedded decoder fixed spec");
const workflowSpecMarker="      TERMINAL_SPEC_JSON: >-\n        ",ws=input.workflow.indexOf(workflowSpecMarker);
require(ws>=0,"workflow spec");const ss=ws+workflowSpecMarker.length;
require(same(JSON.parse(input.workflow.slice(ss,input.workflow.indexOf("\n",ss))),spec),"embedded workflow spec");
const scriptFixed=between(input.producer,"FIXED = ","\ndef validate_spec").slice("FIXED = ".length).trim(),expectedFixed={...spec};delete expectedFixed.ready;
require(same(JSON.parse(scriptFixed),expectedFixed),"producer fixed spec");
const stepMarker="      - name: Preserve exact original dependency subprocess log and receipt\n",step=input.workflow.indexOf(stepMarker),run=input.workflow.indexOf("        run: |\n",step),start=run+"        run: |\n".length,end=input.workflow.indexOf("      - name: Retain complete source-inspection artifact and original process log\n",start);
require(step>=0&&run>step&&end>start,"embedded producer bounds");
const literalLines=input.workflow.slice(start,end).split("\n");require(literalLines.pop()===""&&literalLines.every(x=>x.startsWith("          ")),"producer literal indent");
require(literalLines.map(x=>x.slice(10)).join("\n")+"\n"===input.producer,"whole producer embedding");
const sourcePins=JSON.parse(between(input.after,"const CANONICAL=",";\nconst SELECTED").slice("const CANONICAL=".length));
const workflowIdentity=H.identity(input.sourceWorkflow),wfPin=sourcePins[spec.source_workflow];
require(Object.keys(sourcePins).length===1&&wfPin.bytes===workflowIdentity.size_bytes&&wfPin.sha256===workflowIdentity.sha256&&wfPin.git_blob===workflowIdentity.git_blob&&wfPin.git_blob===spec.source_workflow_git_blob,"canonical source workflow bytes");
const receiptIdentity=H.identity(input.receipt),receipt=JSON.parse(input.receipt),m=receipt.materialization;
require(receiptIdentity.size_bytes===spec.expected_receipt.bytes&&receiptIdentity.sha256===spec.expected_receipt.sha256&&receiptIdentity.git_blob===spec.expected_receipt.git_blob,"saved receipt bytes");
require(receipt.kind==="pinned_native_io_java_source_inspection"&&receipt.status==="inspection_error"&&receipt.source_binding_verified===true&&receipt.source_commit===spec.tested_source_commit&&receipt.helper_commit===spec.source_commit&&receipt.run_id===String(spec.run_id)&&receipt.run_attempt===String(spec.run_attempt)&&receipt.job===spec.job_name,"saved failed source role");
require(m.return_code===1&&m.process_stopped===true&&m.reader_stopped===true&&m.timed_out===false&&m.overflow===false&&m.reader_error===null&&m.eof===true&&m.bytes_retained===3033,"actual saved subprocess flags");
const processPin={bytes:spec.expected_process_log.bytes,sha256:spec.expected_process_log.sha256,git_blob:spec.expected_process_log.git_blob,retained_path:spec.expected_process_log.path};
require(same(m.log,processPin),"saved receipt links exact process log");
const metadata=JSON.parse(input.metadata),artifact=metadata.artifacts.find(x=>x.id===spec.artifact_id);
require(metadata.source_helper_commit===spec.source_commit&&metadata.run_id===spec.run_id&&metadata.job_id===spec.job_id&&metadata.attempt===spec.run_attempt&&metadata.artifact_acquisitions===0,"recorded original custody metadata");
require(artifact&&artifact.name===spec.artifact_name&&artifact.size_in_bytes===spec.artifact_bytes&&artifact.digest==="sha256:"+spec.artifact_sha256&&artifact.workflow_run.id===spec.run_id&&artifact.workflow_run.head_sha===spec.source_commit,"fixed retained artifact metadata");
require(H.blob(input.utility)==="7852e040beff662ebf95dbcabb83d4003375c934","unchanged strict utility");
for(const code of ["INVALID_UTF8_LEAD","INVALID_UTF8_CONTINUATION","TRUNCATED_UTF8","NONCANONICAL_UTF8"])require(input.utility.includes('"'+code+'"')&&input.after.includes('"RAIL_READER_'+code+'"'),"narrow UTF8 fallback "+code);
const total=1048576+spec.expected_receipt.bytes+spec.expected_process_log.bytes;
require(total===1069202&&total<4194304,"all required raw payloads fit cap");
return{schema:1,kind:"independent_retained_process_decoder_static_proof",source:H.identity(input.after),baseline:H.identity(input.before),indexed_derivation:H.identity(input.derivation),indexed_spans:19,whole_forward_reverse:true,inherited_declaration_blocks:blocks,complete_frame_control_prefix:H.identity(newParse),member_inventory_loop:H.identity(newInventory),whole_producer_embedding:true,fixed_spec_equal_in_decoder_workflow_and_producer:true,canonical_source_workflow:workflowIdentity,saved_original_receipt:receiptIdentity,saved_metadata:H.identity(input.metadata),strict_utility:H.identity(input.utility),required_complete_outputs:["inspection.json","original-source-inspection.json","dependency-source-materialization.log"],maximum_aggregate_payload_bytes:total,portable_cap_bytes:4194304,actual_failed_receipt_and_distinct_log_link:true,decoder_factory_or_parser_invoked:false,actual_or_synthetic_log_used:false,original_endpoint_requested:false,runtime_or_native_pipeline_executed:false};
})
