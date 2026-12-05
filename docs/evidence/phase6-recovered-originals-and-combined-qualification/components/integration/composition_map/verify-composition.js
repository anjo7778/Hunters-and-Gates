function verifyCombinedComposition(blobs,H){
"use strict";
const checks=[],check=(v,n)=>{if(!v)throw Error(n);checks.push(n);},eq=(a,b,n)=>check(JSON.stringify(a)===JSON.stringify(b),n);
const ids={binding:"3dae7e752abeef740e6333b92a36416f8b2c6664",inventory:"382f6ebcdedfa7a8c97a341e3290e42818a587af",readme:"d07ca1da561272fb786c2766bec78c99511721ea"};
for(const[k,sha]of Object.entries(ids)){check(typeof blobs[sha]==="string","full "+k);eq(H.blob(blobs[sha]),sha,"full identity "+k);}
const b=JSON.parse(blobs[ids.binding]),i=JSON.parse(blobs[ids.inventory]),named={};
for(const r of b.inputs){const raw=blobs[r.git_blob];check(typeof raw==="string","complete input "+r.name);eq(H.identity(raw),{size_bytes:r.size_bytes,sha256:r.sha256,git_blob:r.git_blob},"input hash "+r.name);named[r.name]=raw;}
const w=JSON.parse(named.windows_eye_map),wi=JSON.parse(named.windows_eye_inventory),m=new Map(JSON.parse(named.modern_initial_map).elements.map(x=>[x.path,{...x}])),f=new Map(JSON.parse(named.ferry_carry_inventory).ferry_source_elements.map(x=>[x.path,{...x}])),j=new Map(JSON.parse(named.journey_movement_map).map(x=>[x.path,{...x}]));
for(const x of JSON.parse(named.modern_owned_map).source_changes)m.set(x.path,{path:x.path,mode:x.mode,type:x.type,sha:x.candidate.git_blob});
for(const x of JSON.parse(named.ferry_clamp_map).elements)f.set(x.path,{path:x.path,mode:x.mode,type:x.type,sha:x.sha});
for(const x of JSON.parse(named.journey_vehicle_map))j.set(x.path,{...x});
const lanes={windows_eye:w.source_elements,modern:[...m.values()],ferry:[...f.values()],journey:[...j.values()]};
eq(Object.fromEntries(Object.entries(lanes).map(([k,v])=>[k,v.length])),{windows_eye:16,modern:13,ferry:4,journey:14},"exact cumulative lane counts");
const union=new Map;for(const[lane,es]of Object.entries(lanes))for(const e of es){check(e.mode==="100644"&&e.type==="blob","source mode/type "+lane+" "+e.path);check(e.path.startsWith("addon/src/"),"source-only path "+e.path);const rows=union.get(e.path)||[];rows.push({lane,...e});union.set(e.path,rows);}
eq(union.size,46,"46 unique source paths");
const conflicts=[...union.entries()].filter(([p,v])=>v.length>1);eq(conflicts.length,1,"single cross-lane conflict");
eq(conflicts[0][0],"addon/src/gameTest/resources/META-INF/neoforge.mods.toml","only gameTest TOML overlap");
const expected=[...union.entries()].map(([path,a])=>({path,mode:"100644",type:"blob",sha:a.length===1?a[0].sha:"37c2d3769b1c4aaf84cbd14974fd9f57039f778b",lanes:a.map(x=>x.lane)})).sort((a,z)=>a.path.localeCompare(z.path));
eq(i.source_elements.map(({path,mode,type,sha,lanes})=>({path,mode,type,sha,lanes})),expected,"complete final chosen tuple union");
eq(i.source_elements.length,46,"inventory source count");
eq(i.source_elements.filter(x=>x.operation==="replace").length,19,"19 replacements");
eq(i.source_elements.filter(x=>x.operation==="add").length,27,"27 additions");
eq(i.source_elements.filter(x=>x.path.startsWith("addon/src/main/")).length,2,"two production paths");
eq(i.source_elements.filter(x=>x.path.startsWith("addon/src/gameTest/")).length,25,"25 gameTest paths");
eq(i.source_elements.filter(x=>x.path.startsWith("addon/src/clientTest/")).length,19,"19 clientTest paths");
eq(w.base_tree,"86a2c743b6e956c8dd612bd84610eecc2d14b7ae","map common baseline tree");
for(const role of ["head","actual_test_merge"]){const r=wi.source_baselines.find(x=>x.role===role);check(!!r,"baseline role "+role);eq(r.tree,w.base_tree,"same baseline tree "+role);}
for(const row of wi.paths){eq(row.baseline_D285_equals_0dba,true,"Windows/Eye same baseline "+row.path);const chosen=i.source_elements.find(x=>x.path===row.path);eq(chosen.baseline_sha,row.baseline_0dba?.git_blob||null,"Windows/Eye original baseline "+row.path);}
eq(b.actual_final_source_path_bindings.length,31,"31 fresh narrow current bindings");
for(const r of b.actual_final_source_path_bindings){
 const chosen=lanes[r.lane].find(x=>x.path===r.path);check(!!chosen,"actual path belongs to lane "+r.path);
 eq(r.final_sha,chosen.sha,"actual lane final SHA "+r.path);eq(r.actual_entry.sha,r.final_sha,"fresh entry SHA "+r.path);eq(r.actual_entry.type,"file","fresh regular source file "+r.path);
 const selected=i.source_elements.find(x=>x.path===r.path);eq(selected.baseline_sha,r.baseline_sha,"shared baseline "+r.path);
 eq(r.operation,r.baseline_sha?"replace":"add","actual baseline operation "+r.path);
}
eq(b.actual_commit_observations[0].commit,"fbb9308de9db38fe532d00929ce31304e0123bad","actual final Ferry commit");eq(b.actual_commit_observations[0].ordered_parents,["f17427ed6250b529999c92a4d1f3759df0da42cc"],"Ferry sole parent");
eq(b.actual_commit_observations[1].commit,"ed600a3db3aa4094b83d755060bef2c96b2bcdf4","actual final Journey commit");eq(b.actual_commit_observations[1].ordered_parents,["286959d27d47b25adcb912190cd5af2ab163de9c"],"Journey sole parent");
const gt=named.base_gametest_toml,wgt=named.windows_gametest_toml,mgt=named.modern_gametest_toml,cgt=named.combined_gametest_toml;
check(wgt.startsWith(gt)&&mgt.startsWith(gt),"entire common gameTest prefix");
eq(H.utf8(gt).length,1035,"gameTest base 1035 bytes");eq(H.utf8(wgt.slice(gt.length)).length,131,"Windows exact suffix 131 bytes");eq(H.utf8(mgt.slice(gt.length)).length,72,"Modern exact suffix 72 bytes");
eq(cgt,gt+wgt.slice(gt.length)+mgt.slice(gt.length),"complete literal concatenation");eq(H.utf8(cgt).length,1238,"combined TOML 1238 bytes");eq(H.blob(cgt),i.conflict_resolution.choice,"reviewed combined TOML choice");
const bc=named.base_client_toml,jc=named.journey_client_toml;check(jc.startsWith(bc),"entire client TOML prefix");eq(H.utf8(bc).length,857,"client base 857 bytes");eq(H.utf8(jc.slice(bc.length)).length,119,"Journey suffix 119 bytes");
check(bc.includes('config="huntersgates.client_test.rail_protocol_observation.mixins.json"\nrequiredMods=["mtr"]'),"inherited rail/MTR registration");
check(jc.includes('config="huntersgates.client_test.journey_movement_observation.mixins.json"\nrequiredMods=["hunter_society"]'),"Journey required-mod registration");
for(const[name,raw]of [["gameTest",cgt],["clientTest",jc]]){const regs=Array.from(raw.matchAll(/^config="([^"]+)"$/gm),x=>x[1]);eq(new Set(regs).size,regs.length,"no duplicate config registration "+name);}
let forward=named.base_world_smoke,reverse=named.journey_world_smoke;
for(const e of b.world_smoke_whole_roundtrip.three_exact_bridges){
 eq(forward.split(e.before).length,2,"unique original WorldSmoke bridge");eq(reverse.split(e.after).length,2,"unique final WorldSmoke bridge");
 forward=forward.replace(e.before,e.after);reverse=reverse.replace(e.after,e.before);
}
eq(forward,named.journey_world_smoke,"complete WorldSmoke forward");eq(reverse,named.base_world_smoke,"complete WorldSmoke reversal");
for(const marker of ["RailPassengerProtocolObservation.currentSnapshot()","RailPassengerProtocolObservation.finishAndSnapshot()",'evidence.put("native_rail_protocol_observation",railProtocol)','serverAction("protect the disposable noncombat ferry observer from mob attacks",observerProtection::begin)'])check(named.base_world_smoke.includes(marker)&&named.journey_world_smoke.includes(marker),"preserved Ferry bridge "+marker);
const configNames=["core_config","damage_config","async_config","journey_config","rail_config"],hooks=[],plugins=[];
for(const name of configNames){const cfg=JSON.parse(named[name]);eq(cfg.required,true,"original required config "+name);eq(cfg.injectors.defaultRequire,1,"original injector requirement "+name);plugins.push(cfg.plugin);for(const short of [...(cfg.mixins||[]),...(cfg.client||[]),...(cfg.server||[])])hooks.push(cfg.package+"."+short);}
eq(hooks.length,25,"25 configured hooks");eq(new Set(hooks).size,25,"no duplicate hook class across affected configs");eq(new Set(plugins).size,4,"four independent plugin classes");
eq(b.configured_class_resolution.length,30,"all plugin and hook references bound");
for(const r of b.configured_class_resolution){check(!!r.resolved_sha,"configured class resolves "+r.class);const selected=i.source_elements.find(x=>x.path===r.path);eq(r.resolved_sha,selected?selected.sha:r.inherited_baseline_sha,"configured class selected/inherited SHA "+r.class);}
for(const[name,text]of [["core_plugin",'Boolean.getBoolean("huntersgates.npcAegisAcquisition")'],["core_plugin",'Boolean.getBoolean("huntersgates.npcCoreTargetAssignments")'],["core_plugin",'Boolean.getBoolean("huntersgates.npcCoreDamageObservation")'],["async_plugin",'Boolean.getBoolean("huntersgates.nativeAsyncReadinessObservation")'],["rail_plugin",'Boolean.getBoolean("huntersgates.ferryProtocolObservation")'],["rail_plugin",'Boolean.getBoolean("huntersgates.railProtocolObservation")'],["rail_plugin",'!"4.1.0-beta.2".equals'],["journey_plugin",'Boolean.getBoolean("huntersgates.journeyMovementChunkObservation")'],["journey_plugin",'"hunter_society".equals(mod.getModId())']])check(named[name].includes(text),"unchanged opt-in literal "+name+" "+text);
eq(i.opt_in_policy.canonical_workflows_changed,false,"canonical workflows unchanged");eq(i.opt_in_policy.diagnostic_launch_workflows_carried,false,"diagnostic launch workflows excluded");eq(i.opt_in_policy.runtime_flags_added_by_inventory,false,"no flag enable");
eq(i.ready,false,"planning not ready");eq(i.outcome_ready,false,"outcome not ready");for(const key of ["commit","tree","ordered_parents","source_peer","tree_peer","qualification"])eq(i.combined_candidate[key],null,"future candidate field null "+key);
eq(i.qualification.fresh_canonical_jobs,21,"fresh canonical 21 required");
eq(i.isolated_outcomes.modern.result,"failure","both Modern failures preserved");eq(i.isolated_outcomes.modern.failures.length,2,"two Modern failure cases");eq(i.isolated_outcomes.modern.cold_signal,"passed","cold pass distinct");eq(i.isolated_outcomes.journey.complete_outcome,null,"no invented Journey result");
eq(blobs[ids.readme],named.existing_closeout_readme+b.readme_append.suffix,"entire historical README plus exact new closeout");
eq(H.identity(b.readme_append.suffix),b.readme_append.suffix_identity,"README suffix identity");
check(b.readme_append.suffix.includes("20261205-combined-source-composition.json"),"README links real inventory");
check(b.readme_append.suffix.includes("all 21 fresh canonical"),"README preserves actual future qualification");
eq(b.closeout_directory.complete_entry_paths.length,b.closeout_directory.complete_entry_count,"complete closeout directory name count");check(!b.closeout_directory.complete_entry_paths.some(x=>x.endsWith("/20261205-combined-source-composition.json")),"proposed inventory absent in complete observed base directory");
return {schema:1,kind:"static_combined_source_composition_audit_proof",passed:true,checks:checks.length,check_names:checks,source_paths:46,replacements:19,additions:27,cross_lane_path_conflicts:1,resolved_by_exact_reviewed_append:1,unresolved_text_merge_conflicts:0,configured_hooks:25,duplicate_hooks:0,readme_prefix_preserved:true,ready:false,outcome_ready:false,limits:["No full candidate tree or recursive tree inspected; this is a narrow composition audit only.","Fresh actual directory entries cover31 Modern/Ferry/Journey paths; Windows/Eye uses its preserved16-source inventory.","No source edit, original endpoint, runtime, reference, workflow change or combined acceptance performed."]};
}
