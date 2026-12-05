/* Pure V8 fixed dbee10 whole-report, retained-watchdog and whole-observer-section transport decoder. No I/O or native execution.
 * Dependency: exact reviewed utility blob 7852e040beff662ebf95dbcabb83d4003375c934.
 * Verify that source with Git helper28038, eval it, then pass the returned U here.
 * Only U strict byte/base64/UTF-8/JSON/hash methods are used; its old rail parser is NOT called.
 * Pass decodeGzipBounded from exact reviewed wrapper f4d735e47f3e25dec637b6d16be7045d6c1aac3a
 * with its pinned pako source. No gzip implementation or bound is changed here.
 */
(function createFerryFreshOpeningReportDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,reportBytes:16*1024*1024,pngBytes:2*1024*1024,memberBytes:16*1024*1024,members:512,zipBytes:128*1024*1024,expandedBytes:512*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c","source_tree":"4186f83a48a7523bc63bda990b9959c6bb7f53c4","event_head":"dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c","source_parent":"b0c9d0e12c1b2c04067f71e6339641b45fa64a17","source_role":"push_head","source_event":"push","source_branch":"diagnostic/phase6-ferry-prepared-door-retention-20261205","source_workflow":".github/workflows/phase6-ferry-prepared-door-retention.yml","run_id":47471492426,"run_attempt":1,"run_terminal_required":true,"run_conclusion":"failure","job_id":145520865885,"job_name":"rendered-coastal-ferry","job_conclusion":"failure","artifact_id":15912423851,"artifact_name":"huntersgates-modern-coastal-ferry-dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c","artifact_bytes":169902,"artifact_sha256":"dca66c820ca63ba13570b31da2f6c6c7f1ec56b143b572a4864a4c9f83c0dde2","expected_seed":70,"expected_country_size":4096,"helper_branch":"diagnostic/phase6-ferry-prepared-door-originals-20261205","helper_parent":"dbee10d4715adaaa6a0a4ddc2216bedafd3a2d7c","original_full_job_log":{"git_blob":"3da1cc5bfde22d3ac0cbfc8ebebfe35af8c35da7","bytes":958959,"sha256":"04426b4d6327200baa6468608cf20eebc7c93c1d857b689ebe4a81c1eb67b530","scope":"Already retrieved exactly once and preserved by root; provenance only. This inspector never requests that log.","retrieval_receipt_blob":"9994851d9c6d9b8a3f27c8142e648789e86b24e9"}};
const CANONICAL={".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},".github/workflows/modern-world.yml":{"bytes":14277,"sha256":"461069ac83459ad3378db3846ccf2e9f6531428b5bfe6e1ab0fe608d09f23f4f","git_blob":"84b0c23d80a6663a253d389ebda7ca4f2ba0026d"},"tools/verify_modern_ferry.py":{"bytes":11589,"sha256":"9ae18154eba05dc381164fd3dfb641861215fe4c4a090ac37a7bf66a7d80ae6d","git_blob":"a75ed2c14028cc387798c2728211822ee15dbff2"},"tools/verify_modern_smoke.py":{"bytes":15951,"sha256":"5e12129544e918e7f4f662e83b0d627309962f9ae530c4aafddded8491b47a04","git_blob":"ae496a0200738c546a8c8483b4f865632c81ba1b"},"tools/verify_client_smoke.py":{"bytes":154563,"sha256":"7b328680118caac573113de6127cfd2e3960e548da0ee61b1142f417548e32f3","git_blob":"bed659d55236c1bc7afaf86a434a92ac7ca7a156"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernWorldSmoke.java":{"bytes":56655,"sha256":"ffa91a870ef9439ab7f33c518f675f8fd178f239cfd38853173beb013ab98f1e","git_blob":"5f88e379828f77953f1d3787cb11d54bd2a48624"},"addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java":{"bytes":143617,"sha256":"d05d23ccf9ff682712681c7a2e1ab607cdb17cab4616caf368f5b6b863b5616f","git_blob":"06401be5cef3dd683d76f5e42554ac73b7f3319e"},"addon/src/clientTest/java/com/huntersandgates/test/client/CityFramebufferDetail.java":{"bytes":1556,"sha256":"7b3db2f6e9776175045c9502b8f9129354677d22e831b0ebeef8d04533839154","git_blob":"146cb14e51966dfe467262ddb5ec0d3722a20c76"},"addon/src/clientTest/java/com/huntersandgates/test/client/RailPassengerProtocolObservation.java":{"bytes":42965,"sha256":"8b145a5ef8bad3e411d99239e38176dd1248ba7ac66aacfd331ed046ed246e24","git_blob":"fcf7087caa02dc143dee0aefa073ee182eb6638c"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailNativeProtocolObservationMixin.java":{"bytes":8083,"sha256":"766043786f7cb8cec3dd994b145102f9b5c0987094f874aee239a6b032a65c3a","git_blob":"7219aa1d81dd0ca139085d104e5e7080a14f20db"},"addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailProtocolObservationPlugin.java":{"bytes":2703,"sha256":"3e5c690639cf998f8c032bcdd29099988b3235de073fcc466958d9dfd84db45b","git_blob":"69947259eb21e97670531d2ce70f5a6081900d31"},".github/workflows/phase6-ferry-prepared-door-retention.yml":{"bytes":2754,"sha256":"2b83e653da35c54188967c46d904075a6dbbed7da2553c900944663767d037dc","git_blob":"fbab874036bc0a131130b3cd52b796264c9aba18"},"addon/src/clientTest/java/com/huntersandgates/test/client/CityFixtureWatchdog.java":{"bytes":18713,"sha256":"07c63eea51054225218e78b78440ae0667fdb807bf082edfb69479b113a18917","git_blob":"9f45488951617244f11d0ed01b9bdb815af89581"}};
const SELECTED=[["result.json","original-result.json.gz",16777216,"original_report",null],["diagnostic-watchdog-modern-smoke.txt","original-watchdog-modern-smoke.txt",1048576,"original_watchdog",null]];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1]),"derived-protocol-sections.json.gz"];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("FERRY_FRESH_OPENING_REPORT_"+code);}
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
 const gz=h.name==="original-result.json.gz"||h.name==="derived-protocol-sections.json.gz";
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
function derivedSectionBytesFromFrame(frame){
 need(frame?.header?.name==="derived-protocol-sections.json.gz"&&frame.header.payload_format==="gzip","DERIVED_GZIP_FRAME");
 const raw=decodeGzipBounded(rawFrame(frame),frame.header.original);
 need(raw instanceof Uint8Array&&raw.length<=LIMITS.reportBytes&&same(U.identityBytes(raw),frame.header.original),"DERIVED_GZIP_ORIGINAL_HASH");
 return raw;
}
function replayWholeSection(row,frame,report,source){
 const out={derived_document_bytes_verified:false,raw_original_report_available:report!==null,
  section_key:row.section_key,section_present:row.section_present,whole_value_replayed_from_original:false,native_acceptance_granted:false,
  scope:"Derived JSON is separate from the authoritative complete original report. Missing, stale, capped or unavailable original observer evidence is not absence of native calls."};
 if(!frame){out.parse={state:"not_transported"};return out;}
 const raw=derivedSectionBytesFromFrame(frame);out.derived_document_bytes_verified=true;
 let document;
 try{document=U.strictJson(U.decodeUtf8Strict(raw,LIMITS.reportBytes),LIMITS.reportBytes);}
 catch(error){out.parse={state:"strict_parse_unavailable",reason:String(error.message).slice(0,180),gzip_uncompressed_bytes_verified:true};return out;}
 need(obj(document),"DERIVED_DOCUMENT_OBJECT");
 keys(document,["schema","kind","source_commit","original_report","report_parse_available","section_key","section_present","scope"].concat(row.section_present===true?["section"]:[]),"DERIVED_DOCUMENT");
 need(document.schema===1&&document.kind==="derived_whole_ferry_protocol_report_section"&&document.source_commit===source,"DERIVED_DOCUMENT_SOURCE");
 need(same(document.original_report,row.source_report)&&document.report_parse_available===row.report_parse_available&&document.section_key===row.section_key&&document.section_present===row.section_present&&typeof document.scope==="string","DERIVED_DOCUMENT_METADATA");
 if(report!==null){
  const present=Object.prototype.hasOwnProperty.call(report,row.section_key);
  need(document.report_parse_available===true&&document.section_present===present,"WHOLE_SECTION_PRESENCE_REPLAY");
  if(present)need(same(document.section,report[row.section_key]),"WHOLE_SECTION_VALUE_REPLAY");
  out.whole_value_replayed_from_original=true;
 }
 out.parse={state:"strict_utf8_json_parsed",gzip_uncompressed_bytes_verified:true,raw_report_values_not_rewritten:true};
 return out;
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
 need(obj(r)&&r.schema===1&&r.kind==="original_failed_ferry_fresh_opening_report_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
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
 const derived=r.derived_observer_export,reportMember=members.get("result.json");
 const sourceReport=reportMember&&!reportMember.directory?{bytes:reportMember.bytes,sha256:reportMember.sha256,git_blob:reportMember.git_blob}:null;
 need(obj(derived)&&derived.output==="derived-protocol-sections.json.gz"&&derived.role==="derived_whole_original_report_section"&&derived.section_key==="native_rail_protocol_observation"&&derived.limit===LIMITS.reportBytes,"DERIVED_FIXED_SCOPE");
 need(same(derived.source_report,sourceReport)&&typeof derived.report_parse_available==="boolean"&&(derived.report_parse_available?typeof derived.section_present==="boolean":derived.section_present===null),"DERIVED_REPORT_BINDING");
 checkId(derived.original,Number.MAX_SAFE_INTEGER,"DERIVED_DOCUMENT_ID");
 if(derived.original.bytes>LIMITS.reportBytes){
  need(derived.status==="portable_omitted"&&derived.reason==="derived_export_bound"&&!frames.has(derived.output)&&!omissions.has(derived.output),"DERIVED_INDIVIDUAL_OMISSION");
 }else{
  checkId(derived.payload,LIMITS.reportBytes+65536,"DERIVED_PAYLOAD_ID");
  need(derived.payload_format==="gzip"&&derived.retained_in_inspection_artifact===true,"DERIVED_PAYLOAD_FORMAT");
  if(derived.payload.bytes>LIMITS.payloadTotal){
   need(derived.status==="portable_omitted"&&derived.reason==="compressed_export_bound"&&derived.compressed_limit===LIMITS.payloadTotal&&!frames.has(derived.output)&&!omissions.has(derived.output),"DERIVED_COMPRESSED_OMISSION");
  }else{
   need(derived.status==="retained_in_inspection_artifact"&&derived.portable_completion_requires_end_marker===true,"DERIVED_RETAINED");
   const f=frames.get(derived.output)||omissions.get(derived.output);
   need(f&&same(f.header.payload,derived.payload)&&same(f.header.original,derived.original),"DERIVED_FRAME_OR_OMISSION");
   expectedNames.push(derived.output);
  }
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
 const derivedReplay=replayWholeSection(derived,frames.get(derived.output),report,s.source_commit);
 return {expectedNames,captures,reportParse,reportOriginalVerified,derivedReplay,expanded};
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
 return {schema:1,kind:"verified_original_failed_ferry_fresh_opening_report_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  capture_binding_replay:facts.captures,raw_report_parse:facts.reportParse,gzip_original_bytes_verified:facts.reportOriginalVerified,derived_observer_section_replay:facts.derivedReplay,all_declared_exports_accounted_for:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["ZIP CRC/member/source claims are exact hosted receipts, not a second ZIP download by this decoder.","The complete original report bytes retain any LAST8 preparation, native_waits and protocol values with their original snapshot/cap limits; the separately labeled derived observer document preserves its whole original value. The selected watchdog is a separate exact original member, when present.","Missing, stale, capped, parse-unavailable, individually oversized and aggregate-omitted evidence does not prove absent native calls.","No PNG payload is selected or decoded. Original archive member identities remain in the custody receipt.","No native gameplay, verifier replay, visual acceptance, later-leg completion or release qualification is granted."]};
}
function originalReportBytes(parsed){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_ferry_fresh_opening_report_transport","PARSED_RESULT_REQUIRED");
 const frame=parsed.frames.find(x=>x.header.name==="original-result.json.gz");need(frame,"REPORT_NOT_TRANSPORTED");
 return reportBytesFromFrame(frame);
}
function derivedObserverBytes(parsed){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_ferry_fresh_opening_report_transport","PARSED_RESULT_REQUIRED");
 const frame=parsed.frames.find(x=>x.header.name==="derived-protocol-sections.json.gz");need(frame,"DERIVED_SECTION_NOT_TRANSPORTED");
 return derivedSectionBytesFromFrame(frame);
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,originalReportBytes,derivedObserverBytes,limits:LIMITS,utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934",gzip_wrapper_blob:"f4d735e47f3e25dec637b6d16be7045d6c1aac3a"});
})
