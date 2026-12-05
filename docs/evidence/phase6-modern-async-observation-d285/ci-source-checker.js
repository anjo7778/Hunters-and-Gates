/* Independent pure V8 source/patch/API preservation checker. No Java, Mixin, future or behavior execution.
Input {manifest,map,derivation,patch,sources:{git_blob:text}, priorHelper, helperDelta, api, priorApi,
primary:{git_blob:text}, historicalMap,currentMap}. G is exact helper28038. */
(function checkModernPassiveSource(x,G){
"use strict";const checks=[];function ok(v,n,d){if(!v)throw Error(n);checks.push({name:n,pass:true,...(d===undefined?{}:{detail:d})});}
const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
function applyIndexed(text,edits,reverse){let s=text;for(const e of reverse?edits.slice().reverse():edits){const from=reverse?e.after:e.before,to=reverse?e.before:e.after;ok(s.slice(e.index,e.index+from.length)===from,"indexed_span_"+checks.length);s=s.slice(0,e.index)+to+s.slice(e.index+from.length);}return s;}
function parsePatch(patch){const lines=patch.split("\n"),out=[];let file=null;for(let i=0;i<lines.length;i++){const f=lines[i].match(/^diff --git a\/(\S+) b\/(\S+)$/);if(f){ok(f[1]===f[2],"patch_same_path_"+out.length);file={path:f[1],hunks:[]};out.push(file);continue;}const h=lines[i].match(/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/);if(!h)continue;ok(!!file,"patch_file_before_hunk");const q={oldStart:+h[1],oldCount:h[2]===undefined?1:+h[2],newStart:+h[3],newCount:h[4]===undefined?1:+h[4],rows:[]};let a=0,b=0;while(a<q.oldCount||b<q.newCount){const line=lines[++i];ok(typeof line==="string"&&[" ","-","+"].includes(line[0]),"patch_row_"+checks.length);q.rows.push(line);if(line[0]!=="+")a++;if(line[0]!=="-")b++;}ok(a===q.oldCount&&b===q.newCount,"patch_hunk_counts_"+checks.length);file.hunks.push(q);}return out;}
function applyPatch(text,file,reverse){const old=text===""?[]:text.slice(0,-1).split("\n");ok(text===""||text.endsWith("\n"),"patch_full_line_file_"+file.path);let pos=0,out=[];for(const h of file.hunks){const begin=(reverse?h.newStart:h.oldStart);const at=begin===0?0:begin-1;ok(at>=pos,"patch_order_"+checks.length);const from=h.rows.filter(v=>v[0]!== (reverse?"-":"+")).map(v=>v.slice(1)),to=h.rows.filter(v=>v[0]!== (reverse?"+":"-")).map(v=>v.slice(1));ok(eq(old.slice(at,at+from.length),from),"patch_exact_context_"+checks.length);out.push(...old.slice(pos,at),...to);pos=at+from.length;}out.push(...old.slice(pos));return out.length?out.join("\n")+"\n":"";}
const m=x.manifest;
ok(m.base_commit==="d285f20293a1d60d08a8604749ab5467f4c59d6c"&&m.base_tree==="86a2c743b6e956c8dd612bd84610eecc2d14b7ae"&&!m.ready&&m.candidate_commit===null,"original_base_and_pending_scope");
ok(m.files.length===12&&m.files.filter(f=>f.action==="replace").length===3&&m.files.filter(f=>f.action==="add").length===9,"exact_twelve_test_only_files");
ok(m.files.every(f=>f.path.startsWith("addon/src/gameTest/")),"no_production_client_build_workflow_source_changes");
const parsed=parsePatch(x.patch);let indexed=0,hunks=0;
for(const f of m.files){
 const before=f.action==="add"?"":x.sources[f.baseline.git_blob],after=x.sources[f.candidate.git_blob];
 ok(typeof before==="string"&&typeof after==="string","complete_file_inputs_"+f.path);
 ok(eq(G.identity(before),f.baseline)&&eq(G.identity(after),f.candidate),"complete_file_hashes_"+f.path);
 const d=x.derivation.files.find(v=>v.path===f.path),q=parsed.find(v=>v.path===f.path);
 ok(!!d&&!!q&&eq(d.baseline,f.baseline)&&eq(d.candidate,f.candidate),"derivation_binding_"+f.path);
 ok(applyIndexed(before,d.edits,false)===after&&applyIndexed(after,d.edits,true)===before,"complete_indexed_roundtrip_"+f.path);
 ok(applyPatch(before,q,false)===after&&applyPatch(after,q,true)===before,"complete_unified_roundtrip_"+f.path);
 indexed+=d.edits.length;hunks+=q.hunks.length;
 const row=x.map.elements.find(v=>v.path===f.path);ok(row&&row.mode==="100644"&&row.type==="blob"&&row.sha===f.candidate.git_blob,"source_map_"+f.path);
}
ok(indexed===22&&hunks===17&&parsed.length===12,"full_22_spans_17_hunks");
const helper=x.sources["59d7a30842d3322d06ce0ea763815a80081d99d2"];
ok(eq(G.identity(x.priorHelper),x.helperDelta.before)&&eq(G.identity(helper),x.helperDelta.after),"five_catch_delta_identities");
ok(x.helperDelta.edits.length===5&&applyIndexed(x.priorHelper,x.helperDelta.edits,false)===helper&&applyIndexed(helper,x.helperDelta.edits,true)===x.priorHelper,"exact_five_counter_only_rebinding");
ok(x.helperDelta.after.size_bytes-x.helperDelta.before.size_bytes===108,"helper_delta_108_bytes");
const sources=m.files.map(f=>({path:f.path,text:x.sources[f.candidate.git_blob]}));
const mixins=sources.filter(f=>f.path.includes("/mixin/")&&f.path.endsWith("Mixin.java"));
const all=mixins.map(f=>f.text).join("\n");
ok((all.match(/original\.call\(/g)||[]).length===9,"nine_original_forward_sites");
ok((all.match(/@WrapMethod\(/g)||[]).length===7&&(all.match(/@WrapOperation\(/g)||[]).length===2,"seven_whole_methods_two_original_operations");
ok((all.match(/finally\{/g)||[]).length===9,"nine_finally_observation_sites");
ok(!/setReturnValue|\.cancel\(|cancellable\s*=\s*true/.test(all),"no_return_or_cancel_override");
for(const call of ["original.call(position,visitor)","original.call(position)","original.call(x,z)","original.call(position,radius)","original.call(future)","original.call()","original.call(states,chunk,value)","original.call(holder)"])ok(all.includes(call),"original_argument_forward_"+call);
ok(!/\b(?:thenApply|thenCompose|thenAccept|whenComplete|handle|supplyAsync|runAsync|completeAsync)\w*\s*\(/.test(helper),"no_new_future_completion_callback");
ok(!/\.(?:join|getNow|complete|completeExceptionally|cancel|obtrudeValue|obtrudeException)\s*\(/.test(helper)&&!/\bnew CompletableFuture/.test(helper),"no_new_future_join_payload_or_mutation");
ok(!/\.(?:getChunk|getChunkNow|getBlockState|getFluidState|setChunkForced|addRegionTicket|removeRegionTicket|pollTask|runAll|tell|execute)\s*\(/.test(helper),"no_native_world_request_ticket_or_task_drive");
ok(helper.includes('MAX_SCOPES=2,MAX_FUTURES=8,MAX_STACK=12')&&helper.includes('Worker[] workers=new Worker[2]'),"explicit_object_retention_bounds");
ok(helper.includes("bytes.length>32768||json.lines().anyMatch(line->line.length()>512)")&&helper.includes("HG_NATIVE_ASYNC_READINESS_UNAVAILABLE"),"whole_record_utf8_and_line_refusal");
ok(helper.includes("if(row!=null&&row.future!=future&&row.joinsActive>0)")&&helper.includes("scope.omissions[call.kind]++"),"active_original_join_not_replaced_omissions_explicit");
ok(helper.includes("if(OLD.get()==call){if(call.previous==null)OLD.remove();else OLD.set(call.previous);}")&&helper.includes("if(matches.isEmpty()&&previous==null)return null"),"nested_old_call_mask_and_finally_restore");
ok(helper.includes("scope.open=false;scope.level=null;scope.helper=null;scope.chunkMap=null;scope.entityManager=null;scope.entityStorage=null;")&&helper.includes("future.future=null;future.owner=null;future.caller=null;")&&helper.includes("worker.owner=null;worker.mailbox=null;worker.latestRunner=null;"),"closed_scope_clears_held_objects");
const signal=x.sources["b2c5790fe3d7250d5582f113ce040fb7e1121d7e"];
ok(signal.includes("if(!NativeAsyncReadinessObservation.signalOperand(asyncObservation[0],true,level.isPositionEntityTicking(vehicle))\n                        ||!NativeAsyncReadinessObservation.signalOperand(asyncObservation[0],false,level.areEntitiesLoaded(position.toLong())))"),"original_OR_operand_order_and_short_circuit");
ok(signal.includes("timeoutTicks=6000")&&signal.includes("if(++readyWait[0]>=4000)")&&signal.includes("level.setChunkForced(position.x,position.z,true);phase[0]=1;"),"original_signal_ticket_and_bounds");
const landmark=x.sources["803a89f0ccf33341666dafa799b0b8ef805581c7"];
ok(landmark.includes("boolean withinOriginalBound = ticks < 2300;")&&landmark.includes("thenExecuteFor(2301, scope::observe)")&&landmark.includes('"huntersgates:empty", 2400, 0, true'),"original_landmark_all_bounds");
ok(eq(x.api.source_selections,x.priorApi.source_selections)&&eq(x.api.original_production_ready,x.priorApi.original_production_ready),"primary_literal_inputs_unchanged_after_error_refinement");
let spans=0;
for(const item of x.api.source_selections){
 const raw=x.primary[item.source.git_blob];ok(typeof raw==="string"&&eq(G.identity(raw),item.source),"primary_complete_source_"+item.class);
 const lines=raw.split("\n");
 for(const s of item.selections){const literal=lines.slice(s.first_line-1,s.last_line).join("\n")+"\n";const start=G.utf8(lines.slice(0,s.first_line-1).join("\n")+(s.first_line>1?"\n":"")).length;
 ok(literal===s.literal&&eq(G.identity(literal),s.identity)&&start===s.utf8_start&&start+G.utf8(literal).length===s.utf8_end,"complete_primary_literal_"+item.class+"_"+s.first_line);spans++;}
 const hist=x.historicalMap.members.find(v=>v.stored_git_blob===item.source.git_blob),cur=x.currentMap.members.find(v=>v.stored_git_blob===item.source.git_blob);
 ok(item.class==="ChunkStorage"?!!cur&&cur.historical_member_identity_claimed===false:!!hist&&hist.individual_historical_size_sha256_matched===true,"provenance_"+item.class);
}
ok(spans===24&&x.api.source_selections.length===11,"eleven_primary_sources_twenty_four_exact_spans");
ok(x.api.historical_container_recovered===false&&x.api.installed_class_equivalence_established===false,"no_archive_or_installed_bytecode_equivalence_claim");
const io=x.primary["58ebd6e97c3369e0bf611c59df95e737ae6ea6ca"];
ok((io.match(/getOrCreateOldDataForRegion\(i, j\)\.join\(\)/g)||[]).length===1&&io.includes("for (int i = chunkpos.getRegionX()")&&io.includes("this.scanChunk(p_223480_, collectfields).join()"),"one_original_region_join_site_inside_native_loop_scan_join_untouched");
const pem=x.primary["dfccad50c90b20bdf41183165cb35688b4fff020"];
ok(pem.includes("private final Long2ObjectMap<PersistentEntitySectionManager.ChunkLoadStatus> chunkLoadStatuses")&&pem.includes("this.chunkLoadStatuses.put(chunkentities.getPos().toLong(), PersistentEntitySectionManager.ChunkLoadStatus.LOADED);"),"declared_map_receiver_and_existing_loaded_put");
return {schema:1,kind:"independent_modern_passive_original_call_static_proof",decision:"CLEAR within static source/call/retention scope",checks,check_count:checks.length,indexed_spans:indexed,unified_hunks:hunks,source_files:12,native_forward_sites:9,exact_primary_spans:spans,java_or_native_executed:false,original_requests:0,installed_mixin_application_verified:false};
})
