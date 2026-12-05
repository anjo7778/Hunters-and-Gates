function composeCp13Supplement(H,I){
 let checks=0;function ok(v,l){checks++;if(!v)throw Error(l);}const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const expected={"hash_utility":{"size_bytes":4917,"sha256":"c7aae0dbca9a5eec876f82ceb8e94e7e8ee71944fe0cc61242c5b9263af55256","git_blob":"28038afa3843be48e4a18ebed257a9790242d5a4"},"base_manifest":{"size_bytes":72440,"sha256":"1b8f8593af719c9378b2dbb962d7f4bbd5857a12d1120b82d5250e4955e60c07","git_blob":"f94694ba3508141ccf314ac00f20ad6b3ac218ec"},"controller_map":{"size_bytes":14368,"sha256":"78e056a914553eb7ab4b96a923f864d19a1b26399e2d7e17976e44f1a81fe3bb","git_blob":"85351574427d0be76df54ee7bb21310279417548"},"native_reader_review_map":{"size_bytes":5922,"sha256":"e537f5548db748ead0bebb53ca9e2b60b87bf2002e2d9eb53fa6d4df17e163ef","git_blob":"e72cdc74dd8b8798c384cca650c9aff3bc918447"},"ci_reader_review_map":{"size_bytes":16211,"sha256":"903bbcd0eb3dbb9dc769e170e6070966ec7a2b164bb717da246de619f673c681","git_blob":"d112368c148374aa829f1d8265fd22bc7acd1026"},"pending_reader_map":{"size_bytes":3943,"sha256":"2f38bb786297e0b590f805f384ca4ab6ef4786d9c622f2e1694e3c4dac53fc51","git_blob":"38e370fdd5a698cdee3f2bfcebc698661ff51114"},"eventual31_map":{"size_bytes":16396,"sha256":"2e9ba0d0bac25041ff929d8ac8f569ab01de03d2f7cf181c1b10dec7511f5443","git_blob":"4985bf85cae64669938b865ab3ea0d1542e22792"},"eventual31_peer":{"size_bytes":15883,"sha256":"70326b941456da286b85940d7e8a63427c0c65a25542ba47eca1a3d80f512fc6","git_blob":"2d438b14cece8da7c38f6844891d8bd84ea6654f"},"release_freshness":{"size_bytes":37186,"sha256":"4372e6e5df49e7b9fa4f5ee20112c6e869e7716a6bf361f9c6fffe547661c8ff","git_blob":"2af260a0dc0b54b3c519cc65e82ccdad13e31866"},"ancestry":{"size_bytes":2645,"sha256":"6e26283bc36e4409b93e5ddb3af8b9db7779d7bb69f7234d21d6a9f5732d12be","git_blob":"2088b714466f1b424cb330f4aeee8e22fdb4e86d"}};for(const[k,id]of Object.entries(expected))ok(eq(H.identity(I[k]),id),"complete input identity "+k);
 const base=JSON.parse(I.base_manifest),controller=JSON.parse(I.controller_map),native=JSON.parse(I.native_reader_review_map),ci=JSON.parse(I.ci_reader_review_map),pending=JSON.parse(I.pending_reader_map),eventual=JSON.parse(I.eventual31_map),eventualPeer=JSON.parse(I.eventual31_peer),fresh=JSON.parse(I.release_freshness),ancestry=JSON.parse(I.ancestry);
 const prefix="docs/evidence/phase6-rail-authority-and-recovered-originals-20261205";
 ok(base.prefix===prefix&&base.files.length===194,"exact initial194 prefix/count");ok(base.ready===false,"base remains unready");
 const files=[...base.files],byPath=new Map(),components=[];
 const safe=p=>typeof p==="string"&&p.startsWith(prefix+"/")&&!p.includes("\\")&&!p.includes(":")&&!/[\x00-\x1f\x7f]/.test(p)&&p.split("/").every(x=>x&&x!=="."&&x!=="..");
 function identity(r){const sha=r.sha??r.git_blob;ok(/^[0-9a-f]{40}$/.test(sha),"Git identity");ok(!r.sha||!r.git_blob||r.sha===r.git_blob,"consistent SHA aliases");ok(Number.isSafeInteger(r.size_bytes)&&r.size_bytes>=0,"full byte count");ok(/^[0-9a-f]{64}$/.test(r.sha256),"full SHA256");ok(!r.mode||r.mode==="100644","ordinary file mode");ok(!r.type||r.type==="blob","blob type");return{sha,size_bytes:r.size_bytes,sha256:r.sha256};}
 for(const r of files){ok(safe(r.path),"safe base path");identity(r);ok(!byPath.has(r.path),"unique base path");byPath.set(r.path,r);}
 function add(path,id,origin){ok(safe(path),"safe addition path");const normalized=identity(id);const row={path,mode:"100644",type:"blob",...normalized,origin};const old=byPath.get(path);if(old){ok(old.mode===row.mode&&old.type===row.type&&old.sha===row.sha&&old.size_bytes===row.size_bytes&&old.sha256===row.sha256,"identical collision");return old.path;}files.push(row);byPath.set(path,row);return path;}
 function artifact(key,path){return add(path,expected[key],{component:"supplement_input",key});}
 const originalBaseMap=artifact("base_manifest",prefix+"/input-maps/initial-checkpoint-manifest.json");
 ok(controller.files.length===34&&controller.count===34,"34 controller payloads");
 let controllerCount=0;
 for(const [i,r]of controller.files.entries()){
  let rel;if(r.path.startsWith("journey-rail-controller-observation/"))rel=r.path.slice("journey-rail-controller-observation/".length);
  else if(r.path.startsWith("docs/evidence/phase6-journey-rail-admission-controller/client-peer/"))rel="client-peer/"+r.path.slice("docs/evidence/phase6-journey-rail-admission-controller/client-peer/".length);
  else throw Error("Unrecognized controller source path");
  add(prefix+"/controller/"+rel,r,{component:"controller",index:i,original_path:r.path});controllerCount++;
 }
 artifact("controller_map",prefix+"/controller/MAP.json");components.push({name:"controller",payloads:controllerCount,map:expected.controller_map});
 const nativePrefix="docs/evidence/phase6-c5526-rail-originals/pre-review/native-producer/";
 ok(native.files.length===13&&native.ready===false&&native.result==="CONDITIONAL_CLEAR","native conditional13");
 for(const[i,r]of native.files.entries()){ok(r.path.startsWith(nativePrefix),"known native peer prefix");add(prefix+"/pending-reader/reviews/native/"+r.path.slice(nativePrefix.length),r,{component:"native_reader_review",index:i,original_path:r.path});}
 artifact("native_reader_review_map",prefix+"/pending-reader/reviews/native/MAP.json");components.push({name:"native_reader_review",payloads:13,map:expected.native_reader_review_map});
 const prepPrefix="docs/evidence/phase6-c5526-rail-originals/preparation/";
 ok(pending.files.length===9&&pending.ready===false&&pending.pending_terminal_binding===true,"pending reader9/unbound");
 for(const[i,r]of pending.files.entries()){ok(r.path.startsWith(prepPrefix),"known reader preparation prefix");add(prefix+"/pending-reader/preparation/"+r.path.slice(prepPrefix.length),r,{component:"pending_reader",index:i,original_path:r.path});}
 artifact("pending_reader_map",prefix+"/pending-reader/preparation/MAP.json");components.push({name:"pending_reader",payloads:9,map:expected.pending_reader_map});
 ok(ci.verdict==="CLEAR_FOR_PENDING_PREPARATION_ONLY"&&ci.final_source_clearance===false&&ci.launch_clearance===false,"CI conditional status");
 const ciReviewPath=artifact("ci_reader_review_map",prefix+"/pending-reader/reviews/ci/REVIEW.json");
 ok(ci.inputs.length===12,"CI12 exact inputs");
 const baselineNames={baseline_producer:"producer.py",baseline_workflow:"workflow.yml",baseline_spec:"spec.json",baseline_decoder:"decoder.js"},ciInputBindings=[];
 for(const r of ci.inputs){
  const id=identity(r);let path;
  if(Object.hasOwn(baselineNames,r.key))path=add(prefix+"/pending-reader/reviews/ci/baseline/"+baselineNames[r.key],r,{component:"ci_reader_review_input",key:r.key});
  else {const matches=files.filter(f=>f.sha===id.sha&&f.size_bytes===id.size_bytes&&f.sha256===id.sha256);ok(matches.length>0,"CI input already declared "+r.key);path=matches.find(f=>f.path.startsWith(prefix+"/pending-reader/preparation/"))?.path??matches[0].path;}
  ciInputBindings.push({key:r.key,path,sha:id.sha,size_bytes:id.size_bytes,sha256:id.sha256});
 }
 ok(ciInputBindings.filter(x=>x.key.startsWith("baseline_")).length===4,"four additional baseline bodies");
 components.push({name:"ci_reader_review",review:expected.ci_reader_review_map,review_path:ciReviewPath,extra_baseline_payloads:4,all12_input_bindings:ciInputBindings});
 artifact("eventual31_map",prefix+"/eventual-composition/source-map.json");artifact("eventual31_peer",prefix+"/eventual-composition/source-map-peer.json");
 ok(eventual.ready===false&&eventual.count===31&&eventual.files.length===31&&eventual.replacements===14&&eventual.additions===17,"eventual31 stays14/17 preparation");
 ok(eventual.canonical_workflows_to_preserve===19&&eventual.diagnostic_workflows_included===0&&eventual.native_acceptance===false,"eventual workflow/acceptance limits");
 ok(eventualPeer.verdict==="CLEAR"&&eventualPeer.ready===false&&eventualPeer.source_changes_requested===false,"eventual peer remains unready");
 ok(eq(eventualPeer.inputs.eventual31,expected.eventual31_map),"eventual peer exact map binding");
 for(const r of eventual.files){identity(r);ok(typeof r.path==="string"&&!r.path.startsWith(".github/workflows/"),"eventual nonworkflow source tuple");}
 components.push({name:"eventual_composition",map:expected.eventual31_map,peer:expected.eventual31_peer,scope:"The two exact preparation records are included. Their31 proposed source tuples are not applied by this evidence-only supplement."});
 artifact("release_freshness",prefix+"/release-readiness/freshness.json");artifact("ancestry",prefix+"/release-readiness/ancestry.json");
 ok(fresh.current_ref_snapshot.head===base.state.canonical_head&&fresh.current_ref_snapshot.test_merge===base.state.canonical_test_merge,"release snapshot matches frozen canonical role");
 ok(fresh.limits.future_acceptance===false&&fresh.limits.native_or_finalizer_execution===false&&fresh.limits.refs_or_launches===false,"freshness is read-only");
 ok(ancestry.canonical_head===base.state.canonical_head&&ancestry.ref_actions===0&&ancestry.native_or_release_result===false&&ancestry.not_a_file_diff_audit===true,"ancestry limits preserved");
 ok(eq(files.slice(0,194),base.files),"all194 original rows structurally identical");
 ok(I.base_manifest.includes('"files":'+JSON.stringify(base.files)),"original row array lexical bytes available");
 const originalRowText=JSON.stringify(base.files).slice(1,-1);
 ok(JSON.stringify(files).startsWith("["+originalRowText+","),"entire194-row lexical sequence preserved");
 const readme=files.filter(f=>f.path===prefix+"/README.md");ok(readme.length===1&&readme[0].sha==="9f939a1df4216b580bc33d4cdc01f8c8d1224fe5","frozen README unchanged");
 ok(files.length===263&&files.length-base.files.length===69,"exact69 payload additions");
 ok(!files.some(f=>f.path===prefix+"/MANIFEST.json"),"MANIFEST remains excluded");
 return {schema:1,kind:"cp13_combined_additive_evidence_manifest_payload",ready:false,prefix,manifest_path:prefix+"/MANIFEST.json",manifest_self_excluded:true,base_manifest:expected.base_manifest,base_manifest_path:originalBaseMap,files,state:base.state,preservation:base.preservation,supplement:{input_identities:expected,components,checks,original_rows_preserved:194,payload_additions:69,payload_files_before_new_verification_artifacts:263,unique_payload_blobs:new Set(files.map(f=>f.sha)).size,payload_bytes_across_paths:files.reduce((n,f)=>n+f.size_bytes,0),original194_row_serialization:H.identity(originalRowText),fresh_terminal_observation:false,claim_scope:"Saved maps and review/metadata receipts only. Source tuples and old source-status snapshots are preserved; no eventual source composition, new terminal outcome, original request, large-tree work, decoder, native runtime, reference or launch is performed."},root_remaining_gate:"Root adds remaining receipts and independently verifies the actual additive checkpoint tree before any CAS. Existing README and frozen state are unchanged."};
}
