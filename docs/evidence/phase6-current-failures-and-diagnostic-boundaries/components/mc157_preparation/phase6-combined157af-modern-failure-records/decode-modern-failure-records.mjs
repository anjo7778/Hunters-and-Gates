/* Pure V8 fixed combined157af Modern retained-failure transport decoder. No I/O or native execution.
 * Reuses strict utility7852; never invokes its old parseHostedLog.
 * Gzip is unchanged reviewed32MiB wrapperf4d735 with pinned pako1a98.
 * Only the new custody artifact is represented. The spent native original endpoint is forbidden.
 * Binary inner ZIP bytes remain binary; all selected original bytes/hashes are authoritative.
 */
(function createCombined157afModernFailureDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,memberBytes:32*1024*1024,members:1024,zipBytes:128*1024*1024,expandedBytes:512*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"8ca363e3909e987d0d7e70c0f703fa570c597792","source_tree":"539a6baac5b2741e1cd797aff92e45b96bd4bb5d","event_head":"8ca363e3909e987d0d7e70c0f703fa570c597792","base_commit":"157af49f3f8073843c6bb5a89d70df3dc34ec2a5","source_parents":["157af49f3f8073843c6bb5a89d70df3dc34ec2a5"],"source_checkout_role":"custody_reader_push_head","source_event":"push","source_branch":"diagnostic/phase6-combined157af-modern-originals-20261205","source_workflow":".github/workflows/phase6-combined157af-modern-originals.yml","run_id":47506750258,"run_attempt":1,"run_terminal_required":true,"run_conclusion":"success","job_id":145632653573,"job_name":"inspect-original-failed-native-modern","job_conclusion":"success","artifact_id":15926916846,"artifact_name":"phase6-original-native-modern-47506750258","artifact_bytes":82959,"artifact_sha256":"9cd24ec9050dd9220b8c5f967074084ed642b077ce40ccf885d4404fb3fd8f6a","helper_branch":"diagnostic/phase6-combined157af-modern-failure-records-20261205","helper_parent":"8ca363e3909e987d0d7e70c0f703fa570c597792","forbidden_original_artifact_id":15925531482,"retained_original_zip_identity":{"bytes":37932,"sha256":"207a479c8c3c117e32de7510b2c1b76471b4640412e37647a3caf88235ffa7b6","git_blob":"f2ddbcccef1064d9776c68f430f61ea97b789587"},"retained_first_inspection_identity":{"bytes":27652,"sha256":"4d1d306aaf724851c718d8ec8a98f63e9a0649210fc6b0190722e6317c125ccd","git_blob":"b18d8729855b853cd7c85818f4c15a29164caf85"},"retained_members":[{"name":"full-arsenal-cast-failure-observation.json","identity":{"bytes":3755,"sha256":"5bb42e504cb79a7042a487264aa4e6dc039de599c1c02a5c5839004bd3b63b60","git_blob":"dd941236051b813c1c106c0f98ee844dc4c4e70e"}},{"name":"full-residence--2963563_-60_10076705-readiness-failure.json","identity":{"bytes":28779,"sha256":"49d20b4c1de8dee281884f2bfef30156ca2a9a434f1954dcb0369a027d4f091a","git_blob":"cc29a51aa190ad0be0c30616f6fce4edc610fb36"}},{"name":"full-roadside-recovery--2963550_-60_10076667-readiness-failure.json","identity":{"bytes":33364,"sha256":"c35fd3d37691806ddc65f3e2fc8a2077876fa7bbc553ba22ee366437f3523d7f","git_blob":"730f9c561857dc11711a7fa35a2f61cc4578cee9"}}],"first_inspection_spec":{"schema":1,"ready":true,"repository":"anjo7778/Hunters-and-Gates","source_commit":"e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f","source_tree":"ca4794a21569a009b603cb62645822dd3f20840b","event_head":"157af49f3f8073843c6bb5a89d70df3dc34ec2a5","base_commit":"86bfb6838065cc5703cf5fb989d1bc70b76e7c15","pull_request":206,"source_event":"pull_request","source_branch":"integration/phase6-native-closeout-20261204","source_workflow":".github/workflows/powers.yml","run_id":47501304718,"run_attempt":1,"run_terminal_required":false,"job_id":145615714937,"job_name":"modern-smoke / native-modern","job_conclusion":"failure","artifact_id":15925531482,"artifact_name":"huntersgates-modern-native-e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f","artifact_bytes":37932,"artifact_sha256":"207a479c8c3c117e32de7510b2c1b76471b4640412e37647a3caf88235ffa7b6","helper_branch":"diagnostic/phase6-combined157af-modern-originals-20261205","helper_parent":"157af49f3f8073843c6bb5a89d70df3dc34ec2a5","original_full_job_log":{"state":"retrieval_failed","git_blob":null,"bytes":null,"sha256":null,"original_request_count":1,"endpoint_consumed":true,"retry_allowed":false,"retrieval_receipt_blob":"5ca2c6a565d00d6f5a74ab603b602ee2a8af320e","scope":"The native evidence owner's sole original full-job-log request returned Transport closed and is consumed. This inspector never requests that log or an alternate endpoint.","consumed_receipt_blob":"99b8b1184ccda20bee92b61a6a51c137f4a532b5"},"source_parents":["86bfb6838065cc5703cf5fb989d1bc70b76e7c15","157af49f3f8073843c6bb5a89d70df3dc34ec2a5"],"source_checkout_role":"pull_request_test_merge","required_job_steps":[{"number":6,"name":"Test physical roads, native engines, aircraft, ownership and civilian integration","status":"completed","conclusion":"failure"},{"number":7,"name":"Reject stale transport test holders when switching to the city-only runtime","status":"completed","conclusion":"skipped"},{"number":8,"name":"Verify optional Society absence with city and transport engines installed","status":"completed","conclusion":"skipped"},{"number":9,"name":"Restore the full test profile without inheriting absence-run outputs","status":"completed","conclusion":"skipped"},{"number":10,"name":"Preserve exact-source native acceptance records","status":"completed","conclusion":"success"},{"number":11,"name":"Run actions/upload-artifact@b7c566a772e6b6bfb58ed0dc250532a479d7789f","status":"completed","conclusion":"success"}],"terminal_metadata_blob":"440b6db779759dae1f9ab435ceebffe9bd2d9347","artifact_metadata_blob":"7169269e1676b5e8b7acacc37fba04b1eabfd117"},"first_recovery_proof":"40ce76f69aa6172e2df2b54894212d3a3dbb3501","acquisition_scope":"Only the never-acquired retained-copy artifact15926916846 is requested. Original artifact15925531482 and all original/helper log endpoints are forbidden."};
const CANONICAL={".github/workflows/modern-world.yml":{"bytes":14277,"sha256":"461069ac83459ad3378db3846ccf2e9f6531428b5bfe6e1ab0fe608d09f23f4f","git_blob":"84b0c23d80a6663a253d389ebda7ca4f2ba0026d"},".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},"addon/build.gradle":{"bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29","git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3"},"tools/fetch_addon_dependencies.py":{"bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf","git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549"},".github/workflows/phase6-combined157af-modern-originals.yml":{"bytes":38748,"sha256":"6b7874d1fd3fc1864a5cfde11a9d42e2a45f3116369b96916cf7d55bbb702300","git_blob":"05e1b1ad86a47bbf56d42d4b855af7d8f28e6574"},"addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArmamentGameTests.java":{"bytes":11146,"sha256":"f16b5252e6452251dec89537af7adbe22b978f83511292a3f83d780c8d38c9e8","git_blob":"8d4b4545f9ce509e5ad00f8d2c0017070882920a"},"addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalMasteryPlaythrough.java":{"bytes":7780,"sha256":"e8dd7dea8114363c70f2d9fecc5854790cdfa1ff2d83ea7f2098fa8effcd603d","git_blob":"d05eede9efab8818eb9575598444271dc5bc8de5"},"addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalCastFailureObservation.java":{"bytes":9771,"sha256":"41325330ef7fa3756372f809db81784523cd793523b47c25971a3d05999f2d15","git_blob":"79fbb873de8f9ac2d9eb601c8a9026edef743526"},"addon/src/gameTest/java/com/huntersandgates/test/NativeTransportRecoveryGameTests.java":{"bytes":22079,"sha256":"63942fd7de9855790fe440eef42ff9ce8380350d8c01fdcb98b2f541bf5ab948","git_blob":"68c6db612ee2082bc1242583c0fa08c8d2f5f9d6"},"addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityLifeGameTests.java":{"bytes":122134,"sha256":"5526e36b283c96b68fe099d1b9eba23c6c3261dc06f8eed3267ae83dada7426d","git_blob":"3fd349284d7d029f160065590dbb7ba5bca97f54"},"addon/src/gameTest/java/com/huntersandgates/test/NativeEntityReadinessFailureObservation.java":{"bytes":16009,"sha256":"8bee42fdc386ac905d6a366bd17703639fd94a5f6f5604a92c416d75dcdd478f","git_blob":"367b3b8e0e3cad05ef0c0b2660b44ba247c30d44"}};
const SELECTED=[["inspection.json","original-first-inspection.json.gz",1048576,"first_custody_inspection","utf8_json","outer",{"bytes":27652,"sha256":"4d1d306aaf724851c718d8ec8a98f63e9a0649210fc6b0190722e6317c125ccd","git_blob":"b18d8729855b853cd7c85818f4c15a29164caf85"}],["original.zip","original-native-modern.zip.gz",33554432,"retained_original_native_archive","binary_zip","outer",{"bytes":37932,"sha256":"207a479c8c3c117e32de7510b2c1b76471b4640412e37647a3caf88235ffa7b6","git_blob":"f2ddbcccef1064d9776c68f430f61ea97b789587"}],["full-arsenal-cast-failure-observation.json","original-arsenal-cast-failure-observation.json.gz",8388608,"original_full_arsenal_cast_failure_observation","utf8_json","inner",{"bytes":3755,"sha256":"5bb42e504cb79a7042a487264aa4e6dc039de599c1c02a5c5839004bd3b63b60","git_blob":"dd941236051b813c1c106c0f98ee844dc4c4e70e"}],["full-residence--2963563_-60_10076705-readiness-failure.json","original-residence-readiness-failure.json.gz",8388608,"original_full_residence_readiness_failure_observation","utf8_json","inner",{"bytes":28779,"sha256":"49d20b4c1de8dee281884f2bfef30156ca2a9a434f1954dcb0369a027d4f091a","git_blob":"cc29a51aa190ad0be0c30616f6fce4edc610fb36"}],["full-roadside-recovery--2963550_-60_10076667-readiness-failure.json","original-roadside-recovery-readiness-failure.json.gz",8388608,"original_full_roadside_recovery_readiness_failure_observation","utf8_json","inner",{"bytes":33364,"sha256":"c35fd3d37691806ddc65f3e2fc8a2077876fa7bbc553ba22ee366437f3523d7f","git_blob":"730f9c561857dc11711a7fa35a2f61cc4578cee9"}]];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1])];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("SAVED_MODERN_LANDMARK_FRAME_"+code);}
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
function manifest(rows,declaredCount,label){
 need(Array.isArray(rows)&&rows.length>0&&rows.length<=LIMITS.members&&declaredCount===rows.length,label+"_MEMBER_COUNT");
 const members=new Map(),folded=new Set();let expanded=0;
 for(const m of rows){
  keys(m,["name","directory","crc32","bytes","sha256","git_blob"],label+"_MEMBER");
  need(typeof m.name==="string"&&m.name.length>0&&!m.name.startsWith("/")&&!/[\\:\x00-\x1f\x7f]/.test(m.name)&&!m.name.split("/").includes(".."),label+"_MEMBER_NAME");
  const normalized=m.name.endsWith("/")?m.name.slice(0,-1):m.name;need(normalized.split("/").every(x=>x!==""&&x!=="."),label+"_MEMBER_CANONICAL_NAME");
  need(!members.has(m.name)&&!folded.has(m.name.toLowerCase()),label+"_MEMBER_DUPLICATE");
  need(typeof m.directory==="boolean"&&/^[0-9a-f]{8}$/.test(m.crc32),label+"_MEMBER_KIND_CRC");
  checkId({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},LIMITS.memberBytes,label+"_MEMBER_ID");
  if(m.directory)need(m.name.endsWith("/")&&m.bytes===0&&m.crc32==="00000000",label+"_DIRECTORY");
  else need(!m.name.endsWith("/"),label+"_REGULAR_MEMBER_SLASH");
  expanded+=m.bytes;need(expanded<=LIMITS.expandedBytes,label+"_EXPANDED_BOUND");members.set(m.name,m);folded.add(m.name.toLowerCase());
 }
 return {members,expanded};
}
function memberIdentity(m){return m?{bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob}:null;}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="saved_copy_combined157af_modern_failure_records_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.event_head===s.event_head&&r.base_commit===s.base_commit&&same(r.source_parents,s.source_parents)&&same(r.source_parents,[s.base_commit])&&r.source_checkout_role==="custody_reader_push_head"&&r.source_checkout_role===s.source_checkout_role&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_saved_copy_spec,s),"RECEIPT_CUSTODY_SOURCE");
 need(s.source_commit===s.event_head&&s.helper_parent===s.source_commit&&s.artifact_id===15926916846&&s.forbidden_original_artifact_id===15925531482&&s.artifact_id!==s.forbidden_original_artifact_id,"SAVED_COPY_ONLY");
 need(r.custody_job_conclusion==="success"&&r.original_native_job_conclusion==="failure"&&r.strict_replay?.status==="not_requested"&&r.strict_replay.executed===false,"NO_NATIVE_ACCEPTANCE_OR_REPLAY");
 need(obj(r.custody_run_snapshot)&&r.custody_run_snapshot.terminal_required===true&&r.custody_run_snapshot.status==="completed"&&r.custody_run_snapshot.conclusion==="success","TERMINAL_CUSTODY_RUN");
 for(const k of ["inner_manifest_matches_first_inspection","all_outer_member_crcs_checked","all_inner_member_crcs_checked","all_outer_members_unchanged_after_inspection","all_inner_members_unchanged_after_inspection","outer_zip_hash_unchanged_after_inspection","inner_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.outer_custody_zip,LIMITS.zipBytes,"OUTER_ZIP_ID");need(r.outer_custody_zip.bytes===s.artifact_bytes&&r.outer_custody_zip.sha256===s.artifact_sha256&&r.outer_custody_zip_retained_in_inspection_artifact==="custody-artifact.zip","FIXED_OUTER_ZIP");
 need(same(r.inner_original_zip,s.retained_original_zip_identity)&&same(r.first_inspection_identity,s.retained_first_inspection_identity),"FIXED_RETAINED_CHAIN_IDENTITIES");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PAYLOAD_LIMIT");
 const layerLimits={zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members};
 need(same(r.archive_limits,{outer:layerLimits,inner:layerLimits,combined_expanded:LIMITS.expandedBytes}),"UNCHANGED_LAYER_AND_COMBINED_LIMITS");
 need(same(r.acquisition,{requested_artifact_id:s.artifact_id,artifact_download_call_sites:1,forbidden_original_artifact_id:s.forbidden_original_artifact_id,original_artifact_request_permitted:false,any_job_log_request_permitted:false}),"SINGLE_NEW_CUSTODY_REQUEST_SCOPE");
 keys(scope,["native_acceptance_granted","custody_job","original_native_job","strict_replay","archive","outer_members","inner_members"],"SCOPE");
 need(scope.native_acceptance_granted===false&&scope.custody_job==="success"&&scope.original_native_job==="failure"&&scope.strict_replay==="not_requested"&&same(scope.archive,r.outer_custody_zip),"SCOPE_BINDING");
 const outer=manifest(r.outer_members,scope.outer_members,"OUTER"),inner=manifest(r.inner_members,scope.inner_members,"INNER");
 const expanded=outer.expanded+inner.expanded;need(expanded<=LIMITS.expandedBytes&&expanded===r.combined_expanded_bytes,"COMBINED_EXPANSION");
 need(same(memberIdentity(outer.members.get("inspection.json")),s.retained_first_inspection_identity)&&outer.members.get("inspection.json").directory===false,"FIRST_INSPECTION_OUTER_MEMBER");
 need(same(memberIdentity(outer.members.get("original.zip")),s.retained_original_zip_identity)&&outer.members.get("original.zip").directory===false,"INNER_ZIP_OUTER_MEMBER");
 for(const selection of s.retained_members){const member=inner.members.get(selection.name);need(member&&same(memberIdentity(member),selection.identity)&&member.directory===false,"EXACT_FAILURE_INNER_MEMBER");}
 need(Array.isArray(r.canonical_custody_sources)&&r.canonical_custody_sources.length===Object.keys(CANONICAL).length,"CANONICAL_COUNT");
 const seenSources=new Set();for(const x of r.canonical_custody_sources){need(obj(x)&&typeof x.path==="string"&&!seenSources.has(x.path)&&CANONICAL[x.path]&&same({bytes:x.bytes,sha256:x.sha256,git_blob:x.git_blob},CANONICAL[x.path]),"CANONICAL_SOURCE_HASH");seenSources.add(x.path);}
 need(Array.isArray(r.selected_original_exports)&&r.selected_original_exports.length===SELECTED.length,"SELECTED_COUNT");
 const expectedNames=["inspection.json"],originals=[];let firstBytes=null,innerZipVerified=false;
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,limit,role,contentKind,layer,expectedId]=SELECTED[i],row=r.selected_original_exports[i],m=(layer==="outer"?outer:inner).members.get(name);
  need(obj(row)&&row.name===name&&row.output===output&&row.limit===limit&&row.role===role&&row.content_kind===contentKind&&row.layer===layer,"SELECTED_FIXED_PATH_AND_LAYER");
  need(m&&!m.directory&&m.bytes<=limit&&same(memberIdentity(m),expectedId)&&same(row.original,expectedId)&&row.retained_through_custody_chain===true,"REQUIRED_SELECTED_ORIGINAL_ID");
  checkId(row.payload,limit+65536,"SELECTED_PAYLOAD_ID");need(row.payload_format==="gzip"&&row.retained_in_inspection_artifact===true,"SELECTED_PAYLOAD_FORMAT");
  if(row.payload.bytes>LIMITS.payloadTotal){need(row.status==="portable_omitted"&&row.reason==="compressed_export_bound"&&row.compressed_limit===LIMITS.payloadTotal&&!frames.has(output)&&!omissions.has(output),"COMPRESSED_OMISSION");originals.push({name,output,layer,content_kind:contentKind,state:"compressed_export_bound",original:expectedId});continue;}
  need(row.status==="retained_in_inspection_artifact"&&row.portable_completion_requires_end_marker===true,"SELECTED_RETAINED");
  expectedNames.push(output);const f=frames.get(output)||omissions.get(output);need(f&&same(f.header.payload,row.payload)&&same(f.header.original,expectedId),"SELECTED_FRAME_OR_OMISSION");
  if(frames.has(output)){
   const raw=selectedBytesFromFrame(f);f.header_original_bytes_verified=true;
   if(output==="original-first-inspection.json.gz")firstBytes=raw;
   if(output==="original-native-modern.zip.gz")innerZipVerified=true;
   originals.push({name,output,layer,content_kind:contentKind,state:"complete_original_bytes_verified",original:expectedId});
  }else originals.push({name,output,layer,content_kind:contentKind,state:"aggregate_payload_omitted",original:expectedId});
 }
 need(same(expectedNames,observed),"EXACT_EXPORT_ORDER_AND_ACCOUNTING");
 let firstReceiptReplayed=false;
 if(firstBytes!==null){
  const first=U.strictJson(U.decodeUtf8Strict(firstBytes,1024*1024),1024*1024),original=s.first_inspection_spec;
  need(obj(first)&&first.schema===1&&first.kind==="original_failed_combined157af_native_modern_custody_only"&&first.inspection_complete===true&&first.native_acceptance_granted===false,"ORIGINAL_FIRST_RECEIPT_KIND");
  need(first.inspection_commit===s.source_commit&&same(first.fixed_original_spec,original)&&first.original_job_conclusion==="failure"&&same(first.original_zip,s.retained_original_zip_identity)&&first.original_zip_retained_in_inspection_artifact==="original.zip","ORIGINAL_FIRST_RECEIPT_CHAIN");
  need(first.source===original.source_commit&&first.source_tree===original.source_tree&&same(first.source_parents,original.source_parents)&&first.source_checkout_role==="pull_request_test_merge"&&first.event_head===original.event_head&&first.base_commit===original.base_commit,"ORIGINAL_NATIVE_SOURCE_ROLE");
  for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(first[k]===true,"ORIGINAL_FIRST_CUSTODY_"+k);
  need(same(first.members,r.inner_members),"COMPLETE_INNER_MANIFEST_REPLAYED_FROM_FIRST_RECEIPT");
  firstReceiptReplayed=true;
 }
 return {expectedNames,originals,expanded,firstReceiptReplayed,innerZipVerified};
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
 return {schema:1,kind:"verified_saved_copy_combined157af_modern_failure_records_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  selected_originals:facts.originals,all_transported_original_gzip_bytes_verified:true,all_declared_exports_accounted_for:true,
  outer_zip_bytes_independently_verified_by_this_parser:false,
  retained_inner_original_zip_bytes_verified:facts.innerZipVerified,
  complete_first_receipt_and_inner_manifest_replayed:facts.firstReceiptReplayed,
  limitations:["Outer/inner CRC and extraction checks are hosted custody facts, not ZIP execution or decompression by this V8 parser.","The retained inner ZIP is independently full-hash checked only when its gzip original is transported; the outer custody ZIP is not exported here.","The first complete custody receipt is replayed against the inner member manifest only when its original bytes are transported.","All five exact originals retain raw bytes. Binary ZIP is never passed to the text accessor; the three original failure JSONs are not interpreted or normalized.","Compressed and aggregate portable omissions remain explicit; required chain members missing or hash-mismatched make hosted inspection fail.","The original native job remains failed. No weapon or readiness cause, native success, verifier replay, original endpoint retry or Phase6 qualification is inferred."]};
}
function originalBytes(parsed,output){
 need(obj(parsed)&&parsed.kind==="verified_saved_copy_combined157af_modern_failure_records_transport","PARSED_RESULT_REQUIRED");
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
