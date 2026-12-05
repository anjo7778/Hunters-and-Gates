function verifyMismatchDecoderSources(inputs,H){
  const checks=[],record=(label,condition)=>{if(!condition)throw Error("MISMATCH_SOURCE_PROOF_"+label);checks.push(label);};
  const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
  const d=JSON.parse(inputs.derivation);
  record("derivation_index_units",d.index_unit==="UTF-16 code units, forward edits apply to then-current text, reverse in reverse order");
  const baseKeys={producer:"baselineProducer",workflow:"baselineWorkflow",spec:"baselineSpec",decoder:"baseline"};
  const reverse=[];
  for(const f of d.files){
    const a=inputs[baseKeys[f.name]],b=inputs[f.name];
    record(f.name+"_base_identity",same(H.identity(a),f.baseline));
    record(f.name+"_candidate_identity",same(H.identity(b),f.candidate));
    let x=a;
    for(const [n,e]of f.edits.entries()){
      record(f.name+"_forward_slice_"+n,x.slice(e.index,e.index+e.before.length)===e.before);
      x=x.slice(0,e.index)+e.after+x.slice(e.index+e.before.length);
    }
    record(f.name+"_whole_forward",x===b);
    for(let n=f.edits.length-1;n>=0;n--){const e=f.edits[n];record(f.name+"_reverse_slice_"+n,x.slice(e.index,e.index+e.after.length)===e.after);x=x.slice(0,e.index)+e.before+x.slice(e.index+e.after.length);}
    record(f.name+"_whole_reverse",x===a);
    reverse.push({artifact:f.name,edits:f.edits.length,forward:true,reverse:true});
  }
  const source=inputs.decoder,base=inputs.baseline;
  function named(s,name){const start=s.indexOf("function "+name+"(");record("function_present_"+name,start>=0);const end=s.indexOf("\nfunction ",start+1);return s.slice(start,end<0?s.length:end);}
  const names=["need","obj","keys","int","same","checkId","rawFrame","validateExpected"];
  const shared=[];
  for(const n of names){const a=named(base,n),b=named(source,n);record("shared_complete_"+n,a===b);shared.push({name:n,...H.identity(b)});}
  const prefix=s=>{const i=s.indexOf("function parseHostedLog(log,expected){"),j=s.indexOf("\n return {schema:1,kind:",i);record("prefix_markers",i>=0&&j>i);return s.slice(i,j+1);};
  const oldPrefix=prefix(base),newPrefix=prefix(source);
  record("entire_parse_control_prefix_exact",oldPrefix===newPrefix);
  record("entire_parse_control_prefix_3745_bytes",H.utf8(newPrefix).length===3745);
  const spec=JSON.parse(inputs.spec);
  const jsFixed=JSON.parse(source.match(/^const FIXED_SPEC=(.+);$/m)[1]);
  record("decoder_exact_spec",same(jsFixed,spec));
  const specLine=inputs.workflow.match(/^        (\{[^\n]+\})$/m);
  record("workflow_spec_line",!!specLine);
  record("workflow_exact_spec",same(JSON.parse(specLine[1]),spec));
  const scriptStart=inputs.workflow.indexOf('          """Compare one retained mismatching source archive');
  const scriptEnd=inputs.workflow.indexOf("\n      - name: Retain untouched outer and inner ZIPs",scriptStart);
  record("workflow_script_markers",scriptStart>=0&&scriptEnd>scriptStart);
  const embedded=inputs.workflow.slice(scriptStart,scriptEnd).split("\n").map(l=>l.startsWith("          ")?l.slice(10):l).join("\n").replace(/\n*$/,"\n");
  record("workflow_complete_python_exact",embedded===inputs.producer);
  function pythonJson(raw){let out="",quoted=false,escape=false;for(let i=0;i<raw.length;){const c=raw[i];if(quoted){out+=c;i++;if(escape)escape=false;else if(c==="\\")escape=true;else if(c==='"')quoted=false;continue;}if(c==='"'){quoted=true;out+=c;i++;continue;}const tail=raw.slice(i),m=/^(True|False|None)\b/.exec(tail);if(m){out+=m[1]==="True"?"true":m[1]==="False"?"false":"null";i+=m[1].length;}else{out+=c;i++;}}return JSON.parse(out);}
  const fs=inputs.producer.indexOf("FIXED = ")+8,fe=inputs.producer.indexOf("\ndef validate_spec():",fs);
  record("python_fixed_markers",fs>=8&&fe>fs);
  const pyFixed=pythonJson(inputs.producer.slice(fs,fe).trim()),withoutReady={...spec};delete withoutReady.ready;
  record("python_fixed_spec_exact",same(pyFixed,withoutReady));
  record("future_ready_false",spec.ready===false);
  record("artifact_fixed",spec.artifact_id===15908906435&&spec.artifact_bytes===8193620&&spec.artifact_sha256==="3621b57c47eddbc939e0a8f06f2378289ff36efb215fb769910155b6d09a0846");
  record("mismatch_preserved",spec.expected_inner_archive.sha256==="7cb48653ca94f9d43eda6f8b3b56d0503815cd07b76a5405f91297fa73f7bfd3"&&spec.historical_archive.sha256==="cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3"&&spec.historical_archive_recovered===false);
  const map=new Map();let overlap=0;
  for(let i=0;i<spec.historical_inventories.length;i++){
    const pin=spec.historical_inventories[i],raw=inputs["inventory"+(i+1)],identity=H.identity(raw),inv=JSON.parse(raw);
    record("inventory_identity_"+i,identity.git_blob===pin.git_blob&&identity.sha256===pin.sha256&&identity.size_bytes===pin.bytes);
    const rows=inv[pin.array];record("inventory_count_"+i,rows.length===pin.count);
    const names=new Set();
    rows.forEach((v,index)=>{const name=v[pin.path_key],bytes=v[pin.bytes_key];record("inventory_unique_"+i+"_"+index,!names.has(name));names.add(name);
      let row=map.get(name);if(row){record("overlap_"+name,row.bytes===bytes&&row.sha256===v.sha256);overlap++;}else{row={member:name,bytes,sha256:v.sha256,provenance:[]};map.set(name,row);}
      row.provenance.push({inventory:pin.git_blob,index});
    });
  }
  const union=[...map.values()].sort((a,b)=>a.member<b.member?-1:a.member>b.member?1:0);
  record("complete_union_exact",same(union,spec.historical_member_pins));
  record("31_unique_6_overlap",union.length===31&&overlap===6);
  const prior=JSON.parse(inputs.priorReceipt),pid=H.identity(inputs.priorReceipt);
  record("prior_receipt_identity",pid.git_blob===spec.expected_receipt.git_blob&&pid.sha256===spec.expected_receipt.sha256&&pid.size_bytes===spec.expected_receipt.bytes);
  record("prior_exact_mismatch",prior.status==="inspection_error"&&prior.error_message==="Materialized archive differs from exact historical primary input"&&prior.source_commit===spec.tested_source_commit&&prior.helper_commit===spec.source_commit);
  record("prior_exact_archives",same(prior.fixed_spec.archive,spec.historical_archive)&&prior.materialized_archive.sha256===spec.expected_inner_archive.sha256&&prior.materialized_archive.verified_against_historical_pin===false);
  record("prior_process_log_link",prior.materialization.log.sha256===spec.expected_process_log.sha256&&prior.materialization.log.git_blob===spec.expected_process_log.git_blob&&prior.materialization.log.bytes===spec.expected_process_log.bytes&&prior.materialization.eof===true&&prior.materialization.return_code===0);
  record("no_permissive_json_fallback",source.includes('need(error.message==="RAIL_READER_JSON_STRUCTURE_BOUND","UNEXPECTED_MANIFEST_JSON_FAILURE")')&&!source.includes("JSON.parse("));
  record("optional_manifest_only",source.includes('h.name===MANIFEST_NAME&&h.reason==="aggregate_4MiB_payload_budget"')&&source.includes('need(omissions.size===(manifestOmission?1:0),"ONLY_MANIFEST_MAY_BE_OMITTED")'));
  record("member_raw_hash_gate",source.includes('need(actualBytes.length===pin.bytes&&U.identityBytes(actualBytes).sha256===pin.sha256,"MATCHED_SOURCE_FULL_HISTORICAL_HASH")'));
  record("strict_original_log_identity",source.includes('need(same(U.identityBytes(logBytes),expected.readerLog),"SAVED_READER_LOG_IDENTITY")'));
  record("caller_binding_explicit",source.includes('Actual helper terminal metadata, sole source parent and original Actions-log custody are independently bound by the caller.'));
  return{schema:1,kind:"independent_mismatch_decoder_static_source_proof",status:"clear",input_identities:Object.fromEntries(Object.entries(inputs).map(([k,v])=>[k,H.identity(v)])),checks:checks.length,reconstruction:reverse,shared_helpers:shared,parse_control_prefix:H.identity(newPrefix),historical_member_pins:{count:union.length,overlap,total_bytes:union.reduce((n,x)=>n+x.bytes,0)},static_only:true,parser_factory_invoked:false,actual_or_synthetic_log_parsed:false,original_endpoint_requested:false};
}
