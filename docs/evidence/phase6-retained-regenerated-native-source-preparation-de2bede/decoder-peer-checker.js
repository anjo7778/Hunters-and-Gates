(function reviewRegeneratedSourceDecoder(input,H){
 const checks=[];const need=(v,c)=>{if(!v)throw Error(c);checks.push(c);};
 function equal(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((v,i)=>equal(v,b[i]));if(!a||!b||typeof a!=="object"||typeof b!=="object")return false;const x=Object.keys(a).sort(),y=Object.keys(b).sort();return x.length===y.length&&x.every((k,i)=>k===y[i]&&equal(a[k],b[k]));}
 const expected={producer:["568b1c21637ca3ea319f492e4f6cd3403ff7ac39","02c9eb4ea397a80673d20c5cf6a61b611f9ffb4a"],workflow:["e1f70bca8dbd435f8db22729e6c159658930eabd","897e6073db76c21d826c5a942d2450b11d83a638"],spec:["730f621834e2a8598a5a1f21b373c7aa0f91708d","fd87523d7010971ef1dc771439007f1bd2de33de"],decoder:["8cffe282713c9d5134b673eb6bb47999718e2ae9","c24c2f88d22d9ad5fa6cb437e483a0bf0448a9b2"]};
 need(H.blob(input.derivation)==="71694502b72009f7d52b4a9748ec7d197fc0a4b3"&&H.blob(input.patch)==="38c4ab7be8db5585f2c288d5b9127758b5bdfd26","FROZEN_DERIVATION_PATCH");
 const d=JSON.parse(input.derivation),parts=input.patch.split(/(?=^diff --git )/m).filter(x=>x.startsWith("diff --git "));
 need(d.files.length===4&&parts.length===4,"FOUR_ARTIFACTS");
 function patchApply(raw,part,reverse){
  const lines=raw.split("\n");need(lines.pop()==="","SOURCE_TRAILING_NEWLINE");const pl=part.split("\n");let i=0,pos=0,out=[],hunks=0;
  while(i<pl.length){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(pl[i]);if(!m){i++;continue;}
   const start=+(reverse?m[3]:m[1])-1,oc=+(reverse?m[4]:m[2]),nc=+(reverse?m[2]:m[4]);need(start>=pos,"HUNK_ORDER");out.push(...lines.slice(pos,start));pos=start;i++;let old=0,neo=0;
   while(i<pl.length&&!pl[i].startsWith("@@ ")){const l=pl[i++];if(l===""){need(i===pl.length,"PATCH_END");break;}let tag=l[0],v=l.slice(1);if(reverse)tag=tag==="+"?"-":tag==="-"?"+":tag;
    if(![" ","-","+"].includes(tag))throw Error("PATCH_TAG");
    if(tag===" "||tag==="-"){if(lines[pos++]!==v)throw Error("PATCH_LITERAL");old++;}
    if(tag===" "||tag==="+"){out.push(v);neo++;}}
   need(old===oc&&neo===nc,"PATCH_COUNTS");hunks++;
  }out.push(...lines.slice(pos));return{raw:out.join("\n")+"\n",hunks};
 }
 const files=[],spans=[7,11,1,13],hunks=[11,13,1,5];
 for(let j=0;j<d.files.length;j++){
  const f=d.files[j],name=f.name,base=input.bases[name],candidate=input[name];
  need(expected[name]&&H.blob(base)===expected[name][0]&&H.blob(candidate)===expected[name][1],"EXACT_"+name);
  need(equal(H.identity(base),f.baseline)&&equal(H.identity(candidate),f.candidate)&&f.edits.length===spans[j],"IDENTITIES_SPANS_"+name);
  let fw=base;for(const e of f.edits){need(fw.slice(e.index,e.index+e.before.length)===e.before,"INDEXED_FORWARD_"+name);fw=fw.slice(0,e.index)+e.after+fw.slice(e.index+e.before.length);}
  let rv=candidate;for(const e of [...f.edits].reverse()){need(rv.slice(e.index,e.index+e.after.length)===e.after,"INDEXED_REVERSE_"+name);rv=rv.slice(0,e.index)+e.before+rv.slice(e.index+e.after.length);}
  need(fw===candidate&&rv===base,"INDEXED_WHOLE_BOTH_"+name);
  const pf=patchApply(base,parts[j],false),pr=patchApply(candidate,parts[j],true);
  need(pf.raw===candidate&&pr.raw===base&&pf.hunks===hunks[j]&&pr.hunks===hunks[j],"UNIFIED_WHOLE_BOTH_"+name);
  files.push({name,baseline:H.identity(base),candidate:H.identity(candidate),indexed_spans:f.edits.length,unified_hunks:pf.hunks,full_forward_reverse:true});
 }
 function jsBlock(raw,name){const start=raw.indexOf("function "+name+"(");need(start>=0,"JS_BLOCK_"+name);const next=raw.indexOf("\nfunction ",start+1);need(next>start,"JS_BLOCK_END_"+name);return raw.slice(start,next+1);}
 const jsNames=["need","obj","keys","int","same","checkId","rawFrame","validateExpected","memberRow"];
 const preserved=jsNames.map(name=>{const a=jsBlock(input.bases.decoder,name),b=jsBlock(input.decoder,name);need(a===b,"EXACT_JS_"+name);return{name,...H.identity(a)};});
 const framing=s=>s.slice(s.indexOf("function parseHostedLog(log,expected){"),s.indexOf(" return {schema:1,kind:",s.indexOf("function parseHostedLog(log,expected){")));
 const prefix=framing(input.decoder);need(prefix===framing(input.bases.decoder)&&H.utf8(prefix).length===3745,"ENTIRE_STRICT_FRAMING_PREFIX");
 const spec=JSON.parse(input.spec),fixed=JSON.parse(input.decoder.match(/^const FIXED_SPEC=(\{.*\});$/m)[1]);
 need(equal(spec,fixed)&&spec.ready===false,"DECODER_FIXED_SPEC_EXACT");
 const env=input.workflow.match(/^        (\{"schema":1,"ready":false,.*\})$/m);need(env&&equal(JSON.parse(env[1]),spec),"WORKFLOW_SPEC_EXACT");
 const start=input.workflow.indexOf('          """Recover fixed contemporary regenerated source'),end=input.workflow.indexOf("      - name: Retain untouched ZIPs",start);
 need(start>0&&end>start,"EMBEDDED_PRODUCER_BOUNDS");
 const embedded=input.workflow.slice(start,end).split("\n").map(l=>l.startsWith("          ")?l.slice(10):l).join("\n");
 need(embedded===input.producer,"COMPLETE_WORKFLOW_PRODUCER_EMBEDDING");
 function pythonJson(raw){let out="",quoted=false;for(let i=0;i<raw.length;){const c=raw[i];if(quoted){out+=c;i++;if(c==="\\"){out+=raw[i++];}else if(c==='"')quoted=false;continue;}if(c==='"'){quoted=true;out+=c;i++;continue;}let found=false;for(const[a,b]of [["True","true"],["False","false"],["None","null"]])if(raw.startsWith(a,i)&&!/[A-Za-z0-9_]/.test(raw[i-1]||"")&&!/[A-Za-z0-9_]/.test(raw[i+a.length]||"")){out+=b;i+=a.length;found=true;break;}if(!found){out+=c;i++;}}return JSON.parse(out);}
 const fixedStart=input.producer.indexOf("FIXED = "),fixedEnd=input.producer.indexOf("\ndef validate_spec():",fixedStart),producerFixed=pythonJson(input.producer.slice(fixedStart+8,fixedEnd).trim());
 const withoutReady={...spec};delete withoutReady.ready;need(equal(producerFixed,withoutReady),"PRODUCER_FIXED_SPEC_EXACT");
 const canonical=JSON.parse(input.decoder.match(/^const CANONICAL=(\{.*\});$/m)[1]);
 const pyStart=input.producer.indexOf("CANONICAL_SOURCES = "),pyEnd=input.producer.indexOf("\n}\n",pyStart)+2;
 const pyMap=JSON.parse(input.producer.slice(pyStart+20,pyEnd));
 need(Object.keys(canonical).length===5&&equal(Object.keys(canonical),Object.keys(pyMap)),"FIVE_CANONICAL_KEYS");
 const canonicalProof=[];for(const[path,id]of Object.entries(canonical)){const raw=input.canonicalContents[path],actual=H.identity(raw);need(actual.git_blob===id.git_blob&&actual.sha256===id.sha256&&actual.size_bytes===id.bytes&&pyMap[path]===id.git_blob,"CANONICAL_ACTUAL_"+path);canonicalProof.push({path,...actual});}
 need(H.blob(input.priorReceipt)===spec.expected_receipt.git_blob&&H.utf8(input.priorReceipt).length===spec.expected_receipt.bytes&&H.sha256(H.utf8(input.priorReceipt))===spec.expected_receipt.sha256,"SAVED_PRIOR_FULL_RECEIPT");
 const prior=JSON.parse(input.priorReceipt),p=spec.previous_acquisition;
 need(prior.kind===p.inspection_kind&&prior.inspection_complete===true&&prior.native_acceptance_granted===false&&prior.historical_archive_recovered===false&&prior.historical_archive_matched===false&&prior.original_source_recovery_status==="inspection_error","PRIOR_RECEIPT_STATUS");
 need(prior.source===p.source_commit&&prior.source_tree===p.source_tree&&prior.source_parent===p.source_parent&&prior.inspection_commit===spec.source_commit&&prior.fixed_original_spec.artifact_id===p.artifact_id&&prior.original_run_conclusion==="failure"&&prior.original_job_conclusion==="failure","PRIOR_RECEIPT_SOURCE");
 const pickId=x=>({bytes:x.bytes,sha256:x.sha256,git_blob:x.git_blob});
 need(equal(prior.retained_inner_archive,{...pickId(spec.expected_inner_archive),path:spec.expected_inner_archive.path})&&equal(prior.inner_manifest,{...pickId(spec.expected_manifest),output:spec.expected_manifest.path,members:spec.expected_manifest.members,expanded_bytes:spec.expected_manifest.expanded_bytes})&&equal(prior.original_zip,pickId(spec.expected_previous_outer_zip)),"PRIOR_INNER_MANIFEST_AND_PREVIOUS_ZIP");
 need(H.blob(input.metadata)===spec.metadata_binding,"FIXED_METADATA");const m=JSON.parse(input.metadata),a=m.retained_artifact;
 need(m.reader_commit===spec.source_commit&&m.reader_tree===spec.source_tree&&m.reader_parent===spec.source_parent&&m.run===spec.run_id&&m.job===spec.job_id&&m.attempt===spec.run_attempt&&m.conclusion==="success","METADATA_SOURCE_RUN_JOB");
 need(a.id===spec.artifact_id&&a.size_in_bytes===spec.artifact_bytes&&a.name===spec.artifact_name&&a.digest==="sha256:"+spec.artifact_sha256&&a.workflow_run.head_sha===spec.source_commit&&a.workflow_run.id===spec.run_id,"EXACT_NEW_COPY_METADATA");
 need(m.underlying_original_artifact===p.artifact_id&&p.reacquisition_forbidden===true&&equal(m.inner_archive,spec.expected_inner_archive)&&equal(m.whole_manifest,pickId(spec.expected_manifest)),"RETAINED_CUSTODY_CHAIN");
 const contract=JSON.parse(input.contract);need(contract.ready===false&&contract.sole_parent===spec.helper_parent&&contract.branch===spec.helper_branch,"PENDING_CONTRACT");
 for(const k of ["candidate_commit","candidate_tree","reader_run","reader_job"])need(contract[k]===null,"FUTURE_NULL_"+k);
 const selectors=spec.requested_source_members;
 need(selectors.length===12&&new Set(selectors).size===12&&equal(contract.source_scope.selectors,selectors),"EXACT_TWELVE_SELECTORS");
 need(spec.expected_inner_archive.sha256==="7cb48653ca94f9d43eda6f8b3b56d0503815cd07b76a5405f91297fa73f7bfd3"&&spec.historical_archive.sha256==="cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3"&&spec.historical_archive_recovered===false&&spec.historical_member_identity_claimed===false,"CURRENT_NOT_HISTORICAL");
 const required=[
 's.ready===true&&same(s,{...FIXED_SPEC,ready:true})',
 'same(U.identityBytes(logBytes),expected.readerLog)',
 'frame&&same(frame.header.payload,id)&&same(frame.header.original,id)',
 'same(U.identityBytes(rawFrame(frame)),id)',
 'actualRows.length===CURRENT_MEMBERS.length&&actualRows.length===12',
 'same(row.complete_retained_manifest_row,actual)',
 'selectedBytes<=s.limits.selected_source_total',
 'manifestId.bytes>LIMITS.payloadTotal&&!frames.has(MANIFEST_NAME)&&manifestOmission',
 'omissions.size===1',
 'same(observed,expectedNames)&&same([...frames.keys()],expectedNames.filter(x=>!omissions.has(x)))',
 'h.name===MANIFEST_NAME&&h.reason==="aggregate_4MiB_payload_budget"',
 'full_manifest_semantics_replayed:false,hosted_complete_manifest_byte_equality_asserted:true',
 'original_zip_bytes_independently_verified_by_this_parser:false',
 'historical_member_identity_claimed:false',
 'charset_inferred:false',
 'Actual helper terminal metadata, sole source parent and original Actions-log custody are independently bound by the caller.'
 ];
 for(const s of required)need(input.decoder.includes(s),"DECODER_BOUNDARY_"+s.slice(0,48));
 need(!input.decoder.includes("function validateManifest(")&&!input.decoder.includes("strictJson(text,LIMITS.manifestBytes)")&&!input.decoder.includes("manifestFrame"),"NO_MANIFEST_JSON_OR_BYTES_PARSE");
 need(input.producer.includes("manifest_raw == retained_manifest_raw")&&input.producer.includes('len(rows) == pin["members"]')&&input.producer.includes('identity(manifest_raw) == {key: pin[key] for key in ("bytes", "sha256", "git_blob")}'),"HOST_FULL_MANIFEST_EQUALITY_GATE");
 need(input.producer.includes('total <= limits["selected_source_total"]')&&input.producer.includes('<= PORTABLE_TOTAL, "Required receipt and current source exports exceed aggregate budget"'),"HOST_ALL_REQUIRED_SOURCE_BUDGET");
 need(spec.expected_manifest.bytes===5722764&&spec.expected_manifest.bytes>4*1024*1024&&spec.limits.selected_source_total===2*1024*1024,"MANDATORY_MANIFEST_OMISSION_AND_SOURCE_BOUND");
 const requiredMaximum=1024*1024+spec.expected_receipt.bytes+spec.limits.selected_source_total;
 need(requiredMaximum<4*1024*1024,"MANDATORY_FRAME_MAXIMUM_WITHIN_AGGREGATE");
 return{schema:1,kind:"independent_regenerated_source_decoder_pairing_and_preservation_proof",status:"clear",files,preserved_javascript:preserved,complete_framing_prefix:H.identity(prefix),full_workflow_embedding_exact:true,all_fixed_specs_equal:true,canonical_sources:canonicalProof,prior_receipt:H.identity(input.priorReceipt),metadata_binding:H.identity(input.metadata),current_inner_archive:spec.expected_inner_archive,unrecovered_historical_archive:spec.historical_archive,requested_members:selectors,required_complete_frames:14,required_manifest_omissions:1,aggregate_payload_bound:4194304,maximum_required_payload_from_declared_bounds:requiredMaximum,manifest_bytes:5722764,checks_count:checks.length,checks,limits:["Pure source reconstruction and read-through only; decoder factory and parseHostedLog were never invoked.","The 12 members are current regenerated sources; no historical member or installed-bytecode identity is claimed.","Whole manifest/ZIP CRC and hash checks remain reviewed hosted claims; no manifest semantic replay or ZIP acquisition by this decoder.","Root must separately bind actual helper commit, sole parent, terminal run/job and original saved-log custody."]};
})