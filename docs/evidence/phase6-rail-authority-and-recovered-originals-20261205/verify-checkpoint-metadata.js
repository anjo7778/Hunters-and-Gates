function assembleCheckpointMetadata(input){
 const H=new Function("return (\n"+input.hash_utility+"\n)")();
 const expected={"native":{"size_bytes":14824,"sha256":"0c5c2c103ceaeb7edb6dad1ec689adc65fa714a8edc5b03577801c62f99fbc0b","git_blob":"9fbe0de0e3ed813321ce65e8de16ba004f113573"},"composition":{"size_bytes":4341,"sha256":"732d466c34f4cb6f02162ad7c18a590f66b26cdd7b55808e42913e37149c182e","git_blob":"e22c450fbc2878e556b997e44a0034e097012c18"},"jr205":{"size_bytes":5922,"sha256":"a1d4285f1598203139200030a864e74ad82b0b1e1e71275d1ad2cb8a87d4b183","git_blob":"a043018118b57e429756cfbb8ca366ad71e2f14a"},"core":{"size_bytes":26168,"sha256":"fe0694c80d8b321fa9270281b46838f20cad55d25e612e7776541e0cbc8bcc67","git_blob":"6775e417abc1137b861316a1f4f45093d40817e9"},"modern":{"size_bytes":16197,"sha256":"913e8e377fcacde1c9f344828d5288fde8e6070d63a337b27b3615d803f04e96","git_blob":"0322f65792c753eb476eee0490edc7ca05f52dde"},"registration":{"size_bytes":20863,"sha256":"e107f2b34170d183276465e82051145450ece9bccab89cf464f9d1d6582c3fbd","git_blob":"3b6173879eb1dca7383c8f13bb2404cb9c69bf14"},"launch_readback":{"size_bytes":1317,"sha256":"4e7978ed218e41e69a3a270dd90471ddd0517983c501d834804c60af189c0ccb","git_blob":"023a9a3135eb8ec276d771f32cdfe248bd02d719"},"ready_contract":{"size_bytes":4220,"sha256":"e17b4818d50d9e2838c0fa151170110f59255ce9b4f360a69ab4db790ecc71a6","git_blob":"c6a46d264627c10645fd68af02feeb0c70038ccc"},"custody":{"size_bytes":134375,"sha256":"dc0794921d105f44ee7ad5bd7b5ae21d39aefe9711efd029f358c7a927540f0f","git_blob":"501935c3b7bb85346abc13ed5f8e6c45056305e0"},"core_chunks":{"size_bytes":15905,"sha256":"dae50a93119cb6633002ed2a7a4b905057d5e8ea4fb5d05b39dff93f81e2dc9f","git_blob":"a25432f61f620770acb14109bf370caef578fa71"},"core_preservation":{"size_bytes":4693,"sha256":"095bb2e74afbc3fbbb41a7690c525279ddb2f34a690aca51b3f694284893fc25","git_blob":"e872cdf82288481356384bceb851df26ebc1bebb"},"core_recovery":{"size_bytes":5504,"sha256":"2b1c64d48ebedc9acf77efff420eed66f1784a375e71cb2023f0579ef601776d","git_blob":"45cef46f2b1931bfc6c9a801af18927d4d3a590d"},"modern_recovery":{"size_bytes":20421,"sha256":"96a41dd0e48fb6b92284fcd0d968184cdffe0c11877474cb4e597ced98f22909","git_blob":"3fb2fb2ffaa4a9073bcb8ffaf8c6d4ebf78751fc"},"modern_binary_limit":{"size_bytes":1306,"sha256":"b0789434fb2ce6a7d95fb6097c04ecc3c5747feea2dd6aa5e193234e9fa6681c","git_blob":"4a62fb406e97f7a49adfb230e24f659cfa622672"}};
 const prefix="docs/evidence/phase6-rail-authority-and-recovered-originals-20261205";
 let checks=0;function check(ok,label){checks++;if(!ok)throw Error(label);}
 function eq(a,b,label){check(a===b,label);}
 const data={};
 for(const[key,want]of Object.entries(expected)){const got=H.identity(input[key]);for(const field of["git_blob","sha256","size_bytes"])eq(got[field],want[field],"full metadata "+key+"/"+field);data[key]=JSON.parse(input[key]);}
 const componentNames=["native","composition","jr205","core","modern"],files=[],seen=new Map(),components=[];
 function add(path,id,origin){
  check(path.startsWith(prefix+"/")&&!path.includes("\\")&&!path.split("/").some(s=>s==="."||s==="..")&&!path.includes("\0"),"bounded additive document path");
  check(/^[a-f0-9]{40}$/.test(id.git_blob)&&/^[a-f0-9]{64}$/.test(id.sha256)&&Number.isSafeInteger(id.size_bytes)&&id.size_bytes>=0,"complete source identity");
  const row={path,mode:"100644",type:"blob",sha:id.git_blob,size_bytes:id.size_bytes,sha256:id.sha256,origin};
  const previous=seen.get(path);
  if(previous){for(const key of["sha","sha256","size_bytes","mode","type"])eq(previous[key],row[key],"exact shared path");return;}
  seen.set(path,row);files.push(row);
 }
 function commonPrefix(paths){
  const first=paths[0].split("/");let count=first.length-1;
  for(const path of paths){const parts=path.split("/");let i=0;while(i<count&&first[i]===parts[i])i++;count=Math.min(count,i);}
  return count?first.slice(0,count).join("/")+"/":"";
 }
 for(const component of componentNames){
  const map=data[component],sourceFiles=map.files;check(Array.isArray(sourceFiles),"complete incoming file map "+component);
  const common=commonPrefix(sourceFiles.map(x=>x.path));let bytes=0;
  sourceFiles.forEach((row,index)=>{
   eq(row.mode??"100644","100644","documented payload mode");eq(row.type??"blob","blob","documented payload type");
   const relative=row.path.slice(common.length);check(relative.length>0,"nonempty namespaced path");
   add(prefix+"/"+component+"/"+relative,row,{component,index});bytes+=row.size_bytes;
  });
  const inputMapPath=prefix+"/input-maps/"+component+".json";
  add(inputMapPath,expected[component],{kind:"immutable_input_map",component});
  components.push({name:component,input_map:expected[component],input_map_path:inputMapPath,source_path_prefix_removed:common,source_files:sourceFiles.length,source_mapped_bytes:bytes});
 }
 for(const key of["registration","launch_readback","ready_contract","custody"])
  add(prefix+"/root/"+key+".json",expected[key],{kind:"root_frozen_metadata",key});
 const allInputFiles=componentNames.flatMap(k=>data[k].files);
 const bySha=new Map(allInputFiles.map(x=>[x.git_blob,x]));
 for(const key of["core_chunks","core_preservation","core_recovery","modern_recovery","modern_binary_limit"]){
  const row=bySha.get(expected[key].git_blob);check(!!row,"receipt already included in component map");
  eq(row.size_bytes,expected[key].size_bytes,"receipt exact size");eq(row.sha256,expected[key].sha256,"receipt exact SHA256");
 }
 const chunks=data.core_chunks,core=data.core,log=core.files.find(x=>x.git_blob===chunks.original.git_blob);
 check(!!log,"whole Core log retained by exact saved identity");
 eq(log.size_bytes,9696930,"whole Core log bytes");eq(log.sha256,chunks.original.sha256,"whole Core log exact declared SHA");
 eq(core.whole_large_log_direct_readback,false,"Core map does not claim direct whole readback");
 eq(core.whole_large_log_complete_content_readback,true,"Core map complete content readback");
 eq(chunks.direct_whole_blob_readback_attempted,false,"Core direct fetch not attempted");
 eq(chunks.direct_whole_blob_readback_exact,false,"Core direct whole fetch not claimed");
 eq(chunks.complete_content_readback_exact,true,"Core complete chunk content readback");
 eq(chunks.strict_utf8_decoding_without_replacement,true,"Core strict UTF8 receipt");
 eq(chunks.no_normalization_or_truncation,true,"Core no normalized original");
 eq(chunks.chunk_count,37,"Core 37 chunks");eq(chunks.chunks.length,37,"Core full chunk rows");
 let end=0;
 chunks.chunks.forEach((chunk,index)=>{
  eq(chunk.index,index,"chunk order");eq(chunk.byte_start,end,"contiguous original byte coverage");
  eq(chunk.byte_end_exclusive-chunk.byte_start,chunk.size_bytes,"chunk full length");
  eq(chunk.full_readback,true,"prior full chunk readback receipt");eq(chunk.created,true,"prior chunk creation receipt");
  const saved=bySha.get(chunk.git_blob);check(!!saved,"complete chunk payload in source map");eq(saved.size_bytes,chunk.size_bytes,"chunk map bytes");eq(saved.sha256,chunk.sha256,"chunk map SHA256");end=chunk.byte_end_exclusive;
 });
 eq(end,chunks.original.size_bytes,"whole original fully covered by metadata intervals");
 const cp=data.core_preservation;eq(cp.frames,4,"Core complete frames");eq(cp.portable_omissions,0,"Core no aggregate omission");
 eq(cp.originals.find(x=>x.git_blob===log.git_blob).direct_whole_readback,false,"preservation proof keeps direct distinction");
 const mr=data.modern_recovery;
 eq(mr.frames,10,"Modern ten complete frames");eq(mr.omissions,0,"Modern no aggregate omission");
 eq(mr.all_originals_saved_and_full_readback_before_content_analysis,true,"Modern preservation before content analysis");
 for(const original of mr.originals){eq(original.full_saved_git_readback_exact,true,"Modern direct saved-text readback receipt");eq(original.strict_utf8_roundtrip_exact,true,"Modern strict original text round trip");const row=bySha.get(original.git_blob);check(!!row,"Modern original mapped");eq(row.size_bytes,original.size_bytes,"Modern bytes");eq(row.sha256,original.sha256,"Modern SHA");}
 check(!!bySha.get(mr.complete_transport_envelope.git_blob),"Modern exact binary envelope mapped");
 eq(data.modern_binary_limit.retry_attempted,false,"no retry of failed binary text read");
 eq(data.modern_binary_limit.original_requests,0,"binary saved-copy limitation is not original request");
 eq(data.jr205.all_complete_text_bodies_fetched_or_saved_and_fully_read_back,true,"jr205 inherited complete preservation assertion");
 check(!!bySha.get("63f237eb219c2a8ddf7fd28394be14197a270c58"),"jr205 whole report preserved by saved identity");
 const reg=data.registration,contract=data.ready_contract,custody=data.custody;
 eq(reg.run.id,47535042505,"current diagnostic run");eq(reg.job.id,145720480230,"current diagnostic job");
 eq(reg.run.status,"in_progress","frozen run snapshot");eq(reg.job.status,"in_progress","frozen job snapshot");
 eq(reg.source.commit,"c5526fa75a0f7e34846b0f512a47be13b93b1da6","current diagnostic source");
 eq(reg.original_endpoint_requests,0,"no diagnostic original acquired in registration");
 eq(reg.native_acceptance,false,"registration not native acceptance");
 eq(contract.commit,reg.source.commit,"ready launch contract source");eq(contract.qualifying_run,false,"diagnostic not canonical qualification");
 eq(contract.native_acceptance,false,"contract not acceptance");
 eq(data.launch_readback.expected_sha,reg.source.commit,"exact source launch readback");
 eq(data.launch_readback.exact,true,"actual branch readback receipt");
 eq(custody.current_required21_terminal_counts.success,18,"canonical eighteen successes");
 eq(custody.current_required21_terminal_counts.failure,3,"canonical three failures");
 eq(custody.root_original_job_logs_consumed.length,61,"root frozen consumed log count");
 eq(custody.pending_root_logs.length,1,"root one pending log");eq(custody.pending_root_logs[0],reg.job.id,"only current diagnostic root log pending");
 eq(custody.root_original_artifact_ZIPs_consumed.length,26,"root frozen original ZIP count");
 eq(custody.retained_copy_artifact_ZIPs_consumed.length,4,"root frozen retained copy count");
 const duplicates=new Map();for(const row of files){const group=duplicates.get(row.sha)||[];group.push(row.path);duplicates.set(row.sha,group);}
 return{schema:1,kind:"additive_checkpoint_payload_preparation",prefix,ready:false,tree_creation_performed:false,ref_actions:0,original_requests:0,copy_requests:0,decodes:0,
  components,files,checks,
  validation:{incoming_components:components.length,incoming_payload_rows:components.reduce((n,x)=>n+x.source_files,0),unique_target_paths:files.length,unique_payload_blobs:duplicates.size,retained_same_blob_multiple_paths:[...duplicates.values()].filter(x=>x.length>1).length,payload_bytes_across_paths:files.reduce((n,x)=>n+x.size_bytes,0),path_policy:"Each incoming map has its own namespace. Exact same-path collisions must have identical mode/type/size/SHA identities; distinct namespaced paths may intentionally reference the same immutable blob. Original map bodies preserve every original path and claim."},
  state:{canonical_head:custody.current_integration_head,canonical_test_merge:custody.current_pr_test_merge,canonical_counts:custody.current_required21_terminal_counts,canonical_scope:custody.current_source_qualification_state,
   diagnostic_source:reg.source.commit,diagnostic_tree:reg.source.tree,diagnostic_run:reg.run.id,diagnostic_job:reg.job.id,diagnostic_snapshot_at_utc:reg.at_utc,diagnostic_status:"in_progress",diagnostic_terminal_original_acquired:false,diagnostic_native_acceptance:false,
   root_custody:{logs_consumed:61,logs_pending:1,original_zips_consumed:26,retained_copies_consumed:4,receipt:expected.custody}},
  preservation:{freshly_verified:"Only complete input map and metadata/receipt bodies were fetched and rehashed for this assembly; no large whole original, source payload or log chunk was reread and no decoder ran.",
   core:{whole_original:chunks.original,chunk_manifest:expected.core_chunks,direct_whole_fetch_attempted:false,direct_whole_readback:false,complete_prior_content_readback:true,complete_prior_chunk_readbacks:37,scope:chunks.proof_scope},
   modern:{recovery:expected.modern_recovery,original_frames:10,aggregate_omissions:0,original_text_direct_saved_readbacks:true,binary_transport_envelope:mr.complete_transport_envelope,binary_text_fetch_limitation:expected.modern_binary_limit,scope:"The verified UTF-8 base64 envelope preserves exact binary transport bytes; this is not a direct UTF-8 readback of binary Git blobs. The original native job log remains spent/unavailable."},
   jr205:{map:expected.jr205,report_git_blob:"63f237eb219c2a8ddf7fd28394be14197a270c58",scope:"Full saved report and source-bound analysis remain the earlier failed f205 episode; native authority cause was not established."}},
  limits:"No checkpoint base tree was inspected and no existing-path absence is claimed. Root must add its remaining CI/source-peer/root receipts, choose the actual checkpoint parent, verify additive composition and own any tree/ref/CAS. Frozen diagnostic metadata is not a terminal result; canonical failures remain failures."};
}
