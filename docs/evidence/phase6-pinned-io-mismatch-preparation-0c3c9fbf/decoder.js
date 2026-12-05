/* Pure V8 retained source-archive mismatch and individually matched member decoder. No I/O or execution.
 * Use exact strict utilities7852e040beff662ebf95dbcabb83d4003375c934 after independent source verification.
 * Producer568b1c21637ca3ea319f492e4f6cd3403ff7ac39/workflowe1f70bca8dbd435f8db22729e6c159658930eabd.
 */
(function createIoMismatchMemberDecoder(U) {
"use strict";
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,summaryBytes:1024*1024,receiptBytes:18129,processLogBytes:4708,memberBytes:16*1024*1024,members:512,expandedBytes:512*1024*1024,zipBytes:128*1024*1024,innerMemberBytes:2*1024*1024,manifestBytes:8*1024*1024});
const FIXED_SPEC={"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b","source_tree":"f670de1f88f900518b0d65a13be515740d223340","source_parent":"d285f20293a1d60d08a8604749ab5467f4c59d6c","source_role":"push_head","source_event":"push","source_branch":"diagnostic/phase6-pinned-io-default-source-20261205","source_workflow":".github/workflows/phase6-pinned-io-default-source.yml","source_workflow_git_blob":"56e1f0e9087a50cc095be2a2b60fb6933491bf0c","run_id":47463325956,"run_attempt":1,"run_conclusion":"failure","job_id":145493935241,"job_name":"inspect-pinned-io-sources","job_conclusion":"failure","artifact_id":15908906435,"artifact_name":"phase6-pinned-io-source-47463325956","artifact_bytes":8193620,"artifact_sha256":"3621b57c47eddbc939e0a8f06f2378289ff36efb215fb769910155b6d09a0846","helper_branch":"diagnostic/phase6-pinned-io-mismatch-inspection-20261205","helper_parent":"0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b","tested_source_commit":"d285f20293a1d60d08a8604749ab5467f4c59d6c","expected_receipt":{"path":"inspection.json","bytes":18129,"sha256":"7e0f66ab2d116fa1b66b5bc31e8064ff51709a7a7865311ddfce359f15651631","git_blob":"fb5daa1b63ddd4c0e7ac95186eaa4b9775d2e775"},"expected_process_log":{"path":"dependency-source-materialization.log","bytes":4708,"sha256":"b3d4d20830dced1af1e71f23887787f44bd1d4422ff43ca3a6e66b628ff87929","git_blob":"0d428877478ba16d2387201fe422fc9875f24017"},"metadata_binding":"50a6640515b1a632a88bdcfa558889bbada2c668","original_actions_log":{"git_blob":"463f6742448572c3de8e3fab3b3bedc236e4388f","bytes":152501,"sha256":"8a185614ab21140af16a7af6042421a20c23df91ece80293b43cd912f93a020b","custody":"7265e410d23bfdd9f81b9e76dc465708a903b018","scope":"Already consumed and saved by root. This inspector never requests any Actions log or reruns materialization."},"event_head":"0c3c9fbfda6dc5fcab85e0b90fe7054996b18a5b","expected_inner_archive":{"path":"inputs/sourcesWithNeoForge.zip","bytes":9400903,"sha256":"7cb48653ca94f9d43eda6f8b3b56d0503815cd07b76a5405f91297fa73f7bfd3","git_blob":"7a8e9ac90cd3ed7335307636c037d7558d681897"},"historical_archive":{"filename":"sourcesWithNeoForge.zip","historical_cache_filename":"sourcesWithNeoForge_c27764b7a30f2bf728484099f782a0465b572a3f_output.zip","bytes":9400903,"sha256":"cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3"},"historical_inventories":[{"path":"docs/evidence/phase6-landmark-work-observation-2be1a446/pinned-source-inventory.json","git_blob":"9802633f7589a5c25e6c204ed46d1a2194202cfb","sha256":"faa7d7c897306b42adc4118d214d7a2e70a8b5ae0d8885b13d577a1875c54e11","array":"pinned_source_files","path_key":"path","bytes_key":"bytes","count":21,"bytes":7081},{"path":"docs/evidence/phase6-readiness-failure-observation-2be1a446/pinned-source-manifest.json","git_blob":"e90933e8833bc5b1191e1786934cdda454f6e608","sha256":"a73ca94d52a7a71fc0771d2786a009087762f2374938739bda92745da4d93868","array":"files","path_key":"member","bytes_key":"size","count":16,"bytes":3077}],"historical_member_pins":[{"member":"net/minecraft/gametest/framework/GameTestHelper.java","bytes":43982,"sha256":"b6f853221e379c1413ab80c74b6ca90a063061fbc8c4a771b885939adb57005b","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":15}]},{"member":"net/minecraft/gametest/framework/GameTestInfo.java","bytes":12018,"sha256":"6aeb45168ffbeed2bf34fa5c9078815437c4c7d7c33ffbc05f42a2c816b89d57","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":9}]},{"member":"net/minecraft/gametest/framework/GameTestRunner.java","bytes":10080,"sha256":"abfbaad0ff667c8ac8fd30d13ce37bc9708040637ba4a5b4db2fa9e47229538a","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":10}]},{"member":"net/minecraft/gametest/framework/GameTestSequence.java","bytes":4929,"sha256":"25f74df973952dd617e879510b2d8cdc6a70eb74a6a4dc98012f3571a0854904","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":11}]},{"member":"net/minecraft/gametest/framework/GameTestServer.java","bytes":12362,"sha256":"c0ddbf8323f4205e999937e946c7d4789c5c15a8e3d8f47372717f86ac72b93d","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":12}]},{"member":"net/minecraft/gametest/framework/GameTestTicker.java","bytes":1159,"sha256":"084cf8b156631ab19729ecca1f13589379bcf97ac2e8372db90487fcefd38d55","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":13}]},{"member":"net/minecraft/gametest/framework/JUnitLikeTestReporter.java","bytes":3331,"sha256":"1ba97b06d42e4836ac482610088d270e975aece03fc18887aec63c7f5605c963","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":15}]},{"member":"net/minecraft/server/MinecraftServer.java","bytes":83629,"sha256":"b906c6597095e206ade6a9db34f76993f667bdf2bfacaeca793ba9ce14e568ed","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":16}]},{"member":"net/minecraft/server/level/ChunkGenerationTask.java","bytes":7136,"sha256":"4eac7a513787444ae16acadb5f4bc1c07682356edb2a1cc3a1ef5e0ccc98794d","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":1}]},{"member":"net/minecraft/server/level/ChunkHolder.java","bytes":14918,"sha256":"2da0c42a6f8efd52ecd3db07c072f028cc943f6d8ab6d24dbbf4be66b34b83b6","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":2},{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":1}]},{"member":"net/minecraft/server/level/ChunkMap.java","bytes":60373,"sha256":"8051062b0f0b25b1f64704371b0d0fb0e9bfc06dd289eae297163bee5164d648","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":3},{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":5}]},{"member":"net/minecraft/server/level/ChunkTaskPriorityQueueSorter.java","bytes":9401,"sha256":"da2a616c658c29332599be75054026bf4643453cce137272e7bd88d701b5b167","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":7}]},{"member":"net/minecraft/server/level/DistanceManager.java","bytes":23492,"sha256":"fd837adb673cdaabee87a195a23f16aceec1ce58f9486bf0f4d9ef217e7ca760","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":0}]},{"member":"net/minecraft/server/level/GenerationChunkHolder.java","bytes":13192,"sha256":"e6c100571befa4fa2736b8bc03b46d73aa30bf9912d3dc5bb7f282feb628900c","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":14},{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":2}]},{"member":"net/minecraft/server/level/ServerChunkCache.java","bytes":22621,"sha256":"02465fed32fb76cf2bc415c6ec58ba3d7cdf7b2580af2de6f9ba0c278c1bf306","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":19},{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":4}]},{"member":"net/minecraft/server/level/ServerLevel.java","bytes":77451,"sha256":"8d1086b8e63b11d340853e7595a63f2f27edc0d690311c9a0d46d5098eb21925","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":20},{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":3}]},{"member":"net/minecraft/server/level/Ticket.java","bytes":2301,"sha256":"7ee631cb9ac4d977d20d37112ca2f246fde1794a473faeb0445ed83c3f950044","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":13}]},{"member":"net/minecraft/util/SortedArraySet.java","bytes":6333,"sha256":"b6e7f72ef110f026d29b28a64fe930fb2b30ebc45bf831c2af87434cff83e0da","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":14}]},{"member":"net/minecraft/util/thread/BlockableEventLoop.java","bytes":4762,"sha256":"042868a63fd726b69217efe694d3acea684b128b552ea72b15dad66c86b3d912","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":0}]},{"member":"net/minecraft/util/thread/ProcessorMailbox.java","bytes":4670,"sha256":"33df74040d084448616c6ea2d878e11f4f659649126db5f7886c2d4df09270a6","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":17},{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":11}]},{"member":"net/minecraft/util/thread/ReentrantBlockableEventLoop.java","bytes":689,"sha256":"f1eb2aec1fe0fe1a44c87e5c6ca130c46a87aad93bdda997136bcbb4766678f1","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":18}]},{"member":"net/minecraft/util/thread/StrictQueue.java","bytes":2945,"sha256":"a15b7da181b252c4e1bdc3ec236151cad14fed99200c41252463208d2752ae72","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":12}]},{"member":"net/minecraft/world/level/chunk/status/ChunkPyramid.java","bytes":4378,"sha256":"5e0f31fc8ff435f2d82667712958a5bbd2f732a6ffe9300a8c88c0f2b89d910c","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":4}]},{"member":"net/minecraft/world/level/chunk/status/ChunkStatusTasks.java","bytes":11504,"sha256":"60133f536d79165089b628dcbaec2a7e2745fac1dba70ae513889f78bc2b70bc","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":5}]},{"member":"net/minecraft/world/level/chunk/status/ChunkStep.java","bytes":6161,"sha256":"d567d5fe44a80323fdde0b83b930343d70ffb8d0272bc5b069ea0538bc2981d2","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":6}]},{"member":"net/minecraft/world/level/chunk/storage/EntityStorage.java","bytes":6510,"sha256":"bcebab541a366207a6f10f8d45b540b995b5a1cb89723b2b44a204cc03774a80","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":8}]},{"member":"net/minecraft/world/level/chunk/storage/IOWorker.java","bytes":11438,"sha256":"a72ead740db0ccc239a4de8e3ef96ff4c3a4aae3bd3c7ab18aaf7b00938248fc","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":10}]},{"member":"net/minecraft/world/level/chunk/storage/SimpleRegionStorage.java","bytes":1991,"sha256":"9ac13716bcf93967f0aab60c22111ab4c694085ac36f6df04a6eba0b40b75153","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":9}]},{"member":"net/minecraft/world/level/entity/ChunkEntities.java","bytes":606,"sha256":"947e3cb5d30dbdb733eb02ddfa37e7e88af3f2db097df98bba9a8199f044c2e9","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":7}]},{"member":"net/minecraft/world/level/entity/PersistentEntitySectionManager.java","bytes":20144,"sha256":"12122c6cd7e2645f9e8d1f3f495298e70e68b9631da5d5ea883199718c255395","provenance":[{"inventory":"e90933e8833bc5b1191e1786934cdda454f6e608","index":6}]},{"member":"net/neoforged/neoforge/gametest/GameTestHooks.java","bytes":4321,"sha256":"94aaab3ae341e8f0b9ecc861fda7f0eac5017dc145d397bde28b1c42f93b818b","provenance":[{"inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","index":8}]}],"historical_pin_union_count":31,"historical_pin_overlap_count":6,"historical_archive_recovered":false,"limits":{"inner_archive":16777216,"inner_member":2097152,"inner_expanded":268435456,"inner_members":32768,"manifest":8388608,"matched_source_total":2097152,"source_path_chars":512},"scope":"Read-only comparison of the exact retained mismatching archive. Complete source members may be exported only when independently recorded historical size/SHA256 both match. Full historical archive remains unrecovered; no unpinned historical identity or container-only explanation is inferred."};
const CANONICAL={".github/workflows/phase6-pinned-io-default-source.yml":{"bytes":39805,"sha256":"6ae8027ebeada959face37e310aa0243ec18bcbd57a0473d4b2de7878c5efee4","git_blob":"56e1f0e9087a50cc095be2a2b60fb6933491bf0c"},"docs/evidence/phase6-landmark-work-observation-2be1a446/pinned-source-inventory.json":{"bytes":7081,"sha256":"faa7d7c897306b42adc4118d214d7a2e70a8b5ae0d8885b13d577a1875c54e11","git_blob":"9802633f7589a5c25e6c204ed46d1a2194202cfb"},"docs/evidence/phase6-readiness-failure-observation-2be1a446/pinned-source-manifest.json":{"bytes":3077,"sha256":"a73ca94d52a7a71fc0771d2786a009087762f2374938739bda92745da4d93868","git_blob":"e90933e8833bc5b1191e1786934cdda454f6e608"}};
const SELECTED=[
 ["inspection.json","original-source-inspection.json","original_source_recovery_receipt",FIXED_SPEC.expected_receipt],
 ["dependency-source-materialization.log","dependency-source-materialization.log","original_dependency_process_log",FIXED_SPEC.expected_process_log]
];
const MEMBER_PINS=FIXED_SPEC.historical_member_pins;
const MANIFEST_NAME="source-archive-member-manifest.json";
const ORDER=["inspection.json",...SELECTED.map(x=>x[1]),...MEMBER_PINS.map(x=>"matched-members/"+x.member),MANIFEST_NAME];
const SHA1=/^[0-9a-f]{40}$/,SHA256=/^[0-9a-f]{64}$/;
function fail(code){throw new Error("IO_MISMATCH_"+code);}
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
 const fixed=SELECTED.find(x=>x[1]===h.name)?.[3],member=MEMBER_PINS.find(x=>"matched-members/"+x.member===h.name);
 const max=h.name==="inspection.json"?LIMITS.summaryBytes:h.name===MANIFEST_NAME?LIMITS.manifestBytes:fixed?.bytes??member?.bytes;
 checkId(h.payload,max,"PAYLOAD_ID");checkId(h.original,max,"ORIGINAL_ID");need(same(h.payload,h.original),"RAW_ORIGINAL_IDENTITY");
 if(fixed)need(same(h.original,{bytes:fixed.bytes,sha256:fixed.sha256,git_blob:fixed.git_blob}),"FIXED_ORIGINAL_MEMBER");
 if(member)need(h.original.bytes===member.bytes&&h.original.sha256===member.sha256,"HISTORICAL_MEMBER_PIN");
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
function validateManifest(value,r,s,comparisons,outerExpanded){
 need(obj(value)&&value.schema===1&&value.kind==="complete_retained_mismatching_source_archive_member_manifest","INNER_MANIFEST_KIND");
 need(same(value.archive,s.expected_inner_archive)&&same(value.historical_archive,s.historical_archive)
  &&value.historical_archive_matched===false&&value.historical_archive_recovered===false,"INNER_MANIFEST_ARCHIVE_SCOPE");
 need(value.all_member_crcs_checked===true&&value.all_member_complete_hashes_checked===true,"INNER_MANIFEST_HOSTED_CHECKS");
 need(Array.isArray(value.members)&&value.members.length===r.inner_manifest.members&&value.members.length>0&&value.members.length<=s.limits.inner_members,"INNER_MANIFEST_MEMBER_COUNT");
 const byName=new Map(),folded=new Set();let expanded=0;
 for(const m of value.members){
  memberRow(m,s.limits.inner_member,"INNER_MEMBER",true);
  need(!byName.has(m.name)&&!folded.has(m.name.toLowerCase()),"INNER_MEMBER_DUPLICATE");
  expanded+=m.bytes;need(expanded<=s.limits.inner_expanded&&outerExpanded+expanded<=LIMITS.expandedBytes,"INNER_COMBINED_EXPANSION");
  byName.set(m.name,m);folded.add(m.name.toLowerCase());
 }
 need(value.expanded_bytes===expanded&&r.inner_manifest.expanded_bytes===expanded,"INNER_MANIFEST_EXPANSION_TOTAL");
 const comment=value.archive_comment_base64;need(typeof comment==="string"&&comment.length<=4*Math.ceil(65535/3),"ARCHIVE_COMMENT_BOUND");
 const padding=comment.endsWith("==")?2:comment.endsWith("=")?1:0;U.decodeBase64Strict(comment,comment.length/4*3-padding,65535);
 for(const row of comparisons){
  const actual=byName.get(row.member);
  if(row.status==="missing")need(!actual,"MISSING_MEMBER_MANIFEST_CONFLICT");
  else need(actual&&same(row.actual,{directory:actual.directory,bytes:actual.bytes,sha256:actual.sha256,git_blob:actual.git_blob,crc32:actual.crc32}),"COMPARISON_MANIFEST_LINK");
 }
 return {state:"complete_manifest_bytes_verified_and_parsed",members:value.members.length,expanded_bytes:expanded,original_zip_bytes_verified:false};
}
function sourceText(frame){
 const pin=MEMBER_PINS.find(x=>"matched-members/"+x.member===frame?.header?.name);
 need(pin&&frame.header.payload_format==="raw"&&same(frame.header.original,frame.header.payload),"MATCHED_SOURCE_FRAME_REQUIRED");
 const raw=rawFrame(frame),id=U.identityBytes(raw);
 need(id.bytes===pin.bytes&&id.sha256===pin.sha256,"MATCHED_SOURCE_TEXT_PIN");
 try{return {text:U.decodeUtf8Strict(raw,LIMITS.innerMemberBytes),state:"strict_utf8",identity:id,individual_historical_size_sha256_matched:true,historical_archive_recovered:false};}
 catch(error){
  need(["RAIL_READER_INVALID_UTF8_LEAD","RAIL_READER_INVALID_UTF8_CONTINUATION","RAIL_READER_TRUNCATED_UTF8","RAIL_READER_NONCANONICAL_UTF8"].includes(error.message),"UNEXPECTED_SOURCE_TEXT_FAILURE");
  return {text:null,state:"strict_utf8_unavailable",reason:error.message,identity:id,original_bytes_preserved:true,charset_inferred:false,individual_historical_size_sha256_matched:true,historical_archive_recovered:false};
 }
}
function validateReceipt(r,s,e,frames,omissions,scope,observed){
 need(obj(r)&&r.schema===1&&r.kind==="retained_mismatching_source_archive_comparison"&&r.inspection_complete===true&&r.native_acceptance_granted===false,"RECEIPT_KIND");
 need(r.historical_archive_recovered===false&&r.historical_archive_matched===false&&r.original_source_recovery_status==="inspection_error","HISTORICAL_ARCHIVE_NOT_RECOVERED");
 need(r.source===s.source_commit&&r.source_tree===s.source_tree&&r.source_parent===s.source_parent&&r.source_role==="push_head"&&r.inspection_commit===e.inspectionCommit&&same(r.fixed_original_spec,s),"RECEIPT_SOURCE");
 need(r.original_run_conclusion==="failure"&&r.original_job_conclusion==="failure"&&r.dependency_or_native_rerun===false&&r.actions_log_request===false,"ORIGINAL_FAILURE_NO_RERUN");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after","original_receipt_byte_identical_to_saved_git_blob","all_inner_member_crcs_checked","all_inner_member_complete_hashes_checked","inner_zip_hash_unchanged_after_inspection"])need(r[k]===true,"CUSTODY_"+k);
 checkId(r.original_zip,LIMITS.zipBytes,"ZIP_ID");
 need(r.original_zip.bytes===s.artifact_bytes&&r.original_zip.sha256===s.artifact_sha256&&r.original_zip_retained_in_inspection_artifact==="original.zip","FIXED_ZIP");
 need(r.portable_aggregate_payload_limit===LIMITS.payloadTotal&&same(r.archive_limits,{zip:LIMITS.zipBytes,member:LIMITS.memberBytes,expanded:LIMITS.expandedBytes,members:LIMITS.members})&&same(r.inner_archive_limits,s.limits),"ARCHIVE_LIMITS");
 keys(scope,["native_acceptance_granted","historical_archive_recovered","original_job","strict_replay","archive","members"],"SCOPE");
 need(scope.native_acceptance_granted===false&&scope.historical_archive_recovered===false&&scope.original_job==="failure"&&scope.strict_replay==="not_requested"&&same(scope.archive,r.original_zip),"SCOPE_BINDING");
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
 need(Array.isArray(r.historical_inventory_provenance)&&r.historical_inventory_provenance.length===s.historical_inventories.length,"PROVENANCE_COUNT");
 for(let i=0;i<s.historical_inventories.length;i++){
  const p=s.historical_inventories[i],row=r.historical_inventory_provenance[i];
  need(same(row,{path:p.path,bytes:p.bytes,sha256:p.sha256,git_blob:p.git_blob,pin_rows:p.count}),"INVENTORY_PROVENANCE");
 }
 need(r.historical_pin_union_count===31&&r.historical_pin_union_count===s.historical_pin_union_count&&r.historical_pin_overlap_count===6&&r.historical_pin_overlap_count===s.historical_pin_overlap_count,"PIN_UNION");
 need(same(r.historical_archive,s.historical_archive)&&s.expected_inner_archive.sha256!==s.historical_archive.sha256,"DISTINCT_ARCHIVE_IDENTITY");
 const innerPin=s.expected_inner_archive,innerId={bytes:innerPin.bytes,sha256:innerPin.sha256,git_blob:innerPin.git_blob},innerMember=members.get(innerPin.path);
 need(innerMember&&!innerMember.directory&&same({bytes:innerMember.bytes,sha256:innerMember.sha256,git_blob:innerMember.git_blob},innerId),"RETAINED_INNER_MEMBER");
 need(same(r.retained_inner_archive,{...innerId,path:innerPin.path}),"RETAINED_INNER_IDENTITY");
 const prior={bytes:s.expected_receipt.bytes,sha256:s.expected_receipt.sha256,git_blob:s.expected_receipt.git_blob};
 need(same(r.saved_receipt,prior),"SAVED_RECEIPT_PIN");
 const comparisons=r.member_comparisons,matched=[];const counts={matched:0,mismatched:0,missing:0};
 need(Array.isArray(comparisons)&&comparisons.length===MEMBER_PINS.length,"COMPARISON_COUNT");
 for(let i=0;i<MEMBER_PINS.length;i++){
  const pin=MEMBER_PINS[i],row=comparisons[i];
  keys(row,["member","expected","provenance","status","actual"],"COMPARISON_ROW");
  need(row.member===pin.member&&same(row.expected,{bytes:pin.bytes,sha256:pin.sha256})&&same(row.provenance,pin.provenance),"COMPARISON_PIN");
  need(["matched","mismatched","missing"].includes(row.status),"COMPARISON_STATUS");counts[row.status]++;
  if(row.status==="missing"){need(row.actual===null,"MISSING_ACTUAL");continue;}
  keys(row.actual,["directory","bytes","sha256","git_blob","crc32"],"COMPARISON_ACTUAL");
  need(typeof row.actual.directory==="boolean"&&/^[0-9a-f]{8}$/.test(row.actual.crc32),"COMPARISON_ACTUAL_KIND");
  checkId({bytes:row.actual.bytes,sha256:row.actual.sha256,git_blob:row.actual.git_blob},LIMITS.innerMemberBytes,"COMPARISON_ACTUAL_ID");
  const isMatch=!row.actual.directory&&row.actual.bytes===pin.bytes&&row.actual.sha256===pin.sha256;
  need((row.status==="matched")===isMatch,"COMPARISON_MATCH_DEFINITION");if(isMatch)matched.push({pin,row});
 }
 need(same(r.member_comparison_counts,counts),"COMPARISON_TOTALS");
 const selected=r.selected_original_exports;
 need(Array.isArray(selected)&&selected.length===SELECTED.length+matched.length+1,"SELECTED_COUNT");
 function retained(row,id){
  need(same(row.original,id)&&same(row.payload,id)&&row.status==="retained_in_inspection_artifact"&&row.payload_format==="raw"&&row.retained_in_inspection_artifact===true&&row.portable_completion_requires_end_marker===true,"SELECTED_CUSTODY");
 }
 for(let i=0;i<SELECTED.length;i++){
  const [name,output,role,pin]=SELECTED[i],row=selected[i],m=members.get(name),id={bytes:pin.bytes,sha256:pin.sha256,git_blob:pin.git_blob};
  need(m&&!m.directory&&same({bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob},id),"REQUIRED_OUTER_MEMBER");
  need(obj(row)&&row.name===name&&row.output===output&&row.role===role&&row.layer==="outer"&&row.retained_in_original_zip===true,"SELECTED_OUTER_ROLE");retained(row,id);
  const frame=frames.get(output);need(frame&&same(frame.header.payload,id)&&same(frame.header.original,id),"SELECTED_OUTER_FRAME");
 }
 let matchedBytes=0;
 const matchedFiles=[];
 for(let i=0;i<matched.length;i++){
  const {pin,row:comparison}=matched[i],row=selected[SELECTED.length+i],actual=comparison.actual,id={bytes:actual.bytes,sha256:actual.sha256,git_blob:actual.git_blob},output="matched-members/"+pin.member;
  need(obj(row)&&row.name===pin.member&&row.output===output&&row.layer==="inner"&&row.role==="individually_matched_historical_source_member"&&row.historical_size_sha256_matched===true&&row.historical_archive_recovered===false&&same(row.provenance,pin.provenance)&&row.text_state==="raw_bytes_not_decoded"&&row.retained_in_original_zip===true,"MATCHED_SOURCE_ROLE");retained(row,id);
  const frame=frames.get(output);need(frame&&same(frame.header.payload,id)&&same(frame.header.original,id),"MATCHED_SOURCE_FRAME");
  const actualBytes=rawFrame(frame);need(actualBytes.length===pin.bytes&&U.identityBytes(actualBytes).sha256===pin.sha256,"MATCHED_SOURCE_FULL_HISTORICAL_HASH");
  matchedBytes+=pin.bytes;need(matchedBytes<=s.limits.matched_source_total,"MATCHED_SOURCE_AGGREGATE");
  matchedFiles.push({member:pin.member,output,identity:id,historical_provenance:pin.provenance,individual_historical_size_sha256_matched:true,historical_archive_recovered:false});
 }
 const manifestRow=selected[selected.length-1],manifest=r.inner_manifest;
 need(obj(manifest)&&manifest.output===MANIFEST_NAME,"MANIFEST_DECLARATION");
 keys(manifest,["output","bytes","sha256","git_blob","members","expanded_bytes"],"MANIFEST_DECLARATION");
 const manifestId={bytes:manifest.bytes,sha256:manifest.sha256,git_blob:manifest.git_blob};checkId(manifestId,LIMITS.manifestBytes,"MANIFEST_ID");need(manifest.bytes>0,"MANIFEST_NONEMPTY");
 int(manifest.members,1,s.limits.inner_members,"MANIFEST_MEMBERS");int(manifest.expanded_bytes,0,s.limits.inner_expanded,"MANIFEST_EXPANDED");need(expanded+manifest.expanded_bytes<=LIMITS.expandedBytes,"COMBINED_ARCHIVE_EXPANDED");
 need(obj(manifestRow)&&manifestRow.name===null&&manifestRow.output===MANIFEST_NAME&&manifestRow.layer==="derived"&&manifestRow.role==="complete_retained_inner_member_manifest"&&manifestRow.retained_in_original_zip===false,"MANIFEST_ROLE");retained(manifestRow,manifestId);
 const manifestFrame=frames.get(MANIFEST_NAME),manifestOmission=omissions.get(MANIFEST_NAME),present=manifestFrame||manifestOmission;
 need(present&&same(present.header.original,manifestId)&&same(present.header.payload,manifestId),"MANIFEST_TRANSPORT_ID");
 need(omissions.size===(manifestOmission?1:0),"ONLY_MANIFEST_MAY_BE_OMITTED");
 const expectedNames=["inspection.json",...SELECTED.map(x=>x[1]),...matchedFiles.map(x=>x.output),MANIFEST_NAME];
 need(same(observed,expectedNames)&&same([...frames.keys()],expectedNames.filter(x=>!omissions.has(x))),"COMPLETE_DECLARED_EXPORT_ORDER");
 let manifestState={state:"whole_manifest_retained_not_portable",reason:manifestOmission?.header.reason,identity:manifestId,original_zip_bytes_verified:false};
 if(manifestFrame){
  const bytes=rawFrame(manifestFrame),text=U.decodeUtf8Strict(bytes,LIMITS.manifestBytes);let value,parsed=false;
  try{value=U.strictJson(text,LIMITS.manifestBytes);parsed=true;}
  catch(error){
   need(error.message==="RAIL_READER_JSON_STRUCTURE_BOUND","UNEXPECTED_MANIFEST_JSON_FAILURE");
   manifestState={state:"complete_manifest_bytes_verified_strict_json_unavailable",reason:error.message,
    identity:manifestId,original_bytes_preserved:true,full_manifest_semantics_replayed:false,original_zip_bytes_verified:false};
  }
  if(parsed)manifestState={...validateManifest(value,r,s,comparisons,expanded),identity:manifestId};
 }
 const priorBytes=rawFrame(frames.get("original-source-inspection.json"));need(same(U.identityBytes(priorBytes),prior),"ORIGINAL_RECEIPT_BYTES_PIN");
 const original=U.strictJson(U.decodeUtf8Strict(priorBytes,LIMITS.receiptBytes),LIMITS.receiptBytes),m=original?.materialization;
 need(obj(original)&&original.kind==="pinned_native_io_java_source_inspection"&&original.status==="inspection_error"&&original.source_binding_verified===true&&original.source_commit===s.tested_source_commit&&original.helper_commit===s.source_commit&&original.run_id===String(s.run_id)&&original.run_attempt===String(s.run_attempt)&&original.job===s.job_name&&same(original.sources,[]),"ORIGINAL_SOURCE_RECEIPT_CONTEXT");
 need(original.error_message==="Materialized archive differs from exact historical primary input"&&same(original.fixed_spec?.archive,s.historical_archive)&&same(original.materialized_archive,{...innerId,retained_path:innerPin.path,verified_against_historical_pin:false}),"ORIGINAL_ARCHIVE_MISMATCH_PRESERVED");
 need(obj(m)&&m.return_code===0&&m.process_stopped===true&&m.reader_stopped===true&&m.timed_out===false&&m.overflow===false&&m.reader_error===null&&m.eof===true&&m.bytes_retained===s.expected_process_log.bytes,"ORIGINAL_PROCESS_COMPLETE");
 const processId={bytes:s.expected_process_log.bytes,sha256:s.expected_process_log.sha256,git_blob:s.expected_process_log.git_blob};
 need(same(m.log,{...processId,retained_path:s.expected_process_log.path}),"ORIGINAL_RECEIPT_LOG_LINK");
 const processRaw=rawFrame(frames.get("dependency-source-materialization.log"));need(same(U.identityBytes(processRaw),processId),"ORIGINAL_PROCESS_LOG_PIN");
 let processText=null,processTextState={state:"strict_utf8",original_bytes_preserved:true};
 try{processText=U.decodeUtf8Strict(processRaw,LIMITS.processLogBytes);}
 catch(error){
  need(["RAIL_READER_INVALID_UTF8_LEAD","RAIL_READER_INVALID_UTF8_CONTINUATION","RAIL_READER_TRUNCATED_UTF8","RAIL_READER_NONCANONICAL_UTF8"].includes(error.message),"UNEXPECTED_LOG_TEXT_FAILURE");
  processTextState={state:"strict_utf8_unavailable",reason:error.message,original_bytes_preserved:true,charset_inferred:false};
 }
 return {expectedNames,expanded,original,processText,processTextState,matchedFiles,matchedBytes,counts,manifestState};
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
 return {schema:1,kind:"verified_individual_historical_members_from_retained_mismatching_archive",
  native_acceptance_granted:false,historical_archive_recovered:false,historical_archive_matched:false,
  inspection:receipt,scope,scope_line:scopeLine,reader_log_identity:expected.readerLog,inspection_commit:expected.inspectionCommit,
  reader_run_id:expected.inspectionRun,reader_job_id:expected.inspectionJob,
  reader_job_binding_scope:"Actual helper terminal metadata, sole source parent and original Actions-log custody are independently bound by the caller.",
  frames:Array.from(frames.values()),omissions:Array.from(omissions.values()),payload_bytes:consumed,expected_export_names:facts.expectedNames,
  original_source_mismatch_receipt:facts.original,original_process_log_text:facts.processText,original_process_log_text_state:facts.processTextState,
  individually_matched_members:facts.matchedFiles,individually_matched_bytes:facts.matchedBytes,member_comparison_counts:facts.counts,
  complete_inner_manifest_verification:facts.manifestState,
  all_declared_exports_accounted_for:true,all_required_original_bytes_verified:true,all_exported_historical_member_bytes_individually_verified:true,
  original_zip_bytes_independently_verified_by_this_parser:false,full_historical_archive_bytes_verified:false,
  limitations:["The original source materialization archive mismatch remains explicit; no global historical source recovery is granted.",
   "Each exported Java member is independently checked against its exact historical size and SHA256, plus actual transported Git identity.",
   "Mismatched, missing and unpinned members are not promoted to historical identity and are never accepted as source exports.",
   "Outer/inner ZIP CRCs, whole archive hashes, member metadata and source/API custody remain hosted claims; this decoder does not reacquire either ZIP.",
   "The complete inner manifest may be explicitly omitted under the4MiB aggregate cap; a verified raw manifest can separately exceed the unchanged strict JSON node bound.",
   "Only concrete strict JSON structure-bound refusal preserves raw manifest without semantic replay; there is no permissive JSON conversion.",
   "Strict UTF-8-unavailable process logs or matched source text retain authoritative raw verified bytes without guessed charset or replacement.",
   "No container-only explanation, dependency rerun, JVM/native execution, acceptance, release or corrective code claim is made."]};
}
return Object.freeze({parseHostedLog,frameBytes:rawFrame,matchedSourceText:sourceText,limits:LIMITS,utility_blob:"7852e040beff662ebf95dbcabb83d4003375c934"});
})
