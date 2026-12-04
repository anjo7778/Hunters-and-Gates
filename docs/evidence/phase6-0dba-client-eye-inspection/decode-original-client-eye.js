/* Pure V8 fixed client Eye failure transport decoder. No I/O or native execution.
 * Dependency: exact reviewed utility blob 7852e040beff662ebf95dbcabb83d4003375c934.
 * Verify that source with Git helper28038, eval it, then pass the returned U here.
 * Only U strict byte/base64/UTF-8/JSON/hash methods are used; its old rail parser is NOT called.
 * Pass decodeGzipBounded from exact reviewed wrapper f4d735e47f3e25dec637b6d16be7045d6c1aac3a
 * with its pinned pako source. No gzip implementation or bound is changed here.
 */
(function createClientEyeFrameDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,reportBytes:32*1024*1024,pngBytes:2*1024*1024,memberBytes:32*1024*1024,members:2048,zipBytes:256*1024*1024,expandedBytes:1024*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"d285f20293a1d60d08a8604749ab5467f4c59d6c","source_tree":"86a2c743b6e956c8dd612bd84610eecc2d14b7ae","event_head":"0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b","base_commit":"86bfb6838065cc5703cf5fb989d1bc70b76e7c15","pull_request":206,"source_event":"pull_request","source_branch":"integration/phase6-native-closeout-20261204","source_workflow":".github/workflows/powers.yml","run_id":47420134157,"run_attempt":1,"run_terminal_required":false,"job_id":145346175787,"job_name":"client-smoke / rendered-client","job_conclusion":"failure","artifact_id":15890779731,"artifact_name":"huntersgates-rendered-client-d285f20293a1d60d08a8604749ab5467f4c59d6c","artifact_bytes":95000148,"artifact_sha256":"a3ed2d1b7a955a78aa355e4c9742e5fb1f1d01ff7e20951c03420f15f1934be9","helper_branch":"diagnostic/phase6-0dba-client-eye-inspection-20261204","helper_parent":"0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b","original_full_job_log":{"git_blob":"47a6bb66575887023466ba1d1e9a22ecb55636da","bytes":1354470,"sha256":"b7f15f09486f674dfac425259405f4b748319480bb9c7c7a1d995992874f44bd","scope":"Already retrieved exactly once by the client evidence owner; declared provenance only. This inspector never requests that log.","retrieval_receipt_blob":"b3bbd44b13d7f5091515e1ca66530c8a6d825b6b"}};
const CANONICAL={".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},".github/workflows/client.yml":{"bytes":4561,"sha256":"31e902f033f51b86a31d32f7a0753920923137fa468e42fda3c34a9a4f68c0b2","git_blob":"4008ed238e8c46c01826d52243b318f09c5c1ed2"},"tools/verify_client_smoke.py":{"bytes":154563,"sha256":"7b328680118caac573113de6127cfd2e3960e548da0ee61b1142f417548e32f3","git_blob":"bed659d55236c1bc7afaf86a434a92ac7ca7a156"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedClientSmoke.java":{"bytes":447762,"sha256":"431ac3f653ce0fa0cf4ee2cdfec95c0f4068ac53eb13a6ee7cfefef6170216c1","git_blob":"164ce79c57eb9e94587b02b5ca4f3699e1a3c391"},"addon/src/clientTest/java/com/huntersandgates/families/sans/clienttest/SansEyeClientProbe.java":{"bytes":37136,"sha256":"e0f97eee681be74eb72008540eea72a4c9da47e7de4910edaa5fab3abeba7a1c","git_blob":"27ee88c359c17b696304139044d57633a568b1cd"}};
const SELECTED=[
 ["result.json","original-result.json.gz",32*1024*1024,"original_report",null],
 ["failure-frame.png","original-failure-frame.png",2*1024*1024,"unbound_failure_frame",null],
 ["probe_sans_twin_blasters_eye_progressive_transcendent.png","original-eye-progressive-transcendent.png",2*1024*1024,"earlier_passed_capture","/screenshots/probe_sans_twin_blasters_eye_progressive_transcendent"],
 ["probe_sans_twin_blasters_eye_cast_only_active.png","original-eye-cast-only-active.png",2*1024*1024,"earlier_passed_capture","/screenshots/probe_sans_twin_blasters_eye_cast_only_active"]
];
const REQUESTED_CAPTURE="probe_sans_twin_blasters_eye_combat_only_on";
const ORDER=["inspection.json",...SELECTED.map(x=>x[1])];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("CLIENT_EYE_FRAME_"+code);}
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
  if(present){const selected={};for(const key of ["filename","width","height","sampled_colors","world_frame","sha256","viewpoint"])selected[key]=recordOriginal[key]??null;need(same(record,selected),"RAW_REPORT_CAPTURE_VALUES");}
 }
 return {name:row.name,report_pointer:row.report_pointer,raw_png_bytes_verified:!!frame,report_record_replayed_from_raw:report!==null,
  record_matches_original_png:b.record_matches_original_png,normal_screenshot_entry_present:b.normal_screenshot_entry_present,
  failed_capture:false,visual_acceptance_granted:false};
}
function replayFailureFrameBinding(row,frame){
 const b=row.failure_frame_binding;need(obj(b)&&b.role==="original_failure_frame_attempt"&&same(b.member_identity,row.original),"FAILURE_FRAME_IDENTITY");
 need(b.report_hash_assigned_by_source===false&&b.successful_screenshot_binding===false,"NO_INVENTED_FAILURE_REPORT_HASH");
 const path="addon/src/clientTest/java/com/huntersandgates/test/client/RenderedClientSmoke.java";
 need(b.producer_source===path&&b.producer_blob===CANONICAL[path].git_blob&&b.producer_method==="fail(Throwable)"&&b.capture_before_generic_cleanup_in_source===true&&b.actual_frame_timestamp_or_named_probe_binding==="not_recorded","FAILURE_FRAME_SOURCE_SCOPE");
 if(frame){const p=pngFacts(rawFrame(frame));need(b.png_signature_matches===p.png_signature_matches&&same(b.png_ihdr_dimensions,p.png_ihdr_dimensions),"FAILURE_PNG_FACTS");}
 return {name:row.name,role:"original_failure_frame_attempt",raw_png_bytes_verified:!!frame,report_hash_assigned_by_source:false,successful_screenshot_binding:false,actual_frame_timestamp_or_named_probe_binding:"not_recorded",visual_acceptance_granted:false};
}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="original_failed_client_eye_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.event_head===s.event_head&&r.base_commit===s.base_commit&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_job_conclusion==="failure"&&r.strict_replay?.status==="not_requested"&&r.strict_replay.executed===false,"ORIGINAL_FAILURE_NO_REPLAY");
 need(obj(r.original_run_snapshot)&&r.original_run_snapshot.terminal_required===false,"SHARED_RUN_SCOPE");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PAYLOAD_LIMIT");
 need(same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members}),"REVIEWED_CLIENT_ARCHIVE_LIMITS");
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
  for(const k of ["schema","status","source_commit","recorded_at","error","verification_scope"])need(same(summary[k],report[k]??null),"RESULT_SUMMARY_"+k);
  need(summary.source_matches===(report.source_commit===s.source_commit)&&summary.full_client_scope_matches===(report.verification_scope==="full")&&summary.failure_status_matches===(report.status==="failed"),"RESULT_SUMMARY_MATCHES");
  need(summary.eye_acceptance_diagnostic_present===Object.prototype.hasOwnProperty.call(report,"eye_acceptance_diagnostic")&&summary.eye_render_diagnostic_present===Object.prototype.hasOwnProperty.call(report,"eye_render_diagnostic"),"DIAGNOSTIC_PRESENCE");
 }
 const requested=summary.requested_capture,requestedMember=members.get(REQUESTED_CAPTURE+".png");
 need(obj(requested)&&requested.name===REQUESTED_CAPTURE&&requested.original_regular_png_member_present===!!(requestedMember&&!requestedMember.directory)&&typeof requested.report_parsed==="boolean"&&typeof requested.normal_screenshot_entry_present==="boolean","REQUESTED_CAPTURE_PRESENCE");
 if(report!==null)need(requested.report_parsed===true&&requested.normal_screenshot_entry_present===(obj(report.screenshots)&&Object.prototype.hasOwnProperty.call(report.screenshots,REQUESTED_CAPTURE)),"REQUESTED_CAPTURE_REPORT_MEMBERSHIP");
 const captures=[];
 for(const row of r.selected_original_exports)if(row.status==="retained_in_inspection_artifact"){
  if(row.report_pointer!==null)captures.push(replayCaptureBinding(row,frames.get(row.output),report));
  if(row.role==="unbound_failure_frame")captures.push(replayFailureFrameBinding(row,frames.get(row.output)));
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
 return {schema:1,kind:"verified_original_failed_client_eye_binary_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  capture_binding_replay:facts.captures,raw_report_parse:facts.reportParse,gzip_original_bytes_verified:facts.reportOriginalVerified,all_declared_exports_accounted_for:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["ZIP CRC/member/source claims are exact hosted receipts, not a second ZIP download by this decoder.","Raw PNG base64/bytes/hash identities are authoritative; no UTF-8 decoding is applied to PNG data.","A report binding or a displayed PNG does not make the original failed capture pass.","Missing, individually oversized and aggregate-omitted outputs remain explicit.","No native gameplay, verifier replay, pixel acceptance or release qualification is granted."]};
}
function pngDataUrl(parsed,name){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_client_eye_binary_transport","PARSED_RESULT_REQUIRED");
 need(SELECTED.some(x=>x[1]===name&&x[3]!=="original_report"),"FIXED_PNG_NAME");
 const frame=parsed.frames.find(x=>x.header.name===name);need(frame,"PNG_NOT_TRANSPORTED");
 need(pngFacts(rawFrame(frame)).png_signature_matches,"PNG_SIGNATURE_REQUIRED");
 return {image_url:"data:image/png;base64,"+frame.payload_base64,original_identity:frame.header.original,
  scope:"Display of exact recovered original PNG bytes only; consult the separate capture-binding result and original failed status."};
}
function originalReportBytes(parsed){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_client_eye_binary_transport","PARSED_RESULT_REQUIRED");
 const frame=parsed.frames.find(x=>x.header.name==="original-result.json.gz");need(frame,"REPORT_NOT_TRANSPORTED");
 return reportBytesFromFrame(frame);
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,pngDataUrl,originalReportBytes,limits:LIMITS,utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934",gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"});
})
