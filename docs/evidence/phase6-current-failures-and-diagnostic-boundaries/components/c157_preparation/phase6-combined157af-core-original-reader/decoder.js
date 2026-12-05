/* Pure V8 fixed combined157af core original transport decoder. No I/O or native execution.
 * Reuses strict byte/base64/UTF-8/JSON/hash utility7852; never invokes its old parseHostedLog.
 * Gzip is the unchanged reviewed32MiB wrapperf4d735 with pinned pako1a98.
 * All selected original bytes remain authoritative; XML/JSON/text is decoded only explicitly.
 */
(function createCombined157afCoreReceiptDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,memberBytes:32*1024*1024,members:1024,zipBytes:128*1024*1024,expandedBytes:512*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f","source_tree":"ca4794a21569a009b603cb62645822dd3f20840b","event_head":"157af49f3f8073843c6bb5a89d70df3dc34ec2a5","base_commit":"86bfb6838065cc5703cf5fb989d1bc70b76e7c15","pull_request":206,"source_event":"pull_request","source_branch":"integration/phase6-native-closeout-20261204","source_workflow":".github/workflows/powers.yml","run_id":47501304718,"run_attempt":1,"run_terminal_required":false,"job_id":145615714735,"job_name":"build-and-test","job_conclusion":"failure","artifact_id":15925202216,"artifact_name":"huntersgates-test-results-e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f","artifact_bytes":3024222,"artifact_sha256":"c1ef0fa54de5376b7b5e6e803f728f5b78d9255bf2980850840478660ef2923d","helper_branch":"diagnostic/phase6-combined157af-core-originals-20261205","helper_parent":"157af49f3f8073843c6bb5a89d70df3dc34ec2a5","original_full_job_log":{"state":"retrieval_failed","git_blob":null,"bytes":null,"sha256":null,"original_request_count":1,"endpoint_consumed":true,"retry_allowed":false,"retrieval_receipt_blob":"2b6cd4cb183e2e5a0b8ce1efc9961a5dc5e69379","scope":"The core evidence owner's sole original full-job-log request returned Transport closed with no original log body and is permanently consumed. The saved 114-byte tool error is not a native log. This inspector never requests that log or an alternate endpoint."},"source_parents":["86bfb6838065cc5703cf5fb989d1bc70b76e7c15","157af49f3f8073843c6bb5a89d70df3dc34ec2a5"],"source_checkout_role":"pull_request_test_merge"};
const CANONICAL={".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},"addon/build.gradle":{"bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29","git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3"},"tools/fetch_addon_dependencies.py":{"bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf","git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549"},"tools/collect_addon_results.py":{"bytes":10550,"sha256":"ca24316a95807048c72524dc6c8b667d96d0f858a1e6bd32a87e9aba2d049925","git_blob":"51bfa843c00751b05250c4a5889e7e6470ee90e6"},"tools/compatibility.py":{"bytes":7475,"sha256":"b8145f755da03524b0d30846dd9c30f1d89467fad4e2f3b3a972d8d211c9ce9d","git_blob":"a0b8837c2bd983e88f77b5c51f0abb7febec9206"},"tools/family_evidence.py":{"bytes":4892,"sha256":"e5fc3f20ac4336be4c6615ebf976b52819a262244b4b83b0e89f4b0c4320b266","git_blob":"66226773f280865247c120dda8bdcb38a4597a50"},"tools/verify_god_acquisition.py":{"bytes":15558,"sha256":"cf3ca2fe6f66ebb198f3aba72004bfca197e7e70a23ebbb345d53d2de64f247f","git_blob":"405dbc355ed605e84317968eeff733f3a09c7e4b"},"tools/verify_npc_aegis_acquisition.py":{"bytes":24023,"sha256":"3c5622e40c4df6acd510a554e04f32d168eb72d6e8252ea25733685a8dd3fb94","git_blob":"fe7cf6a43dd9e29648e745dc4b0d015e19034b1c"}};
const SELECTED=[["gametest-without-society/gametest-results.xml","original-core-without-society.xml.gz",8388608,"original_collected_society_absence_native_report","utf8_xml"],["result.json","original-core-result.json.gz",8388608,"original_collector_result_and_source_commit","utf8_json"],["gametest-without-society/logs/latest.log","original-core-without-society-latest.log.gz",8388608,"original_collected_scrubbed_absence_file_log","utf8_text"],["god-acquisition/source-manifest.json","original-core-god-source-manifest.json.gz",8388608,"original_god_acquisition_source_manifest","utf8_json"],["npc-aegis-acquisition/source-manifest.json","original-core-npc-source-manifest.json.gz",8388608,"original_npc_acquisition_source_manifest","utf8_json"],["gametest-world/gametest-results.xml","original-core-full-native.xml.gz",8388608,"original_collected_full_profile_native_report","utf8_xml"],["god-acquisition/native.xml","original-core-god-native.xml.gz",8388608,"original_god_acquisition_native_report","utf8_xml"],["npc-aegis-acquisition/native.xml","original-core-npc-native.xml.gz",8388608,"original_npc_acquisition_native_report","utf8_xml"],["family-evidence-without-society.json","original-core-family-without-society.json.gz",8388608,"original_collector_absence_family_evidence","utf8_json"],["npc-aegis-acquisition/diagnostics.json","original-core-npc-diagnostics.json.gz",1048576,"original_npc_receipt_and_scrubbed_log_retention_record","utf8_json"],["npc-aegis-acquisition/latest.scrubbed.log","original-core-npc-latest.scrubbed.log.gz",2097152,"original_bounded_scrubbed_npc_file_log","utf8_text"],["god-acquisition/evidence.json","original-core-god-evidence.json.gz",8388608,"original_god_acquisition_evidence","utf8_json"],["npc-aegis-acquisition/evidence.json","original-core-npc-evidence.json.gz",8388608,"original_npc_acquisition_evidence","utf8_json"],["family-evidence.json","original-core-family-full.json.gz",8388608,"original_collector_full_profile_family_evidence","utf8_json"],["gametest-world/logs/latest.log","original-core-full-latest.log.gz",8388608,"original_collected_scrubbed_full_profile_file_log","utf8_text"]];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1])];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("CORE157AF_FRAME_"+code);}
function need(x,c){if(!x)fail(c);}
function obj(x){return x!==null&&typeof x==="object"&&!Array.isArray(x);}
function keys(x,expected,c){need(obj(x),c+"_OBJECT");const a=Object.keys(x).sort(),b=expected.slice().sort();need(a.length===b.length&&a.every((x,i)=>x===b[i]),c+"_KEYS");}
function int(x,min,max,c){need(Number.isSafeInteger(x)&&x>=min&&x<=max,c);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!obj(a)||!obj(b))return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));}
function checkId(x,max,c){keys(x,["bytes","sha256","git_blob"],c);int(x.bytes,0,max,c+"_BYTES");need(SHA1.test(x.git_blob||"")&&SHA256.test(x.sha256||""),c+"_DIGEST");}
for(const key of ["encodeUtf8Strict","decodeUtf8Strict","decodeBase64Strict","identityBytes","strictJson"])need(typeof U?.[key]==="function","PINNED_UTILITY_REQUIRED");
need(typeof decodeGzipBounded==="function","PINNED_32MIB_GZIP_DECODER_REQUIRED");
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
 const gz=h.name!=="inspection.json",selection=SELECTED.find(x=>x[1]===h.name);
 need(h.payload_format===(gz?"gzip":"raw")&&h.transport_encoding==="base64","TRANSPORT_FORMAT");
 checkId(h.payload,gz?LIMITS.payloadTotal:LIMITS.summaryBytes,"PAYLOAD_ID");
 checkId(h.original,gz?selection[2]:LIMITS.summaryBytes,"ORIGINAL_ID");
 if(!gz)need(same(h.payload,h.original),"RAW_ORIGINAL_IDENTITY");
 if(omitted)need(h.reason==="aggregate_4MiB_payload_budget","OMISSION_REASON");
}
function selectedBytesFromFrame(frame){
 const selection=SELECTED.find(x=>x[1]===frame?.header?.name);
 need(selection&&frame.header.payload_format==="gzip","SELECTED_GZIP_FRAME");
 const raw=decodeGzipBounded(rawFrame(frame),frame.header.original);
 need(raw instanceof Uint8Array&&raw.length<=selection[2]&&same(U.identityBytes(raw),frame.header.original),"SELECTED_GZIP_ORIGINAL_HASH");
 return raw;
}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="original_failed_combined157af_core_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.event_head===s.event_head&&r.base_commit===s.base_commit&&same(r.source_parents,s.source_parents)&&same(r.source_parents,[s.base_commit,s.event_head])&&r.source_checkout_role==="pull_request_test_merge"&&r.source_checkout_role===s.source_checkout_role&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_job_conclusion==="failure"&&r.strict_replay?.status==="not_requested"&&r.strict_replay.executed===false,"ORIGINAL_FAILURE_NO_REPLAY");
 need(obj(r.original_run_snapshot)&&r.original_run_snapshot.terminal_required===false,"SHARED_RUN_SCOPE");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PAYLOAD_LIMIT");
 need(same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members}),"REVIEWED_CORE_ARCHIVE_LIMITS");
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
 const expectedNames=["inspection.json"],originals=[];
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,limit,role,contentKind]=SELECTED[i],row=r.selected_original_exports[i],m=members.get(name);
  need(obj(row)&&row.name===name&&row.output===output&&row.limit===limit&&row.role===role&&row.content_kind===contentKind,"SELECTED_FIXED_PATH");
  if(!m||m.directory){need(row.status==="missing"&&!frames.has(output)&&!omissions.has(output),"MISSING_MEMBER_STATUS");originals.push({name,output,content_kind:contentKind,state:"missing"});continue;}
  const id={bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob};
  need(same(row.original,id)&&row.retained_in_original_zip===true,"SELECTED_ORIGINAL_ID");
  if(m.bytes>limit){need(row.status==="portable_omitted"&&row.reason==="individual_export_bound"&&!frames.has(output)&&!omissions.has(output),"INDIVIDUAL_OMISSION");originals.push({name,output,content_kind:contentKind,state:"individual_export_bound",original:id});continue;}
  checkId(row.payload,limit+65536,"SELECTED_PAYLOAD_ID");
  need(row.payload_format==="gzip"&&row.retained_in_inspection_artifact===true,"SELECTED_PAYLOAD_FORMAT");
  if(row.payload.bytes>LIMITS.payloadTotal){need(row.status==="portable_omitted"&&row.reason==="compressed_export_bound"&&row.compressed_limit===LIMITS.payloadTotal&&!frames.has(output)&&!omissions.has(output),"COMPRESSED_OMISSION");originals.push({name,output,content_kind:contentKind,state:"compressed_export_bound",original:id});continue;}
  need(row.status==="retained_in_inspection_artifact"&&row.portable_completion_requires_end_marker===true,"SELECTED_RETAINED");
  expectedNames.push(output);const f=frames.get(output)||omissions.get(output);
  need(f&&same(f.header.payload,row.payload)&&same(f.header.original,id),"SELECTED_FRAME_OR_OMISSION");
  if(frames.has(output)){
   selectedBytesFromFrame(f);
   f.header_original_bytes_verified=true;
   originals.push({name,output,content_kind:contentKind,state:"complete_original_bytes_verified",original:id});
  }else originals.push({name,output,content_kind:contentKind,state:"aggregate_payload_omitted",original:id});
 }
 need(same(expectedNames,observed),"EXACT_EXPORT_ORDER_AND_ACCOUNTING");
 return {expectedNames,originals,expanded};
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
 return {schema:1,kind:"verified_original_failed_combined157af_core_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  selected_originals:facts.originals,all_transported_original_gzip_bytes_verified:true,all_declared_exports_accounted_for:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["ZIP CRC/member/source claims are exact hosted receipts, not a second ZIP download by this decoder.","Raw original bytes/hash identities are authoritative; binary NBT is never decoded as text.","Gzip transport does not restore log lines already omitted or scrubbed by the original collector.","Missing, individually oversized and aggregate-omitted outputs remain explicit.","No target identity, relationship, assignment cause, native gameplay, verifier replay or qualification is inferred."]};
}
function originalBytes(parsed,output){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_combined157af_core_transport","PARSED_RESULT_REQUIRED");
 need(SELECTED.some(x=>x[1]===output),"FIXED_ORIGINAL_OUTPUT");
 const frame=parsed.frames.find(x=>x.header.name===output);need(frame,"ORIGINAL_NOT_TRANSPORTED");
 return selectedBytesFromFrame(frame);
}
function originalText(parsed,output){
 const selected=SELECTED.find(x=>x[1]===output);
 need(selected&&selected[4].startsWith("utf8_"),"TEXT_ROLE_REQUIRED_BINARY_EXCLUDED");
 const raw=originalBytes(parsed,output);
 return U.decodeUtf8Strict(raw,selected[2]);
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,originalBytes,originalText,limits:LIMITS,
 utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934",
 gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"});
})
