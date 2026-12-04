function runRailParserControls(parser){
  const results=[],enc=parser.encodeUtf8Strict,id=parser.identityBytes;
  function b64(a){const tab="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/";let out="";for(let i=0;i<a.length;i+=3){const n=(a[i]<<16)|((a[i+1]||0)<<8)|(a[i+2]||0);out+=tab[(n>>>18)&63]+tab[(n>>>12)&63]+(i+1<a.length?tab[(n>>>6)&63]:"=")+(i+2<a.length?tab[n&63]:"=");}return out;}
  function good(name,fn){fn();results.push({name,result:"PASS"});}
  function rejects(name,fn){let caught=false;try{fn();}catch(e){caught=String(e.message).startsWith("RAIL_READER_");}if(!caught)throw Error("Expected parser rejection: "+name);results.push({name,result:"PASS_REJECTED"});}
  const spec={schema:1,ready:true,repository:"anjo7778/Hunters-and-Gates",source_commit:"a".repeat(40),source_tree:"b".repeat(40),source_branch:"diagnostic/synthetic-parser-control",source_workflow:".github/workflows/synthetic-parser-control.yml",run_id:1,run_attempt:1,job_id:2,job_name:"rendered-journeys",job_conclusion:"failure",artifact_id:3,artifact_name:"huntersgates-modern-journeys-"+"a".repeat(40),artifact_bytes:19,artifact_sha256:"d".repeat(64),expected_seed:24,expected_country_size:1024};
  const expected={originalSpec:spec,inspectionCommit:"c".repeat(40)};
  const gzip=Uint8Array.from("1f8b080000000000020303000000000000000000".match(/../g).map(x=>parseInt(x,16)));
  const timestamp="2026-01-01T00:00:00.0000000Z ";
  function frame(name,payload,original,format){
    const h={schema:1,name,source:spec.source_commit,run:spec.run_id,job:spec.job_id,artifact:spec.artifact_id,payload:id(payload),original:id(original),payload_format:format,transport_encoding:"base64"};
    const encoded=b64(payload),lines=[timestamp+"HG_RAIL_ORIGINAL_BASE64_BEGIN "+JSON.stringify(h)];
    for(let i=0;i<encoded.length;i+=1024)lines.push(timestamp+encoded.slice(i,i+1024));
    lines.push(timestamp+"HG_RAIL_ORIGINAL_BASE64_END "+JSON.stringify({name,bytes:h.payload.bytes,sha256:h.payload.sha256,git_blob:h.payload.git_blob,artifact:spec.artifact_id}));
    return {header:h,lines};
  }
  function build(mode){
    const result=enc(JSON.stringify({synthetic_parser_control:true,status:"failed",source_commit:spec.source_commit})+"\n");
    let collector=new Uint8Array(0),payload=gzip,originalIdentity=id(collector),payloadIdentity=id(payload);
    if(mode==="omitted"){originalIdentity={bytes:6*1024*1024,sha256:"e".repeat(64),git_blob:"f".repeat(40)};payloadIdentity={bytes:5*1024*1024,sha256:"1".repeat(64),git_blob:"2".repeat(40)};}
    const excerpts={schema:1,kind:"derived_bounded_original_collector_excerpts",source:spec.source_commit,original_member:"diagnostic-latest.log.txt",original_identity:originalIdentity,matching_lines:0,omitted_long_or_non_utf8_lines:0,evicted_tail_lines:0,first:[],last:[]};
    if(mode==="interleaved"){
      collector=enc("first\nsecond\nthird\n");originalIdentity=id(collector);
      const line=(n,start,end)=>{const x=collector.subarray(start,end);return{line:n,byte_start:start,byte_end_exclusive:end,original_line_identity:id(x),text:parser.decodeUtf8Strict(x,8192)};};
      excerpts.original_identity=originalIdentity;excerpts.matching_lines=3;excerpts.first=[line(1,0,6),line(3,13,19)];excerpts.last=[line(2,6,13)];
      payload=Uint8Array.from([1,2,3,4]);payloadIdentity=id(payload);
    }
    const rows=[{name:"result.json",directory:false,crc32:"00000000",...id(result)},{name:"diagnostic-latest.log.txt",directory:false,crc32:"00000000",...originalIdentity}];
    const summary={schema:1,synthetic_transport_fixture_not_original_evidence:true,kind:"original_modern_journey_artifact_inspection_only",inspection_complete:true,native_acceptance_granted:false,source:spec.source_commit,source_tree:spec.source_tree,inspection_commit:expected.inspectionCommit,fixed_original_spec:spec,original_job_conclusion:"failure",original_zip:{bytes:spec.artifact_bytes,sha256:spec.artifact_sha256,git_blob:"3".repeat(40)},members:rows,all_member_crcs_checked:true,all_original_member_hashes_unchanged_after_replay:true,source_checkout_clean_before_and_after:true,
      canonical_verifiers:[{path:"tools/verify_modern_journeys.py",bytes:42972,sha256:"59b0895b51af001d993a3b394a23487775798a43211e72838571a4b7bdf92840",git_blob:"1f477cf9b994b527462edb7785f4c31883420d8d"},{path:"tools/verify_modern_smoke.py",bytes:15951,sha256:"5e12129544e918e7f4f662e83b0d627309962f9ae530c4aafddded8491b47a04",git_blob:"ae496a0200738c546a8c8483b4f865632c81ba1b"}],
      unchanged_strict_replay:{status:"failed",returncode:1},portable_aggregate_payload_limit:4194304,
      selected_original_exports:[{name:"result.json",output:"original-result.json",original:id(result),payload:id(result),payload_format:"raw",status:"retained_in_inspection_artifact",portable_completion_requires_end_marker:true},{name:"diagnostic-watchdog-modern-smoke.txt",status:"missing"},{name:"diagnostic-latest.log.txt",output:"original-collector.log.txt.gz",original:originalIdentity,payload:payloadIdentity,payload_format:"gzip",status:"retained_in_inspection_artifact",portable_completion_requires_end_marker:true}]};
    const scope={native_acceptance_granted:false,original_job:"failure",unchanged_strict:"failed",archive:summary.original_zip,members:rows.length};
    const summaryBytes=enc(JSON.stringify(summary)),excerptBytes=enc(JSON.stringify(excerpts));
    const sections=[frame("inspection.json",summaryBytes,summaryBytes,"raw"),frame("original-result.json",result,result,"raw"),frame("collector-excerpts.derived.json",excerptBytes,excerptBytes,"raw")];
    const lines=[timestamp+"HG_RAIL_INSPECTION_SCOPE "+JSON.stringify(scope)];
    for(const x of sections)lines.push(...x.lines);
    if(mode==="omitted"){
      lines.push(timestamp+"HG_RAIL_ORIGINAL_PORTABLE_OMITTED "+JSON.stringify({schema:1,name:"original-collector.log.txt.gz",source:spec.source_commit,run:spec.run_id,job:spec.job_id,artifact:spec.artifact_id,payload:payloadIdentity,original:originalIdentity,payload_format:"gzip",transport_encoding:"base64",reason:"aggregate_4MiB_payload_budget"}));
    }else sections.push(frame("original-collector.log.txt.gz",payload,collector,"gzip")),lines.push(...sections.at(-1).lines);
    return {log:lines.join("\n")+"\n",sections,summary,expected,collector};
  }
  const fixture=build("normal");let parsed;
  good("complete synthetic failed-replay transport preserves failure and gzip pending",()=>{
    parsed=parser.parseHostedLog(fixture.log,expected);
    if(parsed.unchanged_strict_status!=="failed"||parsed.native_acceptance_granted!==false||parsed.gzip_original_bytes_pending.length!==1)throw Error("scope failure");
  });
  good("explicit aggregate omission is retained, not silently treated as delivered",()=>{
    const x=parser.parseHostedLog(build("omitted").log,expected);if(x.omissions.length!==1||x.frames.some(f=>f.header.name==="original-collector.log.txt.gz"))throw Error("omission lost");
  });
  good("byte-budget first/last groups may interleave while exact offsets remain valid",()=>{
    const f=build("interleaved"),x=parser.parseHostedLog(f.log,expected),e=x.frames.find(y=>y.header.name==="collector-excerpts.derived.json");
    const check=parser.verifyCollectorExcerpt(e,f.collector);if(check.verified_original_byte_slices!==3)throw Error("slice count");
  });
  good("raw frame payload bytes can be recovered with exact identity",()=>{
    const f=parsed.frames.find(x=>x.header.name==="original-result.json");if(id(parser.frameBytes(f)).git_blob!==f.header.original.git_blob)throw Error("raw identity");
  });
  rejects("missing final END",()=>parser.parseHostedLog(fixture.log.split("\n").slice(0,-2).join("\n"),expected));
  rejects("missing receipt-declared payload",()=>parser.parseHostedLog(fixture.log.replace(fixture.sections[1].lines.join("\n")+"\n",""),expected));
  rejects("duplicate completed frame",()=>parser.parseHostedLog(fixture.log+fixture.sections[1].lines.join("\n")+"\n",expected));
  rejects("nested BEGIN before END",()=>parser.parseHostedLog(fixture.log.replace(fixture.sections[1].lines[0],fixture.sections[1].lines[0]+"\n"+fixture.sections[1].lines[0]),expected));
  rejects("duplicate JSON header key",()=>parser.parseHostedLog(fixture.log.replace('"schema":1,"name":"inspection.json"','"schema":1,"schema":1,"name":"inspection.json"'),expected));
  rejects("wrong original source binding",()=>parser.parseHostedLog(fixture.log,{...expected,originalSpec:{...spec,source_commit:"4".repeat(40),artifact_name:"huntersgates-modern-journeys-"+"4".repeat(40)}}));
  rejects("footer identity differs from header",()=>parser.parseHostedLog(fixture.log.replace('HG_RAIL_ORIGINAL_BASE64_END {"name":"inspection.json","bytes":','HG_RAIL_ORIGINAL_BASE64_END {"name":"inspection.json","bytes":9'),expected));
  rejects("canonical base64 padding-bit violation",()=>parser.decodeBase64Strict("Zh==",1,4));
  rejects("base64 whitespace",()=>parser.decodeBase64Strict("Z g=",2,4));
  rejects("payload digest mismatch",()=>{
    const lines=fixture.log.split("\n");const at=lines.findIndex(x=>x.includes("HG_RAIL_ORIGINAL_BASE64_BEGIN"))+1;const body=lines[at].slice(timestamp.length);lines[at]=timestamp+(body[0]==="A"?"B":"A")+body.slice(1);parser.parseHostedLog(lines.join("\n"),expected);
  });
  rejects("unexpected non-timestamp frame line",()=>parser.parseHostedLog(fixture.log.replace(timestamp+"HG_RAIL_ORIGINAL_BASE64_BEGIN","HG_RAIL_ORIGINAL_BASE64_BEGIN"),expected));
  rejects("whole-reader failure marker cannot be hidden by complete frames",()=>parser.parseHostedLog(fixture.log+timestamp+'HG_RAIL_INSPECTION_FAILED {"schema":1}\n',expected));
  rejects("an omission cannot replace a payload that fits the aggregate budget",()=>{
    const f=build("normal"),part=f.sections.at(-1),omitted=timestamp+"HG_RAIL_ORIGINAL_PORTABLE_OMITTED "+JSON.stringify({...part.header,reason:"aggregate_4MiB_payload_budget"});
    parser.parseHostedLog(f.log.replace(part.lines.join("\n"),omitted),expected);
  });
  rejects("duplicate omission record",()=>{
    const f=build("omitted"),line=f.log.split("\n").find(x=>x.includes("HG_RAIL_ORIGINAL_PORTABLE_OMITTED"));
    parser.parseHostedLog(f.log+line+"\n",expected);
  });
  rejects("raw bytes not silently accepted as verified gzip original",()=>parser.verifyGzipOriginal(parsed.frames.find(x=>x.header.payload_format==="gzip"),enc("wrong")));
  rejects("invalid UTF8 is not replaced",()=>parser.decodeUtf8Strict(Uint8Array.from([0xc0,0x80]),10));
  return {schema:1,kind:"pure_v8_synthetic_parser_controls",source_is_synthetic:true,actual_original_logs_fetched:false,native_execution:false,archive_crc_claims_in_fixture_are_stubbed_not_evidence:true,tests:results,passed:results.length,failed:0};
}
