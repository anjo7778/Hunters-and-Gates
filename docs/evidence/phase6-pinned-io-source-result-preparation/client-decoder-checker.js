(function checkCorrectedIoDecoder(base, candidate, derivationRaw, patchRaw, specRaw, producerRaw, H) {
  "use strict";
  const must=(v,m)=>{if(!v)throw new Error("IO_RESULT_PEER_"+m);};
  const id=s=>H.identity(s);
  const expected={base:"56609fff6b72ed70a388f75585a99b8aa9c52c73",candidate:"d715c89627b60b4e6d380bc906836080c3f60518",derivation:"2bbd5fc1e9d87548b1c068c49bb7a5d8d13db5bd",patch:"da32c74216635a516addb8aa88b68f06fe8a6208",spec:"1afce68ab6bba9e4eaf4c75d4052ea4ffb97c83f",producer:"6d3e201b6c59dd141047a47525228288115194ec"};
  for(const [key,s] of Object.entries({base,candidate,derivation:derivationRaw,patch:patchRaw,spec:specRaw,producer:producerRaw})) must(id(s).git_blob===expected[key],"IDENTITY_"+key);
  const d=JSON.parse(derivationRaw),f=d.files.find(x=>x.path==="preparation/decoder.js");
  must(f&&f.edits.length===18&&f.hunks===11,"DECODER_COUNTS");
  must(JSON.stringify(f.base)===JSON.stringify(id(base))&&JSON.stringify(f.output)===JSON.stringify(id(candidate)),"DECLARED_IDENTITIES");
  function reconstruct(from,reverse){
    let out="",cursor=0;
    for(const e of f.edits){
      const at=reverse?e.after_offset_utf16:e.before_offset_utf16,old=reverse?e.new:e.old,next=reverse?e.old:e.new;
      must(at>=cursor&&from.slice(at,at+old.length)===old,"INDEXED_SPAN");
      out+=from.slice(cursor,at)+next;cursor=at+old.length;
    }
    return out+from.slice(cursor);
  }
  must(reconstruct(base,false)===candidate&&reconstruct(candidate,true)===base,"INDEXED_FULL_REVERSAL");
  const start=patchRaw.indexOf("diff --git a/preparation/decoder.js b/preparation/decoder.js\n");
  must(start>=0,"UNIFIED_FILE");
  const segment=patchRaw.slice(start),lines=segment.split("\n"),hunks=[];
  for(let i=3;i<lines.length;){
    if(i===lines.length-1&&lines[i]==="")break;
    const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(lines[i++]);must(m,"UNIFIED_HEADER");
    const h={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],old:[],next:[]};
    while(i<lines.length&&!lines[i].startsWith("@@ ")){
      const v=lines[i];if(i===lines.length-1&&v==="")break;
      must([" ","+","-"].includes(v[0]),"UNIFIED_BODY");
      if(v[0]!="+")h.old.push(v.slice(1));if(v[0]!="-")h.next.push(v.slice(1));i++;
    }
    must(h.old.length===h.oldCount&&h.next.length===h.newCount,"UNIFIED_COUNTS");hunks.push(h);
  }
  must(hunks.length===11,"UNIFIED_ELEVEN");
  function apply(from,reverse){
    must(from.endsWith("\n"),"SOURCE_FINAL_LF");
    const l=from.slice(0,-1).split("\n"),out=[];let cursor=0;
    for(const h of hunks){
      const a=reverse?h.newStart:h.oldStart,n=reverse?h.newCount:h.oldCount,old=reverse?h.next:h.old,next=reverse?h.old:h.next;
      const at=n===0?a:a-1;must(at>=cursor,"UNIFIED_ORDER");
      must(JSON.stringify(l.slice(at,at+n))===JSON.stringify(old),"UNIFIED_EXACT_CONTEXT");
      out.push(...l.slice(cursor,at),...next);cursor=at+n;
    }
    return [...out,...l.slice(cursor)].join("\n")+"\n";
  }
  must(apply(base,false)===candidate&&apply(candidate,true)===base,"UNIFIED_FULL_REVERSAL");
  function extract(s,a,b){const i=s.indexOf(a);must(i>=0,"SPAN_START");const j=s.indexOf(b,i+a.length);must(j>=0,"SPAN_END");return s.slice(i,j);}
  const shared=[
    ["scalar_and_digest_helpers","function need(","function bindHeader("],
    ["strict_frame_control","  for(let i=0;i<lines.length;i++){","  const report=parseJson("],
    ["caller_log_binding","function parseHostedLog(","  function finishFrame("],
    ["source_text_accessor","function sourceText(","return Object.freeze("]
  ].map(([name,a,b])=>{const x=extract(base,a,b),y=extract(candidate,a,b);must(x===y,"SHARED_"+name);return {name,...id(x)};});
  const spec=JSON.parse(specRaw);
  const line=candidate.split("\n").find(x=>x.startsWith("const PENDING_SPEC = "));
  const embedded=JSON.parse(line.slice("const PENDING_SPEC = ".length,-1));
  must(JSON.stringify(embedded)===JSON.stringify(spec)&&spec.ready===false,"EMBEDDED_PENDING_SPEC");
  const oldLine=base.split("\n").find(x=>x.startsWith("const PENDING_SPEC = "));
  const previous=JSON.parse(oldLine.slice("const PENDING_SPEC = ".length,-1));
  must(JSON.stringify(previous.limits)===JSON.stringify(spec.limits),"UNCHANGED_LIMITS");
  for(const k of ["source_commit","source_tree","source_parents","helper_parent","source_pins","archive","members"]) must(JSON.stringify(previous[k])===JSON.stringify(spec[k]),"UNCHANGED_SPEC_"+k);
  const restored=JSON.parse(JSON.stringify(spec));
  restored.helper_branch=previous.helper_branch;restored.materialization.project_files[1]=previous.materialization.project_files[1];
  must(JSON.stringify(restored)===JSON.stringify(previous),"ONLY_SPEC_BRANCH_AND_BUILD_RESULT");
  const build=spec.materialization.project_files[1],oldBuild=previous.materialization.project_files[1];
  must(build.text.replace("additionalMinecraftArtifacts.put('gameSourcesWithNeoForge'","additionalMinecraftArtifacts.put('sourcesWithNeoForge'")===oldBuild.text,"EXACT_RESULT_KEY_CORRECTION");
  must(id(build.text).git_blob===build.git_blob&&id(build.text).sha256===build.sha256&&id(build.text).size_bytes===build.size_bytes,"PROJECT_TEXT_PIN");
  const stop="report.materialization.process_stopped===true&&report.materialization.reader_stopped===true";
  must(candidate.includes(stop)&&candidate.includes('retainedLog.bytes===report.materialization.bytes_retained'),"RETAINED_LOG_BINDING");
  must(candidate.includes('same(report.portable_files,entries)')&&candidate.includes('same([...frames.keys()],emitted)')&&candidate.includes('same(complete.omitted,omitted)'),"OMISSION_ACCOUNTING");
  must(candidate.includes('hosted_capture_complete:logEntry?m.process_stopped&&m.reader_stopped&&m.eof&&!m.overflow&&!m.timed_out&&m.reader_error===null:null'),"CAPTURE_COMPLETENESS_SEPARATE");
  must(candidate.includes('h.path===ORDER[1]||!h.complete')&&candidate.includes('charset_inferred:false'),"RAW_LOG_UTF8_SCOPE");
  must(producerRaw.includes('used = SPEC["limits"]["receipt_bytes"]')&&producerRaw.indexOf('log = materialization.get("log")')<producerRaw.indexOf('    for row in report["sources"]:',producerRaw.indexOf("def portable(")),"WRITER_PROCESS_LOG_FIRST");
  must(producerRaw.includes('**facts, "complete": True}')&&producerRaw.includes('entry["state"] = "omitted_aggregate_portable_bound"'),"WRITER_COMPLETE_RETAINED_FILE");
  return {
    schema:1,kind:"independent_corrected_io_decoder_source_preservation_proof",status:"PASS_SOURCE_ONLY",
    inputs:Object.fromEntries(Object.entries({base,candidate,derivation:derivationRaw,patch:patchRaw,spec:specRaw,producer:producerRaw}).map(([k,s])=>[k,id(s)])),
    indexed_spans:18,indexed_full_forward_and_reverse:true,unified_hunks:11,unified_full_forward_and_reverse:true,
    unchanged_spans:shared,embedded_pending_spec_exact:true,spec_changed_only_branch_and_hash_bound_build_result:true,
    fixed_selected_members:spec.members.length,known_member_pins:spec.members.filter(x=>x.expected!==null).length,
    possible_frames:spec.members.length+2,archive:spec.archive,limits:spec.limits,
    process_log_before_sources:true,whole_file_and_capture_flags_distinct:true,exact_conditional_omission_accounting:true,
    factory_or_parser_invocations:0,original_endpoint_requests:0,java_or_native_execution:0,
    scope:"Exact immutable source reconstruction and static writer/decoder contract; no synthetic or actual hosted log was parsed."
  };
})