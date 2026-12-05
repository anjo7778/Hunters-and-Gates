/* Pure V8 fixed corrected Modern42f07 lifecycle/promotion original transport decoder. No I/O or native execution.
 * Reuses strict byte/base64/UTF-8/JSON/hash utility7852; never invokes its old parseHostedLog.
 * Gzip is the unchanged reviewed32MiB wrapperf4d735 with pinned pako1a98.
 * All selected original bytes remain authoritative; XML/JSON/text is decoded only explicitly.
 */
(function createModern42LifecycleReceiptDecoder(U, decodeGzipBounded) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,memberBytes:32*1024*1024,members:1024,zipBytes:128*1024*1024,expandedBytes:512*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"42f07e78c0ed0fde926e70c55bb56d03585631a9","source_tree":"6cf7a5ad088d812605ce8eacf3cce9dc3c9e4068","event_head":"42f07e78c0ed0fde926e70c55bb56d03585631a9","base_commit":null,"pull_request":null,"source_event":"push","source_branch":"diagnostic/phase6-combined157af-modern-observer-compatibility-20261205","source_workflow":".github/workflows/phase6-combined157af-modern-lifecycle-promotion.yml","run_id":47519931456,"run_attempt":1,"run_terminal_required":true,"run_conclusion":"success","job_id":145673767055,"job_name":"observe-original-modern-full-profile","job_conclusion":"success","artifact_id":15933227433,"artifact_name":"huntersgates-modern-lifecycle-promotion-diagnostic-42f07e78c0ed0fde926e70c55bb56d03585631a9","artifact_bytes":35699,"artifact_sha256":"fbf991296a981f095c69925b6e9ae6c77c953524245d5bc000724363fe1e4595","helper_branch":"diagnostic/phase6-modern42f07-lifecycle-promotion-originals-20261205","helper_parent":"42f07e78c0ed0fde926e70c55bb56d03585631a9","original_full_job_log":{"state":"retrieval_failed","git_blob":null,"bytes":null,"sha256":null,"original_request_count":1,"endpoint_consumed":true,"retry_allowed":false,"retrieval_receipt_blob":"b777b672b8599dbb2803100d144f8d312b395553","consumed_receipt_blob":"8cb9b1e0b74b3a80a5a4f417a5b15a17f06d708a","intent_blob":"590f17bc176bb5b373b8f09c436a64e7877954ab","scope":"Root's sole original full-job-log retrieval returned Transport closed and is permanently consumed. The tool error is not a native job log. This reader never requests that log or an alternate original endpoint."},"source_parents":["09bf2e88bcfdee7316a74889e3f73fceed1ba675"],"source_checkout_role":"push_head","required_job_steps":[{"number":5,"name":"Verify pinned complete native city and transport dependencies","status":"completed","conclusion":"success"},{"number":6,"name":"Test physical roads, native engines, aircraft, ownership and civilian integration","status":"completed","conclusion":"success"},{"number":7,"name":"Preserve exact-source native acceptance records","status":"completed","conclusion":"success"},{"number":8,"name":"Run actions/upload-artifact@b7c566a772e6b6bfb58ed0dc250532a479d7789f","status":"completed","conclusion":"success"}],"terminal_metadata_blob":"1011b857d0e37be8528f05f84e04797df072d9a0","artifact_metadata_blob":"f0863d108a7b1bd8db2bebc37c885fe480366d14"};
const CANONICAL={".github/workflows/modern-world.yml":{"bytes":14277,"sha256":"461069ac83459ad3378db3846ccf2e9f6531428b5bfe6e1ab0fe608d09f23f4f","git_blob":"84b0c23d80a6663a253d389ebda7ca4f2ba0026d"},".github/workflows/powers.yml":{"bytes":12714,"sha256":"b713f1867825c19b840d1bcbaff1a2389c2325f5a5c41100946c41b98aa3d7eb","git_blob":"f66285dab3a0d8aa2d68dff32a2492df31d11fdb"},"addon/build.gradle":{"bytes":71574,"sha256":"ced61f1eb60bb0184ad6cfc00b5039f3226e5e569fb4a14e59a5b79655f8c26c","git_blob":"b5652d3d1030f4bb172713dfebfbd7a58a428e1f"},"tools/fetch_addon_dependencies.py":{"bytes":3247,"sha256":"32ac60c6ba7143a170efa8e74b369da05aa7f2b89c42ead9e4680522afffebdf","git_blob":"33684b91aefb377c85268b5c0960a96a8ef04549"},"addon/src/gameTest/java/com/huntersandgates/test/NativeTransportLandmarkGameTests.java":{"bytes":10880,"sha256":"ac7fc5a5f35e214fefd1eea427f92143eed0aa08f4ffd628a9eba89315f4f1f4","git_blob":"803a89f0ccf33341666dafa799b0b8ef805581c7"},"addon/src/gameTest/java/com/huntersandgates/test/RoadFurnitureGameTests.java":{"bytes":16120,"sha256":"5520420e42d9f64510604906060121e02c1e73866f3000a3a2f4b28987824b4e","git_blob":"b2c5790fe3d7250d5582f113ce040fb7e1121d7e"},"addon/src/gameTest/resources/META-INF/neoforge.mods.toml":{"bytes":1416,"sha256":"31f527f9c55605ecb281526d4d5c8a60864c0057f79a2a1df96888b96c725442","git_blob":"facef59822613d4d08cf13a72a7c09bf4346b382"},"addon/src/gameTest/java/com/huntersandgates/test/NativeAsyncReadinessObservation.java":{"bytes":42643,"sha256":"3202d1ab2e1539ce1687fd07888cbe48867b904b0b4b440c7ada05bec909304d","git_blob":"419f10b24c478b08056392b79614a76c10df41c4"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncReadinessPlugin.java":{"bytes":961,"sha256":"35c1c4c2b4da347a648227d73cebf127f14c7932ef7a77d4d6e619c26c0544bb","git_blob":"3196bea1fd08c80e896fac3e9113c67c9b9a14e3"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncIoObservationMixin.java":{"bytes":3740,"sha256":"de1fe73c59d2374c101dfa0c89ecb85ac362e894d4e8f21072259e4922afb024","git_blob":"83fedfaf89216647143e41d13b3dd7f277d553a1"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncMailboxObservationMixin.java":{"bytes":828,"sha256":"413aae43b270d17a71a311f42c75d1aad496a5c11538dec336e4e5f4b89a962a","git_blob":"46aef4d5c887f1e9ee82d1b4e83dae22845f0cd7"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncEntityObservationMixin.java":{"bytes":1256,"sha256":"2e3a1ccf69ea7ed0ed8f29c62a539b66ddffd2d3d81aa00400d12824c2191df1","git_blob":"a44a90c6169682fe1cfcb3d2e52e393c18072497"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncEntityLoadObservationMixin.java":{"bytes":1208,"sha256":"4f67fd562994cb23db85ce6a0068283d8d3725648aed268653e092102372ef42","git_blob":"a47148f4ed632f888073a31084cc15a34b665c95"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncTickingObservationMixin.java":{"bytes":2053,"sha256":"1d2dbd36e943a083584a9ffbdf1fedca13b3c20fc29ad8c2e725e609c9413c7e","git_blob":"c0ff34ed6c38b6d8e0635a563d45695d4b2f6bd6"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncLandmarkObservationMixin.java":{"bytes":944,"sha256":"24afbe5a6d0d595eebff3de56b2c534b938177ffba89d0a9234ed838e9a8f39c","git_blob":"6b65cbac8e56f25abab8e5cfc58b9a29f7fe786e"},"addon/src/gameTest/resources/huntersgates.game_test.async_readiness.mixins.json":{"bytes":565,"sha256":"df364f025acb5e10806f20b16a4194b4be95ba3cb1c880076cdda5b07ebf350a","git_blob":"1be6f9ab75ba10a2a7e3bf0b40971eccf9b70a56"},"addon/src/gameTest/java/com/huntersandgates/test/NativeLandmarkFailureObservation.java":{"bytes":30661,"sha256":"62de4508c0b4319398fc82a0f6cb7b166c2c03e1be71a50613e7b3379411e68f","git_blob":"76945f869378d096109fae6f1a0b21c89fe42b10"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeAsyncOwnedDependencyObservationMixin.java":{"bytes":1353,"sha256":"d5a6784e15b55a382bceb3c3f1e45017bba2d43a91be2bceed1706d7dbcb81fb","git_blob":"394a8e826c907358a592bf35f45dbc555b2d4857"},"addon/src/gameTest/java/com/huntersandgates/test/NativeEntityPromotionObservation.java":{"bytes":38003,"sha256":"584278b35a96b516dc13e4db969d98dbb6506463211f12403ca140d11cfbd655","git_blob":"2fcd47e14ade14cdf367dd7df40b3d6515a3b292"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeEntityPromotionChunkMapMixin.java":{"bytes":5477,"sha256":"d68b6ba0e2a1e5f792ec1846b5271cba44f0c3fb45b05b86e41354d7e7f43c81","git_blob":"2a6c4aa6e78ddc24f37491aafa9efee9732adcb3"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeEntityPromotionChunkHolderMixin.java":{"bytes":3621,"sha256":"f039872cc1dc1de598e2c4d008db2c858ce4a745f7453e37e833c827e25b2eae","git_blob":"c3d726341199622f83c718324a8e929ee473a8e4"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeEntityPromotionFinishMixin.java":{"bytes":834,"sha256":"7acdfd9ff15a264b4c8ddf479b812d540a50336b3b4c506f59ca46fde9c93e16","git_blob":"716b9b99561d6b4d019669072f37db75797f9833"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/NativeEntityPromotionPlugin.java":{"bytes":963,"sha256":"2c1a47031a4c700bb4b5c839e5a14ef32d81f3c714c158361eec1cc5a3336ae3","git_blob":"d449125dd4f20fc7f7b37874c5ff315baa6f4d99"},"addon/src/gameTest/resources/huntersgates.game_test.entity_promotion_observation.mixins.json":{"bytes":393,"sha256":"61eb55df405936f8603cf4c860016f8b721225205754a016618ca0cd92fc28e0","git_blob":"1c380b4a5583ee511489e636d101c4e1d14c6bdb"},"addon/src/gameTest/java/com/huntersandgates/test/NativeTransportRecoveryGameTests.java":{"bytes":24153,"sha256":"54313aca035bbb4207a9e4cacfb2b75ac838af3860e9b11ecb4b66f98d9e01d6","git_blob":"b50f040b57b192378a0ccea568cc4aa75fe09a7d"},"addon/src/gameTest/java/com/huntersandgates/test/NativeSocietyCityLifeGameTests.java":{"bytes":123642,"sha256":"c76482bf97ac1551f8b2350e639c71229e5f4999fd375c2804ecc630108f0d8a","git_blob":"5d354e84ad0e0703b2e5c5b77c967971bdbb27ee"},"addon/src/gameTest/java/com/huntersandgates/test/NativeEntityReadinessFailureObservation.java":{"bytes":16503,"sha256":"a82092e2e61428945f563253bd7be8b14495bf8cb9d32854369edb1d91682673","git_blob":"0851ffd7b57baad114b7b1b2d737fa742922a559"},"addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalMasteryPlaythrough.java":{"bytes":8648,"sha256":"6994269993d669969dd033e4ea7e0f7af591b60d50344bb0ac1149f851d481c0","git_blob":"9f83841722d02ace5e6eff2f61b0b6f55d64fef3"},"addon/src/gameTest/java/com/huntersandgates/families/spirit_arsenal/gametest/ArsenalPlayerLifecycleObservation.java":{"bytes":29195,"sha256":"88408da26a5c675a5302c6e9d7a8fd31d28908b23ff05d01472c1e69a2fd8099","git_blob":"8a811b3a2f177fa701878133aeb32063139b599b"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/ArsenalPlayerDeathObservationMixin.java":{"bytes":2143,"sha256":"3568ffe7cc38fb39b49a9d347a771b7e57c94d53d39f85c6c3940eee5d63e804","git_blob":"9070aaf11e51d753cb792fbafc0034da1c578477"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/ArsenalPlayerRemovalObservationMixin.java":{"bytes":1234,"sha256":"97cc41d602481275db1918a35967aad10feb5a1ca1c6ff2a893935b4beff3f26","git_blob":"154df4da275d26715847bea7499edda0a6b76301"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/ArsenalPlayerTestFinishObservationMixin.java":{"bytes":861,"sha256":"b6fa78f6f24c806bbd0f5c6642af169db02530f44135bfb377d1f158d0f8f1d5","git_blob":"cf3762b43a9d1386c79b8eda0f67ad32d455667e"},"addon/src/gameTest/java/com/huntersandgates/test/mixin/ArsenalPlayerLifecycleObservationPlugin.java":{"bytes":977,"sha256":"ea24b2b139e0f31839f8ee60c25abff7ec07346c8efcd432dcda2bbea00fd6f4","git_blob":"f9b2337617c4b4e28a1575b95bc1cc1331fbb6b1"},"addon/src/gameTest/resources/huntersgates.game_test.arsenal_player_lifecycle_observation.mixins.json":{"bytes":411,"sha256":"ce0496101a1c5fc36e54d0381784f4dd8b0d005cee3a2a6ca724818ae0c8376c","git_blob":"8385c143e875fbee3b187bf94caed346e097e525"},".github/workflows/phase6-combined157af-modern-lifecycle-promotion.yml":{"bytes":6783,"sha256":"cc10bdfe5b93bdbc9590eef0a87981f462879f2e264327710bf8793dab9546ff","git_blob":"edcfa7d2e0828ec3225ba6139e415a102f10d0b5"}};
const SELECTED=[["full-native.xml","original-full-native.xml.gz",8388608,"original_full_profile_native_report","utf8_xml"],["source.json","original-source.json.gz",8388608,"original_collector_source_record","utf8_json"],["full-arsenal-player-lifecycle-observation.json","original-full-arsenal-player-lifecycle-observation.json.gz",32768,"original_full_profile_arsenal_player_lifecycle","utf8_json"],["full-roadside-recovery-entity-promotion.json","original-full-roadside-recovery-entity-promotion.json.gz",32768,"original_full_profile_roadside_entity_promotion","utf8_json"],["full-residence-entity-promotion.json","original-full-residence-entity-promotion.json.gz",32768,"original_full_profile_residence_entity_promotion","utf8_json"],["full-terrain-cost.json","original-full-terrain-cost.json.gz",8388608,"original_full_profile_terrain_cost","utf8_json"],["full-coarse-survey-cost.json","original-full-coarse-survey-cost.json.gz",8388608,"original_full_profile_coarse_survey_cost","utf8_json"],["full-weapon-funds-observations.log","original-full-weapon-funds-observations.log.gz",262144,"original_full_profile_bounded_funds_observations","utf8_text"],["weapon-funds-retention.json","original-weapon-funds-retention.json.gz",1048576,"original_collector_retention_record","utf8_json"]];
const ORDER=["inspection.json",...SELECTED.map(x=>x[1])];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("MODERN42_LIFECYCLE_FRAME_"+code);}
function need(x,c){if(!x)fail(c);}
function obj(x){return x!==null&&typeof x==="object"&&!Array.isArray(x);}
function keys(x,expected,c){need(obj(x),c+"_OBJECT");const a=Object.keys(x).sort(),b=expected.slice().sort();need(a.length===b.length&&a.every((x,i)=>x===b[i]),c+"_KEYS");}
function int(x,min,max,c){need(Number.isSafeInteger(x)&&x>=min&&x<=max,c);}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(!obj(a)||!obj(b))return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&same(a[k],b[k]));}
function checkId(x,max,c){keys(x,["bytes","sha256","git_blob"],c);int(x.bytes,0,max,c+"_BYTES");need(SHA1.test(x.git_blob||"")&&SHA256.test(x.sha256||""),c+"_DIGEST");}
for(const key of ["encodeUtf8Strict","decodeUtf8Strict","decodeBase64Strict","identityBytes","strictJson"])need(typeof U?.[key]==="function","PINNED_UTILITY_REQUIRED");
need(typeof decodeGzipBounded==="function","PINNED_32MIB_GZIP_DECODER_REQUIRED");
function rawFrame(frame){need(obj(frame)&&obj(frame.header)&&typeof frame.payload_base64==="string","FRAME_REQUIRED");const b=U.decodeBase64Strict(frame.payload_base64,frame.header.payload.bytes,LIMITS.payloadTotal);need(same(U.identityBytes(b),frame.header.payload),"FRAME_BYTES_HASH");return b;}
const PROMOTION_SELECTORS=Object.freeze({"full-roadside-recovery-entity-promotion.json":"roadside-recovery","full-residence-entity-promotion.json":"residence"});
function matchingOriginalNames(selectionName,members){
 const fixture=PROMOTION_SELECTORS[selectionName];
 if(fixture===undefined){const m=members.get(selectionName);return m&&!m.directory?[selectionName]:[];}
 const coordinate="(-?(?:0|[1-9][0-9]{0,9}))";
 const pattern=new RegExp("^full-"+fixture+"-"+coordinate+"_"+coordinate+"_"+coordinate+"-entity-promotion\\.json$");
 const matches=[];
 for(const m of members.values()){
  if(m.directory)continue;
  const match=pattern.exec(m.name);
  if(match&&match[0]===m.name&&match.slice(1).every(value=>String(Number(value))===value&&Number(value)>=-2147483648&&Number(value)<=2147483647))matches.push(m.name);
 }
 return matches.sort();
}
function validateExpected(e){
 need(obj(e)&&obj(e.originalSpec),"EXPECTED_REQUIRED");
 const s=e.originalSpec;need(s.ready===true&&same(s,{...FIXED_SPEC,ready:true}),"FIXED_FILLED_SPEC");
 int(s.artifact_id,1,Number.MAX_SAFE_INTEGER,"BOUND_ARTIFACT_ID");int(s.artifact_bytes,1,LIMITS.zipBytes,"BOUND_ARTIFACT_BYTES");
 need(SHA256.test(s.artifact_sha256||"")&&typeof s.artifact_name==="string"&&s.artifact_name.length>0,"BOUND_ARTIFACT_METADATA");
 need(["success","failure","cancelled","timed_out","action_required"].includes(s.job_conclusion)&&["success","failure","cancelled","timed_out","action_required"].includes(s.run_conclusion)&&Array.isArray(s.required_job_steps)&&s.required_job_steps.length>0,"BOUND_TERMINAL_METADATA");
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
 need(obj(r)&&r.schema===1&&r.kind==="original_modern42f07_lifecycle_promotion_custody_only"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.event_head===s.event_head&&r.base_commit===s.base_commit&&same(r.source_parents,s.source_parents)&&s.source_commit===s.event_head&&s.source_commit===s.helper_parent&&s.base_commit===null&&s.pull_request===null&&r.source_checkout_role==="push_head"&&r.source_checkout_role===s.source_checkout_role&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_job_conclusion===s.job_conclusion&&r.strict_replay?.status==="not_requested"&&r.strict_replay.executed===false,"ORIGINAL_TERMINAL_NO_REPLAY");
 need(obj(r.original_run_snapshot)&&r.original_run_snapshot.terminal_required===true&&r.original_run_snapshot.status==="completed"&&r.original_run_snapshot.conclusion===s.run_conclusion,"TERMINAL_PUSH_RUN_SCOPE");
 need(Array.isArray(r.original_steps),"ORIGINAL_STEPS");
 for(const required of s.required_job_steps){
  const found=r.original_steps.filter(step=>obj(step)&&step.number===required.number);
  need(found.length===1&&Object.entries(required).every(([key,value])=>found[0][key]===value),"FIXED_NATIVE_COMMAND_AND_CUSTODY_STEPS");
 }
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal,"PAYLOAD_LIMIT");
 need(same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members}),"REVIEWED_NATIVE_MODERN_ARCHIVE_LIMITS");
 keys(scope,["native_acceptance_granted","original_job","strict_replay","archive","members"],"SCOPE");
 need(scope.native_acceptance_granted===false&&scope.original_job===s.job_conclusion&&scope.strict_replay==="not_requested"&&same(scope.archive,r.original_zip),"SCOPE_BINDING");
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
 const selectedNames=new Set(SELECTED.flatMap(x=>{const names=matchingOriginalNames(x[0],members);return names.length===1?names:[];}));
 const unselected=Array.from(members.values()).filter(m=>!m.directory&&!selectedNames.has(m.name)).map(m=>m.name);
 need(Array.isArray(r.unselected_regular_members)&&r.unselected_regular_members.every(x=>typeof x==="string")&&same(r.unselected_regular_members.slice().sort(),unselected.sort()),"EXACT_UNSELECTED_REGULAR_MEMBER_ACCOUNTING");
 need(Array.isArray(r.canonical_collector_report_sources)&&r.canonical_collector_report_sources.length===Object.keys(CANONICAL).length,"CANONICAL_COUNT");
 const seenSources=new Set();
 for(const x of r.canonical_collector_report_sources){need(obj(x)&&typeof x.path==="string"&&!seenSources.has(x.path)&&CANONICAL[x.path]&&same({bytes:x.bytes,sha256:x.sha256,git_blob:x.git_blob},CANONICAL[x.path]),"CANONICAL_SOURCE_HASH");seenSources.add(x.path);}
 need(Array.isArray(r.selected_original_exports)&&r.selected_original_exports.length===SELECTED.length,"SELECTED_COUNT");
 const expectedNames=["inspection.json"],originals=[];
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,limit,role,contentKind]=SELECTED[i],row=r.selected_original_exports[i];
  const matches=matchingOriginalNames(name,members),resolvedName=matches.length===1?matches[0]:null,m=members.get(resolvedName);
  need(obj(row)&&row.name===name&&row.output===output&&row.limit===limit&&row.role===role&&row.content_kind===contentKind,"SELECTED_FIXED_PATH");
  if(PROMOTION_SELECTORS[name]!==undefined){
   need(same(row.selection_resolution,{kind:"source_writer_origin_pattern",fixture:PROMOTION_SELECTORS[name],matched_original_names:matches,resolved_original_name:resolvedName,unique_required:true}),"EXACT_SOURCE_PATTERN_RESOLUTION");
  }else need(row.selection_resolution===undefined,"NO_UNDECLARED_PATTERN_RESOLUTION");
  if(matches.length>1){need(row.status==="ambiguous"&&row.reason==="Multiple exact source-writer origin matches; no member selected"&&!frames.has(output)&&!omissions.has(output),"AMBIGUOUS_MEMBER_STATUS");originals.push({name,output,content_kind:contentKind,state:"ambiguous_source_writer_origin",matching_original_names:matches});continue;}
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
 return {schema:1,kind:"verified_original_modern42f07_lifecycle_promotion_transport",native_acceptance_granted:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata and original-log custody are supplied and independently bound by the caller; numeric helper job IDs do not occur in the framed payload.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  selected_originals:facts.originals,all_transported_original_gzip_bytes_verified:true,all_declared_exports_accounted_for:true,
  original_zip_bytes_independently_verified_by_this_parser:false,
  limitations:["ZIP CRC/member/source claims are exact hosted receipts, not a second ZIP download by this decoder.","Raw original bytes/hash identities are authoritative; binary NBT is never decoded as text.","Gzip transport does not restore log lines already omitted or scrubbed by the original collector.","Missing, ambiguous source-pattern matches, individually oversized and aggregate-omitted outputs remain explicit. Logical promotion selector names are resolved to actual original paths only in the verified receipt.","No target identity, relationship, assignment cause, native gameplay, verifier replay or qualification is inferred."]};
}
function originalBytes(parsed,output){
 need(obj(parsed)&&parsed.kind==="verified_original_modern42f07_lifecycle_promotion_transport","PARSED_RESULT_REQUIRED");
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
