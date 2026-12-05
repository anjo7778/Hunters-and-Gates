(function verifyJourney286(H,raw,evidence,sourceProof,sources){
  const checks=[];const ck=(name,ok)=>{if(!ok)throw Error(name);checks.push(name);};
  ck("exact_saved_original",H.blob(raw)==="865326ece447969faee1ac0250bf1d2be59363a2");
  const ls=raw.match(/[^\n]*\n|[^\n]+$/g)||[],o=[0];for(const s of ls)o.push(o[o.length-1]+H.utf8(s).length);
  ck("complete_original_lines",ls.length===3382&&o[o.length-1]===650253);
  const verify=(x,one)=>{const a=one?x.line:x.line_start,b=one?x.line:x.line_end;ck("line_bounds_"+a+"_"+b,a>=1&&b<=ls.length&&a<=b);ck("literal_"+a+"_"+b,x.literal===ls.slice(a-1,b).join(""));ck("bytes_"+a+"_"+b,x.byte_start_inclusive===o[a-1]&&x.byte_end_exclusive===o[b]);};
  evidence.all_road_rows.forEach(x=>verify(x,true));evidence.all_step_announcements.forEach(x=>verify(x,true));evidence.context_spans.forEach(x=>verify(x,false));
  const allRoad=ls.map((s,i)=>/Native road journey (bus|border_taxi): tick=/.test(s)?i+1:null).filter(Boolean);
  ck("complete_all_road_rows",JSON.stringify(allRoad)===JSON.stringify(evidence.all_road_rows.map(x=>x.line)));
  const allStep=ls.map((s,i)=>/Modern verification: /.test(s)?i+1:null).filter(Boolean);
  ck("complete_all_step_announcements",JSON.stringify(allStep)===JSON.stringify(evidence.all_step_announcements.map(x=>x.line)));
  ck("road_counts",evidence.all_road_rows.length===81&&evidence.all_road_rows.filter(x=>x.journey==="border_taxi").length===52);
  const ns=s=>{const m=s.match(/^(.+\d\d:\d\d:\d\d)\.(\d+)Z$/);return BigInt(Date.parse(m[1]+"Z"))*1000000n+BigInt((m[2]+"000000000").slice(0,9));};
  for(const g of evidence.stationary_counter_groups){const r=evidence.all_road_rows.filter(x=>x.journey==="border_taxi"&&x.line>=g.first_line&&x.line<=g.last_line);ck("group_count_"+g.first_line,r.length===g.samples);ck("group_unchanged_sampled_fields_"+g.first_line,r.every(x=>x.native_tick_count===g.native_tick_count&&x.position===g.position&&x.observed_distance===g.observed_distance&&x.signal_reason==="clear"&&x.signal_stop==="false"));ck("group_world_delta_"+g.first_line,r[r.length-1].world_tick-r[0].world_tick===g.world_tick_delta);ck("group_time_"+g.first_line,(ns(r[r.length-1].timestamp)-ns(r[0].timestamp)).toString()===g.emitted_timestamp_elapsed_nanos);}
  ck("step_elapsed_emitted_timestamps",(ns(evidence.step_timing.timeout_log_timestamp)-ns(evidence.step_timing.start_log_timestamp)).toString()===evidence.step_timing.emitted_line_delta_nanos);
  for(const x of sourceProof.sources){ck("exact_source_"+x.key,H.blob(sources[x.key])===x.git_blob&&H.identity(sources[x.key]).sha256===x.sha256);}
  for(const x of sourceProof.spans){const a=sources[x.source_key].match(/[^\n]*\n|[^\n]+$/g)||[],b=a.slice(0,x.line_start-1).join(""),v=a.slice(x.line_start-1,x.line_end).join("");ck("source_span_"+x.source_key+"_"+x.line_start,x.line_start>=1&&x.line_end<=a.length&&v===x.literal&&H.utf8(b).length===x.byte_start_inclusive&&H.utf8(b+v).length===x.byte_end_exclusive);}
  ck("source_step_bound",sources.world.includes("STEP_LIMIT=240_000_000_000L"));
  ck("source_counter_binding",sources.traffic.includes('result.put("nativeTicks",Integer.toString(auto.tickCount))'));
  ck("source_checkpoint_predicate",sources.road.includes("return ride.progress>=checkpoint;"));
  ck("source_physical_green_gate",sources.furniture.includes('if (!physicalHead.is(Blocks.LIME_STAINED_GLASS)) return decided(details, "physical_head_not_green", true);'));
  return {schema:1,kind:"actual_saved_journey286_literal_source_verification",checks_passed:checks.length,checks,synthetic_inputs:false,native_or_decoder_execution:false,scope:"Literal and arithmetic verification over the root-saved original and exact executed source; no runtime efficacy assertion"};
})
