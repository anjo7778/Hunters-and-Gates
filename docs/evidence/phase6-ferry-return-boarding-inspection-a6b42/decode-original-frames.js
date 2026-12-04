/* Pure V8 fixed push-source ferry return-boarding transport decoder. No I/O or native execution.
 * Dependency: exact reviewed utility blob 7852e040beff662ebf95dbcabb83d4003375c934.
 * Verify that source with Git helper28038, eval it, then pass the returned U here.
 * Only U strict byte/base64/UTF-8/JSON/hash methods are used; its old rail parser is NOT called.
 * Pass decodeGzipBounded from exact reviewed wrapper f4d735e47f3e25dec637b6d16be7045d6c1aac3a
 * with its pinned pako source. No gzip implementation or bound is changed here.
 */
(function createFerryReturnFrameDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,reportBytes:16*1024*1024,pngBytes:2*1024*1024,memberBytes:16*1024*1024,members:512,zipBytes:128*1024*1024,expandedBytes:512*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"a6b42e2a63462857a99d275f15708bdb5a57675f","source_tree":"eafe1d4addeb8996501a2e5364d3bed31dedbbef","event_head":"a6b42e2a63462857a99d275f15708bdb5a57675f","source_parent":"0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b","source_role":"push_head","source_event":"push","source_branch":"diagnostic/phase6-ferry-passenger-view-20261204","source_workflow":".github/workflows/phase6-ferry-passenger-view.yml","run_id":47437098919,"run_attempt":1,"run_terminal_required":true,"run_conclusion":"failure","job_id":145404958148,"job_name":"rendered-coastal-ferry","job_conclusion":"failure","artifact_id":15897865907,"artifact_name":"huntersgates-modern-coastal-ferry-a6b42e2a63462857a99d275f15708bdb5a57675f","artifact_bytes":1678414,"artifact_sha256":"993007c03f660566f9f1d5411b0b4c453cef37df84013e4caf7ccda262beaff5","expected_seed":70,"expected_country_size":4096,"helper_branch":"diagnostic/phase6-ferry-return-boarding-inspection-20261204","helper_parent":"a6b42e2a63462857a99d275f15708bdb5a57675f","original_full_job_log":{"git_blob":"072e4c8c471c37ea5c954ec8b523174a02a09b75","bytes":1004118,"sha256":"598fb08c84290cca662fc9ccb1d03ccfca99db0365c846d03928b047c72a580c","scope":"Already retrieved exactly once and preserved by root; provenance only. This inspector never requests that log.","retrieval_receipt_blob":"e9662ed3bb307c7f0380a2637d32a8c863b9c9a1"}};
const CANONICAL={".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},".github/workflows/modern-world.yml":{"bytes":14277,"sha256":"461069ac83459ad3378db3846ccf2e9f6531428b5bfe6e1ab0fe608d09f23f4f","git_blob":"84b0c23d80a6663a253d389ebda7ca4f2ba0026d"},"tools/verify_modern_ferry.py":{"bytes":11589,"sha256":"9ae18154eba05dc381164fd3dfb641861215fe4c4a090ac37a7bf66a7d80ae6d","git_blob":"a75ed2c14028cc387798c2728211822ee15dbff2"},"tools/verify_modern_smoke.py":{"bytes":15951,"sha256":"5e12129544e918e7f4f662e83b0d627309962f9ae530c4aafddded8491b47a04","git_blob":"ae496a0200738c546a8c8483b4f865632c81ba1b"},"tools/verify_client_smoke.py":{"bytes":154563,"sha256":"7b328680118caac573113de6127cfd2e3960e548da0ee61b1142f417548e32f3","git_blob":"bed659d55236c1bc7afaf86a434a92ac7ca7a156"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java":{"bytes":56655,"sha256":"ffa91a870ef9439ab7f33c518f675f8fd178f239cfd38853173beb013ab98f1e","git_blob":"5f88e379828f77953f1d3787cb11d54bd2a48624"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java":{"bytes":124638,"sha256":"7c2297172026722f6655794e3473e138246541ef6387904be2dac8785dc5a7d5","git_blob":"b69168a474e6515d86a83573c27d42175ff4fd41"},"addon/src/clientTest/java/com/huntersandgates/test/client/CityFramebufferDetail.java":{"bytes":1556,"sha256":"7b3db2f6e9776175045c9502b8f9129354677d22e831b0ebeef8d04533839154","git_blob":"146cb14e51966dfe467262ddb5ec0d3722a20c76"},".github/workflows/phase6-ferry-passenger-view.yml":{"bytes":2634,"sha256":"0cb0c1758c88e1c3a37e38659f64f312ceec0a3ef4dd4bcedfbb317b4c5d5dbb","git_blob":"15b56c27214cbf29422b76db056f6e30f3aeb1d5"}};
const SELECTED=[
 [
  "result.json",
  "original-result.json.gz",
  16777216,
  "original_report",
  null
 ],
 [
  "coastal_ferry_leg1_boarded.png",
  "original-coastal_ferry_leg1_boarded.png",
  2097152,
  "outbound_capture",
  "/screenshots/coastal_ferry_leg1_boarded"
 ],
 [
  "coastal_ferry_leg1_moving.png",
  "original-coastal_ferry_leg1_moving.png",
  2097152,
  "outbound_capture",
  "/screenshots/coastal_ferry_leg1_moving"
 ],
 [
  "coastal_ferry_leg1_arrival.png",
  "original-coastal_ferry_leg1_arrival.png",
  2097152,
  "outbound_capture",
  "/screenshots/coastal_ferry_leg1_arrival"
 ],
 [
  "return_ferry_ticket.png",
  "original-return_ferry_ticket.png",
  2097152,
  "return_ticket_capture",
  "/screenshots/return_ferry_ticket"
 ]
];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1])];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("FERRY_RETURN_FRAME_"+code);}
function need(x,c){if(!x)fail(c);}
function obj(x){return x!==null&&typeof x==="object"&&!Array.isArray(x);}
function keys(x,expected,c){need(obj(x),c+"_OBJECT");const a=Object.keys(x).sort(),b=expected.slice().sort();need(a.length===b.length&&a.every((x,i)=>x===b[i]),c+"_KEYS");}
function int(x,min,max,c){need(Number.isSafeInteger(x)&&x>=min&&x<=max,c);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!obj(a)||!obj(b))return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));}
function checkId(x,max,c){keys(x,["bytes","sha256","git_blob"],c);int(x.bytes,0,max,c+"_BYTES");need(SHA1.test(x.git_blob||"")&&SHA256.test(x.sha256||""),c+"_DIGEST");}
for(const key of ["encodeUtf8Strict","decodeUtf8Strict","decodeBase64Strict","identityBytes","strictJson"])need(typeof U?.[key]==="function","PINNED_UTILITY_REQUIRED");
need(typeof decodeGzipBounded==="function","PINNED_32MIB_GZIP_DECODER_REQUIRED");
function rawFrame(frame){need(obj(frame)&&obj(frame.header)&&typeof frame.payload_base64==="string","FRAME_REQUIRED");const b=U.decodeBase64Strict(frame.payload_base64,frame.header.payload.bytes,LIMITS.payloadTotal);need(same(U.identityBytes(b),frame.header.payload),"FRAME_BYTES_HASH");return b;}
function pngFacts(raw){const sig=[137,80,78,71,13,10,26,10].every((v,i)=>raw[i]===v);const ihdr=sig&&raw.length>=33&&[0,0,0,13,73,72,68,82].every((v,i)=>raw[i+8]===v);const n=p=>raw[p]*16777216+raw[p+1]*65536+raw[p+2]*256+raw[p+3];return {png_signature_matches:sig,png_ihdr_dimensions:ihdr?{width:n(16),height:n(20)}:null};}
function validateExpected(e){
 need(obj(e)&&obj(e.originalSpec),"EXPECTED_REQUIRED");
 const s=e.originalSpec;need(s.ready===true&&same(s,{...FIXED_SPEC,ready:true}),"FIXED_FILLED_SPEC");
 need(SHA1.test(e.inspectionCommit||""),"EXPECTED_HELPER_COMMIT");
 int(e.inspectionRun,1,Number.MAX_SAFE_INTEGER,"EXPECTED_HELPER_RUN");int(e.inspectionJob,1,Number.MAX_SAFE_INTEGER,"EXPECTED_HELPER_JOB");
 checkId(e.readerLog,LIMITS.logBytes,"EXPECTED_SAVED_READER_LOG");
 return s;
}
function headerCheck(h,s,omitted){
 keys(h,["schema","name","source","run","job","artifact","payload","original","payload_format","transport_encoding"].concat(omitted?["reason"]:[]),"HEADER");
 need(h.schema===1&&ORDER.includes(h.name),"HEADER_NAME");
 need(h.source===s.source_commit&&h.run===s.run_id&&h.job===s.job_id&&h.artifact===s.artifact_id,"HEADER_SOURCE");
 const gz=h.name==="original-result.json.gz";
 need(h.payload_format===(gz?"gzip":"raw")&&h.transport_encoding==="base64","TRANSPORT_FORMAT");
 const max=h.name==="inspection.json"?LIMITS.summaryBytes:gz?LIMITS.payloadTotal:LIMITS.pngBytes;
 checkId(h.payload,max,"PAYLOAD_ID");checkId(h.original,gz?LIMITS.reportBytes:max,"ORIGINAL_ID");
 if(!gz)need(same(h.payload,h.original),"RAW_ORIGINAL_IDENTITY");
 if(omitted)need(h.reason==="aggregate_4MiB_payload_budget","OMISSION_REASON");
}
function reportBytesFromFrame(frame){
 need(frame?.header?.name==="original-result.json.gz"&&frame.header.payload_format==="gzip","REPORT_GZIP_FRAME");
 const raw=decodeGzipBounded(rawFrame(frame),frame.header.original);
 need(raw instanceof Uint8Array&&raw.length<=LIMITS.reportBytes&&same(U.identityBytes(raw),frame.header.original),"REPORT_GZIP_ORIGINAL_HASH");
 return raw;
}
function replayCaptureBinding(row,frame,report){
 const b=row.capture_binding;need(obj(b)&&b.report_pointer===row.report_pointer,"CAPTURE_BINDING");
 for(const key of ["report_parsed","record_present","normal_screenshot_entry_present","filename_matches","sha256_matches","png_signature_matches","dimensions_match_png_ihdr","record_matches_original_png"])need(typeof b[key]==="boolean","CAPTURE_BOOLEAN");
 const record=b.record;need(b.record_present===obj(record),"CAPTURE_RECORD_TYPE");
 const filename=b.record_present&&record.filename===row.name;
 const hash=b.record_present&&record.sha256===row.original.sha256;
 need(b.filename_matches===filename&&b.sha256_matches===hash,"CAPTURE_RECORDED_FILE_HASH");
 if(frame){
  const raw=rawFrame(frame),p=pngFacts(raw);need(b.png_signature_matches===p.png_signature_matches&&same(b.png_ihdr_dimensions,p.png_ihdr_dimensions),"PNG_HEADER_FACTS");
  const dims=b.record_present&&p.png_ihdr_dimensions!==null&&Number.isInteger(record.width)&&Number.isInteger(record.height)&&record.width===p.png_ihdr_dimensions.width&&record.height===p.png_ihdr_dimensions.height;
  need(b.dimensions_match_png_ihdr===dims&&b.record_matches_original_png===(filename&&hash&&dims),"PNG_RECORD_DIMENSIONS");
 }
 if(report!==null){
  const shots=report.screenshots,stem=row.name.slice(0,-4),recordOriginal=obj(shots)?shots[stem]:undefined;
  const present=obj(recordOriginal);need(b.report_parsed===true&&b.record_present===present,"RAW_REPORT_CAPTURE_MEMBERSHIP");
  need(b.normal_screenshot_entry_present===(obj(shots)&&Object.prototype.hasOwnProperty.call(shots,stem)),"RAW_REPORT_NORMAL_MEMBERSHIP");
  if(present){const selected={};for(const key of ["filename","width","height","sampled_colors","world_frame","sha256","view"])selected[key]=recordOriginal[key]??null;need(same(record,selected),"RAW_REPORT_CAPTURE_VALUES");}
 }
 return {name:row.name,report_pointer:row.report_pointer,raw_png_bytes_verified:!!frame,report_record_replayed_from_raw:report!==null,
  record_matches_original_png:b.record_matches_original_png,normal_screenshot_entry_present:b.normal_screenshot_entry_present,
  failed_capture:false,visual_acceptance_granted:false};
}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="original_failed_ferry_return_boarding_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.event_head===s.event_head&&r.source_parent===s.source_parent&&r.source_role==="push_head"&&s.source_commit===s.event_head&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_job_conclusion==="failure"&&r.strict_replay?.status==="not_requested"&&r.strict_replay.executed===false,"ORIGINAL_FAILURE_NO_REPLAY");
 need(obj(r.original_run_snapshot)&&r.original_run_snapshot.terminal_required===true&&r.original_run_snapshot.status==="completed"&&r.original_run_snapshot.conclusion===s.run_conclusion,"TERMINAL_PUSH_RUN_SCOPE");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PAYLOAD_LIMIT");
 need(same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members}),"REVIEWED_FERRY_ARCHIVE_LIMITS");
 keys(scope,["native_acceptance_granted","original_job","strict_replay","archive","members"],"SCOPE");
 need(scope.native_acceptance_granted===false&&scope.original_job==="failure"&&scope.strict_replay==="not_requested"&&same(scope.archive,r.original_zip),"SCOPE_BINDING");
 need(Array.isArray(r.members)&&r.members.length>0&&r.members.length<=LIMITS.members&&scope.members===r.members.length,"MEMBER_COUNT");
 const members=new Map(),folded=new Set();let expanded=0;
 for(const m of r.members){
  keys(m,["name","directory","crc32","bytes","sha256","git_blob"],"MEMBER");
  need(typeof m.name==="string"&&m.name.length>0&&!m.name.startsWith("/")&&!/[\\:\x00-\x1f\x7f]/.test(m.name)&&!m.name.split("/").includes(".."),"MEMBER_NAME");
  const normalized=m.name.endsWith("/")?m.name.slice(0,-1):m.name;need(normalized.split("/").every(x=>x!==""&&x!=="."),"MEMBER_CANONICAL_NAME");
  need(!members.has(m.name)&&!folded.has(m.name.toLowerCase()),"MEMBER_DUPLICATE");
  need(typeof m.directory==="boolean"&&/^[0-9a-f]{8}$/.test(m.crc32),"MEMBER_KIND_CRC");
  checkId({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},LIMITS.memberBytes,"MEMBER_ID");
  if(m.directory)need(m.name.endsWith("/")&&m.bytes===0&&m.crc32==="00000000","DIRECTORY");
  else need(!m.name.endsWith("/"),"REGULAR_MEMBER_SLASH");
  expanded+=m.bytes;need(expanded<=LIMITS.expandedBytes,"EXPANDED_BOUND");members.set(m.name,m);folded.add(m.name.toLowerCase());
 }
 need(Array.isArray(r.canonical_collector_report_sources)&&r.canonical_collector_report_sources.length===Object.keys(CANONICAL).length,"CANONICAL_COUNT");
 const seenSources=new Set();
 for(const x of r.canonical_collector_report_sources){need(obj(x)&&typeof x.path==="string"&&!seenSources.has(x.path)&&CANONICAL[x.path]&&same({bytes:x.bytes,sha256:x.sha256,git_blob:x.git_blob},CANONICAL[x.path]),"CANONICAL_SOURCE_HASH");seenSources.add(x.path);}
 need(Array.isArray(r.selected_original_exports)&&r.selected_original_exports.length===SELECTED.length,"SELECTED_COUNT");
 const expectedNames=["inspection.json"];
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,limit,role,pointer]=SELECTED[i],row=r.selected_original_exports[i],m=members.get(name),gz=role==="original_report";
  need(obj(row)&&row.name===name&&row.output===output&&row.limit===limit&&row.role===role&&row.report_pointer===pointer,"SELECTED_FIXED_PATH");
  if(!m||m.directory){need(row.status==="missing"&&!frames.has(output)&&!omissions.has(output),"MISSING_MEMBER_STATUS");continue;}
  const id={bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob};
  need(same(row.original,id)&&row.retained_in_original_zip===true,"SELECTED_ORIGINAL_ID");
  if(m.bytes>limit){need(row.status==="portable_omitted"&&row.reason==="individual_export_bound"&&!frames.has(output)&&!omissions.has(output),"INDIVIDUAL_OMISSION");continue;}
  checkId(row.payload,gz?LIMITS.reportBytes+65536:LIMITS.pngBytes,"SELECTED_PAYLOAD_ID");
  need(row.payload_format===(gz?"gzip":"raw")&&row.retained_in_inspection_artifact===true,"SELECTED_PAYLOAD_FORMAT");
  if(gz&&row.payload.bytes>LIMITS.payloadTotal){need(row.status==="portable_omitted"&&row.reason==="compressed_export_bound"&&row.compressed_limit===LIMITS.payloadTotal&&!frames.has(output)&&!omissions.has(output),"COMPRESSED_OMISSION");continue;}
  need(row.status==="retained_in_inspection_artifact"&&row.portable_completion_requires_end_marker===true,"SELECTED_RETAINED");
  if(!gz)need(same(row.payload,id),"SELECTED_RAW_PAYLOAD");
  expectedNames.push(output);const f=frames.get(output)||omissions.get(output);need(f&&same(f.header.payload,row.payload)&&same(f.header.original,id),"SELECTED_FRAME_OR_OMISSION");
 }
 need(same(expectedNames,observed),"EXACT_EXPORT_ORDER_AND_ACCOUNTING");
 let report=null,reportOriginalVerified=false,reportParse={state:"not_transported",scope:"Raw report remains authoritative in the original ZIP or explicitly omitted gzip payload."};
 const reportFrame=frames.get("original-result.json.gz");
 if(reportFrame){
  const raw=reportBytesFromFrame(reportFrame);reportOriginalVerified=true;
  try{report=U.strictJson(U.decodeUtf8Strict(raw,LIMITS.reportBytes),LIMITS.reportBytes);need(obj(report),"REPORT_OBJECT");reportParse={state:"strict_utf8_json_parsed",gzip_original_bytes_verified:true,unrelated_numbers_rewritten:false};}
  catch(error){report=null;reportParse={state:"strict_parse_unavailable",reason:String(error.message).slice(0,180),gzip_original_bytes_verified:true,raw_bytes_retained:true,scope:"Lossless decompression and all original hashes passed. No permissive JSON/text conversion was substituted; report-membership replay remains unavailable."};}
 }
 const summary=r.original_result_summary;need(obj(summary),"RESULT_SUMMARY");
 const rm=members.get("result.json");need(summary.present===!!(rm&&!rm.directory),"RESULT_PRESENCE");
 if(rm&&!rm.directory)need(same(summary.original_report_identity,{bytes:rm.bytes,sha256:rm.sha256,git_blob:rm.git_blob}),"RESULT_ORIGINAL_IDENTITY");
 if(report!==null){
  for(const k of ["schema","status","source_commit","recorded_at","current_step","error","fixture"])need(same(summary[k],report[k]??null),"RESULT_SUMMARY_"+k);
  need(summary.source_matches===(report.source_commit===s.source_commit)&&summary.fixture_matches===(report.fixture==="coastal_ferry")&&summary.failure_status_matches===(report.status==="failed"),"RESULT_SUMMARY_MATCHES");
 }
 const captures=[];
 for(const row of r.selected_original_exports)if(row.status==="retained_in_inspection_artifact"){
  if(row.report_pointer!==null)captures.push(replayCaptureBinding(row,frames.get(row.output),report));
 }
 return {expectedNames,captures,reportParse,reportOriginalVerified,expanded};
}
function parseHostedLog(log,expected){
 need(typeof log==="string"&&log.length<=LIMITS.logBytes,"LOG_CHAR_BOUND");const logBytes=U.encodeUtf8Strict(log);need(logBytes.length<=LIMITS.logBytes,"LOG_BYTE_BOUND");
 const s=validateExpected(expected);need(same(U.identityBytes(logBytes),expected.readerLog),"SAVED_READER_LOG_IDENTITY");
 const lines=log.split("\n");need(lines.length<=LIMITS.logLines,"LOG_LINE_BOUND");
 const frames=new Map(),omissions=new Map(),observed=[];let current=null,scope=null,scopeLine=null,consumed=0,lastRank=-1;
 function begin(text,omitted,line){
  const h=U.strictJson(text,LIMITS.headerChars);headerCheck(h,s,omitted);
  const rank=ORDER.indexOf(h.name);need(scope!==null&&rank>lastRank&&!frames.has(h.name)&&!omissions.has(h.name),"EXPORT_ORDER");lastRank=rank;observed.push(h.name);
  if(omitted){need(h.name!=="inspection.json"&&consumed+h.payload.bytes>LIMITS.payloadTotal,"AGGREGATE_OMISSION");omissions.set(h.name,{header:h,line});}
  else{need(observed.length!==1||h.name==="inspection.json","INSPECTION_FIRST");need(consumed+h.payload.bytes<=LIMITS.payloadTotal,"AGGREGATE_BOUND");consumed+=h.payload.bytes;current={header:h,chunks:[],length:0,lastLength:null,start:line};}
 }
 // A BOM is accepted only immediately before an anchored Actions timestamp, never inside payload bytes.
 const stamp=/^\uFEFF?\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\d|3[01])T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,9})?Z /;
 for(let i=0;i<lines.length;i++){
  let line=lines[i];if(line.endsWith("\r"))line=line.slice(0,-1);const m=stamp.exec(line),body=m?line.slice(m[0].length):line;
  if(body.startsWith("HG_RAIL_INSPECTION_FAILED ")){need(m,"FAILED_TIMESTAMP");fail("HOST_INSPECTION_FAILED");}
  if(body.startsWith("HG_RAIL_INSPECTION_SCOPE ")){need(m&&!current&&!scope&&observed.length===0,"SCOPE_ORDER");scope=U.strictJson(body.slice(25),LIMITS.headerChars);scopeLine=i+1;continue;}
  if(body.startsWith("HG_RAIL_ORIGINAL_BASE64_BEGIN ")){need(m&&!current,"NESTED_BEGIN_OR_TIMESTAMP");begin(body.slice(30),false,i+1);continue;}
  if(body.startsWith("HG_RAIL_ORIGINAL_PORTABLE_OMITTED ")){need(m&&!current,"OMISSION_TIMESTAMP");begin(body.slice(34),true,i+1);continue;}
  if(body.startsWith("HG_RAIL_ORIGINAL_BASE64_END ")){
   need(m&&current,"END_WITHOUT_BEGIN");const end=U.strictJson(body.slice(28),LIMITS.headerChars);keys(end,["name","bytes","sha256","git_blob","artifact"],"END");
   need(end.name===current.header.name&&end.artifact===s.artifact_id&&same({bytes:end.bytes,sha256:end.sha256,git_blob:end.git_blob},current.header.payload),"END_MATCH");
   const base64=current.chunks.join(""),raw=U.decodeBase64Strict(base64,current.header.payload.bytes,LIMITS.payloadTotal);need(same(U.identityBytes(raw),current.header.payload),"PAYLOAD_FULL_HASH");
   frames.set(end.name,{header:current.header,end,payload_base64:base64,start_line:current.start,end_line:i+1,payload_verified:true,header_original_bytes_verified:current.header.payload_format==="raw"});
   current=null;continue;
  }
  if(current){need(m&&body.length>0&&body.length<=1024&&/^[A-Za-z0-9+/]+={0,2}$/.test(body),"PAYLOAD_LINE");if(current.lastLength!==null)need(current.lastLength===1024,"NONFINAL_SHORT_CHUNK");current.chunks.push(body);current.lastLength=body.length;current.length+=body.length;need(current.length<=4*Math.ceil(current.header.payload.bytes/3),"PAYLOAD_ENCODED_BOUND");continue;}
  need(!/^HG_RAIL_(?:ORIGINAL_|INSPECTION_)/.test(body),"UNKNOWN_MARKER");
 }
 need(current===null&&scope!==null&&frames.has("inspection.json"),"INCOMPLETE_REQUIRED_TRANSPORT");
 const receipt=U.strictJson(U.decodeUtf8Strict(rawFrame(frames.get("inspection.json")),LIMITS.summaryBytes),LIMITS.summaryBytes);
 const facts=validateReceipt(receipt,s,expected,frames,omissions,scope,observed);
 return {schema:1,kind:"verified_original_failed_ferry_return_boarding_binary_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  capture_binding_replay:facts.captures,raw_report_parse:facts.reportParse,gzip_original_bytes_verified:facts.reportOriginalVerified,all_declared_exports_accounted_for:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["ZIP CRC/member/source claims are exact hosted receipts, not a second ZIP download by this decoder.","Raw PNG base64/bytes/hash identities are authoritative; no UTF-8 decoding is applied to PNG data.","A report binding or a displayed PNG does not make the original failed capture pass.","Missing, individually oversized and aggregate-omitted outputs remain explicit.","No native gameplay, verifier replay, pixel acceptance or release qualification is granted."]};
}
function pngDataUrl(parsed,name){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_ferry_return_boarding_binary_transport","PARSED_RESULT_REQUIRED");
 need(SELECTED.some(x=>x[1]===name&&x[3]!=="original_report"),"FIXED_PNG_NAME");
 const frame=parsed.frames.find(x=>x.header.name===name);need(frame,"PNG_NOT_TRANSPORTED");
 need(pngFacts(rawFrame(frame)).png_signature_matches,"PNG_SIGNATURE_REQUIRED");
 return {image_url:"data:image/png;base64,"+frame.payload_base64,original_identity:frame.header.original,
  scope:"Display of exact recovered original PNG bytes only; consult the separate capture-binding result and original failed status."};
}
function originalReportBytes(parsed){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_ferry_return_boarding_binary_transport","PARSED_RESULT_REQUIRED");
 const frame=parsed.frames.find(x=>x.header.name==="original-result.json.gz");need(frame,"REPORT_NOT_TRANSPORTED");
 return reportBytesFromFrame(frame);
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,pngDataUrl,originalReportBytes,limits:LIMITS,utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934",gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"});
})
