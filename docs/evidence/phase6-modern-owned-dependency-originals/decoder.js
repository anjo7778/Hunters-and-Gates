/* Pure V8 fixed 529b Modern owned-dependency original transport decoder. No I/O or native execution.
 * Reuses strict byte/base64/UTF-8/JSON/hash utility7852; never invokes its old parseHostedLog.
 * Gzip is the unchanged reviewed32MiB wrapperf4d735 with pinned pako1a98.
 * All selected original bytes remain authoritative; XML/JSON/text is decoded only explicitly.
 */
(function createModernAsyncReceiptDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,memberBytes:32*1024*1024,members:1024,zipBytes:128*1024*1024,expandedBytes:512*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc","source_tree":"4056a1cca7e8ade5fcc6bb9b302c625c4da26484","event_head":"529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc","base_commit":"d21626fbcd48edea0596330955e480b6d56af0f5","source_event":"push","source_branch":"diagnostic/phase6-native-owned-dependency-observation-20261205","source_workflow":".github/workflows/phase6-native-owned-dependency-observation.yml","run_id":47488706602,"run_attempt":1,"run_terminal_required":true,"job_id":145576254814,"job_name":"native-modern","job_conclusion":"failure","artifact_id":15919424039,"artifact_name":"huntersgates-modern-native-529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc","artifact_bytes":42612,"artifact_sha256":"bc1dbdf950294b7b49f959c8e2e60f055744d7bb5f1a10e799e6461ed808e605","helper_branch":"diagnostic/phase6-modern-owned-dependency-originals-20261205","helper_parent":"529b11b3e4fd2d70f8f87a6478fd77a8bd696ffc","original_full_job_log":{"state":"retrieval_failed","git_blob":null,"bytes":null,"sha256":null,"original_request_count":1,"endpoint_consumed":true,"retry_allowed":false,"retrieval_receipt_blob":"7361635afe798fe49494c10153fe6ba89a3496c8","scope":"Root's sole original full-job-log request returned Transport closed and is consumed. The received 114-byte error body is not an original job log; the initial classification is explicitly superseded by the corrected retrieval receipt. No original log bytes were recovered. This inspector never requests that log or an alternate endpoint.","consumed_receipt_blob":"b2155a2c99c391f66149cd25753422c4bab64745"},"source_parents":["d21626fbcd48edea0596330955e480b6d56af0f5"],"source_checkout_role":"diagnostic_push_head","run_conclusion":"failure","required_job_steps":[{"number":6,"name":"Test physical roads, native engines, aircraft, ownership and civilian integration","status":"completed","conclusion":"failure"},{"number":7,"name":"Reject stale transport test holders when switching to the city-only runtime","status":"completed","conclusion":"skipped"},{"number":8,"name":"Verify optional Society absence with city and transport engines installed","status":"completed","conclusion":"skipped"},{"number":9,"name":"Restore the full test profile without inheriting absence-run outputs","status":"completed","conclusion":"skipped"},{"number":10,"name":"Preserve exact-source native acceptance records","status":"completed","conclusion":"success"},{"number":11,"name":"Run actions/upload-artifact@b7c566a772e6b6bfb58ed0dc250532a479d7789f","status":"completed","conclusion":"success"}],"terminal_metadata_blob":"6bd285168bf9f0e0a26046171f516b4f1f28f3eb"};
const CANONICAL={".github/workflows/modern-world.yml":{"bytes":14277,"sha256":"461069ac83459ad3378db3846ccf2e9f6531428b5bfe6e1ab0fe608d09f23f4f","git_blob":"84b0c23d80a6663a253d389ebda7ca4f2ba0026d"},".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},"addon/build.gradle":{"bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29","git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3"},"tools/fetch_addon_dependencies.py":{"bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf","git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549"},".github/workflows/phase6-native-owned-dependency-observation.yml":{"bytes":7549,"sha256":"086c755ff5767eefc2d5b310c15e8b9a9055b34ef4cd6fbf64a2f6311eabb0d4","git_blob":"d606262bfb9b1c91e249c0d800a72b11dd1ae3f7"},"addon/src/gameTest/java/com/huntersandgates/test/NativeTransportLandmarkGameTests.java":{"bytes":10880,"sha256":"ac7fc5a5f35e214fefd1eea427f92143eed0aa08f4ffd628a9eba89315f4f1f4","git_blob":"803a89f0ccf33341666dafa799b0b8ef805581c7"},"addon/src/gameTest/java/com/huntersandgates/test/RoadFurnitureGameTests.java":{"bytes":16120,"sha256":"5520420e42d9f64510604906060121e02c1e73866f3000a3a2f4b28987824b4e","git_blob":"b2c5790fe3d7250d5582f113ce040fb7e1121d7e"},"addon/src/gameTest/resources/META-INF/neoforge.mods.toml":{"bytes":1107,"sha256":"badce2247fa4cf81a80f5edb3106a6064e291ff409323b58fc3fa2eda9df734c","git_blob":"a3eb0f69db23be0e835abec913ba980749c06288"},"addon/src/gameTest/java/com/huntersandgates/test/NativeAsyncReadinessObservation.java":{"bytes":42643,"sha256":"3202d1ab2e1539ce1687fd07888cbe48867b904b0b4b440c7ada05bec909304d","git_blob":"419f10b24c478b08056392b79614a76c10df41c4"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncReadinessPlugin.java":{"bytes":961,"sha256":"35c1c4c2b4da347a648227d73cebf127f14c7932ef7a77d4d6e619c26c0544bb","git_blob":"3196bea1fd08c80e896fac3e9113c67c9b9a14e3"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncIoObservationMixin.java":{"bytes":3740,"sha256":"de1fe73c59d2374c101dfa0c89ecb85ac362e894d4e8f21072259e4922afb024","git_blob":"83fedfaf89216647143e41d13b3dd7f277d553a1"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncMailboxObservationMixin.java":{"bytes":828,"sha256":"413aae43b270d17a71a311f42c75d1aad496a5c11538dec336e4e5f4b89a962a","git_blob":"46aef4d5c887f1e9ee82d1b4e83dae22845f0cd7"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncEntityObservationMixin.java":{"bytes":1256,"sha256":"2e3a1ccf69ea7ed0ed8f29c62a539b66ddffd2d3d81aa00400d12824c2191df1","git_blob":"a44a90c6169682fe1cfcb3d2e52e393c18072497"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncEntityLoadObservationMixin.java":{"bytes":1208,"sha256":"4f67fd562994cb23db85ce6a0068283d8d3725648aed268653e092102372ef42","git_blob":"a47148f4ed632f888073a31084cc15a34b665c95"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncTickingObservationMixin.java":{"bytes":2053,"sha256":"1d2dbd36e943a083584a9ffbdf1fedca13b3c20fc29ad8c2e725e609c9413c7e","git_blob":"c0ff34ed6c38b6d8e0635a563d45695d4b2f6bd6"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncOwnedDependencyObservationMixin.java":{"bytes":1353,"sha256":"d5a6784e15b55a382bceb3c3f1e45017bba2d43a91be2bceed1706d7dbcb81fb","git_blob":"394a8e826c907358a592bf35f45dbc555b2d4857"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncLandmarkObservationMixin.java":{"bytes":944,"sha256":"24afbe5a6d0d595eebff3de56b2c534b938177ffba89d0a9234ed838e9a8f39c","git_blob":"6b65cbac8e56f25abab8e5cfc58b9a29f7fe786e"},"addon/src/gameTest/resources/huntersgates.game_test.async_readiness.mixins.json":{"bytes":565,"sha256":"df364f025acb5e10806f20b16a4194b4be95ba3cb1c880076cdda5b07ebf350a","git_blob":"1be6f9ab75ba10a2a7e3bf0b40971eccf9b70a56"},"addon/src/gameTest/java/com/huntersandgates/test/NativeLandmarkFailureObservation.java":{"bytes":30661,"sha256":"62de4508c0b4319398fc82a0f6cb7b166c2c03e1be71a50613e7b3379411e68f","git_blob":"76945f869378d096109fae6f1a0b21c89fe42b10"}};
const SELECTED=[["full-native.xml","original-full-native.xml.gz",8388608,"original_full_profile_native_report","utf8_xml"],["source.json","original-source.json.gz",8388608,"original_collector_source_record","utf8_json"],["full-landmark-async-readiness.json","original-full-landmark-async-readiness.json.gz",32768,"original_full_profile_landmark_async_readiness","utf8_json"],["full-cold_signal-async-readiness.json","original-full-cold_signal-async-readiness.json.gz",32768,"original_full_profile_cold_signal_async_readiness","utf8_json"],["full-landmark-failure-observation.json","original-full-landmark-failure-observation.json.gz",131072,"original_full_profile_landmark_failure_observation","utf8_json"],["without-society.xml","original-without-society.xml.gz",8388608,"original_society_absence_native_report","utf8_xml"],["without-society-landmark-async-readiness.json","original-without-society-landmark-async-readiness.json.gz",32768,"original_absence_profile_landmark_async_readiness","utf8_json"],["without-society-cold_signal-async-readiness.json","original-without-society-cold_signal-async-readiness.json.gz",32768,"original_absence_profile_cold_signal_async_readiness","utf8_json"],["without-society-landmark-failure-observation.json","original-without-society-landmark-failure-observation.json.gz",131072,"original_absence_profile_landmark_failure_observation","utf8_json"],["full-terrain-cost.json","original-full-terrain-cost.json.gz",8388608,"original_full_profile_terrain_cost","utf8_json"],["full-coarse-survey-cost.json","original-full-coarse-survey-cost.json.gz",8388608,"original_full_profile_coarse_survey_cost","utf8_json"],["without-society-terrain-cost.json","original-without-society-terrain-cost.json.gz",8388608,"original_absence_profile_terrain_cost","utf8_json"],["without-society-coarse-survey-cost.json","original-without-society-coarse-survey-cost.json.gz",8388608,"original_absence_profile_coarse_survey_cost","utf8_json"],["full-weapon-funds-observations.log","original-full-weapon-funds-observations.log.gz",262144,"original_full_profile_bounded_funds_observations","utf8_text"],["without-society-weapon-funds-observations.log","original-without-society-weapon-funds-observations.log.gz",262144,"original_absence_profile_bounded_funds_observations","utf8_text"],["weapon-funds-retention.json","original-weapon-funds-retention.json.gz",1048576,"original_collector_retention_record","utf8_json"]];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1])];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("MODERN_ASYNC_FRAME_"+code);}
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
 need(obj(r)&&r.schema===1&&r.kind==="original_failed_modern_async_readiness_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.event_head===s.event_head&&r.base_commit===s.base_commit&&same(r.source_parents,s.source_parents)&&same(r.source_parents,[s.base_commit])&&s.source_commit===s.event_head&&r.source_checkout_role==="diagnostic_push_head"&&r.source_checkout_role===s.source_checkout_role&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_job_conclusion==="failure"&&r.strict_replay?.status==="not_requested"&&r.strict_replay.executed===false,"ORIGINAL_FAILURE_NO_REPLAY");
 need(obj(r.original_run_snapshot)&&r.original_run_snapshot.terminal_required===true&&r.original_run_snapshot.status==="completed"&&r.original_run_snapshot.conclusion===s.run_conclusion,"TERMINAL_ISOLATED_RUN_SCOPE");
 need(Array.isArray(r.original_steps),"ORIGINAL_STEPS");
 for(const required of s.required_job_steps){
  const found=r.original_steps.filter(step=>obj(step)&&step.number===required.number);
  need(found.length===1&&Object.entries(required).every(([key,value])=>found[0][key]===value),"FIXED_FULL_FAILURE_SKIPPED_ABSENCE_AND_CUSTODY_STEPS");
 }
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PAYLOAD_LIMIT");
 need(same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members}),"REVIEWED_NATIVE_MODERN_ARCHIVE_LIMITS");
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
 const selectedNames=new Set(SELECTED.map(x=>x[0]));
 const unselected=Array.from(members.values()).filter(m=>!m.directory&&!selectedNames.has(m.name)).map(m=>m.name);
 need(Array.isArray(r.unselected_regular_members)&&r.unselected_regular_members.every(x=>typeof x==="string")&&same(r.unselected_regular_members.slice().sort(),unselected.sort()),"EXACT_UNSELECTED_REGULAR_MEMBER_ACCOUNTING");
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
 return {schema:1,kind:"verified_original_failed_modern_async_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  selected_originals:facts.originals,all_transported_original_gzip_bytes_verified:true,all_declared_exports_accounted_for:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["ZIP CRC/member/source claims are exact hosted receipts, not a second ZIP download by this decoder.","Raw original bytes/hash identities are authoritative; binary NBT is never decoded as text.","Gzip transport does not restore log lines already omitted or scrubbed by the original collector.","Missing, individually oversized and aggregate-omitted outputs remain explicit.","No native failure predicate, pending-future causality, worker relationship, gameplay repair, verifier replay or qualification is inferred."]};
}
function originalBytes(parsed,output){
 need(obj(parsed)&&parsed.kind==="verified_original_failed_modern_async_transport","PARSED_RESULT_REQUIRED");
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
