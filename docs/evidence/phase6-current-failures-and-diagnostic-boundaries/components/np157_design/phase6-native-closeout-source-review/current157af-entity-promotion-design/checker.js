function verifyEntityPromotionDesign(H,raw,input){
"use strict";
const checks=[];const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
function check(name,yes){if(!yes)throw new Error(name);checks.push({name,pass:true});}
for(const[k,id]of Object.entries(input.inputs))check("complete saved input "+k,typeof raw[k]==="string"&&eq(H.identity(raw[k]),id));
const d=JSON.parse(raw.literal),historical=JSON.parse(raw.historical_map),contemporary=JSON.parse(raw.contemporary_map),project=JSON.parse(raw.project_binding);
check("design only and actual source role",d.ready===false&&d.implementation_written===false&&d.source_parent==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5"&&d.observed_checkout==="e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f");
for(const[k,s]of Object.entries(d.source_identities)){
 check("complete declared body "+k,eq(H.identity(raw[k]),s.identity));
 if(s.role==="individual_historical_member"){const m=historical.members.find(x=>x.member===s.path);check("historical member pin "+k,!!m&&m.stored_git_blob===s.identity.git_blob&&m.identity.bytes===s.identity.size_bytes&&m.identity.sha256===s.identity.sha256&&m.individual_historical_size_sha256_matched);}
 if(s.role==="contemporary_regenerated_member"){const m=contemporary.members.find(x=>x.member===s.path);check("contemporary member pin "+k,!!m&&m.stored_git_blob===s.identity.git_blob&&m.identity.bytes===s.identity.size_bytes&&m.identity.sha256===s.identity.sha256&&m.historical_member_identity_claimed===false);}
 if(s.role==="executed_current_project_source"){const m=project.canonical_sources.find(x=>x.path===s.path);check("current project pin "+k,!!m&&m.git_blob===s.identity.git_blob&&m.bytes===s.identity.size_bytes&&m.sha256===s.identity.sha256);}
}
for(const s of d.source_selections){
const whole=raw[s.source_key],ls=whole.split("\n"),t=ls.slice(s.start_line-1,s.end_line).join("\n");
check("complete indexed selection "+s.source_key+":"+s.start_line,t===s.text&&whole.slice(s.start_utf16,s.start_utf16+t.length)===t&&eq(H.identity(t),s.selection_identity));
check("UTF8 offset and source identity "+s.source_key+":"+s.start_line,H.utf8(whole.slice(0,s.start_utf16)).length===s.start_utf8_byte&&eq(H.identity(whole),s.source));
}
const exact=(key,parts,label)=>check(label,parts.every(p=>raw[key].includes(p)));
exact("ChunkMap",["private CompletableFuture<ChunkResult<List<ChunkAccess>>> getChunkRangeFuture(","this.getChunkRangeFuture(p_281455_, 2, p_329942_ -> ChunkStatus.FULL)","ChunkHolder chunkholder = this.getUpdatingChunkIfPresent(l);","if (chunkholder == null)","return UNLOADED_CHUNK_LIST_FUTURE;","list.add(chunkholder.scheduleChunkGenerationTask(chunkstatus, this));","return Util.sequence(list).thenApply"],"exact range source and early absence branch");
check("range two mapper source sites",(raw.ChunkMap.slice(raw.ChunkMap.indexOf("private CompletableFuture<ChunkResult<List<ChunkAccess>>> getChunkRangeFuture"),raw.ChunkMap.indexOf("public ReportedException debugFutures")).match(/p_282923_\.apply\(/g)||[]).length===2);
check("updateFutures exactly two entity future writes",(raw.ChunkHolder.match(/this\.entityTickingChunkFuture\s*=/g)||[]).length===2);
exact("ChunkHolder",["private volatile CompletableFuture<ChunkResult<LevelChunk>> entityTickingChunkFuture","private CompletableFuture<?> pendingFullStateConfirmation","completablefuture.thenRunAsync(() -> p_142999_.onFullChunkStatusChange(this.pos, p_287621_), p_143001_);","this.pendingFullStateConfirmation = completablefuture;","this.scheduleFullChunkPromotion(p_143004_, this.entityTickingChunkFuture, p_143005_, FullChunkStatus.ENTITY_TICKING);"],"exact field and existing delivery-stage source");
check("original confirmation thenRunAsync source site count",(raw.ChunkHolder.match(/\.thenRunAsync\(/g)||[]).length===1);
exact("GenerationChunkHolder",["protected final ChunkPos pos;","public ChunkPos getPos() {\n        return this.pos;"],"held final position metadata needs no holder lookup");
exact("Util",["public static <V> CompletableFuture<List<V>> sequence(List<? extends CompletableFuture<V>> p_137568_)","CompletableFuture.allOf(p_137568_.toArray(new CompletableFuture[0]))","p_137568_.stream().map(CompletableFuture::join).toList()"],"original sequence shape and original internal joins unchanged");
exact("ExistingAsync",["if(!future.isDone())return \"pending_at_read\";","if(future.isCancelled())return \"cancelled_at_read\";","if(future.isCompletedExceptionally())return \"exceptional_at_read\";","return \"completed_normally_at_read\";"],"existing no-get future state pattern");
exact("ExistingReadiness",["row.put(\"visible_holder\", holder(visible));","holder(updating)","row.put(\"entity_ticking_future\", future(holder.getEntityTickingChunkFuture()));"],"exact existing original reference passthrough sites");
exact("GameTestInfo",["private void finish() {","this.done = true;","if (this.timer.isRunning())","this.timer.stop();"],"exact cleanup fallback native body");
exact("Roadside",["if (++readyTicks[0] >= 180)","var position = new ChunkPos(key); level.setChunkForced(position.x, position.z, true);","return chunks.stream().allMatch(key -> level.areEntitiesLoaded(key)"],"original roadside actors and readiness budget source preserved as baseline");
exact("Residence",["boolean withinOriginalBound=++ticks[0]<240;","fixture.level.setChunkForced(x,z,true);forced.add(chunk);","boolean ready=forced.stream().allMatch(chunk->fixture.level.areEntitiesLoaded(chunk.toLong())"],"original residence key/force/guard budget source");
exact("Build",["gameTestServer {","type = 'gameTestServer'","systemProperty 'huntersgates.gameTestFilter', providers.gradleProperty('gameTestFilter').getOrElse('')"],"exact GameTest process property forwarding site");
check("new opt-in absent from unchanged base",!raw.Build.includes("nativeEntityPromotionObservation"));
check("both flags remain root-composed and default off",d.property.default==="false"&&d.property.proposed_line.endsWith(".getOrElse('false')")&&d.property.isolated_arg==="-PnativeEntityPromotionObservation=true");
check("bounded exact current chains",d.bounds.active_scopes===2&&d.bounds.authored_watched_keys_per_scope===64&&d.bounds.current_assigned_chain_per_key===1&&d.bounds.actual_input_futures_per_chain===25&&d.bounds.extra_stage_futures_per_chain===5&&d.bounds.full_terminal_chain_count===1&&d.bounds.unique_future_state_reads_in_one_terminal_chain_maximum===30);
check("bounded output no retained completed histories",d.bounds.output_bytes===32768&&d.bounds.completed_history===0);
check("no new future work/lookup",d.snapshot_rules.new_future_callbacks===0&&d.snapshot_rules.replacement_callbacks===0&&d.snapshot_rules.new_tasks===0&&d.snapshot_rules.new_joins===0&&d.snapshot_rules.new_get_or_getNow===0&&d.snapshot_rules.new_chunk_or_holder_lookups===0);
check("honest future and source limits",d.snapshot_rules.normal_completion_is_not_ChunkResult_success&&d.snapshot_rules.non_atomic&&d.source_limits.historical_archive_recovered===false&&d.source_limits.Util_historical_member_identity_claimed===false&&d.source_limits.installed_native_class_equivalence===false);
return {schema:1,kind:"entity_promotion_passive_design_static_source_proof",checks_passed:checks.length,checks,source_bodies:Object.keys(d.source_identities).length,exact_source_selections:d.source_selections.length,proposed_hook_groups:d.proposed_hooks.length,implementation_written:false,source_approval_pending:true,native_or_original_requests:0,scope:"Pure saved-body/hash/literal/API-design checks. No source patch, JVM, original/ZIP, parser factory, ref, launch or acceptance."};
}
