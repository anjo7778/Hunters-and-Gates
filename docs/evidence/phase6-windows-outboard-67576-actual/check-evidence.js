function auditOutboardActual(log,bundleText,sourceText,terminalText,custodyText,oldRecords,sourceBodies,currentTree,G){
 const checks=[];const need=(name,pass)=>{checks.push({name,pass:!!pass});if(!pass)throw Error(name);};
 const id=G.identity(log);
 need("whole_original_log_identity",id.git_blob==="c6c77a0848723f812e8c8273ffd7670d41306f97"&&id.size_bytes===603065&&id.sha256==="19b8bdd080b77e17f8f224c221816780027eeded1f5eb8dfeca8817cee911a3a");
 const b=JSON.parse(bundleText),s=JSON.parse(sourceText),t=JSON.parse(terminalText),c=JSON.parse(custodyText),lines=log.split("\n");
 need("same_episode_metadata",b.commit==="67576bde56cdad99d6653fc2a381e1e422b69bcf"&&b.run_id===47468941168&&b.job_id===145512535831&&b.attempt===1);
 need("terminal_metadata_identity",G.identity(terminalText).git_blob==="9d8eb72b9e4ab7e4edb8c7ed8f896da5957e5327");
 need("terminal_commit_parent_tree",t.commit.sha===b.commit&&t.commit.tree.sha===b.tree&&t.commit.parents.length===1&&t.commit.parents[0].sha===b.parent);
 need("terminal_run_failure",t.run.id===b.run_id&&t.run.run_attempt===1&&t.run.head_sha===b.commit&&t.run.event==="push"&&t.run.conclusion==="failure"&&t.run.status==="completed");
 const j=t.jobs.jobs.find(x=>x.id===b.job_id);need("terminal_job_failure",j&&j.conclusion==="failure"&&j.status==="completed");
 need("native_and_strict_npc_failed",j.steps.find(x=>x.number===9)?.conclusion==="failure"&&j.steps.find(x=>x.number===10)?.conclusion==="failure");
 need("other_required_steps_success",[5,6,7,8,11,12,13,14].every(n=>j.steps.find(x=>x.number===n)?.conclusion==="success"));
 need("root_once_only_custody_identity",G.identity(custodyText).git_blob==="0818e43eccd72e0c067e9d4c7f6e1e69c2075d3b");
 need("root_once_only_custody",c.requests===1&&c.maximum===1&&c.no_retry===true&&c.complete_decoded_utf8_saved_before_analysis===true&&c.bom_preserved===true&&c.complete_readback_exact===true);
 const expected=["HG_NPC_CORE_LIVE_TARGET","HG_NPC_CORE_DAMAGE","HG_NPC_CORE_DROP","HG_NPC_CORE_COLLECTION","HG_NPC_PHASE0_TERMINAL"],v={};
 need("five_complete_records",b.records.length===5&&b.records.every((r,i)=>r.marker===expected[i]));
 const normalize=x=>x.replace(/^\uFEFF?(?=\d{4}-\d\d-\d\dT)/,"").replace(/^\d{4}-\d\d-\d\dT[\d:.]+Z /,"").replace(/\r$/,"");
 for(const r of [...b.records,...b.auxiliary_records]){
  const literal=lines.slice(r.first_line-1,r.last_line).join("\n")+"\n";
  need(r.marker+"_literal_full_range",literal===r.literal&&JSON.stringify(G.identity(literal))===JSON.stringify(r.literal_identity));
  const start=G.utf8(lines.slice(0,r.first_line-1).join("\n")+(r.first_line>1?"\n":"")).length;
  need(r.marker+"_byte_offsets",r.start_byte===start&&r.end_byte===start+G.utf8(literal).length);
  const rows=lines.slice(r.first_line-1,r.last_line).map(normalize);
  if(r.marker.startsWith("HG_"))rows[0]=rows[0].slice(rows[0].indexOf(r.marker+" ")+r.marker.length+1);
  const json=rows.join("\n");
  need(r.marker+"_complete_json_reconstruction",json===r.decoded_json&&JSON.stringify(JSON.parse(json))===JSON.stringify(r.value)&&JSON.stringify(G.identity(json))===JSON.stringify(r.decoded_json_identity));
  v[r.marker]=r.value;
 }
 for(const r of b.literal_ranges){const literal=lines.slice(r.first_line-1,r.last_line).join("\n")+"\n";need(r.name+"_exact_literal",literal===r.literal&&G.identity(literal).git_blob===r.identity.git_blob);}
 const d=v.HG_NPC_CORE_DROP,q=v.HG_NPC_CORE_COLLECTION,a=v.HG_NPC_CORE_DAMAGE,l=v.HG_NPC_CORE_LIVE_TARGET,f=v.HG_NPC_PHASE0_TERMINAL;
 need("same_exact_armed_body_and_drop",q.original_body===d.context.body_uuid&&q.original_drop===d.context.drop_uuid&&f.original_body===q.original_body&&f.original_drop===q.original_drop&&a.original_body===q.original_body);
 need("expected_actual_player",d.context.expected_player_uuid==="2971f4c7-e277-4547-b727-9f4dd2c08d80"&&q.expected_party.player===d.context.expected_player_uuid);
 need("actual_original_player_post",d.post.first.player_ref===true&&d.post.first.player_uuid_match===true&&d.post.first.player_uuid===d.context.expected_player_uuid&&d.post.first.player_type==="minecraft:player");
 need("pre3_post1_leave1_no_event_error",d.pre.matched===3&&d.post.matched===1&&d.leave.matched===1&&d.pre.omitted===0&&d.post.omitted===0&&d.leave.omitted===0&&d.errors===0&&d.wrong_thread===0&&d.wrong_world===0);
 need("pre_first_and_latest_only",d.pre.first.seq===1&&d.pre.latest.seq===3&&d.pre.first.drop_tick===8&&d.pre.first.delay===true&&d.pre.latest.drop_tick===10&&d.pre.latest.delay===false);
 need("post_at_tick10_count1_to0",d.post.first.drop_tick===10&&d.post.first.body_tick===2357&&d.post.first.original_count===1&&d.post.first.current_count===0&&!d.post.first.removed&&d.post.first.alive);
 need("leave_at_tick10_discarded",d.leave.first.drop_tick===10&&d.leave.first.body_tick===2357&&d.leave.first.removed&&!d.leave.first.alive&&d.leave.first.reason==="DISCARDED");
 need("actual_callback_order",BigInt(d.pre.latest.nano)<BigInt(d.post.first.nano)&&BigInt(d.post.first.nano)<BigInt(d.leave.first.nano));
 need("actual_playerTouch_discard_stack",d.first_leave_stack.some(x=>x.includes("ItemEntity.playerTouch:387"))&&d.first_leave_stack.some(x=>x.includes("Entity.discard:339"))&&d.first_leave_stack.length===24&&d.stack_more===true);
 need("listener_lifecycle_clean",d.registration_complete&&d.registrations===3&&d.registration_errors===0&&d.cleanup_complete&&d.unregister_attempts===3&&d.unregister_errors===0);
 need("first_escrow_after_item_removed",q.first.body_tick===2360&&q.first.drop_tick===10&&q.first.drop_removed===true&&q.first.drop_alive===false&&d.post.first.body_tick<q.first.body_tick);
 need("all_200_captured_ticks_no_collect",q.native_tick_calls===200&&q.capture_limit===256&&q.uncaptured_calls===0&&q.observation_errors===0&&q.observed_collection_returns===0&&q.observed_collection_true_returns===0);
 need("first_last_filtered_empty_no_lot",[q.first,q.last].every(x=>x["tick.filtered_drop_count"]===0&&x.last_recorded_native_call==="tick.filtered_drop_count"&&x.native_tick_returned_normally&&x.actual_lot_after===false&&x.fixture_lot_after===false));
 need("no_live_target_snapshot",l.captured===false&&l.capture_attempted===false&&Object.keys(l.snapshot).length===0&&l.setter_calls===2001&&l.uncaptured_setters===1967);
 need("actual_damage_calls_recorded",a.combat_calls===3999&&a.native_execute_entries===95&&a.native_execute_returns===95&&a.native_execute_true===95&&a.native_hurt_calls===187&&a.native_hurt_returns===187&&a.native_hurt_true===170&&a.Post_events===170&&a.captured_positive_Post_events===170);
 need("damage_no_capture_omissions_or_god_refusal",a.errors===0&&a.combat_scope_omissions===0&&a.action_omissions===0&&a.hurt_omissions===0&&a.incoming_omissions===0&&a.Post_omissions===0&&a.captured_GodDominion_refusals===0);
 need("phase0_original_bound_unreached_later_paths",f.npc_phase===0&&f.stage_tick===2413&&f.home_game_time_at_failed_bound===6413&&f.elapsed_native_ticks===4000&&f.original_bound_native_ticks===4000&&f.core_pickup_tick===0&&f.waits[0].observations===3999&&f.waits.slice(1).every(x=>x.observations===0));
 const w=v.windows_workshop_qualification;
 need("workshop_exact_scope_pass",w.status==="pass"&&w.release_acceptance===false&&w.source_commit===b.commit&&w.source_tree===b.tree&&w.units.passed===9&&w.native.passed===55&&w.native.expected===55&&w.native.methods.length===55&&new Set(w.native.methods).size===55&&w.native.failed_or_duplicate.length===0);
 for(const x of s.spans){const body=sourceBodies[x.name];need("source_"+x.name+"_"+x.first_line+"_bound",G.identity(body).git_blob===x.source.git_blob&&body.split("\n").slice(x.first_line-1,x.last_line).join("\n")+"\n"===x.literal&&G.identity(x.literal).git_blob===x.literal_identity.git_blob);}
 for(const x of s.current_source_leaves){const actual=currentTree.tree.find(z=>z.path===x.path);need("leaf_"+x.path,actual&&actual.sha===x.sha&&actual.mode===x.mode&&actual.type===x.type);}
 need("native20tick_cadence_preserved",sourceBodies.discovery.includes("hunter.tickCount%20==0")&&q.first.body_tick%20===0&&q.last.body_tick===6340);
 need("removed_original_drop_rejected_by_provenance",sourceBodies.discovery.includes("drop.isRemoved()||!drop.isAlive()"));
 need("unreached_inventory_assertion_after_missing_lot_return",sourceBodies.npc_fixture.indexOf('if(core==null)')<sourceBodies.npc_fixture.indexOf('hunter.player.getInventory().countItem(ArtifactContent.AEGIS_CORE.get())==0'));
 const old={};for(const x of oldRecords)old[x.marker]=x.value;
 need("prior_episode_different_physical_identities",old.HG_NPC_CORE_DROP.context.drop_uuid!==d.context.drop_uuid&&old.HG_NPC_CORE_DROP.context.expected_player_uuid!==d.context.expected_player_uuid);
 need("prior_pickup433_not_current10",old.HG_NPC_CORE_DROP.post.first.drop_tick===433&&d.post.first.drop_tick===10);
 need("prior_one_false_collect_current_none",old.HG_NPC_CORE_COLLECTION.observed_collection_returns===1&&old.HG_NPC_CORE_COLLECTION.observed_collection_true_returns===0&&q.observed_collection_returns===0);
 return {schema:1,kind:"independent_original_67576_complete_episode_proof",inputs:{original_log:id,literal:G.identity(bundleText),source_spans:G.identity(sourceText),terminal:G.identity(terminalText),custody:G.identity(custodyText)},checks,comparison:{prior_original_log:"4bf5adb97ec187c35bedfafcf4d833ba3f1038d7",prior_analysis:"7fd29ac9f19a145285a2a27bd4478fdbe727fd60",current:"c6c77a0848723f812e8c8273ffd7670d41306f97"},scope:"Pure V8 exact text/JSON/hash and observed-record/source checks. No native simulation, original endpoints, inventory delta inference, or transfer of current cause into an earlier episode."};
}
