/* Pure V8 fixed retained-copy current regenerated source decoder. No I/O or execution.
 * Strict utility 7852e040beff662ebf95dbcabb83d4003375c934 must be independently verified.
 * Producer 02c9eb4ea397a80673d20c5cf6a61b611f9ffb4a; workflow 897e6073db76c21d826c5a942d2450b11d83a638.
 * Current 7cb486 archive provenance is distinct from unrecovered historical cc2300.
 */
(function createRetainedRegeneratedSourceDecoder(U) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,receiptBytes:84167,memberBytes:16*1024*1024,members:512,expandedBytes:512*1024*1024,zipBytes:128*1024*1024,innerMemberBytes:2*1024*1024,manifestBytes:8*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"de2bede323f6090b90e2ad4f02c268751f98c4c7","source_tree":"ad099a2e13072e83d6ca954115b0d6f146b97948","source_parent":"0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b","source_role":"push_head","source_event":"push","source_branch":"diagnostic/phase6-pinned-io-mismatch-inspection-20261205","source_workflow":".github/workflows/phase6-pinned-io-mismatch-inspection.yml","source_workflow_git_blob":"7e0088ca3ba13c73b84fecb812314fd60ad28eb6","run_id":47469307909,"run_attempt":1,"run_conclusion":"success","job_id":145513752878,"job_name":"inspect-retained-source-mismatch","job_conclusion":"success","artifact_id":15911565129,"artifact_name":"phase6-original-io-source-mismatch-47469307909","artifact_bytes":17198684,"artifact_sha256":"5cde0638460e8dad10206cc34bd919c3d1a798e412f62745d9cfc13a95cea2f2","helper_branch":"diagnostic/phase6-retained-regenerated-native-source-20261205","helper_parent":"de2bede323f6090b90e2ad4f02c268751f98c4c7","tested_source_commit":"d285f20293a1d60d08a8604749ab5467f4c59d6c","expected_receipt":{"path":"inspection.json","bytes":84167,"sha256":"e42a97f672f94251a47dbce8ce386e856996cac4131c64193de2132e5d761c4e","git_blob":"e023125164420058566ebd41366d42b4ca0fa85e"},"expected_inner_archive":{"path":"inputs/sourcesWithNeoForge.zip","bytes":9400903,"sha256":"7cb48653ca94f9d43eda6f8b3b56d0503815cd07b76a5405f91297fa73f7bfd3","git_blob":"7a8e9ac90cd3ed7335307636c037d7558d681897"},"expected_manifest":{"path":"source-archive-member-manifest.json","bytes":5722764,"sha256":"c77416cba17d02f18fdf237d2b41f46142d10e77ec9959dcc45cf57643689593","git_blob":"dfbea8e01ab274b703d11f66bc8b1e9ddfc5861c","members":7342,"expanded_bytes":34038415},"expected_previous_outer_zip":{"path":"original.zip","bytes":8193620,"sha256":"3621b57c47eddbc939e0a8f06f2378289ff36efb215fb769910155b6d09a0846","git_blob":"b5efbee985c15d16cf15608e718c98cfb351658e"},"metadata_binding":"bc84fd693c8bd6cd4eaab06430db9d379fd1d4f9","original_actions_log":{"git_blob":"f91e48565d5d710b8c7ff3f09fff8863843148a2","bytes":1022078,"sha256":"a1fe575058bc147b8c90590999c810d9c67691bf66b869d3d87bf07b9db0c4db","custody":"6dbd31e925a527b373ebaeb7ed360ec2693f5ea4","scope":"Already consumed and saved by root. This inspector never requests any Actions log or reruns materialization."},"event_head":"de2bede323f6090b90e2ad4f02c268751f98c4c7","previous_acquisition":{"artifact_id":15908906435,"consumed_receipt":"aff4d9037fcc77f4e9b210a0a14aa7a77a114f2f","reacquisition_forbidden":true,"source_commit":"0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b","source_tree":"f670de1f88f900518b0d65a13be515740d223340","source_parent":"d285f20293a1d60d08a8604749ab5467f4c59d6c","inspection_kind":"retained_mismatching_source_archive_comparison"},"historical_archive":{"filename":"sourcesWithNeoForge.zip","historical_cache_filename":"sourcesWithNeoForge_c27764b7a30f2bf728484099f782a0465b572a3f_output.zip","bytes":9400903,"sha256":"cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3"},"historical_archive_recovered":false,"historical_member_identity_claimed":false,"source_generation":{"neoforge":"21.1.259","moddev":"2.0.149","scope":"Current regenerated source bytes from the exact retained pinned pipeline archive; not historical member identity or installed runtime bytecode identity."},"requested_source_members":["net/minecraft/world/entity/item/ItemEntity.java","net/minecraft/world/entity/player/Player.java","net/minecraft/world/entity/Entity.java","net/minecraft/server/network/ServerGamePacketListenerImpl.java","net/minecraft/Util.java","net/minecraft/util/thread/ProcessorHandle.java","net/minecraft/world/level/chunk/storage/ChunkStorage.java","net/minecraft/world/level/chunk/storage/RegionFileStorage.java","net/minecraft/world/level/chunk/storage/RegionFile.java","net/minecraft/server/level/WorldGenRegion.java","net/minecraft/world/level/levelgen/blending/Blender.java","net/minecraft/world/level/Level.java"],"limits":{"inner_archive":16777216,"inner_member":2097152,"inner_expanded":268435456,"inner_members":32768,"manifest":8388608,"selected_source_total":2097152,"source_path_chars":512},"scope":"Read only the exact new retained artifact and its unchanged current regenerated source archive. Reconstruct and byte-compare the complete prior member manifest before exporting the 12 fixed complete members. Neither the historical cc2300 archive nor historical identity of these members is recovered or inferred."};
const CANONICAL={".github/workflows/phase6-pinned-io-mismatch-inspection.yml":{"bytes":74718,"sha256":"0f43c1d31c77109df32d090aa5f5cb559a793b7195e94f3d695a68c18c452311","git_blob":"7e0088ca3ba13c73b84fecb812314fd60ad28eb6"},".github/workflows/phase6-pinned-io-default-source.yml":{"bytes":39805,"sha256":"6ae8027ebeada959face37e310aa0243ec18bcbd57a0473d4b2de7878c5efee4","git_blob":"56e1f0e9087a50cc095be2a2b60fb6933491bf0c"},"addon/build.gradle":{"bytes":71260,"sha256":"17fa0142ae7fead184203f028bdec77e41528a4f86c8a0f13f2e2758ef6fce29","git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3"},"addon/settings.gradle":{"bytes":270,"sha256":"62b63804572ee936328cdd8e7a911292a9fd9903d8c5af47cd4663e6b47bc80e","git_blob":"76ec4f65d627eb1c8282dca33231c1dd2af9da59"},"addon/gradle.properties":{"bytes":252,"sha256":"3ccbfd30aadf46abe15a4c15209085be647192982d04b99082aaaee23173d526","git_blob":"6976dfa0395136bdf427d82218bd52f2bd5a7397"}};
const SELECTED=[
 ["inspection.json","prior-mismatch-inspection.json","prior_complete_mismatch_comparison_receipt",FIXED_SPEC.expected_receipt]
];
const CURRENT_MEMBERS=FIXED_SPEC.requested_source_members;
const MANIFEST_NAME="source-archive-member-manifest.json";
const ORDER=["inspection.json",...SELECTED.map(x=>x[1]),...CURRENT_MEMBERS.map(x=>"regenerated-members/"+x),MANIFEST_NAME];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("REGENERATED_SOURCE_"+code);}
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
 const fixed=SELECTED.find(x=>x[1]===h.name)?.[3],current=CURRENT_MEMBERS.find(x=>"regenerated-members/"+x===h.name);
 const max=h.name==="inspection.json"?LIMITS.summaryBytes:h.name===MANIFEST_NAME?LIMITS.manifestBytes:fixed?.bytes??(current?LIMITS.innerMemberBytes:0);
 checkId(h.payload,max,"PAYLOAD_ID");checkId(h.original,max,"ORIGINAL_ID");need(same(h.payload,h.original),"RAW_ORIGINAL_IDENTITY");
 if(fixed)need(same(h.original,{bytes:fixed.bytes,sha256:fixed.sha256,git_blob:fixed.git_blob}),"FIXED_ORIGINAL_MEMBER");
 if(h.name===MANIFEST_NAME)need(same(h.original,{bytes:s.expected_manifest.bytes,sha256:s.expected_manifest.sha256,git_blob:s.expected_manifest.git_blob}),"FIXED_MANIFEST_IDENTITY");
 if(omitted)need(h.name===MANIFEST_NAME&&h.reason==="aggregate_4MiB_payload_budget","ONLY_MANIFEST_AGGREGATE_OMISSION");
}
function memberRow(m,max,c,metadata){
 const expected=["name","directory","crc32","bytes","sha256","git_blob"].concat(metadata?["zip_metadata"]:[]);
 keys(m,expected,c);
 need(typeof m.name==="string"&&m.name.length>0&&(!metadata||m.name.length<=FIXED_SPEC.limits.source_path_chars)
  &&!m.name.startsWith("/")&&!/[\\:\x00-\x1f\x7f]/.test(m.name)&&!m.name.split("/").includes(".."),c+"_NAME");
 const normalized=m.name.endsWith("/")?m.name.slice(0,-1):m.name;
 need(normalized.split("/").every(x=>x!==""&&x!=="."),c+"_CANONICAL_NAME");
 need(typeof m.directory==="boolean"&&/^[0-9a-f]{8}$/.test(m.crc32),c+"_KIND_CRC");
 checkId({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},max,c+"_ID");
 if(m.directory)need(m.name.endsWith("/")&&m.bytes===0&&m.crc32==="00000000",c+"_DIRECTORY");
 else need(!m.name.endsWith("/"),c+"_REGULAR_SLASH");
 if(metadata){
  const z=m.zip_metadata;
  keys(z,["date_time","compressed_bytes","compression","flags","create_system","create_version","extract_version","internal_attr","external_attr","header_offset","extra_base64","comment_base64"],c+"_ZIP_METADATA");
  need(Array.isArray(z.date_time)&&z.date_time.length===6,c+"_DATE");
  for(const n of z.date_time)int(n,0,65535,c+"_DATE_VALUE");
  for(const k of ["flags","create_system","create_version","extract_version","internal_attr"])int(z[k],0,65535,c+"_"+k);
  int(z.external_attr,0,4294967295,c+"_EXTERNAL_ATTR");
  int(z.compressed_bytes,0,FIXED_SPEC.expected_inner_archive.bytes,c+"_COMPRESSED_BYTES");
  int(z.header_offset,0,FIXED_SPEC.expected_inner_archive.bytes,c+"_HEADER_OFFSET");
  need(z.compression===0||z.compression===8,c+"_COMPRESSION");
  const mode=(z.external_attr>>>16)&61440;
  need((z.flags&1)===0&&[0,32768,16384].includes(mode)&&(m.directory?mode!==32768:mode!==16384),c+"_REGULAR_UNENCRYPTED");
  for(const k of ["extra_base64","comment_base64"]){
   const value=z[k];need(typeof value==="string"&&value.length<=4*Math.ceil(65535/3),c+"_METADATA_BASE64");
   const padding=value.endsWith("==")?2:value.endsWith("=")?1:0;
   U.decodeBase64Strict(value,value.length/4*3-padding,65535);
  }
 }
}
function sourceText(frame){
 const member=CURRENT_MEMBERS.find(x=>"regenerated-members/"+x===frame?.header?.name);
 need(member&&frame.original_raw_bytes_verified===true&&frame.header.payload_format==="raw"
  &&same(frame.header.original,frame.header.payload),"CURRENT_SOURCE_FRAME_REQUIRED");
 const raw=rawFrame(frame),id=U.identityBytes(raw);
 const scope={historical_member_identity_claimed:false,historical_archive_recovered:false,
  scope:"Current regenerated source only; obtain this frame from parseHostedLog for receipt/manifest custody binding."};
 try{return {text:U.decodeUtf8Strict(raw,LIMITS.innerMemberBytes),state:"strict_utf8",identity:id,...scope};}
 catch(error){
  need(["RAIL_READER_INVALID_UTF8_LEAD","RAIL_READER_INVALID_UTF8_CONTINUATION","RAIL_READER_TRUNCATED_UTF8","RAIL_READER_NONCANONICAL_UTF8"].includes(error.message),"UNEXPECTED_SOURCE_TEXT_FAILURE");
  return {text:null,state:"strict_utf8_unavailable",reason:error.message,identity:id,original_bytes_preserved:true,charset_inferred:false,...scope};
 }
}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="retained_current_regenerated_native_source_inspection"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.historical_archive_recovered===false&&r.historical_archive_matched===false&&r.historical_member_identity_claimed===false&&r.prior_archive_mismatch_preserved===true,"HISTORICAL_IDENTITY_NOT_CLAIMED");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.source_parent===s.source_parent&&r.source_role==="push_head"&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_run_conclusion==="success"&&r.original_job_conclusion==="success"&&r.dependency_or_native_rerun===false&&r.actions_log_request===false,"RETAINED_COPY_SUCCESS_NO_RERUN");
 need(same(r.source_generation,s.source_generation),"SOURCE_GENERATION_SCOPE");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after","original_receipt_byte_identical_to_saved_git_blob","all_inner_member_crcs_checked","all_inner_member_complete_hashes_checked","inner_zip_hash_unchanged_after_inspection","full_manifest_byte_identical_to_retained_copy"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");
 need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal&&same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members})&&same(r.inner_archive_limits,s.limits),"ARCHIVE_LIMITS");
 keys(scope,["native_acceptance_granted","historical_archive_recovered","original_job","strict_replay","archive","members"],"SCOPE");
 need(scope.native_acceptance_granted===false&&scope.historical_archive_recovered===false&&scope.original_job==="success"&&scope.strict_replay==="not_requested"&&same(scope.archive,r.original_zip),"SCOPE_BINDING");
 need(Array.isArray(r.members)&&r.members.length>0&&r.members.length<=LIMITS.members&&scope.members===r.members.length,"MEMBER_COUNT");
 const members=new Map(),folded=new Set();let expanded=0;
 for(const m of r.members){
  memberRow(m,LIMITS.memberBytes,"MEMBER",false);need(!members.has(m.name)&&!folded.has(m.name.toLowerCase()),"MEMBER_DUPLICATE");
  expanded+=m.bytes;need(expanded<=LIMITS.expandedBytes,"EXPANDED_BOUND");members.set(m.name,m);folded.add(m.name.toLowerCase());
 }
 const sourceRows=r.canonical_source_helper_workflow;
 need(Array.isArray(sourceRows)&&sourceRows.length===Object.keys(CANONICAL).length,"CANONICAL_COUNT");const paths=new Set();
 for(const row of sourceRows){
  keys(row,["path","bytes","sha256","git_blob"],"CANONICAL_ROW");
  need(typeof row.path==="string"&&!paths.has(row.path)&&CANONICAL[row.path]&&same({bytes:row.bytes,sha256:row.sha256,git_blob:row.git_blob},CANONICAL[row.path]),"CANONICAL_SOURCE_HASH");paths.add(row.path);
 }
 need(same(r.historical_archive,s.historical_archive)&&s.expected_inner_archive.sha256!==s.historical_archive.sha256
  &&s.historical_archive_recovered===false&&s.historical_member_identity_claimed===false&&s.previous_acquisition.reacquisition_forbidden===true,"DISTINCT_ARCHIVE_IDENTITY");
 function requiredMember(pin,code){
  const id={bytes:pin.bytes,sha256:pin.sha256,git_blob:pin.git_blob},m=members.get(pin.path);
  need(m&&!m.directory&&same({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},id),code);return id;
 }
 const innerPin=s.expected_inner_archive,innerId=requiredMember(innerPin,"RETAINED_INNER_MEMBER");
 need(same(r.retained_inner_archive,{...innerId,path:innerPin.path}),"RETAINED_INNER_IDENTITY");
 const previousZipId=requiredMember(s.expected_previous_outer_zip,"PREVIOUS_OUTER_ZIP_MEMBER");
 need(same(r.retained_previous_outer_zip,{...previousZipId,member:s.expected_previous_outer_zip.path,current_reinspection_scope:"Whole member CRC/hash only; not recursively extracted."}),"PREVIOUS_OUTER_ZIP_SCOPE");
 const prior=requiredMember(s.expected_receipt,"PRIOR_RECEIPT_MEMBER");
 need(same(r.saved_receipt,prior),"SAVED_RECEIPT_PIN");
 const manifestPin=s.expected_manifest,manifestId=requiredMember(manifestPin,"COMPLETE_MANIFEST_MEMBER");
 need(same(r.inner_manifest,{output:manifestPin.path,...manifestId,members:manifestPin.members,expanded_bytes:manifestPin.expanded_bytes}),"COMPLETE_MANIFEST_DECLARATION");
 int(manifestPin.members,1,s.limits.inner_members,"MANIFEST_MEMBERS");int(manifestPin.expanded_bytes,0,s.limits.inner_expanded,"MANIFEST_EXPANDED");
 need(expanded+manifestPin.expanded_bytes<=LIMITS.expandedBytes,"COMBINED_ARCHIVE_EXPANDED");
 const selected=r.selected_original_exports,actualRows=r.selected_source_members;
 need(Array.isArray(actualRows)&&actualRows.length===CURRENT_MEMBERS.length&&actualRows.length===12,"CURRENT_MEMBER_COUNT");
 need(Array.isArray(selected)&&selected.length===SELECTED.length+CURRENT_MEMBERS.length+1,"SELECTED_COUNT");
 function retained(row,id){
  need(same(row.original,id)&&same(row.payload,id)&&row.status==="retained_in_inspection_artifact"&&row.payload_format==="raw"&&row.retained_in_inspection_artifact===true&&row.portable_completion_requires_end_marker===true,"SELECTED_CUSTODY");
 }
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,role,pin]=SELECTED[i],row=selected[i],id={bytes:pin.bytes,sha256:pin.sha256,git_blob:pin.git_blob};
  need(obj(row)&&row.name===name&&row.output===output&&row.role===role&&row.layer==="outer"&&row.retained_in_original_zip===true,"SELECTED_OUTER_ROLE");retained(row,id);
  const frame=frames.get(output);need(frame&&same(frame.header.payload,id)&&same(frame.header.original,id),"SELECTED_OUTER_FRAME");
 }
 const sourceFiles=[];let selectedBytes=0;
 for(let i=0;i<CURRENT_MEMBERS.length;i++){
  const member=CURRENT_MEMBERS[i],actual=actualRows[i],row=selected[SELECTED.length+i],output="regenerated-members/"+member;
  memberRow(actual,LIMITS.innerMemberBytes,"CURRENT_MEMBER",true);need(actual.name===member&&!actual.directory,"CURRENT_MEMBER_SELECTOR");
  const id={bytes:actual.bytes,sha256:actual.sha256,git_blob:actual.git_blob};
  need(obj(row)&&row.name===member&&row.output===output&&row.layer==="inner"&&row.role==="current_regenerated_source_member"
   &&row.historical_member_identity_claimed===false&&row.historical_archive_recovered===false
   &&row.text_state==="raw_bytes_not_decoded"&&row.retained_in_original_zip===true&&same(row.complete_retained_manifest_row,actual),"CURRENT_SOURCE_ROLE");
  retained(row,id);
  const frame=frames.get(output);need(frame&&same(frame.header.payload,id)&&same(frame.header.original,id),"CURRENT_SOURCE_FRAME");
  need(same(U.identityBytes(rawFrame(frame)),id),"CURRENT_SOURCE_FULL_HASH");
  selectedBytes+=id.bytes;need(selectedBytes<=s.limits.selected_source_total,"CURRENT_SOURCE_AGGREGATE");
  sourceFiles.push({member,output,identity:id,complete_retained_manifest_row:actual,
   archive_identity:innerId,full_manifest_identity:manifestId,historical_member_identity_claimed:false,historical_archive_recovered:false});
 }
 need(r.selected_source_count===CURRENT_MEMBERS.length&&r.selected_source_bytes===selectedBytes,"CURRENT_SOURCE_TOTALS");
 const manifestRow=selected[selected.length-1];
 need(obj(manifestRow)&&manifestRow.name===MANIFEST_NAME&&manifestRow.output===MANIFEST_NAME&&manifestRow.layer==="outer"
  &&manifestRow.role==="complete_retained_inner_member_manifest"&&manifestRow.retained_in_original_zip===true,"MANIFEST_ROLE");retained(manifestRow,manifestId);
 const manifestOmission=omissions.get(MANIFEST_NAME);
 need(manifestId.bytes>LIMITS.payloadTotal&&!frames.has(MANIFEST_NAME)&&manifestOmission
  &&same(manifestOmission.header.original,manifestId)&&same(manifestOmission.header.payload,manifestId)
  &&omissions.size===1,"FIXED_WHOLE_MANIFEST_AGGREGATE_OMISSION");
 const expectedNames=["inspection.json",...SELECTED.map(x=>x[1]),...sourceFiles.map(x=>x.output),MANIFEST_NAME];
 need(same(observed,expectedNames)&&same([...frames.keys()],expectedNames.filter(x=>!omissions.has(x))),"COMPLETE_DECLARED_EXPORT_ORDER");
 const manifestState={state:"whole_manifest_retained_not_portable",reason:manifestOmission.header.reason,identity:manifestId,
  full_manifest_semantics_replayed:false,hosted_complete_manifest_byte_equality_asserted:true,original_zip_bytes_verified:false};
 const priorBytes=rawFrame(frames.get("prior-mismatch-inspection.json"));need(same(U.identityBytes(priorBytes),prior),"ORIGINAL_RECEIPT_BYTES_PIN");
 const original=U.strictJson(U.decodeUtf8Strict(priorBytes,LIMITS.receiptBytes),LIMITS.receiptBytes),p=s.previous_acquisition;
 need(obj(original)&&original.schema===1&&original.kind===p.inspection_kind&&original.inspection_complete===true
  &&original.native_acceptance_granted===false&&original.historical_archive_recovered===false
  &&original.historical_archive_matched===false&&original.original_source_recovery_status==="inspection_error"
  &&original.source===p.source_commit&&original.source_tree===p.source_tree&&original.source_parent===p.source_parent
  &&original.inspection_commit===s.source_commit&&original.fixed_original_spec?.artifact_id===p.artifact_id
  &&original.original_run_conclusion==="failure"&&original.original_job_conclusion==="failure","PRIOR_COMPLETE_COMPARISON_CONTEXT");
 need(same(original.retained_inner_archive,{...innerId,path:innerPin.path})
  &&same(original.inner_manifest,{...manifestId,output:MANIFEST_NAME,members:manifestPin.members,expanded_bytes:manifestPin.expanded_bytes})
  &&same(original.original_zip,previousZipId)&&same(original.historical_archive,s.historical_archive),"PRIOR_ARCHIVE_AND_MANIFEST_BINDING");
 for(const k of ["all_member_crcs_checked","all_inner_member_crcs_checked","all_inner_member_complete_hashes_checked","inner_zip_hash_unchanged_after_inspection","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection"])need(original[k]===true,"PRIOR_CUSTODY_"+k);
 return {expectedNames,expanded,original,sourceFiles,selectedBytes,manifestState};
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
 return {schema:1,kind:"verified_current_regenerated_members_from_fixed_retained_copy",
  native_acceptance_granted:false,historical_archive_recovered:false,historical_archive_matched:false,historical_member_identity_claimed:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata, sole source parent and original Actions-log custody are independently bound by the caller.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  prior_complete_mismatch_receipt:facts.original,current_regenerated_members:facts.sourceFiles,current_regenerated_bytes:facts.selectedBytes,
  complete_inner_manifest_verification:facts.manifestState,
  all_declared_exports_accounted_for:true,all_required_original_bytes_verified:true,all_selected_current_source_bytes_verified:true,
  original_zip_bytes_independently_verified_by_this_parser:false,full_historical_archive_bytes_verified:false,
  limitations:["These 12 members are current regenerated source from the exact retained 7cb486 archive, not historically pinned member identities.",
   "The historical cc2300 archive mismatch remains explicit; no global historical source recovery or installed-runtime bytecode equivalence is granted.",
   "Whole source bytes are checked against their transported SHA256/Git identities and the hosted selected rows from the exact retained manifest.",
   "Outer/inner ZIP CRCs, archive hashes, complete manifest reconstruction and source/API custody are hosted claims; this decoder does not reacquire ZIPs.",
   "The fixed 5,722,764-byte full manifest exceeds the unchanged4MiB portable budget and must have an exact explicit omission; no capped JSON is permissively parsed.",
   "Strict UTF-8-unavailable source text retains authoritative raw verified bytes without guessed charset or replacement.",
   "No dependency rerun, JVM/native execution, acceptance, release, original-archive retry or corrective code claim is made."]};
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,currentSourceText:sourceText,limits:LIMITS,utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"});
})
