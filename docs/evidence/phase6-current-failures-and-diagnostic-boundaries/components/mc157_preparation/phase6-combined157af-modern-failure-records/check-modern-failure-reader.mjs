function checkCurrentModernFailureReader(input,H){
 const checks=[];let exactSpanChecks=0,patchRowChecks=0,sourceSpanChecks=0;
 function ok(x,name){checks.push({name,pass:!!x});if(!x)throw Error(name);}
 const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const specs={producer:"7620305206c3cdf1b41968371682b06d4da72b66",workflow:"b2ef6345e01257a51de067f428eefdcc40af0373",spec:"74670af55906888a273e8a23e9fbdab0494b6533",decoder:"721e3143d776b6713fa7e2d28f64a6043204b542"};
 const bases={producer:"088fa0316770782768d06378ab3ba1951c1ae1b0",workflow:"a23069f10d7adce564789a735d8cec1266312bc0",spec:"aaf63c4f84b6dda2fc899dd3d57ad4cc97d18667",decoder:"69b1e4dae5a58295bbe305c28e277aacaa5cdddb"};
 const names={producer:"producer.py",workflow:"workflow.yml",spec:"spec.json",decoder:"decoder.js"};
 const D=JSON.parse(input.derivation),P=input.candidate.producer,W=input.candidate.workflow,J=input.candidate.decoder,S=JSON.parse(input.candidate.spec);
 ok(D.files.length===4&&D.source_parent==="8ca363e3909e987d0d7e70c0f703fa570c597792","four-file derivation exact parent");
 for(const key of Object.keys(names)){
  const base=input.base[key],candidate=input.candidate[key],row=D.files.find(x=>x.name===names[key]);
  ok(H.blob(base)===bases[key]&&H.blob(candidate)===specs[key],key+" frozen complete body identities");
  ok(row&&eq(row.base,H.identity(base))&&eq(row.candidate,H.identity(candidate))&&row.edit_count===row.edits.length,key+" derivation full identities");
  let out=base;for(const e of row.edits){if(out.slice(e.at,e.at+e.before.length)!==e.before)throw Error("indexed forward "+key+" "+e.label);out=out.slice(0,e.at)+e.after+out.slice(e.at+e.before.length);exactSpanChecks++;}
  ok(out===candidate,key+" whole indexed forward");
  for(const e of row.edits.slice().reverse()){if(out.slice(e.at,e.at+e.after.length)!==e.after)throw Error("indexed reverse "+key+" "+e.label);out=out.slice(0,e.at)+e.before+out.slice(e.at+e.after.length);exactSpanChecks++;}
  ok(out===base,key+" whole indexed reverse");
 }
 ok(eq(D.files.map(x=>x.edit_count),[12,12,1,13]),"exact38 indexed edits");
 function parsePatch(text){
  const lines=text.split("\n"),files=[];let i=0;
  while(i<lines.length-1){
   const start=/^--- a\/(.+)$/.exec(lines[i++]);if(!start||lines[i++]!=="+++ b/"+start[1])throw Error("patch file header");
   const f={name:start[1],hunks:[]};
   while(i<lines.length-1&&!lines[i].startsWith("--- a/")){
    const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i++]);if(!h)throw Error("patch hunk header");
    const v={oldStart:+h[1],oldCount:+h[2],newStart:+h[3],newCount:+h[4],rows:[]};
    while(i<lines.length-1&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("--- a/")){const row=lines[i++];if(!/^[ +\-]/.test(row))throw Error("patch row marker");v.rows.push(row);}
    if(v.rows.filter(x=>x[0]!=="+").length!==v.oldCount||v.rows.filter(x=>x[0]!=="-").length!==v.newCount)throw Error("patch counts");
    f.hunks.push(v);
   }files.push(f);
  }return files;
 }
 function applyPatch(raw,file,reverse){
  ok(raw.endsWith("\n"),file.name+" source terminal newline "+reverse);
  const rows=raw.slice(0,-1).split("\n"),out=[];let at=0;
  for(const h of file.hunks){
   const start=reverse?h.newStart:h.oldStart,count=reverse?h.newCount:h.oldCount,otherStart=reverse?h.oldStart:h.newStart,otherCount=reverse?h.oldCount:h.newCount;
   const begin=start-(count?1:0);if(begin<at)throw Error("overlapping patch");out.push(...rows.slice(at,begin));at=begin;
   if(out.length!==otherStart-(otherCount?1:0))throw Error("new hunk position");
   for(const row of h.rows){
    const symbol=reverse?(row[0]==="+"?"-":row[0]==="-"?"+":" "):row[0],text=row.slice(1);
    if(symbol!=="+"){if(rows[at]!==text)throw Error("patch exact context "+file.name+" "+at);at++;patchRowChecks++;}
    if(symbol!=="-")out.push(text);
   }
  }out.push(...rows.slice(at));return out.join("\n")+"\n";
 }
 const patches=parsePatch(input.patch);ok(eq(patches.map(x=>x.name),Object.values(names)),"all4 unified patch files");
 for(const key of Object.keys(names)){const f=patches.find(x=>x.name===names[key]);ok(applyPatch(input.base[key],f,false)===input.candidate[key],key+" full unified forward");ok(applyPatch(input.candidate[key],f,true)===input.base[key],key+" full unified reverse");}
 ok(eq(patches.map(x=>x.hunks.length),[11,14,2,6]),"all33 unified hunks");
 function pyDefinitions(raw){const lines=raw.split("\n"),out={};for(let i=0;i<lines.length;i++){const m=/^(def|class) (\w+)\b/.exec(lines[i]);if(!m)continue;let j=i+1;while(j<lines.length&&(lines[j]===""||/^\s|^#/.test(lines[j])))j++;out[m[2]]=lines.slice(i,j).join("\n");}return out;}
 const bp=pyDefinitions(input.base.producer),ap=pyDefinitions(P),protectedPython=Object.keys(bp).filter(x=>x!=="main");
 for(const name of protectedPython)ok(ap[name]===bp[name],"complete unchanged Python definition "+name);
 ok(protectedPython.length===17&&protectedPython.includes("NoRedirect"),"15 original non-main functions plus2classes exact");
 function jsFunction(raw,name){const lines=raw.split("\n"),start=lines.findIndex(x=>x.startsWith("function "+name+"("));if(start<0)throw Error("missing JS function "+name);if(lines[start].endsWith("}"))return lines[start];let end=start+1;while(end<lines.length&&!/^}/.test(lines[end]))end++;if(end===lines.length)throw Error("JS ending "+name);return lines.slice(start,end+1).join("\n");}
 const protectedJs=["fail","need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","manifest","memberIdentity","originalText"];
 for(const name of protectedJs)ok(jsFunction(input.base.decoder,name)===jsFunction(J,name),"complete unchanged JS helper "+name);
 function parserPrefix(raw){const start=raw.indexOf("function parseHostedLog"),end=raw.indexOf("\n return {schema:1,kind:",start);if(start<0||end<start)throw Error("literal parser prefix boundary");return raw.slice(start,end+1);}
 const prefix=parserPrefix(J);ok(prefix===parserPrefix(input.base.decoder)&&H.identity(prefix).size_bytes===3781,"whole3781-byte parsing/framing/receipt-validation prefix exact");
 const line=(raw,start)=>raw.split("\n").find(x=>x.startsWith(start));
 ok(line(J,"const LIMITS=")===line(input.base.decoder,"const LIMITS="),"all decoder byte/member/line/gzip limits exact");
 ok(W.includes("        "+JSON.stringify(S)+"\n")&&W.split(JSON.stringify(S)).length===2,"complete exact pending spec embedding once");
 const embed=P.split("\n").slice(0,-1).map(x=>"          "+x).join("\n")+"\n";
 ok(W.includes(embed)&&W.split(embed).length===2,"entire producer embedded once");
 ok(S.ready===false&&S.helper_parent==="8ca363e3909e987d0d7e70c0f703fa570c597792","unlaunched readyfalse and sole custody parent");
 const C=JSON.parse(line(J,"const CANONICAL=").slice(16,-1)),SS=JSON.parse(line(J,"const SELECTED=").slice(15,-1)),DS=JSON.parse(line(J,"const FIXED_SPEC=").slice(17,-1));
 ok(eq(S,DS),"standalone spec and whole decoder FIXED_SPEC exact");
 function py(x,n=0){if(x===null)return"None";if(typeof x==="boolean")return x?"True":"False";if(typeof x==="string"||typeof x==="number")return JSON.stringify(x);if(Array.isArray(x))return"["+x.map(y=>py(y,n)).join(", ")+"]";return"{\n"+Object.entries(x).map(([k,v])=>" ".repeat(n+4)+JSON.stringify(k)+": "+py(v,n+4)).join(",\n")+"\n"+" ".repeat(n)+"}";}
 const F={...S};delete F.ready;
 ok(P.includes("FIXED = "+py(F)+"\n\ndef validate_spec"),"whole Python fixed metadata equals spec except ready");
 const pinMap={};let sourceBytes=0;
 for(const[path,raw]of Object.entries(input.sources)){
  const id=H.identity(raw),expect={bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob},actual=input.actual_tuples[path];pinMap[path]=id.git_blob;sourceBytes+=id.size_bytes;
  ok(eq(expect,C[path])&&actual?.sha===id.git_blob&&actual?.size===id.size_bytes&&actual?.type==="file","complete current source and actual custody tuple "+path);
 }
 ok(Object.keys(C).length===11&&Object.keys(pinMap).length===11&&sourceBytes===329165,"all11current source bodies329165bytes");
 ok(P.includes("CANONICAL_SOURCES = "+py(pinMap)+"\n\nclass InspectionError"),"whole Python canonical map exact");
 const selectedText="SELECTED = (\n"+SS.map(x=>"    ("+x.map(y=>py(y,4)).join(", ")+"),").join("\n")+"\n)";
 ok(P.includes(selectedText+"\n\ndef export_frames"),"whole five-selection Python/JS pairing");
 const inspection=JSON.parse(input.first_inspection),meta=JSON.parse(input.metadata),terminal=JSON.parse(input.terminal),recovery=JSON.parse(input.recovery),commit=JSON.parse(input.commit);
 const id=H.identity(input.first_inspection);
 ok(id.git_blob==="b18d8729855b853cd7c85818f4c15a29164caf85"&&eq(S.retained_first_inspection_identity,{bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob}),"complete saved original first receipt identity");
 ok(H.blob(input.metadata)==="8ef58dccf365cb412afc197f3e0dffa97dc1f601"&&H.blob(input.terminal)==="7335565fef2f7ade0b5fbdd4b8b5239eb5f619e8"&&H.blob(input.recovery)==="40ce76f69aa6172e2df2b54894212d3a3dbb3501","exact saved custody metadata/terminal/recovery");
 const art=meta.listing.artifacts.find(x=>x.id===15926916846);
 ok(art&&S.artifact_id===art.id&&S.artifact_bytes===art.size_in_bytes&&S.artifact_bytes===82959&&S.artifact_sha256===art.digest.slice(7)&&S.artifact_sha256==="9cd24ec9050dd9220b8c5f967074084ed642b077ce40ccf885d4404fb3fd8f6a"&&S.artifact_name===art.name&&!art.expired,"exact new retained outer artifact");
 ok(S.forbidden_original_artifact_id===15925531482&&S.artifact_id!==S.forbidden_original_artifact_id,"spent original artifact explicitly distinct and forbidden");
 ok(eq(S.first_inspection_spec,inspection.fixed_original_spec)&&inspection.kind==="original_failed_combined157af_native_modern_custody_only"&&inspection.inspection_complete===true&&inspection.native_acceptance_granted===false,"complete first receipt fixed spec/kind");
 ok(eq(S.retained_original_zip_identity,inspection.original_zip)&&inspection.original_zip.bytes===37932&&inspection.original_zip.sha256==="207a479c8c3c117e32de7510b2c1b76471b4640412e37647a3caf88235ffa7b6"&&inspection.original_zip.git_blob==="f2ddbcccef1064d9776c68f430f61ea97b789587","exact original inner ZIP unchanged");
 ok(S.first_inspection_spec.original_full_job_log.endpoint_consumed===true&&S.first_inspection_spec.original_full_job_log.retry_allowed===false&&S.first_inspection_spec.original_full_job_log.retrieval_receipt_blob==="5ca2c6a565d00d6f5a74ab603b602ee2a8af320e","original native log remains spent");
 for(const k of ["all_member_crcs_checked","all_original_member_hashes_unchanged_after_inspection","original_zip_hash_unchanged_after_inspection","source_checkout_clean_before_and_after"])ok(inspection[k]===true,"saved first complete custody flag "+k);
 const expectedNames=["full-arsenal-cast-failure-observation.json","full-residence--2963563_-60_10076705-readiness-failure.json","full-roadside-recovery--2963550_-60_10076667-readiness-failure.json"];
 ok(eq(S.retained_members.map(x=>x.name),expectedNames)&&eq(SS.slice(2).map(x=>x[0]),expectedNames),"onlythree exact original failure selectors");
 for(let n=0;n<3;n++){const selection=S.retained_members[n],m=inspection.members.find(x=>x.name===selection.name);ok(m&&!m.directory&&eq(selection.identity,{bytes:m.bytes,sha256:m.sha256,git_blob:m.git_blob})&&eq(SS[n+2][6],selection.identity)&&SS[n+2][5]==="inner"&&SS[n+2][4]==="utf8_json"&&SS[n+2][2]===8388608,"complete original failure identity "+selection.name);}
 ok(eq(SS[0],["inspection.json","original-first-inspection.json.gz",1048576,"first_custody_inspection","utf8_json","outer",S.retained_first_inspection_identity]),"whole first receipt selection unchanged role");
 ok(eq(SS[1],["original.zip","original-native-modern.zip.gz",33554432,"retained_original_native_archive","binary_zip","outer",S.retained_original_zip_identity]),"whole binary inner ZIP retained with original32MiB bound");
 ok(SS.length===5&&SS.reduce((n,x)=>n+x[6].bytes,0)===131482,"five full originals131482bytes");
 const portableProjection=(1<<20)+SS.reduce((n,x)=>n+x[6].bytes+65536,0);
 ok(portableProjection===1507738&&portableProjection<(4<<20),"conservative raw-plus64KiB-per-gzip and1MiBreceipt projection below unchanged4MiB");
 const jr=terminal.full_job_metadata,rr=terminal.run;
 ok(jr.id===S.job_id&&jr.id===145632653573&&jr.run_id===S.run_id&&jr.name===S.job_name&&jr.head_sha===S.event_head&&jr.status==="completed"&&jr.conclusion==="success"&&jr.run_attempt===1,"actual successful retained-copy producer job");
 ok(rr.id===S.run_id&&rr.id===47506750258&&rr.head_sha===S.event_head&&rr.event==="push"&&rr.path===S.source_workflow&&rr.head_branch===S.source_branch&&rr.status==="completed"&&rr.conclusion==="success"&&rr.run_attempt===1,"actual successful custody push run");
 ok(commit.sha===S.source_commit&&commit.tree.sha===S.source_tree&&eq(commit.parents.map(x=>x.sha),S.source_parents)&&eq(S.source_parents,[S.base_commit])&&S.source_commit===S.helper_parent&&S.source_commit===S.event_head,"actual custody source/sole parent/new helper role");
 ok(recovery.reader_commit===S.source_commit&&recovery.reader_job===S.job_id&&recovery.reader_run===S.run_id&&recovery.original_archive===S.forbidden_original_artifact_id&&S.first_recovery_proof===H.blob(input.recovery),"previous complete recovery joins correct original chain");
 ok(P.split("download_original(outer_zip)").length===2&&!P.includes('"/actions/jobs/" + str(SPEC["job_id"]) + "/logs"'),"one retained artifact download site and no job log endpoint");
 for(const literal of [
 'require(inner_members == first.get("members"), "Complete retained native member manifest differs from first custody")',
 'sum(row["bytes"] for row in outer_members) + sum(item.file_size for item in entries) <= MAX_TOTAL',
 'check_originals(outer_destination, outer_members)','check_originals(inner_destination, inner_members)',
 'gzip.compress(raw, compresslevel=9, mtime=0)','require(gzip.decompress(payload) == raw, "Selected original compression is not lossless")',
 '"outer_custody_zip_retained_in_inspection_artifact": "custody-artifact.zip"',
 '"original_artifact_request_permitted": False, "any_job_log_request_permitted": False',
 '"strict_replay": {"status": "not_requested", "executed": False}'
 ])ok(P.includes(literal),"preserved native-custody boundary "+literal);
 ok(P.includes('for selection in SPEC["retained_members"]:\n        member = inner_by_name.get(selection["name"])')&&J.includes('for(const selection of s.retained_members){const member=inner.members.get(selection.name);need(member&&same(memberIdentity(member),selection.identity)&&member.directory===false,"EXACT_FAILURE_INNER_MEMBER");}'),"matching exact three-member checks before transport");
 ok(W.includes("retention-days: 90")&&W.includes("timeout-minutes: 15")&&W.includes("cancel-in-progress: false")&&W.includes("persist-credentials: false"),"original wrapper limits and isolated custody preserved");
 const binding=JSON.parse(input.binding);
 ok(binding.canonical_sources.length===11&&binding.source_selection.length===7,"complete source literal binding");
 for(const row of binding.source_selection){const raw=input.sources[row.path],lines=raw.split("\n"),selection=lines.slice(row.start_line-1,row.end_line).join("\n")+"\n";ok(selection===row.text&&eq(H.identity(selection),row.selection),"source selection "+row.path+":"+row.start_line);sourceSpanChecks++;}
 return{schema:1,kind:"current_modern_retained_failure_reader_static_preservation_proof",checks_passed:checks.length,checks,indexed_span_comparisons:exactSpanChecks,unified_exact_context_line_comparisons:patchRowChecks,unified_hunks:33,protected_python_definitions:protectedPython,protected_js_helpers:protectedJs,parser_prefix:H.identity(prefix),canonical_source_count:11,canonical_source_bytes:sourceBytes,source_literal_spans:sourceSpanChecks,complete_original_selection_count:5,complete_selected_original_bytes:131482,conservative_portable_projection_bytes:portableProjection,artifacts:Object.fromEntries(Object.keys(specs).map(k=>[k,H.identity(input.candidate[k])])),derivation:H.identity(input.derivation),patch:H.identity(input.patch),source_binding:H.identity(input.binding),ready:false,decoder_factory_invocations:0,original_requests:0,native_execution:false,scope:"Static full text/hash preservation and custody/source binding only; no actual original failure member bodies, native-cause conclusion, decoder execution or qualification."};
}
