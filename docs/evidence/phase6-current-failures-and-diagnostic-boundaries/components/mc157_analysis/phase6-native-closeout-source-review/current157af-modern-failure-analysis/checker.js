function analyzeCurrentModernFailures(H, raw, manifest) {
  "use strict";
  const checks=[];
  function check(label,pass,detail){if(!pass)throw new Error(label);checks.push({label,pass:true,...(detail===undefined?{}:{detail})});}
  function same(a,b){return JSON.stringify(a)===JSON.stringify(b);}
  for(const [key,expected] of Object.entries(manifest.inputs)){
    check("complete input "+key,typeof raw[key]==="string");
    check("exact input identity "+key,same(H.identity(raw[key]),expected));
  }
  const L=JSON.parse(raw.literal), A=JSON.parse(raw.arsenal), R=JSON.parse(raw.residence), D=JSON.parse(raw.roadside),
    I=JSON.parse(raw.inspection), C=JSON.parse(raw.recovery), P=JSON.parse(raw.project_binding), M=JSON.parse(raw.historical_map);
  check("actual current source roles",L.source_head==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5"&&L.source_checkout==="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f"&&L.native_run===47501304718&&L.native_job===145615714937);
  check("whole actual recovery six frames no omissions",C.frames===6&&C.omissions===0&&C.first_inspection_exact_to_saved_original===true&&C.retained_inner_original_zip_bytes_verified===true);
  check("actual original and retained copy ownership",C.forbidden_original_artifact===15925531482&&C.retained_copy.id===15926916846&&C.retained_copy.requests===1&&C.retained_copy.retry_allowed===false);
  check("current actual recovery has no native acceptance",C.native_acceptance===false);
  for(const k of ["arsenal","residence","roadside"]){
    const id=H.identity(raw[k]), row=L.original_records[k], exported=I.selected_original_exports.find(x=>x.original?.git_blob===id.git_blob);
    check("whole original literal "+k,row.complete_text===raw[k]&&same(row.identity,id));
    check("actual selected member "+k,!!exported&&exported.layer==="inner"&&exported.original.bytes===id.size_bytes&&exported.original.sha256===id.sha256&&exported.retained_through_custody_chain===true);
    check("actual source commit "+k,JSON.parse(raw[k]).source_commit===L.source_checkout);
    check("no capture read-error key "+k,!/"(?:read_error|unavailable)"\s*:/.test(raw[k]));
  }
  const xml=raw.xml,rows=[...xml.matchAll(/<testcase\b[^>]*>/g)].map(m=>{
    const tag=m[0], close=tag.endsWith("/>")?m.index+tag.length:xml.indexOf("</testcase>",m.index)+11;
    if(close<m.index+tag.length)throw new Error("missing testcase close");
    const text=xml.slice(m.index,close),attrs=Object.fromEntries([...tag.matchAll(/([\w:.-]+)="([^"]*)"/g)].map(a=>[a[1],a[2]]));
    return {start:m.index,end:close,text,attrs,failure:/<failure\b/.test(text),skipped:/<skipped\b/.test(text)};
  });
  check("whole generated XML testcase records",rows.length===1111);
  check("whole generated XML unique pairs",new Set(rows.map(x=>x.attrs.classname+"\0"+x.attrs.name)).size===1102);
  check("whole generated XML failure and skip counts",rows.filter(x=>x.failure).length===3&&rows.filter(x=>x.skipped).length===0);
  const expectedNames=["earnedweaponrolesleadtopaidreturningautonomywithoutrankorsystemgrants","nativeroadsiderecoverypreservesonecargobearingvehicleacrosspaymentclosurereloadandcollection","hiddennativesectionskeepcivilianidentitywithoutallocationorchunkcopy"];
  check("exact current three failed tests",same(rows.filter(x=>x.failure).map(x=>x.attrs.name),expectedNames));
  for(const s of L.xml_failure_selections){
    check("complete failed testcase slice "+s.attributes.name,xml.slice(s.start_utf16,s.end_utf16)===s.text&&same(H.identity(s.text),s.selection_identity));
    check("failed testcase UTF8 index "+s.attributes.name,H.utf8(xml.slice(0,s.start_utf16)).length===s.start_utf8_byte);
  }
  check("actual original cast guard operands",A.frozen_guard_pass===false&&A.native_cast_returned===true&&A.original_postcast_cooldown===false&&A.original_payment_operands_evaluated===false&&A.original_checked_mana===null&&A.original_checked_cost===null);
  check("actual local outcome callback count and native time",A.completed_outcome_callbacks===8&&A.game_test_tick===5600&&A.game_time===22290&&A.server_tick===22290);
  check("actual original Arsenal bounds",A.original_test_timeout_ticks===25000&&A.original_outcome_delay_ticks===110&&A.original_quiet_delay_ticks===590);
  check("actual later actor state only",A.actor.removed===true&&A.actor.alive===false&&A.actor.added_to_level===false&&A.actor.health===0&&A.actor.same_native_uuid_body===false&&A.actor.tick_count===5089);
  check("actual later fresh witness",A.witness.tick_count===0&&A.witness.removed===false&&A.witness.alive===true&&A.witness.added_to_level===true&&A.witness.same_native_uuid_body===true&&A.witness.health===1000);
  function counts(r,field,holder=false){const a=r.watched_chunks.map(x=>String(holder?x.visible_holder[field]:x[field]));return Object.fromEntries([...new Set(a)].map(v=>[v,a.filter(x=>x===v).length]));}
  function summarize(r){const q={};for(const f of ["entity_manager_load_status","entity_manager_visibility","entities_loaded","position_entity_ticking","entity_storage_empty_chunk_cache"])q[f]=counts(r,f);for(const f of ["full_future","ticking_future","entity_ticking_future"])q[f]=counts(r,f,true);return q;}
  for(const [key,r,n,bound,tick] of [["roadside",D,19,180,179],["residence",R,16,240,239]]){
    check(key+" whole watched chunk and actor scope",r.watched_chunk_count===n&&r.watched_chunks.length===n&&r.omitted_watched_chunks===0&&r.omitted_held_actors===0);
    check(key+" original failed readiness bound",r.original_readiness_result===false&&r.original_bound_already_failed===true&&r.original_observation_bound===bound&&r.failed_readiness_observations===bound&&r.game_test_tick===tick);
    check(key+" later snapshot and original cap labels",r.snapshot_reads_are_not_atomic===true&&r.chunk_limit===64&&r.queue_scan_limit===256&&r.ticket_limit_per_chunk===8);
    check(key+" empty completed-load inbox",r.completed_load_inbox.entries_scanned===0&&r.completed_load_inbox.more_entries_at_scan_end===false&&r.completed_load_inbox.watched_keys_in_scanned_entries.length===0);
    check(key+" shared IO metadata, not per-chunk progress",r.native_entity_storage.pending_write_count===0&&r.native_entity_storage.io_mailbox.status_bits===0&&r.native_entity_storage.io_mailbox.queued_tasks===0&&r.native_entity_storage.deserializer_mailbox.status_bits===0&&r.native_entity_storage.deserializer_mailbox.queued_tasks_scanned===0);
    check(key+" every actual holder and original forced ticket",r.watched_chunks.every(x=>x.visible_holder.present&&x.updating_holder.same_as_visible&&same(x.visible_holder,x.updating_holder.state)&&x.visible_holder.ticket_level===31&&x.visible_holder.queue_level===31&&x.existing_tickets.truncated===false&&x.existing_tickets.first.some(t=>t.type==="forced"&&t.level===31)));
    check(key+" every own FULL success and desired ENTITY status",r.watched_chunks.every(x=>x.visible_holder.full_future==="completed_success"&&x.visible_holder.ticket_target_full_status==="ENTITY_TICKING"&&x.visible_holder.latest_completed_generation_status==="minecraft:full"&&x.visible_holder.persisted_status==="minecraft:full"));
    check(key+" every distance range true with no pending unload",r.watched_chunks.every(x=>x.distance_manager_entity_ticking_range===true&&x.entity_unload_pending===false));
    check(key+" exact literal summary",same(summarize(r),L.observed_counts[key]));
  }
  check("roadside all nineteen FRESH HIDDEN",D.watched_chunks.every(x=>x.entity_manager_load_status==="FRESH"&&x.entity_manager_visibility==="HIDDEN"&&!x.entities_loaded&&!x.position_entity_ticking&&x.entity_storage_empty_chunk_cache===true&&x.visible_holder.entity_ticking_future==="pending"));
  check("roadside block promotion future counts",D.watched_chunks.filter(x=>x.visible_holder.ticking_future==="completed_success").length===18&&D.watched_chunks.filter(x=>x.visible_holder.ticking_future==="pending").length===1);
  check("residence actual load-state counts",R.watched_chunks.filter(x=>x.entity_manager_load_status==="FRESH").length===10&&R.watched_chunks.filter(x=>x.entity_manager_load_status==="LOADED").length===6);
  check("residence actual visibility counts",R.watched_chunks.filter(x=>x.entity_manager_visibility==="HIDDEN").length===10&&R.watched_chunks.filter(x=>x.entity_manager_visibility==="TRACKED").length===4&&R.watched_chunks.filter(x=>x.entity_manager_visibility==="TICKING").length===2);
  check("residence actual promotion future counts",R.watched_chunks.filter(x=>x.visible_holder.entity_ticking_future==="completed_success").length===2&&R.watched_chunks.filter(x=>x.visible_holder.entity_ticking_future==="pending").length===14&&R.watched_chunks.filter(x=>x.visible_holder.ticking_future==="pending").length===3);
  check("no watched PENDING entity-load status in either snapshot",[...D.watched_chunks,...R.watched_chunks].every(x=>x.entity_manager_load_status!=="PENDING"));
  check("actual capture intervals distinct from readiness wait",D.capture_nanos===4716587&&R.capture_nanos===1046106&&D.native_game_time===256028&&R.native_game_time===283729);
  check("project source role current head and merge",P.source_role.current_native_source_head===L.source_head&&P.source_role.current_native_checkout===L.source_checkout);
  const paths=[...new Set(L.source_selections.map(s=>s.path))];
  for(const path of paths){
    const whole=raw["source:"+path], id=H.identity(whole);
    if(path.startsWith("net/")){
      const row=M.members.find(m=>m.member===path);
      check("individual historical source identity "+path,!!row&&row.individual_historical_size_sha256_matched===true&&row.strict_utf8_verified===true&&row.full_git_readback_exact===true&&row.stored_git_blob===id.git_blob&&row.identity.bytes===id.size_bytes&&row.identity.sha256===id.sha256);
    }else{
      const row=P.canonical_sources.find(x=>x.path===path);
      check("actual current source binding "+path,!!row&&row.git_blob===id.git_blob&&row.bytes===id.size_bytes&&row.sha256===id.sha256&&row.actual_custody_source_tuple.sha===id.git_blob);
    }
  }
  for(const s of L.source_selections){
    const whole=raw["source:"+s.path],lines=whole.split("\n"),slice=lines.slice(s.start_line-1,s.end_line).join("\n");
    check("literal source lines "+s.path+":"+s.start_line,slice===s.text&&whole.slice(s.start_utf16,s.start_utf16+s.text.length)===s.text);
    check("literal source identity/index "+s.path+":"+s.start_line,same(H.identity(slice),s.selection_identity)&&H.utf8(whole.slice(0,s.start_utf16)).length===s.start_utf8_byte&&same(H.identity(whole),s.source));
  }
  function contains(path,parts,label){check(label,parts.every(t=>raw["source:"+path].includes(t)));}
  const ch="net/minecraft/server/level/ChunkHolder.java",cm="net/minecraft/server/level/ChunkMap.java",pm="net/minecraft/world/level/entity/PersistentEntitySectionManager.java",sl="net/minecraft/server/level/ServerLevel.java",es="net/minecraft/world/level/chunk/storage/EntityStorage.java";
  contains(ch,["this.pendingFullStateConfirmation.cancel(false);","this.entityTickingChunkFuture = p_143004_.prepareEntityTickingChunk(this);","this.scheduleFullChunkPromotion(p_143004_, this.entityTickingChunkFuture, p_143005_, FullChunkStatus.ENTITY_TICKING);","p_143000_.thenAccept(p_329909_ -> p_329909_.ifSuccess(p_200424_ -> completablefuture.complete(null)));"],"source exact confirmation and ENTITY future relation");
  contains(cm,["this.getChunkRangeFuture(p_281455_, 2, p_329942_ -> ChunkStatus.FULL)","for (int i = -p_282030_; i <= p_282030_; i++)","for (int j = -p_282030_; j <= p_282030_; j++)","list.add(chunkholder.scheduleChunkGenerationTask(chunkstatus, this));","return Util.sequence(list).thenApply","this.mainThreadExecutor);"],"source original 25-input FULL range and asynchronous continuation");
  contains(pm,["this.chunkLoadStatuses.defaultReturnValue(PersistentEntitySectionManager.ChunkLoadStatus.FRESH);","this.chunkVisibility.defaultReturnValue(Visibility.HIDDEN);","this.chunkLoadStatuses.put(p_157563_, PersistentEntitySectionManager.ChunkLoadStatus.PENDING);","this.permanentStorage.loadEntities(chunkpos).thenAccept(this.loadingInbox::add)","this.chunkLoadStatuses.put(chunkentities.getPos().toLong(), PersistentEntitySectionManager.ChunkLoadStatus.LOADED);","this.chunkLoadStatuses.remove(p_157569_);"],"source load admission, completion and unload-reset semantics");
  contains(sl,["this.entityManager::updateChunkStatus","return this.entityManager.areEntitiesLoaded(p_143320_);","return this.entityManager.canPositionTick(p_143341_) && this.chunkSource.chunkMap.getDistanceManager().inEntityTickingRange(ChunkPos.asLong(p_143341_));"],"source exact two fixture predicates and listener wiring");
  contains(es,["if (this.emptyChunks.contains(p_156551_.toLong()))","return CompletableFuture.completedFuture(emptyChunk(p_156551_));","CompletableFuture<Optional<CompoundTag>> completablefuture = this.simpleRegionStorage.read(p_156551_);"],"source cached-empty storage is separate from manager status");
  check("source availability limitation",M.historical_archive_recovered===false&&L.native_source_availability.whole_historical_archive_recovered===false&&L.native_source_availability.installed_native_class_equivalence_claimed===false);
  return {schema:1,kind:"current157af_modern_failure_literal_and_native_promotion_static_proof",checks_passed:checks.length,checks,source_count:paths.length,source_selection_count:L.source_selections.length,whole_original_json_bytes:H.utf8(raw.arsenal).length+H.utf8(raw.residence).length+H.utf8(raw.roadside).length,xml_summary:{records:rows.length,unique_class_name_pairs:1102,failures:3,skipped:0},observed_counts:{roadside:summarize(D),residence:summarize(R)},decision:{behavior_fix_supported:false,readiness_boundary:"pending original entity-ticking promotion; exact aggregate input/continuation/confirmation not observed",arsenal_boundary:"original cast true and immediate cooldown false; later dead/removed actor does not time or explain refusal"},execution_scope:"Pure text/hash/JSON/static source checks only. No JVM, native run, original or ZIP request, decoder factory, ref or source edit."};
}
