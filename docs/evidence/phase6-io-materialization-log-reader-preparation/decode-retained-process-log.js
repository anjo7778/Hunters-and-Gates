/* Pure V8 fixed retained dependency-process log decoder. No I/O, dependency or native execution.
 * Use exact strict utilities7852e040beff662ebf95dbcabb83d4003375c934 after independent source verification.
 * Producer4eb4e5953b28ee3950d6ca46144bd11deda79bb0/workflowfdf0f09ff6f18c97a7c95e7fe2303751783929f3.
 */
(function createIoProcessLogDecoder(U) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,receiptBytes:17593,processLogBytes:3033,memberBytes:16*1024*1024,members:512,expandedBytes:512*1024*1024,zipBytes:128*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"546d67750c45dfd7a026a24b5f53415f664241dd","source_tree":"8feed3122ac09ef566a34458511a23327f9847cf","source_parent":"d285f20293a1d60d08a8604749ab5467f4c59d6c","source_role":"push_head","source_event":"push","source_branch":"diagnostic/phase6-pinned-io-source-inspection-20261205","source_workflow":".github/workflows/phase6-pinned-io-source-inspection.yml","source_workflow_git_blob":"a596eb034f39539fa8ae9c26e6a443110c35714b","run_id":47454429227,"run_attempt":1,"run_conclusion":"failure","job_id":145464166538,"job_name":"inspect-pinned-io-sources","job_conclusion":"failure","artifact_id":15904527193,"artifact_name":"phase6-pinned-io-source-47454429227","artifact_bytes":5964,"artifact_sha256":"59795307ae707fe6e0505ff7a3e243b7d3356a5905d8a529d8d9d929be34c0ad","helper_branch":"diagnostic/phase6-io-materialization-log-inspection-20261205","helper_parent":"546d67750c45dfd7a026a24b5f53415f664241dd","tested_source_commit":"d285f20293a1d60d08a8604749ab5467f4c59d6c","expected_receipt":{"path":"inspection.json","bytes":17593,"sha256":"963292c62c9d9941a0df677f656fd122aeb974421ec16bc9e60485cdfb2a9fa1","git_blob":"5165dfd510d34b938633a1a782b7fc492aadf83c"},"expected_process_log":{"path":"dependency-source-materialization.log","bytes":3033,"sha256":"1e392a98994d1e92cfa017eae5be4adb07dbc4f6daca49eb80a153ea7d136525","git_blob":"878fd233eed5fe53cca383ae2f0288a1d921d7f0"},"metadata_binding":"50037aa95fa73e89bab5a1faa888006f3c350140","original_actions_log":{"git_blob":"9eeb665d488ff8dda539011fcac3c4a81c322b65","bytes":140697,"sha256":"b9a634f66e3910e9c56284a2d68c90e812f3ed4af46d7153fccde6a242504c37","custody":"a0d53074c8de8c437a21e729404f48a1a1750872","scope":"Already consumed and saved by root. This inspector never requests the Actions log; the selected3033-byte subprocess log is a distinct original artifact member."},"event_head":"546d67750c45dfd7a026a24b5f53415f664241dd"};
const CANONICAL={".github/workflows/phase6-pinned-io-source-inspection.yml":{"bytes":38377,"sha256":"2495a07c97050e4a0f5f09068aed9af83bd35c803927652e2c8071e65fa1a97f","git_blob":"a596eb034f39539fa8ae9c26e6a443110c35714b"}};
const SELECTED=[
 ["inspection.json","original-source-inspection.json","original_source_recovery_receipt",FIXED_SPEC.expected_receipt],
 ["dependency-source-materialization.log","dependency-source-materialization.log","original_dependency_process_log",FIXED_SPEC.expected_process_log]
];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1])];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("IO_PROCESS_LOG_"+code);}
function need(x,c){if(!x)fail(c);}
function obj(x){return x!==null&&typeof x==="object"&&!Array.isArray(x);}
function keys(x,expected,c){need(obj(x),c+"_OBJECT");const a=Object.keys(x).sort(),b=expected.slice().sort();need(a.length===b.length&&a.every((x,i)=>x===b[i]),c+"_KEYS");}
function int(x,min,max,c){need(Number.isSafeInteger(x)&&x>=min&&x<=max,c);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!obj(a)||!obj(b))return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));}
function checkId(x,max,c){keys(x,["bytes","sha256","git_blob"],c);int(x.bytes,0,max,c+"_BYTES");need(SHA1.test(x.git_blob||"")&&SHA256.test(x.sha256||""),c+"_DIGEST");}
for(const key of ["encodeUtf8Strict","decodeUtf8Strict","decodeBase64Strict","identityBytes","strictJson"])need(typeof U?.[key]==="function","PINNED_UTILITY_REQUIRED");
function rawFrame(frame){need(obj(frame)&&obj(frame.header)&&typeof frame.payload_base64==="string","FRAME_REQUIRED");const b=U.decodeBase64Strict(frame.payload_base64,frame.header.payload.bytes,LIMITS.payloadTotal);need(same(U.identityBytes(b),frame.header.payload),"FRAME_BYTES_HASH");return b;}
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
 need(h.payload_format==="raw"&&h.transport_encoding==="base64","RAW_TRANSPORT_REQUIRED");
 const pin=SELECTED.find(x=>x[1]===h.name)?.[3],max=h.name==="inspection.json"?LIMITS.summaryBytes:pin?.bytes;
 checkId(h.payload,max,"PAYLOAD_ID");checkId(h.original,max,"ORIGINAL_ID");need(same(h.payload,h.original),"RAW_ORIGINAL_IDENTITY");
 if(pin)need(same(h.original,{bytes:pin.bytes,sha256:pin.sha256,git_blob:pin.git_blob}),"FIXED_ORIGINAL_MEMBER");
 if(omitted)need(h.reason==="aggregate_4MiB_payload_budget","OMISSION_REASON");
}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="original_failed_dependency_log_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.source_parent===s.source_parent&&r.source_role==="push_head"&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_run_conclusion==="failure"&&r.original_job_conclusion==="failure"&&r.dependency_or_native_rerun===false&&r.actions_log_request===false,"ORIGINAL_FAILURE_NO_RERUN");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after","original_receipt_byte_identical_to_saved_git_blob"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");
 need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal&&same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members}),"ARCHIVE_LIMITS");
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
 need(Array.isArray(r.canonical_source_helper_workflow)&&r.canonical_source_helper_workflow.length===1,"CANONICAL_COUNT");
 const source=r.canonical_source_helper_workflow[0];need(source.path===s.source_workflow&&same({bytes:source.bytes,sha256:source.sha256,git_blob:source.git_blob},CANONICAL[source.path]),"CANONICAL_SOURCE_HASH");
 const prior={bytes:s.expected_receipt.bytes,sha256:s.expected_receipt.sha256,git_blob:s.expected_receipt.git_blob};
 need(same(r.saved_receipt,prior),"SAVED_RECEIPT_PIN");
 need(Array.isArray(r.selected_original_exports)&&r.selected_original_exports.length===2,"SELECTED_COUNT");
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,role,pin]=SELECTED[i],row=r.selected_original_exports[i],m=members.get(name),id={bytes:pin.bytes,sha256:pin.sha256,git_blob:pin.git_blob};
  need(m&&!m.directory&&same({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},id),"REQUIRED_ORIGINAL_MEMBER");
  need(obj(row)&&row.name===name&&row.output===output&&row.role===role&&same(row.original,id)&&same(row.payload,id),"SELECTED_FIXED_IDENTITY");
  need(row.status==="retained_in_inspection_artifact"&&row.payload_format==="raw"&&row.retained_in_original_zip===true&&row.retained_in_inspection_artifact===true&&row.portable_completion_requires_end_marker===true,"SELECTED_CUSTODY");
  const frame=frames.get(output);need(frame&&same(frame.header.payload,id)&&same(frame.header.original,id),"SELECTED_FRAME");
 }
 need(omissions.size===0&&same(observed,ORDER)&&same([...frames.keys()],ORDER),"COMPLETE_FIXED_EXPORT_ORDER");
 const priorBytes=rawFrame(frames.get("original-source-inspection.json"));
 need(same(U.identityBytes(priorBytes),prior),"ORIGINAL_RECEIPT_BYTES_PIN");
 const original=U.strictJson(U.decodeUtf8Strict(priorBytes,LIMITS.receiptBytes),LIMITS.receiptBytes),m=original?.materialization;
 need(obj(original)&&original.kind==="pinned_native_io_java_source_inspection"&&original.status==="inspection_error"&&original.source_binding_verified===true&&original.source_commit===s.tested_source_commit&&original.helper_commit===s.source_commit&&original.run_id===String(s.run_id)&&original.run_attempt===String(s.run_attempt)&&original.job===s.job_name,"ORIGINAL_SOURCE_RECEIPT_CONTEXT");
 need(obj(m)&&m.return_code===1&&m.process_stopped===true&&m.reader_stopped===true&&m.timed_out===false&&m.overflow===false&&m.reader_error===null&&m.eof===true&&m.bytes_retained===s.expected_process_log.bytes,"ORIGINAL_PROCESS_FAILURE");
 const processId={bytes:s.expected_process_log.bytes,sha256:s.expected_process_log.sha256,git_blob:s.expected_process_log.git_blob};
 need(same(m.log,{...processId,retained_path:s.expected_process_log.path}),"ORIGINAL_RECEIPT_LOG_LINK");
 const processRaw=rawFrame(frames.get("dependency-source-materialization.log"));
 need(same(U.identityBytes(processRaw),processId),"ORIGINAL_PROCESS_LOG_PIN");
 let processText=null,processTextState={state:"strict_utf8",original_bytes_preserved:true};
 try{processText=U.decodeUtf8Strict(processRaw,LIMITS.processLogBytes);}
 catch(error){
  need(["RAIL_READER_INVALID_UTF8_LEAD","RAIL_READER_INVALID_UTF8_CONTINUATION","RAIL_READER_TRUNCATED_UTF8","RAIL_READER_NONCANONICAL_UTF8"].includes(error.message),"UNEXPECTED_LOG_TEXT_FAILURE");
  processTextState={state:"strict_utf8_unavailable",reason:error.message,original_bytes_preserved:true,charset_inferred:false};
 }
 return {expectedNames:ORDER.slice(),expanded,original,processText,processTextState};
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
   frames.set(end.name,{header:current.header,end,payload_base64:base64,start_line:current.start,end_line:i+1,payload_verified:true,original_raw_bytes_verified:true});
   current=null;continue;
  }
  if(current){need(m&&body.length>0&&body.length<=1024&&/^[A-Za-z0-9+/]+={0,2}$/.test(body),"PAYLOAD_LINE");if(current.lastLength!==null)need(current.lastLength===1024,"NONFINAL_SHORT_CHUNK");current.chunks.push(body);current.lastLength=body.length;current.length+=body.length;need(current.length<=4*Math.ceil(current.header.payload.bytes/3),"PAYLOAD_ENCODED_BOUND");continue;}
  need(!/^HG_RAIL_(?:ORIGINAL_|INSPECTION_)/.test(body),"UNKNOWN_MARKER");
 }
 need(current===null&&scope!==null&&frames.has("inspection.json"),"INCOMPLETE_REQUIRED_TRANSPORT");
 const receipt=U.strictJson(U.decodeUtf8Strict(rawFrame(frames.get("inspection.json")),LIMITS.summaryBytes),LIMITS.summaryBytes);
 const facts=validateReceipt(receipt,s,expected,frames,omissions,scope,observed);
 return {schema:1,kind:"verified_original_failed_io_process_log_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata, sole source parent and complete original Actions-log custody are independently bound by the caller; numeric helper IDs are not invented payload fields.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  original_source_failure_receipt:facts.original,original_process_log_text:facts.processText,original_process_log_text_state:facts.processTextState,
  all_declared_exports_accounted_for:true,all_required_original_bytes_verified:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["The distinct3033-byte dependency subprocess log is not a repeat of the source helper's already-consumed Actions log.",
   "Complete original receipt and process-log payloads are independently verified against their fixed byte lengths/SHA256/Git identities; raw bytes remain authoritative.",
   "Byte-for-byte artifact-receipt equality with the saved Git copy, ZIP CRCs and source/API custody are hosted claims, not another archive acquisition by this decoder.",
   "All three fixed raw outputs fit the reviewed4MiB budget under their bounds; any missing, omitted, malformed or truncated required frame is refused.",
   "A process log that is not strict UTF-8 remains raw verified bytes without guessed text or byte replacement.",
   "No source dependency rerun, JVM/native execution, GameTest/verifier replay, cause attribution, corrective edit, acceptance or release qualification is granted."]};
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,limits:LIMITS,utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"});
})
