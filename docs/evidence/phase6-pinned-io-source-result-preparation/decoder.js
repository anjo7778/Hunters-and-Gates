/* Fixed HG_PHASE6_IO_SOURCE transport decoder. Pure V8; no I/O or native execution.
 * Dependencies: unchanged 7852e040beff662ebf95dbcabb83d4003375c934 strict utilities
 * and 28038afa3843be48e4a18ebed257a9790242d5a4 Git helper; independently hash before evaluation.
 * Producer 6d3e201b6c59dd141047a47525228288115194ec; pending workflow 05bd75a4caecca844960f3425ce82340753d9953.
 * Future actual helper/run/job and original log identity must be supplied from separately verified custody.
 */
(function createPinnedIoSourceResultParser(U, G) {
"use strict";
const PENDING_SPEC = {"schema":1,"ready":false,"repository":"anjo7778/Hunters-and-Gates","source_commit":"d285f20293a1d60d08a8604749ab5467f4c59d6c","source_tree":"86a2c743b6e956c8dd612bd84610eecc2d14b7ae","source_parents":["86bfb6838065cc5703cf5fb989d1bc70b76e7c15","0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"],"helper_branch":"diagnostic/phase6-pinned-io-source-result-20261205","helper_parent":"d285f20293a1d60d08a8604749ab5467f4c59d6c","source_pins":[{"path":"addon/build.gradle","git_blob":"e4172ae4e3eb149f5d0996e7318ea86e73e56ac3","bytes":71260},{"path":"addon/gradle.properties","git_blob":"6976dfa0395136bdf427d82218bd52f2bd5a7397","bytes":252},{"path":"addon/settings.gradle","git_blob":"76ec4f65d627eb1c8282dca33231c1dd2af9da59","bytes":270},{"path":"addon/gradlew","git_blob":"23d15a9367071145e9c79bb4ddf879d1fbe78b5d","bytes":8733},{"path":"addon/gradle/wrapper/gradle-wrapper.jar","git_blob":"f8e1ee3125fe0768e9a76ee977ac089eb657005e","bytes":45633},{"path":"addon/gradle/wrapper/gradle-wrapper.properties","git_blob":"50bfc3320d6fd57d60c5c7a7211428b783d55daa","bytes":339},{"path":"docs/evidence/phase6-landmark-work-observation-2be1a446/pinned-source-inventory.json","git_blob":"9802633f7589a5c25e6c204ed46d1a2194202cfb","bytes":7081},{"path":"docs/evidence/phase6-readiness-failure-observation-2be1a446/pinned-source-manifest.json","git_blob":"e90933e8833bc5b1191e1786934cdda454f6e608","bytes":3077}],"archive":{"filename":"sourcesWithNeoForge.zip","historical_cache_filename":"sourcesWithNeoForge_c27764b7a30f2bf728484099f782a0465b572a3f_output.zip","bytes":9400903,"sha256":"cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3"},"historical_archive_inventory":"9802633f7589a5c25e6c204ed46d1a2194202cfb","historical_io_member_manifest":"e90933e8833bc5b1191e1786934cdda454f6e608","no_retained_copy_review":"0243ad9e90e9ce4c2b11fe8b486ccb46befaf72f","materialization":{"kind":"isolated_dependency_source_pipeline","minecraft":"1.21.1","neoforge":"21.1.259","moddev_plugin":"2.0.149","gradle":"9.2.1","gradle_distribution_sha256":"72f44c9f8ebcb1af43838f45ee5c4aa9c5444898b3468ab3f4af7b6076c5bc3f","java_major":21,"project_files":[{"path":"settings.gradle","text":"pluginManagement {\n    repositories {\n        gradlePluginPortal()\n        maven { url = 'https://maven.neoforged.net/releases' }\n    }\n}\nrootProject.name = 'phase6-pinned-io-source-inspection'\n","size_bytes":194,"sha256":"9e58d4f90aa2ae560f249965878187f40a92f8ea12a16f45e6efcedcdc1f651b","git_blob":"462dfae26c42a50acbad2ae985f652f191a85c15"},{"path":"build.gradle","text":"plugins {\n    id 'java-library'\n    id 'net.neoforged.moddev' version '2.0.149'\n}\njava.toolchain.languageVersion = JavaLanguageVersion.of(21)\nneoForge {\n    enable {\n        version = '21.1.259'\n        disableRecompilation = false\n    }\n    additionalMinecraftArtifacts.put('gameSourcesWithNeoForge', project.file('build/pinned-sources/sourcesWithNeoForge.zip'))\n}\n","size_bytes":366,"sha256":"1614a2f3c46dcc9e30f527b05f59aa2a6849a844ece607ee17b0a3d10a83f2a5","git_blob":"94f72a1dd1c9ebd34d52f9206efa3522511f2225"},{"path":"gradle.properties","text":"org.gradle.jvmargs=-Xmx3G\norg.gradle.daemon=false\norg.gradle.parallel=false\norg.gradle.caching=false\n","size_bytes":101,"sha256":"fd1a69bcc57488e7081fb51af52d516f9794cc8c67a0d9dfaabac98499699a9a","git_blob":"4c1714ad568d80cbaa8491b686d20647e3039a2a"}],"copy_wrapper":[{"source":"addon/gradlew","target":"gradlew"},{"source":"addon/gradle/wrapper/gradle-wrapper.jar","target":"gradle/wrapper/gradle-wrapper.jar"},{"source":"addon/gradle/wrapper/gradle-wrapper.properties","target":"gradle/wrapper/gradle-wrapper.properties"}],"command":["bash","gradlew","--no-daemon","--max-workers=2","--console=plain",":createMinecraftArtifacts"],"result":"build/pinned-sources/sourcesWithNeoForge.zip","scope":"Only dependency transformation/decompilation and materialization. No addon compilation, application/GameTest/native game run, acceptance verifier, javap or original artifact/log request."},"members":[{"member":"net/minecraft/world/level/chunk/storage/IOWorker.java","expected":{"bytes":11438,"sha256":"a72ead740db0ccc239a4de8e3ef96ff4c3a4aae3bd3c7ab18aaf7b00938248fc"},"required_methods":["isOldChunkAround","createOldDataForRegion"],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/world/level/chunk/storage/ChunkStorage.java","expected":null,"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/world/level/chunk/storage/RegionFileStorage.java","expected":null,"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/world/level/chunk/storage/RegionFile.java","expected":null,"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/Util.java","expected":null,"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/util/thread/ProcessorMailbox.java","expected":{"bytes":4670,"sha256":"33df74040d084448616c6ea2d878e11f4f659649126db5f7886c2d4df09270a6"},"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/util/thread/ProcessorHandle.java","expected":null,"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/util/thread/StrictQueue.java","expected":{"bytes":2945,"sha256":"a15b7da181b252c4e1bdc3ec236151cad14fed99200c41252463208d2752ae72"},"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/server/level/WorldGenRegion.java","expected":null,"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/world/level/levelgen/blending/Blender.java","expected":null,"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/world/level/chunk/status/ChunkStatusTasks.java","expected":{"bytes":11504,"sha256":"60133f536d79165089b628dcbaec2a7e2745fac1dba70ae513889f78bc2b70bc"},"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/server/level/ChunkMap.java","expected":{"bytes":60373,"sha256":"8051062b0f0b25b1f64704371b0d0fb0e9bfc06dd289eae297163bee5164d648"},"required_methods":[],"scope":"Actual old-data-query, storage producer, dispatch or native generation call-path source."},{"member":"net/minecraft/world/level/chunk/storage/EntityStorage.java","expected":{"bytes":6510,"sha256":"bcebab541a366207a6f10f8d45b540b995b5a1cb89723b2b44a204cc03774a80"},"required_methods":[],"scope":"Separate entity-readiness storage path; no cause transfer from landmark."},{"member":"net/minecraft/world/level/entity/PersistentEntitySectionManager.java","expected":{"bytes":20144,"sha256":"12122c6cd7e2645f9e8d1f3f495298e70e68b9631da5d5ea883199718c255395"},"required_methods":[],"scope":"Separate entity-readiness storage path; no cause transfer from landmark."},{"member":"net/minecraft/world/level/chunk/storage/SimpleRegionStorage.java","expected":{"bytes":1991,"sha256":"9ac13716bcf93967f0aab60c22111ab4c694085ac36f6df04a6eba0b40b75153"},"required_methods":[],"scope":"Separate entity-readiness storage path; no cause transfer from landmark."},{"member":"net/minecraft/server/network/ServerGamePacketListenerImpl.java","expected":null,"required_methods":[],"scope":"Exact current AIR watchdog move-packet/position/chunk-wait source path; no transfer of landmark or previous Presence cause."},{"member":"net/minecraft/world/entity/Entity.java","expected":null,"required_methods":[],"scope":"Exact current AIR watchdog move-packet/position/chunk-wait source path; no transfer of landmark or previous Presence cause."},{"member":"net/minecraft/world/level/Level.java","expected":null,"required_methods":[],"scope":"Exact current AIR watchdog move-packet/position/chunk-wait source path; no transfer of landmark or previous Presence cause."},{"member":"net/minecraft/server/level/ServerChunkCache.java","expected":{"bytes":22621,"sha256":"02465fed32fb76cf2bc415c6ec58ba3d7cdf7b2580af2de6f9ba0c278c1bf306"},"required_methods":[],"scope":"Exact current AIR watchdog move-packet/position/chunk-wait source path; no transfer of landmark or previous Presence cause."},{"member":"net/minecraft/server/MinecraftServer.java","expected":{"bytes":83629,"sha256":"b906c6597095e206ade6a9db34f76993f667bdf2bfacaeca793ba9ce14e568ed"},"required_methods":[],"scope":"Exact current AIR watchdog move-packet/position/chunk-wait source path; no transfer of landmark or previous Presence cause."}],"limits":{"archive_bytes":16777216,"central_entries":32768,"member_bytes":2097152,"expanded_bytes":268435456,"selected_source_bytes":2097152,"portable_total_bytes":4194304,"receipt_bytes":262144,"manifest_bytes":8388608,"materialization_seconds":1200,"materialization_log_bytes":4194304,"shutdown_seconds":10,"source_path_chars":512},"host":"ubuntu","scope":"Read-only primary text-source recovery. Exact historical archive and known member hashes must match; mismatch is inspection failure, never a substitute primary input or runtime qualification.","additional_actual_stack_scope":"Five fixed current-watchdog members share this same pinned archive; no second acquisition and no cap change."};
const SPEC = {...PENDING_SPEC,ready:true};
const ORDER=["inspection.json","dependency-source-materialization.log",...SPEC.members.map(row=>"sources/"+row.member)];
const KINDS=ORDER.map((_,index)=>index===0?"derived_receipt":index===1?"original_dependency_process_log":"original_java_source");
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,jsonHeaderChars:16384,
  payloadTotal:SPEC.limits.portable_total_bytes,receiptBytes:SPEC.limits.receipt_bytes,
  sourceBytes:SPEC.limits.selected_source_bytes,processLogBytes:SPEC.limits.materialization_log_bytes,chunkChars:768});
const STAMP=/^\uFEFF?\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\d|3[01])T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,9})?Z /;
const SHA1=/^[0-9a-f]{40}$/, SHA256=/^[0-9a-f]{64}$/;
function need(v,code){if(!v)throw new Error("IO_SOURCE_"+code);}
function obj(v){return v!==null&&typeof v==="object"&&!Array.isArray(v);}
function same(a,b){
  if(a===b)return true;
  if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>same(v,b[i]));
  if(!obj(a)||!obj(b))return false;
  const ka=Object.keys(a).sort(),kb=Object.keys(b).sort();
  return ka.length===kb.length&&ka.every((k,i)=>k===kb[i]&&same(a[k],b[k]));
}
function keys(v,wanted,code){need(obj(v)&&same(Object.keys(v).sort(),wanted.slice().sort()),code);}
function integer(v,min,max,code){need(Number.isSafeInteger(v)&&v>=min&&v<=max,code);}
function digest(v,max,code){
  keys(v,["bytes","sha256","git_blob"],code+"_KEYS");
  integer(v.bytes,0,max,code+"_BYTES");
  need(typeof v.sha256==="string"&&typeof v.git_blob==="string"&&SHA256.test(v.sha256)&&SHA1.test(v.git_blob),code+"_HASHES");
}
function triplet(v){return {bytes:v.bytes,sha256:v.sha256,git_blob:v.git_blob};}
function parseJson(text,max){return U.strictJson(text,max);}

function sourceMethodName(text,name){return new RegExp("\\b"+name+"\\s*\\(").test(text);}
function bindHeader(h,index,binding){
  keys(h,["path","kind","bytes","sha256","git_blob","complete","state","source_commit","helper_commit","archive_sha256","base64_bytes","chunk_count"],"HEADER_KEYS");
  need(h.path===ORDER[index]&&h.kind===KINDS[index]&&h.state==="emitted"&&typeof h.complete==="boolean","HEADER_SCOPE");
  need(h.source_commit===SPEC.source_commit&&h.helper_commit===binding.helper_commit&&h.archive_sha256===SPEC.archive.sha256,"HEADER_BINDING");
  digest(triplet(h),index===0?LIMITS.receiptBytes:index===1?LIMITS.processLogBytes:LIMITS.sourceBytes,"HEADER_IDENTITY");
  need(index!==0||h.bytes>0&&h.complete,"HEADER_RECEIPT_BYTES");
  integer(h.base64_bytes,0,4*Math.ceil(LIMITS.payloadTotal/3),"HEADER_BASE64_BOUND");
  need(h.base64_bytes===4*Math.ceil(h.bytes/3)&&h.chunk_count===Math.ceil(h.base64_bytes/LIMITS.chunkChars),"HEADER_CHUNK_COUNT");
}
function validateReport(report,frames,complete,binding){
  need(obj(report)&&report.schema===1&&report.kind==="pinned_native_io_java_source_inspection","REPORT_KIND");
  need(["source_recovery_complete","source_recovery_incomplete","inspection_error"].includes(report.status),"REPORT_STATUS");
  need(report.source_commit===SPEC.source_commit&&report.source_tree===SPEC.source_tree&&report.helper_commit===binding.helper_commit,"REPORT_SOURCE");
  need(report.run_id===String(binding.run_id)&&report.run_attempt===String(binding.attempt)&&report.job==="inspect-pinned-io-sources","REPORT_RUN_BINDING");
  need(same(report.fixed_spec,SPEC),"REPORT_FIXED_SPEC");
  need(["native_acceptance_granted","native_gameplay_run","addon_compilation_or_tests_run","javap_used","original_actions_log_or_artifact_requested"].every(k=>report[k]===false),"REPORT_SCOPE");
  need(Array.isArray(report.source_files)&&report.source_files.length<=SPEC.source_pins.length&&Array.isArray(report.sources)&&report.sources.length<=SPEC.members.length&&Array.isArray(report.portable_files)&&report.portable_files.length<=SPEC.members.length+1,"REPORT_ARRAYS");
  const hostedComplete=report.status==="source_recovery_complete",available=[];
  for(let i=0;i<report.source_files.length;i++){
    const row=report.source_files[i],pin=SPEC.source_pins[i];
    keys(row,["path","bytes","sha256","git_blob"],"SOURCE_PIN_KEYS");
    digest(triplet(row),2*1024*1024,"SOURCE_PIN_IDENTITY");
    need(row.path===pin.path&&row.bytes===pin.bytes&&row.git_blob===pin.git_blob,"SOURCE_PIN_BINDING");
  }
  const retainedLog=obj(report.materialization)?report.materialization.log:undefined;
  if(retainedLog!==undefined&&retainedLog!==null){
    need(obj(retainedLog)&&report.materialization.process_stopped===true&&report.materialization.reader_stopped===true,"PROCESS_LOG_STOPPED");
    digest(triplet(retainedLog),LIMITS.processLogBytes,"PROCESS_LOG_IDENTITY");
    need(retainedLog.retained_path===ORDER[1]&&retainedLog.bytes===report.materialization.bytes_retained,"PROCESS_LOG_BINDING");
    available.push({path:ORDER[1],kind:KINDS[1],...triplet(retainedLog),complete:true});
  }
  for(let i=0;i<report.sources.length;i++){
    const row=report.sources[i],fixed=SPEC.members[i],path=ORDER[i+2];
    need(obj(row)&&row.member===fixed.member&&same(row.expected_identity,fixed.expected)&&typeof row.complete==="boolean","SOURCE_MEMBER_BINDING");
    if(Object.hasOwn(row,"retained_path")){
      need(row.retained_path===path&&row.crc_verified===true&&row.original_member_complete===true,"SOURCE_MEMBER_CUSTODY");
      digest(row.identity,LIMITS.sourceBytes,"SOURCE_MEMBER_IDENTITY");
      integer(row.crc32,0,0xffffffff,"SOURCE_MEMBER_CRC");
      if(fixed.expected!==null)need(row.identity.bytes===fixed.expected.bytes&&row.identity.sha256===fixed.expected.sha256,"HISTORICAL_MEMBER_PIN");
      need(["strict_valid","unavailable"].includes(row.utf8),"SOURCE_UTF8_STATE");
      if(Object.hasOwn(row,"required_method_names")){
        keys(row.required_method_names,fixed.required_methods,"SOURCE_METHOD_KEYS");
        need(Object.values(row.required_method_names).every(v=>typeof v==="boolean"),"SOURCE_METHOD_FLAGS");
      }
      if(row.complete)need(row.status==="original_source_verified"&&row.utf8==="strict_valid"&&obj(row.required_method_names)&&Object.values(row.required_method_names).every(Boolean),"SOURCE_COMPLETENESS");
      available.push({path,kind:"original_java_source",...row.identity,complete:row.complete});
    } else {
      need(!row.complete&&!Object.hasOwn(row,"identity"),"UNRETAINED_SOURCE_NOT_COMPLETE");
    }
  }
  let used=LIMITS.receiptBytes;
  const entries=available.map(e=>{
    const fits=used+e.bytes<=LIMITS.payloadTotal;
    if(fits)used+=e.bytes;
    return {...e,state:fits?"emitted":"omitted_aggregate_portable_bound"};
  });
  need(same(report.portable_files,entries),"PORTABLE_DECISION_OR_IDENTITY");
  const emitted=["inspection.json",...entries.filter(e=>e.state==="emitted").map(e=>e.path)];
  const omitted=entries.filter(e=>e.state!=="emitted");
  need(same([...frames.keys()],emitted),"EXACT_EMITTED_ORDER");
  need(same(complete.emitted,emitted)&&same(complete.omitted,omitted),"COMPLETE_EXPORT_ACCOUNTING");
  for(const e of entries.filter(e=>e.state==="emitted")){
    const f=frames.get(e.path);need(f&&same(triplet(f.header),triplet(e))&&f.header.kind===e.kind&&f.header.complete===e.complete,"FRAME_REPORT_IDENTITY");
    if(e.kind!==KINDS[1]){
    const index=ORDER.indexOf(e.path)-2,row=report.sources[index],fixed=SPEC.members[index];
    need(f.utf8_validation.state===(row.utf8==="strict_valid"?"valid":"invalid"),"SOURCE_UTF8_REPORT");
    if(Object.hasOwn(row,"required_method_names")){
      need(typeof f.text==="string","SOURCE_METHOD_TEXT");
      for(const name of fixed.required_methods)need(sourceMethodName(f.text,name)===row.required_method_names[name],"SOURCE_METHOD_NAME_"+name);
    }
    }
  }
  if(Object.hasOwn(report,"source_binding_verified"))need(report.source_binding_verified===true,"SOURCE_BINDING_FLAG");
  if(Object.hasOwn(report,"source_checkout_unchanged"))need(report.source_checkout_unchanged===true,"SOURCE_CLEAN_FLAG");
  if(Object.hasOwn(report,"post_read_archive_unchanged"))need(typeof report.post_read_archive_unchanged==="boolean","POST_ARCHIVE_FLAG");
  if(Object.hasOwn(report,"isolated_project_files")){
    const rows=report.isolated_project_files;
    need(Array.isArray(rows)&&rows.length===6,"PROJECT_FILE_COUNT");
    for(let i=0;i<3;i++){
      const row=rows[i],fixed=SPEC.materialization.project_files[i];
      need(same(row,{path:fixed.path,bytes:fixed.size_bytes,sha256:fixed.sha256,git_blob:fixed.git_blob}),"PROJECT_FILE_IDENTITY");
    }
    for(let i=0;i<3;i++){
      const row=rows[i+3],fixed=SPEC.materialization.copy_wrapper[i],pin=SPEC.source_pins.find(p=>p.path===fixed.source);
      keys(row,["path","source_path","bytes","sha256","git_blob"],"WRAPPER_COPY_KEYS");
      digest(triplet(row),1024*1024,"WRAPPER_COPY_IDENTITY");
      need(row.path===fixed.target&&row.source_path===fixed.source&&row.bytes===pin.bytes&&row.git_blob===pin.git_blob,"WRAPPER_COPY_BINDING");
      const original=report.source_files.find(p=>p.path===fixed.source);
      need(original&&same(triplet(row),triplet(original)),"WRAPPER_SOURCE_EXACT");
    }
  }
  if(Object.hasOwn(report,"materialization")){
    const m=report.materialization;
    need(obj(m)&&same(m.command,SPEC.materialization.command)&&m.working_directory_scope==="isolated dependency project outside tested-source"&&m.timeout_seconds===SPEC.limits.materialization_seconds&&m.output_cap_bytes===SPEC.limits.materialization_log_bytes&&m.target_game_or_test_executed===false,"MATERIALIZATION_SCOPE");
    need(["timed_out","overflow","eof","process_stopped","reader_stopped"].every(k=>typeof m[k]==="boolean"),"MATERIALIZATION_FLAGS");
    integer(m.bytes_retained,0,SPEC.limits.materialization_log_bytes,"MATERIALIZATION_BYTES");
    need(m.reader_error===null||typeof m.reader_error==="string","MATERIALIZATION_READER_ERROR");
    if(m.return_code!==null)integer(m.return_code,-2147483648,4294967295,"MATERIALIZATION_RETURN");
    if(m.duration_nanos!==null)integer(m.duration_nanos,0,Number.MAX_SAFE_INTEGER,"MATERIALIZATION_DURATION");
    if(Object.hasOwn(m,"log")){
      digest(triplet(m.log),SPEC.limits.materialization_log_bytes,"MATERIALIZATION_LOG");
      need(m.log.retained_path==="dependency-source-materialization.log"&&m.log.bytes===m.bytes_retained,"MATERIALIZATION_LOG_BINDING");
    }
  }
  if(Object.hasOwn(report,"materialized_archive")){
    const a=report.materialized_archive;
    need(obj(a)&&typeof a.verified_against_historical_pin==="boolean","ARCHIVE_RECORD");
    digest(triplet(a),SPEC.limits.archive_bytes,"ARCHIVE_IDENTITY");
    need(a.retained_path==="inputs/"+SPEC.archive.filename,"ARCHIVE_RETAINED_PATH");
    if(a.verified_against_historical_pin)need(a.bytes===SPEC.archive.bytes&&a.sha256===SPEC.archive.sha256,"HISTORICAL_ARCHIVE_PIN");
  }
  if(Object.hasOwn(report,"archive_members")){
    const a=report.archive_members;
    need(obj(a),"MEMBER_MANIFEST");
    digest(triplet(a),SPEC.limits.manifest_bytes,"MEMBER_MANIFEST_IDENTITY");
    integer(a.member_count,1,SPEC.limits.central_entries,"MEMBER_COUNT");
    integer(a.expanded_bytes,0,SPEC.limits.expanded_bytes,"MEMBER_EXPANDED_BOUND");
    need(a.retained_path==="source-archive-members.json"&&a.all_crcs_verified===true&&a.all_member_hashes_retained===true,"MEMBER_MANIFEST_CUSTODY");
  }
  if(hostedComplete){
    need(report.source_binding_verified===true&&report.source_files.length===SPEC.source_pins.length&&report.source_checkout_unchanged===true&&report.post_read_archive_unchanged===true,"COMPLETE_SOURCE_BINDING");
    need(report.sources.length===SPEC.members.length&&report.sources.every(row=>row.complete&&row.original_member_complete)&&report.archive_members&&report.materialized_archive?.verified_against_historical_pin===true,"COMPLETE_SOURCE_MEMBERS");
    need(report.isolated_project_files?.length===6,"COMPLETE_ISOLATED_PROJECT");
    const m=report.materialization;
    need(m&&m.process_stopped&&m.reader_stopped&&!m.timed_out&&!m.overflow&&m.reader_error===null&&m.eof&&m.return_code===0&&m.log,"COMPLETE_MATERIALIZATION");
  } else if(report.status==="inspection_error"){
    need(typeof report.error_type==="string"&&typeof report.error_message==="string"&&report.error_message.length<=512,"ERROR_RECEIPT");
  }
  const logEntry=entries.find(e=>e.kind===KINDS[1]),m=report.materialization;
  const processLogTransport={
    state:logEntry?logEntry.state:"unavailable_no_retained_identity",
    whole_retained_file_verified:logEntry?.state==="emitted",
    hosted_capture_complete:logEntry?m.process_stopped&&m.reader_stopped&&m.eof&&!m.overflow&&!m.timed_out&&m.reader_error===null:null,
    capture_flags:obj(m)?{timed_out:m.timed_out,overflow:m.overflow,eof:m.eof,process_stopped:m.process_stopped,reader_stopped:m.reader_stopped,reader_error:m.reader_error,return_code:m.return_code}:null,
    utf8_state:logEntry?.state==="emitted"?frames.get(ORDER[1]).utf8_validation.state:"unavailable"
  };
  const completeRecovery=hostedComplete&&same(emitted,ORDER)&&omitted.length===0&&[...frames.values()].every(f=>f.header.complete&&(f.header.kind===KINDS[1]||f.utf8_validation.state==="valid"));
  return {hosted_complete:hostedComplete,complete_recovery:completeRecovery,expected_exports:emitted,omitted,portable_reserved_and_payload_bytes:used,process_log_transport:processLogTransport};
}
function parseHostedLog(log,binding){
  need(obj(U)&&obj(G)&&["encodeUtf8Strict","decodeUtf8Strict","decodeBase64Strict","identityBytes","strictJson"].every(k=>typeof U[k]==="function")&&typeof G.identity==="function","VERIFIED_DEPENDENCIES_REQUIRED");
  keys(binding,["helper_commit","run_id","job_id","attempt","log_identity"],"CALLER_BINDING_KEYS");
  need(typeof binding.helper_commit==="string"&&SHA1.test(binding.helper_commit)&&binding.helper_commit!==SPEC.source_commit,"CALLER_HELPER_BINDING");
  integer(binding.run_id,1,Number.MAX_SAFE_INTEGER,"CALLER_RUN");
  integer(binding.job_id,1,Number.MAX_SAFE_INTEGER,"CALLER_JOB");
  integer(binding.attempt,1,1000000,"CALLER_ATTEMPT");
  digest(binding.log_identity,LIMITS.logBytes,"EXPECTED_LOG");
  need(typeof log==="string"&&log.length<=LIMITS.logBytes,"LOG_BOUND");
  const logBytes=U.encodeUtf8Strict(log);need(logBytes.length<=LIMITS.logBytes,"LOG_UTF8_BOUND");
  const logIdentity=U.identityBytes(logBytes),gi=G.identity(log);
  need(same(logIdentity,binding.log_identity)&&same(logIdentity,{bytes:gi.size_bytes,sha256:gi.sha256,git_blob:gi.git_blob}),"ORIGINAL_LOG_IDENTITY");
  const lines=log.split("\n");need(lines.length<=LIMITS.logLines,"LOG_LINE_BOUND");
  const frames=new Map();let current=null,completion=null,total=0,lastIndex=-1,completionLine=null;
  function finishFrame(lineNo){
    const h=current.header,encoded=current.chunks.join("");
    const raw=U.decodeBase64Strict(encoded,h.bytes,LIMITS.payloadTotal);
    need(same(U.identityBytes(raw),triplet(h)),"PAYLOAD_HASH");
    let text=null,utf8Validation={state:"unavailable"};
    try{text=U.decodeUtf8Strict(raw,h.path===ORDER[0]?LIMITS.receiptBytes:h.path===ORDER[1]?LIMITS.processLogBytes:LIMITS.sourceBytes);utf8Validation={state:"valid"};}
    catch(error){
      need(h.path!==ORDER[0]&&(h.path===ORDER[1]||!h.complete)&&["RAIL_READER_INVALID_UTF8_LEAD","RAIL_READER_INVALID_UTF8_CONTINUATION","RAIL_READER_TRUNCATED_UTF8","RAIL_READER_NONCANONICAL_UTF8"].includes(error.message),"UNEXPECTED_UTF8_FAILURE");
      utf8Validation={state:"invalid",error:error.message,charset_inferred:false};
    }
    frames.set(h.path,{header:h,payload_base64:encoded,decoded:raw,text,utf8_validation:utf8Validation,start_line:current.line,end_line:lineNo,bytes_verified:true});
    current=null;
  }
  for(let i=0;i<lines.length;i++){
    let line=lines[i];if(line.endsWith("\r"))line=line.slice(0,-1);
    const stamp=STAMP.exec(line),body=stamp?line.slice(stamp[0].length):line;
    need(!/^\uFEFFHG_PHASE6_IO_SOURCE_/.test(body),"BOM_INSIDE_MARKER");
    if(body.startsWith("HG_PHASE6_IO_SOURCE_FILE ")){
      need(stamp&&!current&&!completion,"HEADER_ORDER_OR_TIMESTAMP");
      const h=parseJson(body.slice("HG_PHASE6_IO_SOURCE_FILE ".length),LIMITS.jsonHeaderChars);
      need(obj(h),"HEADER_OBJECT");const index=ORDER.indexOf(h.path);
      need(index>=0&&index>lastIndex&&!frames.has(h.path)&&(lastIndex>=0||index===0),"FIXED_FILE_ORDER");
      bindHeader(h,index,binding);total+=h.bytes;need(total<=LIMITS.payloadTotal,"AGGREGATE_PAYLOAD_BOUND");
      current={header:h,chunks:[],line:i+1};lastIndex=index;if(h.chunk_count===0)finishFrame(i+1);continue;
    }
    if(body.startsWith("HG_PHASE6_IO_SOURCE_BASE64 ")){
      need(stamp&&current&&!completion,"CHUNK_WITHOUT_FRAME_OR_TIMESTAMP");
      const q=parseJson(body.slice("HG_PHASE6_IO_SOURCE_BASE64 ".length),LIMITS.jsonHeaderChars);
      keys(q,["path","index","total","data"],"CHUNK_KEYS");
      const h=current.header,index=current.chunks.length;
      need(q.path===h.path&&q.index===index&&q.total===h.chunk_count&&typeof q.data==="string","CHUNK_IDENTITY_OR_INDEX");
      const expected=index===h.chunk_count-1?h.base64_bytes-LIMITS.chunkChars*index:LIMITS.chunkChars;
      need(q.data.length===expected&&/^[A-Za-z0-9+/]+={0,2}$/.test(q.data),"CHUNK_WIDTH_OR_ALPHABET");
      current.chunks.push(q.data);if(current.chunks.length===h.chunk_count)finishFrame(i+1);continue;
    }
    if(body.startsWith("HG_PHASE6_IO_SOURCE_COMPLETE ")){
      need(stamp&&!current&&!completion&&frames.has(ORDER[0]),"COMPLETE_ORDER_OR_TIMESTAMP");
      const q=parseJson(body.slice("HG_PHASE6_IO_SOURCE_COMPLETE ".length),LIMITS.jsonHeaderChars);
      keys(q,["source_commit","helper_commit","receipt","emitted","omitted","native_acceptance_granted"],"COMPLETE_KEYS");
      need(q.source_commit===SPEC.source_commit&&q.helper_commit===binding.helper_commit&&q.native_acceptance_granted===false,"COMPLETE_BINDING");
      digest(q.receipt,LIMITS.receiptBytes,"COMPLETE_RECEIPT");
      need(same(q.receipt,triplet(frames.get(ORDER[0]).header)),"COMPLETE_RECEIPT_IDENTITY");
      need(Array.isArray(q.emitted)&&Array.isArray(q.omitted),"COMPLETE_ARRAYS");completion=q;completionLine=i+1;continue;
    }
    need(!body.startsWith("HG_PHASE6_IO_SOURCE_"),"UNKNOWN_OR_MALFORMED_MARKER");
    need(!current,"NONFRAME_LINE_INSIDE_PAYLOAD");
  }
  need(!current&&completion&&frames.has(ORDER[0]),"TRUNCATED_OR_MISSING_COMPLETION");
  const report=parseJson(frames.get(ORDER[0]).text,LIMITS.receiptBytes),facts=validateReport(report,frames,completion,binding);
  return {
    schema:1,kind:"verified_fixed_io_source_transport",source_commit:SPEC.source_commit,source_tree:SPEC.source_tree,helper_commit:binding.helper_commit,
    helper_run:binding.run_id,helper_job:binding.job_id,attempt:binding.attempt,original_log:logIdentity,
    framing_and_payload_hashes_verified:true,hosted_source_recovery_complete:facts.hosted_complete,
    complete_source_recovery_verified:facts.complete_recovery,native_acceptance_granted:false,
    inspection:report,files:[...frames.values()].map(({decoded,...f})=>f),process_log_transport:facts.process_log_transport,
    completion,completion_line:completionLine,expected_export_paths:facts.expected_exports,omissions:facts.omitted,
    decoded_payload_bytes:total,portable_reserved_and_payload_bytes:facts.portable_reserved_and_payload_bytes,
    original_archive_bytes_independently_verified_by_this_decoder:false,
    limitations:[
      "Caller must independently bind the saved original log to the actual run/job/attempt and the reviewed helper tree/sole parent before supplying its identity. The receipt contains run/attempt and the fixed job slug; its numeric job ID is external custody, not an invented payload field.",
      "Only optional U+FEFF immediately before an anchored log timestamp and a trailing log-line CR are removed for framing; decoded payload bytes are unchanged.",
      "Each emitted original Java source is reconstructed and independently hash-verified. Complete source text requires strict UTF-8. Any incomplete non-UTF-8 member remains authoritative bytes with an explicit invalid state; no charset or replacement text is inferred.",
      "The optional dependency-process log is a distinct complete retained file, never the original Actions log. Its whole-file hashes and export/omission decision are verified separately from hosted capture flags. A whole retained file may contain a truncated subprocess capture; invalid UTF-8 remains raw bytes with no replacement or charset guess. If no stopped retained identity was established, no process-log row is invented.",
      "Whole archive equality, all-member CRC/hash checks, source checkout/API provenance, and subprocess facts remain hosted-inspector claims. The decoder verifies their fixed receipt bindings but does not download or inspect another archive.",
      "The fixed first-ready specification, original archive hash, ten historical selected-member pins and exact selected-member order are required. Unknown historical member identities are bound by the recovered exact archive and reported original-byte hashes, not invented expected hashes.",
      "Incomplete recovery, inspection errors, or honest portable omissions never yield complete_source_recovery_verified=true. A complete hosted recovery can still have incomplete portable transport when the unchanged 4MiB aggregate bound is reached.",
      "No GameTest/native acceptance, application behavior, prior failure cause, production correction, merge or release approval is inferred."
    ]
  };
}
function frameBytes(frame){
  need(obj(frame)&&obj(frame.header)&&ORDER.includes(frame.header.path)&&typeof frame.payload_base64==="string","FRAME_ACCESSOR_INPUT");
  const index=ORDER.indexOf(frame.header.path),h=frame.header;
  digest(triplet(h),index===0?LIMITS.receiptBytes:index===1?LIMITS.processLogBytes:LIMITS.sourceBytes,"FRAME_ACCESSOR_IDENTITY");
  const raw=U.decodeBase64Strict(frame.payload_base64,h.bytes,LIMITS.payloadTotal);
  need(same(U.identityBytes(raw),triplet(h)),"FRAME_ACCESSOR_HASH");
  return raw;
}
function sourceText(frame){
  need(obj(frame)&&obj(frame.header)&&KINDS[ORDER.indexOf(frame.header.path)]==="original_java_source","SOURCE_TEXT_ROLE");
  return U.decodeUtf8Strict(frameBytes(frame),LIMITS.sourceBytes);
}
return Object.freeze({parseHostedLog,frameBytes,sourceText,limits:LIMITS,fixed_binding:Object.freeze({source_commit:SPEC.source_commit,source_tree:SPEC.source_tree,ordered_source_parents:Object.freeze(SPEC.source_parents.slice()),helper_parent:SPEC.helper_parent,helper_branch:SPEC.helper_branch,helper_commit:null,run_id:null,job_id:null,attempt:null}),dependencies:Object.freeze({utilities:"7852e040beff662ebf95dbcabb83d4003375c934",git_helper:"28038afa3843be48e4a18ebed257a9790242d5a4"}),pending_spec_git_blob:"1afce68ab6bba9e4eaf4c75d4052ea4ffb97c83f"});
})
