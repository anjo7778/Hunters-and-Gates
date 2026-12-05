function checkArsenalLifecycleDesign(G,bodies,manifestRaw,proposalRaw,literalRaw){
 const checks=[];const check=(v,n)=>{if(!v)throw Error("ARSENAL_DESIGN:"+n);checks.push(n);};const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const manifest=JSON.parse(manifestRaw);
 for(const [name,identity] of Object.entries(manifest.inputs)){check(typeof bodies[identity.git_blob]==="string","full source present "+name);check(same(G.identity(bodies[identity.git_blob]),identity),"full identity "+name);}
 const proposal=JSON.parse(proposalRaw),literal=JSON.parse(literalRaw),get=name=>bodies[manifest.inputs[name].git_blob];
 check(proposal.status==="DESIGN_ONLY_REQUIRES_ROOT_REVIEW"&&proposal.source_changes===0&&proposal.original_requests===0&&proposal.ref_actions===0&&!proposal.native_execution,"design only no code or runtime action");
 check(proposal.future_source_manifest===null&&proposal.future_candidate===null&&proposal.future_run===null,"future actual identities pending");
 check(literal.selections.length===16,"16 complete exact source selections");
 for(const s of literal.selections){
  const raw=bodies[s.source.git_blob];check(typeof raw==="string","span source available "+s.key);check(same(G.identity(raw),s.source),"span full source hash "+s.key);
  const lines=raw.split("\n"),text=lines.slice(s.start_line-1,s.end_line).join("\n")+(s.end_line<lines.length?"\n":"");
  const prior=lines.slice(0,s.start_line-1).join("\n")+(s.start_line>1?"\n":"");
  check(text===s.text,"span complete literal "+s.key+" "+s.start_line);
  check(G.utf8(prior).length===s.start_utf8_byte&&prior.length===s.start_utf16,"span original byte and UTF16 offset "+s.key+" "+s.start_line);
  check(same(G.identity(text),s.selection_identity),"span hash "+s.key+" "+s.start_line);
 }
 const actual=JSON.parse(get("snapshot"));check(actual.frozen_guard_pass===false&&actual.native_cast_returned===true&&actual.original_postcast_cooldown===false,"actual original cast and failed first operand");
 check(actual.original_payment_operands_evaluated===false&&actual.original_checked_mana===null&&actual.original_checked_cost===null,"actual remaining payment operands unobserved");
 check(actual.actor.health===0&&actual.actor.alive===false&&actual.actor.removed===true&&actual.actor.added_to_level===false&&actual.actor.same_native_uuid_body===false,"actual later held body state only");
 check(actual.completed_outcome_callbacks===8&&actual.original_test_timeout_ticks===25000&&actual.original_outcome_delay_ticks===110&&actual.original_quiet_delay_ticks===590,"actual original outcomes and bounds");
 const fixture=get("fixture");
 check(fixture.includes("h.onEachTick(()->{if(!closed){fixture.player.tick();fixture.player.doTick();}});"),"original tick and doTick exact pair");
 check(fixture.includes("timeoutTicks=25000")&&fixture.includes("later(110,this::verifyOutcome)")&&fixture.includes("later(590,this::next)"),"original delays exact");
 check(fixture.includes("nativeCooldown&&(checkedMana=HunterMana.current(fixture.player))==before-(checkedCost=HunterMana.cost(fixture.player,skill.cost()))"),"original payment short circuit exact");
 check(fixture.includes("finally {h.assertTrue(paid,originalMessage);}"),"original assertion finally exact");
 check(get("formation").includes("for(int i=0;i<61;i++)player.tick();"),"setup ticks predate returned fixture");
 check(get("test_hunters").includes("player.discard();"),"normal cleanup removal exists");
 const entity=get("entity"),common=get("common_hooks"),patch=get("serverplayer_patch");
 check(entity.includes("public final void setRemoved(Entity.RemovalReason p_146876_)"),"source final removal method declaration");
 const pos=entity.indexOf("public final void setRemoved("),end=entity.indexOf("protected void unsetRemoved()",pos),body=entity.slice(pos,end);
 check(body.includes("if (this.removalReason == null)")&&body.indexOf("this.removalReason = p_146876_;")<body.indexOf("this.levelCallback.onRemove(p_146876_);"),"first stored reason precedes native removal callback");
 check(common.includes("public static boolean onLivingDeath(LivingEntity entity, DamageSource src) {\n        return NeoForge.EVENT_BUS.post(new LivingDeathEvent(entity, src)).isCanceled();\n    }"),"actual public death event returns cancellation");
 check(get("living_death_event").includes("implements ICancellableEvent")&&get("living_death_event").includes("public DamageSource getSource()"),"cancelable event with original source accessor");
 check(patch.includes("public void die(DamageSource p_9035_)")&&patch.includes("+        if (net.neoforged.neoforge.common.CommonHooks.onLivingDeath(this, p_9035_)) return;"),"immutable official ServerPlayer method and original hook call");
 check(get("game_test_helper").includes("public final GameTestInfo testInfo;"),"exact held test identity accessible without new lookup");
 const info=get("game_test_info");check(info.includes("private void finish()")&&info.includes("this.done = true;")&&info.includes("public void fail(Throwable p_127623_) {\n        this.error = p_127623_;\n        this.finish();"),"original terminal test lifecycle boundary");
 const version=JSON.parse(get("api_version_binding"));check(version.version.neoforge==="21.1.259"&&version.version.upstream_merge_commit==="3cae64530de368936d4c07497d3f0a25e2f9ffec","release linked immutable upstream version");
 check(proposal.design.record.caps.includes("32 KiB")&&proposal.design.record.caps.includes("512 characters"),"proposed explicit whole record caps");
 check(proposal.design.active_scope.includes("61 setup ticks")&&proposal.design.active_scope.includes("unobserved"),"pre-arm gap explicit");
 check(proposal.source_limits.some(x=>x.includes("installed")),"installed class limit explicit");
 return{schema:1,kind:"arsenal_lifecycle_design_source_only_static_proof",result:"CLEAR_FOR_DESIGN_REVIEW_ONLY",checks:checks.length,passed:checks,complete_inputs:Object.keys(manifest.inputs).length,complete_input_bytes:Object.values(manifest.inputs).reduce((n,x)=>n+x.size_bytes,0),literal_spans:16,code_authored:false,implementation_proven:false,original_or_archive_requests:0,native_or_decoder_execution:false,limitations:["This proves the cited existing source and actual snapshot boundaries, not unimplemented wrapper behavior.","No actual death time/cause or installed-class equivalence follows from the current failed snapshot.","Root design review is required before source implementation; no candidate/ref/runtime is created."]};
}
