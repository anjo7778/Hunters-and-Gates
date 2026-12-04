function runFinal21ParserControls(P, template, lanes, summaryScope, indexScope) {
  "use strict";
  const rows=[];
  function check(name,fn){try{const detail=fn();rows.push({name,status:"passed",detail:detail===undefined?null:detail});}catch(e){rows.push({name,status:"failed",error:String(e.message||e)});}}
  function need(v,m){if(!v)throw Error(m);}
  function clone(x){return JSON.parse(JSON.stringify(x));}
  function canonical(v){if(v===null||typeof v!=="object")return JSON.stringify(v);if(Array.isArray(v))return "["+v.map(canonical).join(", ")+"]";return "{"+Object.keys(v).sort().map(k=>JSON.stringify(k)+": "+canonical(v[k])).join(", ")+"}";}
  function b64(bytes){const abc="ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/",out=[];for(let i=0;i<bytes.length;i+=3){const a=bytes[i],b=bytes[i+1]||0,c=bytes[i+2]||0;out.push(abc[a>>2],abc[((a&3)<<4)|(b>>4)],i+1<bytes.length?abc[((b&15)<<2)|(c>>6)]:"=",i+2<bytes.length?abc[c&63]:"=");}return out.join("");}
  const stamp="2026-12-04T00:00:00.0000000Z ";
  const abc=P.encodeUtf8Strict("abc"),abcId=P.identityBytes(abc);
  const gzip=Uint8Array.from("1f8b08000000000002ff4b4c4a0600c241243503000000".match(/../g).map(x=>parseInt(x,16)));
  const png=Uint8Array.from([137,80,78,71,13,10,26,10]); // Synthetic signature-only transport oracle; never rendered.
  const spec=clone(template),helper="4".repeat(40);
  spec.ready=true;spec.source={head:{commit:"1".repeat(40),tree:"a".repeat(40)},merge:{commit:"2".repeat(40),tree:"a".repeat(40)},base:{commit:"3".repeat(40),tree:"b".repeat(40)}};spec.case_inventory_review_blob="c".repeat(40);
  let artifact=30000;
  for(const [i,lane] of spec.lanes.entries()){
    lane.run_id=10000+i;lane.run_attempt=1;lane.job_id=20000+i;lane.job_conclusion="failure";
    const role=lanes[lane.key].role,source=role==="head"||role==="head_and_base"?spec.source.head.commit:spec.source.merge.commit;
    for(const [j,a] of lane.artifacts.entries()){a.state="present";a.id=++artifact;a.name=lanes[lane.key].artifact_names[j].replace("{source}",source).replace("{run}",String(lane.run_id));a.bytes=gzip.length;a.sha256=P.identityBytes(gzip).sha256;}
    lane.original_log=lanes[lane.key].artifact_names.length?{state:"not_requested",git_blob:null,bytes:null,sha256:null,retrieval_receipt_blob:null}:{state:"present",...abcId,retrieval_receipt_blob:"d".repeat(40)};
  }
  const expected={helper_commit:helper,spec};
  const conclusions={};for(const lane of spec.lanes)conclusions[lane.key]=lane.job_conclusion;
  const summary={schema:1,kind:"fixed_final21_original_evidence_inspection_only",inspection_complete:false,native_acceptance_granted:false,source:spec.source,helper_commit:helper,case_inventory_review_blob:spec.case_inventory_review_blob,mandatory_leaf_count:21,root_workflow_count:8,original_job_conclusions:conclusions,inspection_results:spec.lanes.map(lane=>({lane:lane.key,inspection_complete:false,log_custody_complete:null,error_type:"SyntheticIncomplete",reason:"Transport test only; no real execution.",artifact_replays:[]})),source_checkout_clean_before_and_after:true,original_actions_log_requests:0,spec,scope:summaryScope};
  const journey=spec.lanes.find(x=>x.key==="journey");
  summary.inspection_results.find(x=>x.lane==="journey").artifact_replays=[{role:"evidence",state:"present",zip:{bytes:journey.artifacts[0].bytes,sha256:journey.artifacts[0].sha256,git_blob:"e".repeat(40)},replay_status:"failed"}];
  const scope={inspection_complete:false,native_acceptance_granted:false,original_conclusions:conclusions,lanes:21};
  function frame(name,lane,artifact,payload,original,format){
    return {header:{schema:1,name,lane,artifact,helper_commit:helper,source:spec.source,payload:P.identityBytes(payload),original,payload_format:format,transport_encoding:"base64"},bytes:payload};
  }
  const initial=[frame("inspection-summary.json","all21",null,P.encodeUtf8Strict(JSON.stringify(summary,null,2)+"\n"),null,"raw")];
  initial[0].header.original=initial[0].header.payload;
  initial.push(frame("source-before.json.gz","all21",null,gzip,abcId,"gzip"),frame("source-after.json.gz","all21",null,gzip,abcId,"gzip"));
  for(const lane of spec.lanes)initial.push(frame(lane.key+"/inspection.json.gz",lane.key,null,gzip,abcId,"gzip"));
  const client=spec.lanes.find(x=>x.key==="client");
  initial.push(frame("client/selected-original-pngs/phone_identity.png","client",client.artifacts[0].id,png,P.identityBytes(png),"png"));
  function build(items,opts){
    opts=opts||{};let text="",consumed=0,pngBytes=0,metadata=0,framed=0;
    const indexItems=[];
    function line(s){text+=stamp+s+"\n";}
    for(const item of items){
      if(item.omission){
        const row=item.omission,body="HG_FINAL21_PORTABLE_OMITTED "+canonical(row);metadata+=P.encodeUtf8Strict(body+"\n").length;line(body);indexItems.push({...row,payload:{bytes:row.payload.bytes,sha256:row.payload.sha256,git_blob:row.payload.git_blob},omission_record_logged:true});continue;
      }
      const h=item.header,beg="HG_FINAL21_BASE64_BEGIN "+canonical(h),end={name:h.name,bytes:h.payload.bytes,sha256:h.payload.sha256,git_blob:h.payload.git_blob,lane:h.lane,artifact:h.artifact},ending="HG_FINAL21_BASE64_END "+canonical(end);
      metadata+=P.encodeUtf8Strict(beg+"\n"+ending+"\n").length;consumed+=h.payload.bytes;if(h.payload_format==="png")pngBytes+=h.payload.bytes;framed++;
      line(beg);const encoded=b64(item.bytes);for(let i=0;i<encoded.length;i+=1024)line(encoded.slice(i,i+1024));line(ending);
      indexItems.push({name:h.name,status:"framed",payload:{bytes:h.payload.bytes,sha256:h.payload.sha256,git_blob:h.payload.git_blob},readback_completion_requires_matching_end_marker_and_independent_hash:true});
    }
    const index={schema:1,payload_bytes:consumed,framing_metadata_bytes:metadata,original_png_payload_bytes:pngBytes,framed_items:framed,items:indexItems,portable_candidates_limit:512,framing_metadata_limit_bytes:1048576,scope:indexScope};
    const unlogged=opts.unlogged||0;
    const indexMarker={identity:unlogged?{bytes:1234,sha256:"a".repeat(64),git_blob:"b".repeat(40)}:P.identityBytes(P.encodeUtf8Strict(JSON.stringify(index,null,2)+"\n")),items:indexItems.length+unlogged,framed_items:framed,omitted_items:indexItems.filter(x=>x.status==="omitted").length+unlogged,omission_records_not_logged:unlogged,payload_bytes:consumed,framing_metadata_bytes:metadata};
    line("HG_FINAL21_PORTABLE_INDEX "+canonical(indexMarker));line("HG_FINAL21_INSPECTION_SCOPE "+canonical(scope));
    return text;
  }
  const omitted={omission:{name:"client/selected-originals/oversized-diagnostic.json.gz",status:"omitted",reason:"aggregate4MiB_payload_budget",payload:{bytes:5*1024*1024,sha256:"a".repeat(64),git_blob:"b".repeat(40)}}};
  const good=build([...initial,omitted]);
  function negative(name,mutate,code){check(name,()=>{let error;try{P.parseHostedLog(mutate(good),expected);}catch(e){error=e.message;}need(error&&(!code||error.includes(code)),"Expected refusal "+code+"; got "+error);return error;});}
  function markerMutation(log,prefix,change,which){
    let hit=0;return log.split("\n").map(line=>{if(line.startsWith(stamp+prefix)){if(hit++===(which||0)){const x=JSON.parse(line.slice((stamp+prefix).length));change(x);return stamp+prefix+canonical(x);}}return line;}).join("\n");
  }
  check("complete partial/failing inspection transport, explicit omission and exact index reconstruction",()=>{const r=P.parseHostedLog(good,expected);need(r.frames.length===25&&r.omissions.length===1&&r.index_body_independently_reconstructed&&r.summary.inspection_complete===false&&r.native_acceptance_granted===false,"Transport scope");need(r.summary.inspection_results.find(x=>x.lane==="journey").artifact_replays[0].replay_status==="failed","Lost strict failure");return {frames:r.frames.length,omissions:r.omissions.length};});
  check("verified PNG data URL and separately verified gzip original",()=>{const r=P.parseHostedLog(good,expected),p=r.frames.find(x=>x.header.payload_format==="png"),g=r.frames.find(x=>x.header.payload_format==="gzip");need(P.pngDataUrl(p)==="data:image/png;base64,"+b64(png),"PNG bytes altered");need(!g.original_bytes_verified&&P.verifyGzipOriginal(g,abc).original_bytes_verified,"Gzip original distinction");let error;try{P.verifyGzipOriginal(g,P.encodeUtf8Strict("abd"));}catch(e){error=e.message;}need(error&&error.includes("GZIP_ORIGINAL_DIGEST"),"Bad original accepted");return "No decoder or real PNG/native acceptance exercised.";});
  check("unlogged omissions retain unverified full-index boundary",()=>{const r=P.parseHostedLog(build(initial,{unlogged:1}),expected);need(r.unlogged_omission_count===1&&!r.index_body_independently_reconstructed&&r.index_contents===null,"Invented missing index body");});
  negative("truncated frame refuses missing END",log=>log.slice(0,log.indexOf(stamp+"HG_FINAL21_BASE64_END")).replace(/\n$/,""),"TRUNCATED_FRAME");
  negative("mismatched END identity",log=>markerMutation(log,"HG_FINAL21_BASE64_END ",x=>x.bytes++),"END_HEADER_MISMATCH");
  negative("duplicate frame name",()=>build([...initial,initial[1]]),"DUPLICATE_EXPORT_NAME");
  negative("wrong helper commit",log=>markerMutation(log,"HG_FINAL21_BASE64_BEGIN ",x=>x.helper_commit="f".repeat(40)),"HEADER_SOURCE");
  negative("wrong source role identity",log=>markerMutation(log,"HG_FINAL21_BASE64_BEGIN ",x=>x.source.merge.commit="f".repeat(40)),"HEADER_SOURCE");
  negative("wrong artifact for selected PNG",log=>markerMutation(log,"HG_FINAL21_BASE64_BEGIN ",x=>x.artifact++,24),"HEADER_SCOPE");
  negative("unknown export name",log=>markerMutation(log,"HG_FINAL21_BASE64_BEGIN ",x=>x.name="client/arbitrary.bin",24),"UNKNOWN_EXPORT_NAME");
  negative("duplicate metadata key",log=>log.replace('"artifact": null,','"artifact": null, "artifact": null,'),"JSON_DUPLICATE_KEY");
  negative("malformed noncanonical base64 padding",log=>log.replace(stamp+b64(png)+"\n",stamp+"iVBORw0KGgp=\n"),"BASE64_NONCANONICAL_PAD_BITS");
  negative("hash mismatch with canonical base64",log=>log.replace(stamp+b64(png)+"\n",stamp+"iVBORw0KGgA=\n"),"PAYLOAD_DIGEST");
  negative("missing terminal index",log=>log.split("\n").filter(x=>!x.startsWith(stamp+"HG_FINAL21_PORTABLE_INDEX ")).join("\n"),"SCOPE_ORDER");
  negative("missing terminal scope",log=>log.split("\n").filter(x=>!x.startsWith(stamp+"HG_FINAL21_INSPECTION_SCOPE ")).join("\n"),"MISSING_SUMMARY_INDEX_OR_SCOPE");
  negative("index totals disagree",log=>markerMutation(log,"HG_FINAL21_PORTABLE_INDEX ",x=>x.payload_bytes++),"INDEX_BUDGET_TOTALS");
  negative("full reconstructed index digest disagrees",log=>markerMutation(log,"HG_FINAL21_PORTABLE_INDEX ",x=>x.identity.sha256="f".repeat(64)),"RECONSTRUCTED_INDEX_DIGEST");
  negative("scope cannot grant native acceptance",log=>markerMutation(log,"HG_FINAL21_INSPECTION_SCOPE ",x=>x.native_acceptance_granted=true),"FINAL_SCOPE_MISMATCH");
  check("unfilled future identities refused",()=>{let e;try{P.parseHostedLog(good,{helper_commit:helper,spec:template});}catch(x){e=x.message;}need(e&&e.includes("UNFILLED_OR_WRONG_SPEC"),"Unfilled accepted");});
  negative("aggregate4MiB payload bound",log=>markerMutation(log,"HG_FINAL21_BASE64_BEGIN ",x=>x.payload.bytes=4*1024*1024,1),"AGGREGATE_PAYLOAD_BOUND");
  negative("per-category original ceiling",log=>markerMutation(log,"HG_FINAL21_BASE64_BEGIN ",x=>x.original.bytes=32*1024*1024+1,1),"ORIGINAL_BYTES");
  negative("aggregate2MiB PNG bound",()=>{const f=frame("client/selected-original-pngs/sanctuary_vault_rejoined.png","client",client.artifacts[0].id,png,P.identityBytes(png),"png");f.header.payload={bytes:2*1024*1024,sha256:"a".repeat(64),git_blob:"b".repeat(40)};f.header.original=f.header.payload;return build([...initial,f]);},"PNG_AGGREGATE_BOUND");
  negative("512 visible candidate bound",()=>{const extra=Array.from({length:488},(_,i)=>frame("client/derived-portable/f"+i+".json.gz","client",client.artifacts[0].id,gzip,abcId,"gzip"));return build([...initial,...extra]);},"VISIBLE_CANDIDATE_COUNT");
  negative("1MiB framing metadata bound",()=>{const extra=Array.from({length:400},(_,i)=>frame("client/derived-portable/"+("x".repeat(1850))+i+".json.gz","client",client.artifacts[0].id,gzip,abcId,"gzip"));return build([...initial,...extra]);},"FRAMING_METADATA_BOUND");
  check("BOM before anchored timestamp within frame preserves original identity",()=>{
    const line=stamp+b64(png)+"\n",modified=good.replace(line,"\uFEFF"+line);
    need(modified!==good,"BOM test did not change wrapper");
    const original=P.parseHostedLog(good,expected),actual=P.parseHostedLog(modified,expected);
    const a=original.frames.find(x=>x.header.payload_format==="png"),b=actual.frames.find(x=>x.header.payload_format==="png");
    need(a.payload_base64===b.payload_base64&&JSON.stringify(P.identityBytes(P.frameBytes(a)))===JSON.stringify(P.identityBytes(P.frameBytes(b))),"Wrapper BOM changed payload identity");
    need(P.pngDataUrl(a)===P.pngDataUrl(b),"Wrapper BOM changed original PNG bytes");
  });
  negative("BOM inside base64 payload remains rejected",log=>log.replace(stamp+b64(png)+"\n",stamp+"\uFEFF"+b64(png)+"\n"),"INVALID_BASE64_LINE");
  return {schema:1,scope:"Synthetic pure-V8 transport controls only; all source/run/artifact IDs are deliberate test values, not actual future qualification. No original logs/ZIPs, native execution, image display or gzip decompression.",checks:rows.length,passed:rows.filter(x=>x.status==="passed").length,failed:rows.filter(x=>x.status==="failed").length,rows};
}
