function checkCombinedGameTestDescriptor(H,I){
 let checks=0;const passed=[];function ok(n,v){checks++;if(!v)throw Error(n);passed.push(n);}
 const expected={base:"d77935f0d686ff0f1598fc3884906e591ee06212",windows:"7e4609bbd2c69f2168d57a42613038d75c277a75",modern:"a3eb0f69db23be0e835abec913ba980749c06288",candidate:"37c2d3769b1c4aaf84cbd14974fd9f57039f778b"},ids={};
 for(const k of Object.keys(expected)){ids[k]=H.identity(I[k]);ok("full "+k+" identity",ids[k].git_blob===expected[k]);}
 const win='\n[[mixins]]\nconfig="huntersgates.game_test.npc_core_damage_observation.mixins.json"\nrequiredMods=["hunter_society", "slrdungeons"]\n',modern='\n[[mixins]]\nconfig="huntersgates.game_test.async_readiness.mixins.json"\n';
 ok("entire1035-byte base",ids.base.size_bytes===1035);
 ok("exact Windows131-byte suffix",I.windows===I.base+win&&H.utf8(win).length===131);
 ok("exact Modern72-byte suffix",I.modern===I.base+modern&&H.utf8(modern).length===72);
 ok("entire combined1238-byte source",I.candidate===I.base+win+modern&&ids.candidate.size_bytes===1238);
 ok("reverse Modern suffix returns exact Windows",I.candidate.slice(0,-modern.length)===I.windows);
 ok("reverse only Windows suffix returns exact Modern",I.candidate.slice(0,I.base.length)+I.candidate.slice(I.base.length+win.length)===I.modern);
 ok("remove both returns exact0dba base",I.candidate.slice(0,I.base.length)===I.base);
 const configs=s=>[...s.matchAll(/^config="([^"]+)"$/gm)].map(m=>m[1]);
 const b=configs(I.base),c=configs(I.candidate);
 ok("all existing registration order exact",JSON.stringify(c.slice(0,b.length))===JSON.stringify(b));
 ok("two unique registrations appended",c.length===b.length+2&&new Set(c).size===c.length&&c.slice(-2)[0]==="huntersgates.game_test.npc_core_damage_observation.mixins.json"&&c.slice(-1)[0]==="huntersgates.game_test.async_readiness.mixins.json");
 ok("no runtime option is set",!I.candidate.includes("JAVA_TOOL_OPTIONS")&&!I.candidate.includes("-Dhuntersgates.")&&!I.candidate.includes("npcCoreDamageObservation=true")&&!I.candidate.includes("nativeAsyncReadinessObservation=true"));
 ok("Windows optional dependency gates exact",win.includes('requiredMods=["hunter_society", "slrdungeons"]'));
 const actual=[];
 for(const [role,which]of [["base_head","base"],["tested_merge","base"],["windows","windows"],["modern","modern"]]){
  const a=I.actual[role];ok("fresh exact actual leaf "+role,a.entry.path==="addon/src/gameTest/resources/META-INF/neoforge.mods.toml"&&a.entry.type==="file"&&a.entry.sha===ids[which].git_blob&&a.entry.size===ids[which].size_bytes);
  actual.push({role,ref:a.ref,entry:{path:a.entry.path,type:a.entry.type,sha:a.entry.sha,size:a.entry.size},api_response_computed_identity:a.response_identity});
 }
 ok("0dba andD285 same tested base",I.actual.base_head.entry.sha===I.actual.tested_merge.entry.sha);
 const rp=JSON.parse(I.rootProof);
 ok("root input/result identities independently confirmed",["baseline","windows","modern","result"].every((k,n)=>JSON.stringify(rp[k])===JSON.stringify(ids[["base","windows","modern","candidate"][n]])));
 ok("root append literals exact",rp.appends.length===2&&rp.appends[0].text===win&&rp.appends[1].text===modern);
 return{schema:1,kind:"independent_combined_gameTest_descriptor_append_only_peer",passed:true,checks,assertions:passed,path:"addon/src/gameTest/resources/META-INF/neoforge.mods.toml",identities:ids,actual_source_leaf_bindings:actual,base_complete_bytes:I.base,exact_appends:[{role:"existing Windows conditional observation registration",bytes:131,text:win},{role:"existing Modern async observation registration",bytes:72,text:modern}],existing_config_count:b.length,combined_config_count:c.length,root_proof:H.identity(I.rootProof),no_ref_runtime_original_or_behavior_change:true,limits:["Preparation-only source composition on0dba/D285 baseline, not an overwrite of current main or an integration commit.","No option/property is enabled by these TOML entries. Existing config/plugin semantics remain their separately reviewed source; combined hosted qualification remains pending.","Fresh narrow leaf identities bind both inherited test sources; no full-tree or original endpoint request occurred."]};
}
