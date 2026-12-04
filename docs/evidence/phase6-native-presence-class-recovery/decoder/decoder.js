/* Fixed HG_PHASE6_NATIVE_CLASS transport decoder. Pure V8; no I/O or target execution.
 * Dependencies: unchanged 7852e040beff662ebf95dbcabb83d4003375c934 utilities
 * and 28038afa3843be48e4a18ebed257a9790242d5a4 Git helper, independently hash before eval.
 * Producer b82a894b7876aa4937941cd54e6092a64d29d07e / workflow f54bd0c242005996da5150047ddff116b1eef7fd.
 */
(function createPinnedPresenceClassParser(U, G) {
"use strict";
const SPEC = {"schema":1,"ready":true,"repository":"anjo7778/Hunters-and-Gates","source_commit":"7bffa218beb0731a061711d7f33fb78bca28f635","source_tree":"eb93802788290244bbd828dc177cac9c4586bbc6","helper_branch":"diagnostic/phase6-native-presence-class-inspection-20261204","lock":{"path":"pack.lock.json","git_blob":"4f44c9054dabc6b0cb4e0d4e983cbb2d00dc7345","bytes":5864,"sha256":"491b4779548b1cf7cc2f72332f2c6a0d16e3792bf6869968221334d061f6457e"},"jar":{"name":"SLR | Solo Leveling: Hunter Society","projectID":1686831,"fileID":9083180,"filename":"SLHS-1.0.11.jar","url":"https://edge.forgecdn.net/files/9083/180/SLHS-1.0.11.jar","sha256":"f8613dc549bcf4f4f510ad1b6c824d23246eea3fb9c52d4736a79c1516978cdd","size":2664252,"side":"both","source":"https://www.curseforge.com/minecraft/mc-mods/slr-solo-leveling-hunter-society"},"classes":[{"member":"com/nexshey/huntersociety/presence/HunterPresenceManager.class","owner":"com.nexshey.huntersociety.presence.HunterPresenceManager","expected":null,"required_methods":["maintainAmbientPresence","assignAmbientGroup","findDryHunterSpawn","isDryHunterSpawn"],"scope":"Complete class identity is computed from the verified original locked JAR before disassembly; no unknown expected class hash or method descriptor is invented. External callees are not implicitly recovered."}],"provenance_map":"ec7bdaefff41eb443a7ac109e5fdbf8964c91120","limits":{"jar_bytes":134217728,"central_entries":65536,"class_bytes":2097152,"javap_output_bytes":4194304,"javap_seconds":90,"portable_total_bytes":4194304,"receipt_bytes":131072,"stdout_chunk_bytes":65536,"javap_shutdown_seconds":10},"scope":"Static primary-class recovery only on a hosted Windows runner; no target class execution, native gameplay, source mutation or acceptance.","missing_input_receipt":"8bac7298733704706f1fde7c5ba974d7f0e35e45","host":"windows"};

const HELPER="a564e61adbe3d67c52a433910412721d412e840a";
const RUN=47413735074, JOB=145323835593, ATTEMPT=1;
const MEMBER=SPEC.classes[0].member, OWNER=SPEC.classes[0].owner;
const ORDER=["inspection.json","classes/"+MEMBER,OWNER+".javap.txt"];
const KINDS=["derived_receipt","original_class","derived_javap"];
const LIMITS=Object.freeze({logBytes:16*1024*1024,logLines:150000,jsonHeaderChars:16384,
  payloadTotal:SPEC.limits.portable_total_bytes,receiptBytes:SPEC.limits.receipt_bytes,
  classBytes:SPEC.limits.class_bytes,javapBytes:SPEC.limits.javap_output_bytes,chunkChars:768});
const STAMP=/^\uFEFF?\d{4}-(?:0[1-9]|1[0-2])-(?:0[1-9]|[12]\d|3[01])T(?:[01]\d|2[0-3]):[0-5]\d:[0-5]\d(?:\.\d{1,9})?Z /;
const SHA1=/^[0-9a-f]{40}$/, SHA256=/^[0-9a-f]{64}$/;
function need(v,code){if(!v)throw new Error("NATIVE_CLASS_"+code);}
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
function methodPresence(text,name){return new RegExp("^  [^#\\r\\n;{}]*\\b"+name+"\\s*\\(","m").test(text);}
function reversibleAsciiByteView(raw){
  let part="",parts=[],length=0;
  for(const b of raw){
    const token=b===92?"\\\\":(b===9||b===10||b===13||(b>=32&&b<=126))?String.fromCharCode(b):"\\x"+b.toString(16).padStart(2,"0");
    length+=token.length;need(length<=LIMITS.javapBytes,"ESCAPED_VIEW_BOUND");
    part+=token;if(part.length>=8192){parts.push(part);part="";}
  }
  parts.push(part);const text=parts.join("");let at=0,index=0;
  while(at<text.length){
    let b=text.charCodeAt(at++);
    if(b===92){
      const next=text[at++];
      if(next==="\\")b=92;
      else{need(next==="x"&&/^[0-9a-f]{2}$/.test(text.slice(at,at+2)),"ESCAPED_VIEW_ESCAPE");b=parseInt(text.slice(at,at+2),16);at+=2;}
    }
    need(index<raw.length&&b===raw[index++],"ESCAPED_VIEW_BYTE_REVERSAL");
  }
  need(index===raw.length,"ESCAPED_VIEW_LENGTH_REVERSAL");
  return {encoding:"reversible_ascii_byte_escape_v1",text,identity:U.identityBytes(U.encodeUtf8Strict(text)),
    byte_reversal_verified:true,charset_inferred:false,
    scope:"Derived byte view: backslash is doubled; non-ASCII/control bytes except tab/CR/LF use lowercase backslash-x plus two hex digits. Original payload/base64/hash remain authoritative."};
}
function bindHeader(h,index){
  keys(h,["path","kind","bytes","sha256","git_blob","complete","state","source_commit","helper_commit","jar_sha256","base64_bytes","chunk_count"],"HEADER_KEYS");
  need(h.path===ORDER[index]&&h.kind===KINDS[index]&&h.state==="emitted"&&typeof h.complete==="boolean","HEADER_SCOPE");
  need(h.source_commit===SPEC.source_commit&&h.helper_commit===HELPER&&h.jar_sha256===SPEC.jar.sha256,"HEADER_BINDING");
  digest(triplet(h),index===0?LIMITS.receiptBytes:index===1?LIMITS.classBytes:LIMITS.javapBytes,"HEADER_IDENTITY");
  need(index===0?h.bytes>0&&h.complete:index===1?h.bytes>=8:h.bytes>0||!h.complete,"HEADER_MINIMUM_BYTES");
  integer(h.base64_bytes,0,4*Math.ceil(LIMITS.payloadTotal/3),"HEADER_BASE64_BOUND");
  need(h.base64_bytes===4*Math.ceil(h.bytes/3)&&h.chunk_count===Math.ceil(h.base64_bytes/LIMITS.chunkChars),"HEADER_CHUNK_COUNT");
}
function validateReport(report,frames,complete){
  need(obj(report)&&report.schema===1&&report.kind==="pinned_native_presence_class_inspection","REPORT_KIND");
  need(["static_recovery_complete","static_recovery_incomplete","inspection_error"].includes(report.status),"REPORT_STATUS");
  need(report.source_commit===SPEC.source_commit&&report.source_tree===SPEC.source_tree&&report.helper_commit===HELPER,"REPORT_SOURCE");
  need(report.provenance_map===SPEC.provenance_map&&report.missing_input_receipt===SPEC.missing_input_receipt&&report.inspection_host==="windows","REPORT_CONTEXT");
  need(same(report.fixed_jar,SPEC.jar)&&same(report.fixed_classes,SPEC.classes)&&same(report.limits,SPEC.limits),"REPORT_FIXED_SPEC");
  need(report.native_acceptance_granted===false&&report.local_jvm_used===false&&report.native_gameplay_run===false&&report.original_actions_log_or_zip_requested===false,"REPORT_SCOPE");
  need(Array.isArray(report.classes)&&report.classes.length<=1&&report.classes.every(obj)&&Array.isArray(report.portable_files)&&report.portable_files.length<=2,"REPORT_ARRAYS");
  const hostedComplete=report.status==="static_recovery_complete";
  const row=report.classes[0];
  const available=[];
  if(row){
    need(row.member===MEMBER&&row.owner===OWNER&&row.expected_identity===null,"CLASS_FIXED_IDENTITY");
    if(Object.hasOwn(row,"retained_path")){
      need(row.retained_path===ORDER[1]&&row.status==="original_class_verified"&&row.crc_verified===true&&row.original_class_complete===true,"CLASS_CUSTODY");
      digest(row.identity,LIMITS.classBytes,"CLASS_IDENTITY");
      integer(row.identity.bytes,8,LIMITS.classBytes,"CLASS_SIZE");integer(row.crc32,0,0xffffffff,"CLASS_CRC");
      integer(row.major_version,0,65535,"CLASS_VERSION");
      available.push({path:ORDER[1],kind:KINDS[1],...row.identity,complete:true});
    }
    if(Object.hasOwn(row,"disassembly")){
      const d=row.disassembly;
      need(obj(d)&&row.retained_path===ORDER[1]&&d.retained_path===ORDER[2],"JAVAP_FIXED_PATH");
      digest(triplet(d),LIMITS.javapBytes,"JAVAP_IDENTITY");
      integer(d.written_bytes,0,LIMITS.javapBytes,"JAVAP_WRITTEN");
      need(["overflow","eof","timed_out","reader_stopped","process_stopped","complete","complete_required_recovery"].every(k=>typeof d[k]==="boolean"),"JAVAP_FLAGS");
      need(d.reader_stopped&&d.process_stopped&&d.target_class_executed===false&&d.output_limit_bytes===LIMITS.javapBytes,"JAVAP_SCOPE");
      need(d.reader_error===null||typeof d.reader_error==="string","JAVAP_READER_ERROR");
      integer(d.return_code,-2147483648,4294967295,"JAVAP_RETURN_CODE");
      keys(d.required_method_declarations,SPEC.classes[0].required_methods,"JAVAP_REQUIRED_METHODS");
      need(Object.values(d.required_method_declarations).every(v=>typeof v==="boolean"),"JAVAP_METHOD_FLAGS");
      const calculated=!d.timed_out&&d.return_code===0&&d.eof&&!d.overflow&&d.reader_error===null&&
        d.bytes===d.written_bytes&&d.bytes<LIMITS.javapBytes&&Object.values(d.required_method_declarations).every(Boolean);
      need(d.complete===calculated&&d.complete_required_recovery===calculated&&row.complete===calculated,"JAVAP_COMPLETENESS");
      need(Array.isArray(d.invocation)&&d.invocation.length===10&&d.invocation.every(v=>typeof v==="string"),"JAVAP_INVOCATION");
      need(same(d.invocation.slice(1,9),["-J-Xmx256m","-J-Dfile.encoding=UTF-8","-p","-c","-s","-constants","-sysinfo","-v"]),"JAVAP_ARGUMENTS");
      need(d.invocation[0].replace(/\\/g,"/").endsWith("/bin/javap.exe")&&
        d.invocation[9].replace(/\\/g,"/").endsWith("/native-presence-class-inspection/classes/"+MEMBER),"JAVAP_EXECUTABLE_AND_INPUT");
      available.push({path:ORDER[2],kind:KINDS[2],...triplet(d),complete:d.complete});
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
  }
  if(Object.hasOwn(report,"source_binding_verified"))need(report.source_binding_verified===true,"SOURCE_BINDING_FLAG");
  if(Object.hasOwn(report,"post_read_original_jar_unchanged"))need(report.post_read_original_jar_unchanged===true,"POST_JAR_FLAG");
  if(Object.hasOwn(report,"original_jar")){
    const j=report.original_jar;need(obj(j),"JAR_RECORD");digest(triplet(j),SPEC.limits.jar_bytes,"JAR_IDENTITY");
    need(j.bytes===SPEC.jar.size&&j.sha256===SPEC.jar.sha256&&j.retained_path==="inputs/"+SPEC.jar.filename&&j.verified_against_source_lock===true,"JAR_PIN_BINDING");
  }
  if(hostedComplete){
    need(report.source_binding_verified===true&&report.post_read_original_jar_unchanged===true&&report.original_jar,"COMPLETE_SOURCE_AND_JAR");
    need(report.classes.length===1&&row.complete===true&&row.original_class_complete===true&&row.disassembly?.complete_required_recovery===true,"COMPLETE_CLASS");
    const central=report.jar_central_directory;need(obj(central),"CENTRAL_MANIFEST");
    digest(triplet(central),Number.MAX_SAFE_INTEGER,"CENTRAL_IDENTITY");integer(central.entries,1,SPEC.limits.central_entries,"CENTRAL_ENTRIES");
    need(central.scope==="Central-directory metadata only; CRC and bytes are independently read for selected classes only.","CENTRAL_SCOPE");
    const java=report.javap;need(obj(java)&&typeof java.version==="string"&&/^21(?:[.\s]|$)/.test(java.version),"JAVAP_VERSION");
    digest(java.version_output,4096,"JAVAP_VERSION_OUTPUT");
  }
  if(frames.has(ORDER[1])){
    const b=frames.get(ORDER[1]).decoded;
    need(b.length>=8&&b[0]===0xca&&b[1]===0xfe&&b[2]===0xba&&b[3]===0xbe&&b[6]*256+b[7]===row.major_version,"CLASS_MAGIC_OR_VERSION");
  }
  if(frames.has(ORDER[2])&&frames.get(ORDER[2]).header.complete){
    const frame=frames.get(ORDER[2]),txt=frame.text===null?frame.escaped_byte_view?.text:frame.text;
    need(typeof txt==="string","JAVAP_STRUCTURAL_BYTE_VIEW");
    const lines=txt.split(/\r?\n/),d=row.disassembly;
    for(const name of SPEC.classes[0].required_methods)need(methodPresence(txt,name)===d.required_method_declarations[name],"JAVAP_DECLARATION_"+name);
    const quotedOwner=MEMBER.slice(0,-6).replace(/[.*+?^$()|[\]{}\\]/g,"\\$&");
    need(lines.some(line=>new RegExp("^\\s*this_class:\\s+#\\d+\\s+//\\s+"+quotedOwner+"\\s*$").test(line)),"JAVAP_CLASS_OWNER");
    need(lines.some(line=>line.trim()==="SHA-256 checksum "+row.identity.sha256),"JAVAP_CLASS_SHA");
    need(lines.some(line=>new RegExp("^\\s*Last modified .*; size "+row.identity.bytes+" bytes\\s*$").test(line)),"JAVAP_CLASS_SIZE");
  }
  const completeRecovery=hostedComplete&&same(emitted,ORDER)&&omitted.length===0&&[...frames.values()].every(f=>f.header.complete);
  return {hosted_complete:hostedComplete,complete_recovery:completeRecovery,expected_exports:emitted,omitted,portable_reserved_and_payload_bytes:used};
}
function parseHostedLog(log,binding){
  need(obj(U)&&obj(G)&&["encodeUtf8Strict","decodeUtf8Strict","decodeBase64Strict","identityBytes","strictJson"].every(k=>typeof U[k]==="function")&&typeof G.identity==="function","VERIFIED_DEPENDENCIES_REQUIRED");
  keys(binding,["run_id","job_id","attempt","log_identity"],"CALLER_BINDING_KEYS");
  need(binding.run_id===RUN&&binding.job_id===JOB&&binding.attempt===ATTEMPT,"CALLER_JOB_BINDING");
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
    let text=null,escapedByteView=null,utf8Validation={state:h.path===ORDER[2]?"not_requested_incomplete":"not_requested_binary"};
    if(h.path===ORDER[0]){text=U.decodeUtf8Strict(raw,LIMITS.receiptBytes);utf8Validation={state:"valid"};}
    else if(h.path===ORDER[2]&&h.complete){
      try{text=U.decodeUtf8Strict(raw,LIMITS.javapBytes);utf8Validation={state:"valid"};}
      catch(error){
        need(["RAIL_READER_INVALID_UTF8_LEAD","RAIL_READER_INVALID_UTF8_CONTINUATION","RAIL_READER_TRUNCATED_UTF8","RAIL_READER_NONCANONICAL_UTF8"].includes(error.message),"UNEXPECTED_UTF8_FAILURE");
        utf8Validation={state:"invalid",error:error.message,charset_inferred:false};
        escapedByteView=reversibleAsciiByteView(raw);
      }
    }
    frames.set(h.path,{header:h,payload_base64:encoded,decoded:raw,text,utf8_validation:utf8Validation,escaped_byte_view:escapedByteView,start_line:current.line,end_line:lineNo,bytes_verified:true});
    current=null;
  }
  for(let i=0;i<lines.length;i++){
    let line=lines[i];if(line.endsWith("\r"))line=line.slice(0,-1);
    const stamp=STAMP.exec(line),body=stamp?line.slice(stamp[0].length):line;
    need(!/^\uFEFFHG_PHASE6_NATIVE_CLASS_/.test(body),"BOM_INSIDE_MARKER");
    if(body.startsWith("HG_PHASE6_NATIVE_CLASS_FILE ")){
      need(stamp&&!current&&!completion,"HEADER_ORDER_OR_TIMESTAMP");
      const h=parseJson(body.slice("HG_PHASE6_NATIVE_CLASS_FILE ".length),LIMITS.jsonHeaderChars);
      need(obj(h),"HEADER_OBJECT");const index=ORDER.indexOf(h.path);
      need(index>=0&&index>lastIndex&&!frames.has(h.path)&&(lastIndex>=0||index===0),"FIXED_FILE_ORDER");
      bindHeader(h,index);total+=h.bytes;need(total<=LIMITS.payloadTotal,"AGGREGATE_PAYLOAD_BOUND");
      current={header:h,chunks:[],line:i+1};lastIndex=index;if(h.chunk_count===0)finishFrame(i+1);continue;
    }
    if(body.startsWith("HG_PHASE6_NATIVE_CLASS_BASE64 ")){
      need(stamp&&current&&!completion,"CHUNK_WITHOUT_FRAME_OR_TIMESTAMP");
      const q=parseJson(body.slice("HG_PHASE6_NATIVE_CLASS_BASE64 ".length),LIMITS.jsonHeaderChars);
      keys(q,["path","index","total","data"],"CHUNK_KEYS");
      const h=current.header,index=current.chunks.length;
      need(q.path===h.path&&q.index===index&&q.total===h.chunk_count&&typeof q.data==="string","CHUNK_IDENTITY_OR_INDEX");
      const expected=index===h.chunk_count-1?h.base64_bytes-LIMITS.chunkChars*index:LIMITS.chunkChars;
      need(q.data.length===expected&&/^[A-Za-z0-9+/]+={0,2}$/.test(q.data),"CHUNK_WIDTH_OR_ALPHABET");
      current.chunks.push(q.data);if(current.chunks.length===h.chunk_count)finishFrame(i+1);continue;
    }
    if(body.startsWith("HG_PHASE6_NATIVE_CLASS_COMPLETE ")){
      need(stamp&&!current&&!completion&&frames.has(ORDER[0]),"COMPLETE_ORDER_OR_TIMESTAMP");
      const q=parseJson(body.slice("HG_PHASE6_NATIVE_CLASS_COMPLETE ".length),LIMITS.jsonHeaderChars);
      keys(q,["source_commit","helper_commit","receipt","emitted","omitted","native_acceptance_granted"],"COMPLETE_KEYS");
      need(q.source_commit===SPEC.source_commit&&q.helper_commit===HELPER&&q.native_acceptance_granted===false,"COMPLETE_BINDING");
      digest(q.receipt,LIMITS.receiptBytes,"COMPLETE_RECEIPT");
      need(same(q.receipt,triplet(frames.get(ORDER[0]).header)),"COMPLETE_RECEIPT_IDENTITY");
      need(Array.isArray(q.emitted)&&Array.isArray(q.omitted),"COMPLETE_ARRAYS");completion=q;completionLine=i+1;continue;
    }
    need(!body.startsWith("HG_PHASE6_NATIVE_CLASS_"),"UNKNOWN_OR_MALFORMED_MARKER");
    need(!current,"NONFRAME_LINE_INSIDE_PAYLOAD");
  }
  need(!current&&completion&&frames.has(ORDER[0]),"TRUNCATED_OR_MISSING_COMPLETION");
  const report=parseJson(frames.get(ORDER[0]).text,LIMITS.receiptBytes),facts=validateReport(report,frames,completion);
  return {
    schema:1,kind:"verified_fixed_native_class_transport",source_commit:SPEC.source_commit,source_tree:SPEC.source_tree,helper_commit:HELPER,
    helper_run:RUN,helper_job:JOB,attempt:ATTEMPT,original_log:logIdentity,
    framing_and_payload_hashes_verified:true,hosted_static_recovery_complete:facts.hosted_complete,
    complete_static_recovery_verified:facts.complete_recovery,native_acceptance_granted:false,
    inspection:report,files:[...frames.values()].map(({decoded,...f})=>f),
    completion,completion_line:completionLine,expected_export_paths:facts.expected_exports,omissions:facts.omitted,
    decoded_payload_bytes:total,portable_reserved_and_payload_bytes:facts.portable_reserved_and_payload_bytes,
    original_jar_bytes_independently_verified_by_this_decoder:false,
    limitations:[
      "Caller must independently bind the saved original log to the actual run/job/attempt and reviewed helper source before supplying its identity.",
      "Only optional U+FEFF immediately before an anchored log timestamp and a trailing log-line CR are removed for framing; decoded payload bytes are unchanged.",
      "Original class and derived javap bytes are hash-verified. A complete javap payload that fails strict UTF-8 is retained as original binary with a byte-reversible ASCII view capped at the unchanged 4MiB javap bound; no charset is inferred or byte replaced. ASCII declarations/owner/checksum are checked against that explicitly derived view.",
      "Original full JAR and selected-member CRC checks remain hosted-inspector claims; this decoder does not inspect another JAR or archive.",
      "Incomplete recovery or honest portable omissions never yields complete_static_recovery_verified=true. Incomplete javap bytes are retained without claiming strict UTF-8 text or a complete method body.",
      "No target-class execution, behavioral correction, prior failure cause, native/runtime/source acceptance or release approval is inferred."
    ]
  };
}
return Object.freeze({parseHostedLog,limits:LIMITS,fixed_binding:Object.freeze({source_commit:SPEC.source_commit,source_tree:SPEC.source_tree,helper_commit:HELPER,run_id:RUN,job_id:JOB,attempt:ATTEMPT}),dependencies:Object.freeze({utilities:"7852e040beff662ebf95dbcabb83d4003375c934",git_helper:"28038afa3843be48e4a18ebed257a9790242d5a4"})});
})
