function verifyCombined157afCoreReader(input,G){
 const checks=[];function ok(v,label){checks.push({label,pass:!!v});if(!v)throw Error("CORE_READER_STATIC: "+label);}
 function eq(a,b,label){ok(JSON.stringify(a)===JSON.stringify(b),label);}
 function body(sha){const s=input[sha];ok(typeof s==="string","complete input "+sha);const id=G.identity(s);ok(id.git_blob===sha,"Git content hash "+sha);return s;}
 function json(sha){return JSON.parse(body(sha));}
 function py(v,d=0){if(v===null)return"None";if(v===true)return"True";if(v===false)return"False";if(typeof v!=="object")return JSON.stringify(v);if(Array.isArray(v))return"["+v.map(x=>py(x,d+1)).join(", ")+"]";return"{\n"+Object.entries(v).map(([k,x])=>"    ".repeat(d+1)+JSON.stringify(k)+": "+py(x,d+1)).join(",\n")+"\n"+"    ".repeat(d)+"}";}
 function cut(s,a,b){const p=s.indexOf(a),q=s.indexOf(b,p+a.length);ok(p>=0&&q>=0,"bounded source section "+a.slice(0,36));return s.slice(p,q);}
 const ids={
  producer:"1a221de2084376e773840fe7d50c9b54114ea23e",workflow:"c0b53420bb0829a51ba7d4c5e66f13324fd5f305",spec:"ecc9a2e51e8076f6e83304bc716af751c1f4c9b3",decoder:"7309ce3c819fe977de66ed85145d03db801ce701",
  baseProducer:"5d0b4adb18febf61031e665c933e535b796e9692",baseWorkflow:"5110c1bcb868cb27a0ac7a01cab78ea41e6abd74",baseSpec:"04830e6f4f935c6ffd1975f95db5da8e5f5e133a",baseDecoder:"b0095d200902a70c5073fee79535d9f596326a54",
  derivation:"8d18594d74b7a25ae7624286e2eed27c49845be4",patch:"d4ff4fac67618fc65b574231f60a19d065aebfe7",binding:"750c7a6223e48c6f39d36f279cde82e4b1c7eef7",
  metadata:"7332df78d3f10af8ea79795e32c79531918ceacd",terminal:"be3aee81a44fb54290819405bc46929cd66b93dc",failure:"2b6cd4cb183e2e5a0b8ce1efc9961a5dc5e69379",profile:"c78693590908187f398594c365eeb233b9eb4d49"
 };
 const texts=Object.fromEntries(Object.entries(ids).map(([k,id])=>[k,body(id)]));
 const derivation=JSON.parse(texts.derivation),binding=JSON.parse(texts.binding),spec=JSON.parse(texts.spec),oldSpec=JSON.parse(texts.baseSpec),md=JSON.parse(texts.metadata),terminal=JSON.parse(texts.terminal),failure=JSON.parse(texts.failure);
 eq(derivation.artifacts.map(x=>x.key),["producer","workflow","spec","decoder"],"exact four derived artifacts");
 eq(derivation.artifacts.map(x=>x.edits.length),[12,9,1,10],"exact indexed counts");
 let indexed=0;
 for(const a of derivation.artifacts){
  let s=body(a.before.git_blob);eq(G.identity(s),a.before,"full before identity "+a.key);const expected=body(a.after.git_blob);eq(G.identity(expected),a.after,"full after identity "+a.key);
  for(let i=0;i<a.edits.length;i++){const e=a.edits[i];ok(e.index===i+1&&Number.isInteger(e.offset_utf16)&&e.offset_utf16>=0,"sequential indexed offset "+a.key+" "+i);ok(s.slice(e.offset_utf16,e.offset_utf16+e.before.length)===e.before,"complete before span "+a.key+" "+i);s=s.slice(0,e.offset_utf16)+e.after+s.slice(e.offset_utf16+e.before.length);indexed++;}
  ok(s===expected,"whole indexed forward "+a.key);
  for(const e of a.edits.slice().reverse()){ok(s.slice(e.offset_utf16,e.offset_utf16+e.after.length)===e.after,"complete after span "+a.key+" "+e.index);s=s.slice(0,e.offset_utf16)+e.before+s.slice(e.offset_utf16+e.after.length);}
  ok(s===body(a.before.git_blob),"whole indexed reverse "+a.key);
 }
 function parsePatch(raw){
  ok(raw.endsWith("\n"),"patch final LF");const lines=raw.split("\n").slice(0,-1),files=[];let at=0;
  while(at<lines.length){ok(lines[at].startsWith("--- a/"),"patch old path");const old=lines[at++].slice(6);ok(lines[at].startsWith("+++ b/"),"patch new path");const path=lines[at++].slice(6);ok(old===path,"patch path pairing");const hunks=[];
   while(at<lines.length&&!lines[at].startsWith("--- a/")){
    const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[at++]);ok(!!m,"unified hunk header");const h={oldStart:+m[1],oldCount:+m[2],newStart:+m[3],newCount:+m[4],lines:[]};let a=0,b=0;
    while(at<lines.length&&!lines[at].startsWith("@@ ")&&!lines[at].startsWith("--- a/")){const line=lines[at++];ok(/^[ +\-]/.test(line),"unified line tag");h.lines.push(line);if(line[0]!=="+")a++;if(line[0]!=="-")b++;}
    ok(a===h.oldCount&&b===h.newCount,"unified declared complete line counts");hunks.push(h);
   }files.push({path,hunks});
  }return files;
 }
 function applyPatch(source,file,reverse){
  ok(source.endsWith("\n"),"source final LF "+file.path);const rows=source.split("\n").slice(0,-1),out=[];let at=0;
  for(const h of file.hunks){const start=(reverse?h.newStart:h.oldStart)-1;ok(start>=at&&start<=rows.length,"unified ordered offset "+file.path);out.push(...rows.slice(at,start));at=start;
   for(const raw of h.lines){const tag=reverse?(raw[0]==="+"?"-":raw[0]==="-"?"+":" "):raw[0],line=raw.slice(1);if(tag!=="+"){ok(rows[at]===line,"unified exact source line "+file.path+" "+(at+1));at++;}if(tag!=="-")out.push(line);}
  }out.push(...rows.slice(at));return out.join("\n")+"\n";
 }
 const patches=parsePatch(texts.patch);eq(patches.map(x=>x.path),derivation.artifacts.map(x=>x.path),"complete patch file order");
 let hunks=0;for(let i=0;i<patches.length;i++){const p=patches[i],a=derivation.artifacts[i];ok(applyPatch(body(a.before.git_blob),p,false)===body(a.after.git_blob),"whole unified forward "+a.key);ok(applyPatch(body(a.after.git_blob),p,true)===body(a.before.git_blob),"whole unified reverse "+a.key);hunks+=p.hunks.length;}eq(hunks,26,"unified total hunks");
 const fixed={...spec};delete fixed.ready;
 ok(texts.producer.includes("FIXED = "+py(fixed)+"\n\ndef validate_spec"),"whole Python fixed spec embedding");
 const scalar=/      TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/.exec(texts.workflow);ok(!!scalar,"workflow one compact spec scalar");eq(JSON.parse(scalar[1]),spec,"whole workflow spec semantic equality");
 const lineIndent=s=>s.split("\n").slice(0,-1).map(x=>"          "+x).join("\n")+"\n";
 ok(texts.workflow.includes(lineIndent(texts.producer)),"whole producer byte-exact workflow embedding");
 ok(texts.workflow.split(lineIndent(texts.producer)).length===2,"producer embedded exactly once");
 const dspec=JSON.parse(cut(texts.decoder,"const FIXED_SPEC=","\nconst CANONICAL=").slice(17,-1));eq(dspec,spec,"whole paired decoder fixed spec");
 const dcan=JSON.parse(cut(texts.decoder,"const CANONICAL=","\nconst SELECTED=").slice(16,-1)),selected=JSON.parse(cut(texts.decoder,"const SELECTED=","\nconst ORDER=").slice(15,-1));
 eq(selected,binding.selected,"whole fifteen paired selectors");
 eq(selected.length,15,"fixed fifteen paths");ok(new Set(selected.map(x=>x[0])).size===15&&new Set(selected.map(x=>x[1])).size===15,"no selected input/output collisions");
 ok(selected.every(x=>x.length===5&&x[2]>0&&x[2]<=8388608&&x[4].startsWith("utf8_")),"bounded complete text roles");
 ok(!selected.some(x=>x[0]==="source.json"),"no invented root source.json");
 const psel="SELECTED = (\n"+selected.map(x=>"    ("+x.map(v=>JSON.stringify(v)).join(", ")+"),").join("\n")+"\n)";
 ok(texts.producer.includes(psel+"\n\ndef export_frames"),"whole producer selected tuples");
 const pins={};for(const row of binding.canonical_source_rows)pins[row.path]=row.git_blob;
 ok(texts.producer.includes("CANONICAL_SOURCES = "+JSON.stringify(pins,null,4)+"\n\nclass InspectionError"),"whole producer canonical pins");
 eq(Object.keys(pins).length,8,"exact eight source pins");eq(Object.keys(dcan),Object.keys(pins),"decoder source pin order");
 let sourceBytes=0;
 const directories={};for(const[k,v]of Object.entries(binding.metadata_refs.directories)){directories[k]=json(v.git_blob);eq(G.identity(input[v.git_blob]),{size_bytes:v.size_bytes,sha256:v.sha256,git_blob:v.git_blob},"full actual directory metadata identity "+k);ok(Array.isArray(directories[k]),"actual directory array "+k);ok(v.ref===spec.source_commit,"directory immutable merge ref "+k);}
 for(const row of binding.canonical_source_rows){
  const s=body(row.git_blob),id=G.identity(s);sourceBytes+=id.size_bytes;eq(id,{size_bytes:row.size_bytes,sha256:row.sha256,git_blob:row.git_blob},"whole source body "+row.path);
  eq(dcan[row.path],{bytes:id.size_bytes,sha256:id.sha256,git_blob:id.git_blob},"decoder full source identity "+row.path);
  const key=row.path.startsWith(".github/")?"workflow_dir":row.path.startsWith("tools/")?"tools_dir":"addon_dir";const found=directories[key].filter(x=>x.path===row.path);ok(found.length===1,"unique actual source path "+row.path);ok(found[0].type==="file"&&found[0].sha===row.git_blob&&found[0].size===row.size_bytes,"actual path type/size/hash "+row.path);
 }
 eq(sourceBytes,149719,"eight complete source bytes");eq(sourceBytes,binding.canonical_source_complete_bytes,"binding source byte sum");
 for(const s of binding.literal_source_spans){const whole=body(s.source_blob);ok(whole.slice(s.start_utf16,s.end_utf16_exclusive)===s.text,"literal source whole span "+s.label);eq(G.identity(s.text),s.identity,"literal source span hash "+s.label);}
 const commits={};for(const[k,v]of Object.entries(binding.metadata_refs.commits)){commits[k]=json(v.git_blob);eq(G.identity(input[v.git_blob]),{size_bytes:v.size_bytes,sha256:v.sha256,git_blob:v.git_blob},"full immutable commit metadata "+k);ok(commits[k].sha===v.actual_commit,"actual commit identity "+k);}
 ok(commits.head.sha===spec.event_head&&commits.merge.sha===spec.source_commit&&commits.base.sha===spec.base_commit,"head/merge/base source roles");
 ok(commits.head.tree.sha===spec.source_tree&&commits.merge.tree.sha===spec.source_tree,"complete immutable head/merge tree equality");
 eq(commits.merge.parents.map(x=>x.sha),[spec.base_commit,spec.event_head],"actual ordered merge parents");eq(spec.source_parents,[spec.base_commit,spec.event_head],"spec ordered merge parents");
 eq(commits.head.parents.map(x=>x.sha),["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"],"actual head parent");
 ok(spec.ready===false&&spec.schema===1&&spec.repository==="anjo7778/Hunters-and-Gates","pending fixed repository/schema");
 ok(spec.helper_parent===spec.event_head&&spec.helper_branch==="diagnostic/phase6-combined157af-core-originals-20261205","unique helper sole head role");
 ok(spec.source_event==="pull_request"&&spec.source_checkout_role==="pull_request_test_merge"&&spec.run_terminal_required===false,"PR source/shared-run role");
 for(const k of ["schema","repository","base_commit","pull_request","source_event","source_branch","source_workflow","run_attempt","run_terminal_required","job_conclusion","source_checkout_role"])eq(spec[k],oldSpec[k],"preserved role field "+k);
 const ar=md.artifact;
 for(const[k,a]of [["artifact_id","id"],["artifact_name","name"],["artifact_bytes","size_in_bytes"]])eq(spec[k],ar[a],"exact saved artifact "+k);
 ok(ar.digest==="sha256:"+spec.artifact_sha256&&!ar.expired,"saved artifact digest/unexpired");
 ok(ar.workflow_run.id===spec.run_id&&ar.workflow_run.head_sha===spec.event_head&&ar.workflow_run.head_branch===spec.source_branch,"saved artifact source/run");
 const run=terminal.full_run_metadata,job=terminal.full_job_metadata;
 ok(run.id===spec.run_id&&run.head_sha===spec.event_head&&run.event===spec.source_event&&run.run_attempt===spec.run_attempt&&run.path===spec.source_workflow&&run.head_branch===spec.source_branch,"complete saved run role");
 ok(run.pull_requests.some(p=>p.number===spec.pull_request&&p.head.sha===spec.event_head&&p.base.sha===spec.base_commit),"complete saved PR head/base");
 ok(job.id===spec.job_id&&job.run_id===spec.run_id&&job.name===spec.job_name&&job.status==="completed"&&job.conclusion==="failure"&&job.head_sha===spec.event_head&&job.run_attempt===1,"complete terminal failed core job");
 for(const[number,name,outcome]of [[15,"Test native System integration in a disposable game world","success"],[16,"Earn the authentic God discovery in a separate always-fresh native world","success"],[17,"Require exactly one genuine God acquisition and original saved receipts","success"],[18,"Acquire the NPC-first Aegis through its separate always-fresh native world","success"],[19,"Require exactly one genuine NPC acquisition and original custody receipts","success"],[21,"Verify player powers with optional Hunter Society absent","failure"],[22,"Collect scrubbed test evidence","success"]])ok(job.steps.some(x=>x.number===number&&x.name===name&&x.conclusion===outcome),"external saved numbered step "+number);
 ok(failure.run_id===spec.run_id&&failure.job_id===spec.job_id&&failure.head===spec.event_head&&failure.expected_checkout_source===spec.source_commit,"saved unavailable log source binding");
 ok(failure.original_request_count===1&&failure.original_log_available===false&&failure.structured_original_body_absent===true&&failure.budget_state==="SPENT_PERMANENTLY"&&failure.retry_or_alternate_original===false,"permanently spent missing original log");
 ok(failure.error_classification.kind==="tool_error_text_not_a_job_log"&&failure.exact_error_text.size_bytes===114,"tool error explicitly excluded from original log");
 eq(spec.original_full_job_log.retrieval_receipt_blob,ids.failure,"exact unavailable log receipt in spec");
 for(const k of ["git_blob","bytes","sha256"])ok(spec.original_full_job_log[k]===null,"missing native log "+k);
 ok(spec.original_full_job_log.state==="retrieval_failed"&&spec.original_full_job_log.original_request_count===1&&spec.original_full_job_log.endpoint_consumed===true&&spec.original_full_job_log.retry_allowed===false,"fixed consumed unavailable-log semantics");
 const core=JSON.parse(texts.profile).lanes.find(x=>x.key==="core").artifacts.find(x=>x.role==="evidence").bounds;
 eq(core,{zip_bytes_max:134217728,member_bytes_max:33554432,expanded_bytes_max:536870912,members_max:1024},"unchanged exact core final21 archive profile");
 const limitLine='MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 32 << 20, 512 << 20, 1024';
 ok(texts.producer.includes(limitLine)&&texts.baseProducer.includes(limitLine),"whole producer archive limits preserved");
 eq(cut(texts.decoder,"const LIMITS=","\nconst FIXED_SPEC="),cut(texts.baseDecoder,"const LIMITS=","\nconst FIXED_SPEC="),"whole decoder limits preserved");
 function pythonDefs(s){const m=new Map();for(const match of s.matchAll(/^(?:def|class) ([A-Za-z_]\w*)[^\n]*\n/gm)){let at=match.index+match[0].length,end=s.length;for(const line of s.slice(at).split("\n")){if(line.length&&/^\S/.test(line)){end=at;break;}at+=line.length+1;}m.set(match[1],s.slice(match.index,end));}return m;}
 const pa=pythonDefs(texts.producer),pb=pythonDefs(texts.baseProducer),unchanged=["InspectionError","require","unique","invalid_constant","decode","identity","write_json","read_bounded","NoRedirect","api","git","source_proof","download_original","inspect_zip","check_originals","export_frames"];
 for(const name of unchanged)ok(pa.get(name)===pb.get(name)&&pa.has(name),"complete inherited Python definition "+name);
 ok(pa.get("validate_spec").replace("Fixed original combined157af core specification differs","Fixed original native-modern absence specification differs")===pb.get("validate_spec"),"validate_spec only diagnostic message changed");
 const frameStart="function parseHostedLog(",frameEnd=' return {schema:1,kind:"verified_original_failed_';
 const frame=cut(texts.decoder,frameStart,frameEnd),oldFrame=cut(texts.baseDecoder,frameStart,frameEnd);
 ok(frame===oldFrame,"complete parse/control and receipt validation prefix preserved");eq(G.identity(frame).size_bytes,3781,"exact complete prefix byte size");
 function jsSections(s){const ms=[...s.matchAll(/^function ([A-Za-z_]\w*)/gm)];return new Map(ms.map((m,i)=>[m[1],s.slice(m.index,i+1<ms.length?ms[i+1].index:s.indexOf("\nreturn Object.freeze",m.index))]));}
 const ja=jsSections(texts.decoder),jb=jsSections(texts.baseDecoder);
 const unchangedJS=["need","obj","keys","int","same","checkId","rawFrame","validateExpected","headerCheck","selectedBytesFromFrame","originalText"];
 for(const name of unchangedJS)ok(ja.get(name)===jb.get(name)&&ja.has(name),"complete inherited JS function section "+name);
 ok(ja.get("validateReceipt").replace("original_failed_combined157af_core_custody_only","original_failed_native_modern_absence_custody_only").replace("REVIEWED_CORE_ARCHIVE_LIMITS","REVIEWED_NATIVE_MODERN_ARCHIVE_LIMITS")===jb.get("validateReceipt"),"receipt validator only kind/error-label substitutions");
 ok(ja.get("parseHostedLog").replace("verified_original_failed_combined157af_core_transport","verified_original_failed_native_modern_absence_transport")===jb.get("parseHostedLog"),"whole parseHostedLog only result-kind substitution");
 ok(ja.get("originalBytes").replace("verified_original_failed_combined157af_core_transport","verified_original_failed_native_modern_absence_transport")===jb.get("originalBytes"),"whole byte accessor only result-kind substitution");
 ok(ja.get("fail").replace("CORE157AF_FRAME_","MODERN_ABSENCE_FRAME_")===jb.get("fail"),"whole fail helper only diagnostic prefix");
 eq(texts.producer.match(/download_original\(/g)?.length,2,"one original ZIP definition and one main invocation");
 eq(texts.producer.match(/api\("[^"\n]*"/g),texts.baseProducer.match(/api\("[^"\n]*"/g),"all original metadata API call path expressions preserved");
 ok(!texts.producer.includes('"/logs"')&&!texts.producer.includes('"/logs/')&&!texts.workflow.includes("runGameTest")&&!texts.producer.includes("gradlew"),"no original log endpoint/native command introduced");
 ok(texts.producer.includes('subprocess.check_output(["git", *args]')&&texts.producer.includes('timeout=30'),"only preserved bounded source git subprocess");
 for(const fixed of ["timeout-minutes: 15","python-version: '3.12'","persist-credentials: false","fetch-depth: 1","retention-days: 90","if-no-files-found: warn","if: always()","cancel-in-progress: false"])ok(texts.workflow.includes(fixed)&&texts.baseWorkflow.includes(fixed),"preserved wrapper control "+fixed);
 eq(texts.workflow.match(/uses: [^\n]+/g),texts.baseWorkflow.match(/uses: [^\n]+/g),"all pinned setup/checkout/upload actions unchanged");
 ok(texts.workflow.includes("branches: ['"+spec.helper_branch+"']")&&texts.workflow.includes("path: core-original-inspection/"),"exact separate helper plumbing");
 ok(texts.producer.includes('"inspection_complete": True, "native_acceptance_granted": False')&&texts.decoder.includes("native_acceptance_granted:false"),"explicit nonqualification output");
 ok(binding.artifact_zip_allocated===false&&binding.artifact_zip_requests===0,"preparation has no artifact allocation or request");
 return {schema:1,kind:"combined157af_core_original_reader_static_proof",status:"PASS",check_count:checks.length,checks,full_indexed_spans:indexed,full_unified_hunks:hunks,
  full_source_pins:8,full_source_bytes:sourceBytes,complete_selected_originals:15,inherited_python_definitions:unchanged,inherited_js_function_sections:unchangedJS,
  unchanged_parser_prefix:{start:"function parseHostedLog(",end_exclusive:' return {schema:1,kind:"verified_original_failed_',bytes:3781,scope:"Includes receipt parsing and validateReceipt call before the result object."},
  source_roles:{head:spec.event_head,checkout:spec.source_commit,base:spec.base_commit,helper_parent:spec.helper_parent,shared_run_terminal_required:false},
  limits:{zip:134217728,member:33554432,expanded:536870912,members:1024,portable:4194304,selected_max:8388608},
  execution:"Pure text/hash/JSON metadata reconstruction only. No producer, reader factory, hosted-log parser, archive, native, JVM, Gradle, verifier or original endpoint execution.",native_acceptance_granted:false};
}
