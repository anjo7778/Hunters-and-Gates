(function checkGeometry(inputs,H){
 const checks=[];function ok(name,condition){if(!condition)throw Error(name);checks.push(name);}
 const literal=JSON.parse(inputs.literal),fw=JSON.parse(inputs.fresh_window),sa=JSON.parse(inputs.supported_approach),m=JSON.parse(inputs.metro1);
 for(const[key,id]of Object.entries(literal.whole_input_identities)){ok("input exists "+key,typeof inputs[key]==="string");ok("whole identity "+key,JSON.stringify(H.identity(inputs[key]))===JSON.stringify(id));}
 for(const s of literal.source_spans){ok("exact span "+s.input+":"+s.start_line,inputs[s.input].slice(s.start_utf16,s.end_utf16)===s.text);ok("span identity "+s.input+":"+s.start_line,H.identity(s.text).git_blob===s.git_blob);}
 const dir=JSON.parse(inputs.service_directory);
 for(const name of ["rail_plan","rail_generation","rail_server","journey_server","adapter","train_dispatch"]){const id=H.identity(inputs[name]);ok("actual ad4 service binding "+name,dir.some(x=>x.type==="file"&&x.sha===id.git_blob&&x.size===id.size_bytes&&x.url.includes("ref=ad4e80d58376cf4ca5306a96729d7fa7132cdb66")));}
 const rb=JSON.parse(inputs.current_reader_binding);ok("current Transit binding",rb.canonical_sources.some(x=>x.git_blob===H.identity(inputs.transit).git_blob&&x.actual_directory_entry.sha===x.git_blob));
 for(const key of ["timetable","planner"]){const b=JSON.parse(inputs.extra_source_binding);const row=b.rows.find(x=>x.occurrences[0].tuple.sha===H.identity(inputs[key]).git_blob);ok("exact root plan tuple "+key,!!row&&row.occurrences.length===2&&row.occurrences.every(x=>x.tuple.mode==="100644"&&x.tuple.type==="blob"&&x.tuple.sha===H.identity(inputs[key]).git_blob));}
 ok("bound root fragment",JSON.parse(inputs.air_source_binding).rows.some(x=>x.occurrences.length===2&&x.occurrences.every(o=>o.tuple.sha===H.identity(inputs.bound).git_blob)));
 const gm=JSON.parse(inputs.geometry_slice_manifest);for(const key of["fresh_window","supported_approach","boarding_decisions"])ok("original untouched slice "+key,gm.slices.some(x=>x.identity.git_blob===H.identity(inputs[key]).git_blob&&x.exact_slice&&x.added_newline===false));
 ok("fresh record count",fw.history.length===4&&fw.events_total===4&&fw.events_omitted===0);
 ok("fresh phases",JSON.stringify(fw.history.map(x=>x.phase))===JSON.stringify(["supported_goal_prepared","actual_crouched_hold","positive_same_vehicle_closure","fresh_same_door_revalidated"]));
 ok("client point ordering",JSON.stringify(fw.history.map(x=>x.client_tick))==="[35104,35106,35118,59049]");
 ok("one exact selected door",fw.history.every(x=>x.native_vehicle==="7438407591825996369"&&x.car===0&&x.native_model==="light_rail_3r_rht"&&JSON.stringify(x.world_target)==="[286.125,85.05,-193]"));
 ok("physical goal/support",fw.history.every(x=>JSON.stringify(x.supported_goal)==="[285.5,85,-191.5]"&&JSON.stringify(x.retained_support_block)==="[285,84,-192]"&&JSON.stringify(x.retained_collision_top)==="[285,84,-192,286,85,-191]"));
 ok("initial held false",fw.history[0].actual_crouched_hold===false&&fw.history[0].positive_closure_observed===false);
 ok("closure observation",fw.history[2].observed_door_multiplier===-1&&fw.history[2].positive_closure_observed===true);
 ok("revalidation held/closed",fw.history[3].actual_crouched_hold===true&&fw.history[3].positive_closure_observed===true);
 ok("six first phases",Object.keys(sa.events).length===6);
 ok("actual start anchor",JSON.stringify(sa.events.selected_door_observed.client_posture.position)==="[290.5,85,-190.5]");
 ok("first ordinary path tick",sa.events.ordinary_path_input_requested.client_posture.client_tick===35051);
 ok("actual airborne lower sample",sa.events.airborne_path_input_requested.client_posture.position[1]<85);
 ok("standing forward follows fresh same door",sa.events.standing_forward_requested.client_posture.client_tick===59051);
 ok("generated both flanks",inputs.rail_generation.includes("for(int flank:new int[]{-1,1})")||/for\s*\(int flank\s*:\s*new int\[\]\s*\{\s*-1\s*,\s*1\s*\}\s*\)/.test(inputs.rail_generation));
 ok("positive anchor formula",inputs.rail_plan.includes("(inside.getZ() != entrance.getZ() ? 3 : 0)")&&inputs.rail_plan.includes("(inside.getX() != entrance.getX() ? 3 : 0)"));
 ok("native route repeat A B A",inputs.rail_server.includes("route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));route.getRoutePlatforms().add(new RoutePlatformData(b.getId()));route.getRoutePlatforms().add(new RoutePlatformData(a.getId()));"));
 ok("two paid directions share link",inputs.rail_server.includes("for(int direction=0;direction<2;direction++)")&&inputs.rail_server.includes("List.of(link.id())"));
 ok("fixture native route from link",inputs.transit.includes('nativeRoute=MtrNativeAdapter.stableId("route/"+route.roadEdges().stream()'));
 ok("actual pose dependency",inputs.transit.includes("var cars=vehicle.getVehicleCarsAndPositions();")&&inputs.transit.includes("int sign=vehicle.getReversed()?-1:1;")&&inputs.transit.includes("Vec3 target=pose.transformForwards(local,Vec3::xRot,Vec3::yRot,Vec3::zRot,Vec3::add);"));
 ok("initial relocation before inJourney",inputs.transit.includes('require(!inJourney,"Fixture cannot relocate a passenger during a journey");')&&inputs.transit.includes("p.teleportTo(p.serverLevel(),viewpoint.x,viewpoint.y,viewpoint.z,0,0);inJourney=true;"));
 ok("height guard retained",inputs.transit.includes("boolean heightLost=mc.player.getY()<anchor.y-.65;"));
 ok("fresh guard retained",inputs.transit.includes("if(!prepared.held||!prepared.closed||!sameRailDoor(prepared.door,selected))return false;"));
 ok("fixed same-door identity",inputs.transit.includes("&&a.box.equals(b.box)&&a.target.equals(b.target)"));
 let rotation=0,residual=0,actives=0;for(const s of m.schedules){const d=s.departures;let gap=d[0]+s.repeat_millis-d.at(-1);for(let i=1;i<d.length;i++)gap=Math.max(gap,d[i]-d[i-1]);ok("actual max gap "+s.siding,gap===s.maximum_gap_millis);rotation+=gap+s.circuit_millis+10050;if(s.active_at_entry){residual=s.circuit_millis+10050;actives++;}}
 const budget=Math.ceil((rotation+residual)/50)*50,last=m.progress.at(-1);
 ok("one active siding",actives===1);ok("rotation exact",rotation===1603464&&m.rotation_millis===rotation);ok("residual exact",residual===603634&&m.residual_millis===residual);ok("budget exact",budget===2207100&&m.budget_millis===budget);ok("fixed deadline",m.deadline_native_millis===m.entry_native_millis+budget);
 ok("progress revalidations",m.progress.length===717&&m.schedule_revalidations===717);
 ok("observed native elapsed",last.native_millis-m.entry_native_millis===1446000&&(last.server_tick-m.entry_server_tick)*50===1446000);
 ok("observed wall elapsed",last.wall_elapsed_millis===1462127);
 ok("remaining bound",m.deadline_native_millis-last.native_millis===761100);
 ok("actual selected authority read",last.riding_native_vehicle===m.boarded_native_vehicle&&m.boarded_native_vehicle==="7438407591825996369");
 ok("freeze normalized schedules",inputs.timetable.includes('frozen.equals(normalized),"Frozen native sidings, schedules, routes or fleet changed during boarding wait"'));
 ok("budget not departure prediction",inputs.bound.includes("It does not advance a clock, reserve a turn, or predict an unadmitted departure."));
 ok("separate same-flank stair connector",inputs.rail_generation.includes("for(int along=12;along<=14;along++)for(int side=3;side<=8;side++){")&&inputs.rail_generation.includes("sideX*side*flank"));
 ok("running deck lower",inputs.rail_generation.includes("column.y()-1,z),Blocks.SMOOTH_STONE")&&inputs.rail_generation.includes("for(int y=column.y();y<=column.y()+6;y++)"));
 ok("planner original slope range",inputs.planner.includes("if(rise>1.01||rise< -1.01)continue;"));
 ok("planner original path cost",inputs.planner.includes("double cost=e.cost+1+Math.abs(rise)*.25;"));
 ok("planner bounds unchanged",inputs.planner.includes("RADIUS=64, MAX_EXPANSIONS=4096")&&inputs.planner.includes("if(path.size()>256)return Optional.empty();"));

 return {schema:1,kind:"ad4_metro_geometry_timetable_static_proof",state:"pass",checks:checks.length,passed:checks,source_spans:literal.source_spans.length,result:{rotation_millis:rotation,residual_millis:residual,budget_millis:budget,actual_native_wait_millis:1446000,last_recorded_wall_elapsed_millis:1462127,remaining_native_budget_millis:761100},limits:["Static source/identity/arithmetic proof only; no native or parser execution.","Does not establish a pre-placement orientation/reversal-to-door-side mapping or authorize any behavior change."]};
})
