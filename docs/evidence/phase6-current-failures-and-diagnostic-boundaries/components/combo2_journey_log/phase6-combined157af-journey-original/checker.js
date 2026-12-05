function verifyCurrentJourneyOriginalEpisode(H,input){
"use strict";
const checks=[];function need(ok,label){if(!ok)throw Error("CURRENT_JOURNEY_EPISODE_"+label);checks.push(label);}
const raw=input.original,l=JSON.parse(input.literal),a=JSON.parse(input.artifact),term=JSON.parse(input.terminal);
need(H.blob(raw)==="3d247c54022142eb176142462fa9a66d558c1e1a","original_git");
need(H.identity(raw).sha256==="c4c0640cf7272ff002f3a1027ba1f6991e02376106b197322a4fc47e9e82db8f","original_sha256");
need(H.utf8(raw).length===5163158&&raw.charCodeAt(0)===65279,"whole_bytes_and_bom");
const lines=raw.split("\n");need(lines.length===10348&&l.line_count===lines.length,"line_count");
const all=[];let utf16=0,utf8=0;for(let i=0;i<lines.length;i++){const text=lines[i]+(i<lines.length-1?"\n":"");const n=H.utf8(text).length;all.push({line:i+1,start_utf16:utf16,end_utf16:utf16+text.length,start_utf8:utf8,end_utf8:utf8+n,text});utf16+=text.length;utf8+=n;}
need(utf16===raw.length&&utf8===5163158,"all_offsets");
for(const [name,predicate,count] of [
["complete_logged_step_starts",x=>x.text.includes("Modern verification: "),994],
["complete_first_read_timetable_log_lines",x=>x.text.includes("Native passenger frozen timetable "),6],
["initial_exact_checkout_lines",x=>x.line<600&&x.text.includes("e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f"),4]]){
const expected=all.filter(predicate);need(expected.length===count&&JSON.stringify(expected)===JSON.stringify(l[name]),name+"_complete_exact");
}
for(let i=0;i<l.selected_original_ranges.length;i++){const r=l.selected_original_ranges[i],s=all[r.start_line-1],e=all[r.end_line-1];need(r.start_utf16===s.start_utf16&&r.end_utf16===e.end_utf16&&r.start_utf8===s.start_utf8&&r.end_utf8===e.end_utf8&&raw.slice(r.start_utf16,r.end_utf16)===r.text,"literal_range_"+i);}
for(let i=0;i<l.source_spans.length;i++){const r=l.source_spans[i],text=input.sources[r.path];need(typeof text==="string"&&JSON.stringify(H.identity(text))===JSON.stringify(r.source_identity),"source_identity_"+i);need(text.split("\n").slice(r.start_line-1,r.end_line).join("\n")===r.text,"source_literal_"+i);}
need(lines[10253]==="2026-12-05T10:18:12.2078502Z HUNTERS_GATES_CITY_WATCHDOG_FAILED: modern-smoke total deadline; step=wait for a real empty charter aircraft with open doors; diagnostic=diagnostic-watchdog-modern-smoke.txt","actual_total_deadline");
need(lines[10250].endsWith("Modern verification: wait for a real empty charter aircraft with open doors"),"charter_wait_start");
need(lines[10086].endsWith("Modern verification: verify completed passenger_flight itinerary"),"flight_completion_check_label");
need(lines[10262].includes("finished with non-zero exit value 124"),"native_exit_124");
need(lines[10279].includes("Process completed with exit code 1"),"gradle_step_exit_1");
need(lines[10318].includes("49 files uploaded"),"upload_file_count");
need(a.artifact.id===15927887128&&a.artifact.size_in_bytes===13365829&&a.artifact.digest==="sha256:2bf374b41e61cce1356efd6d58558699ccf52864c9bdbc1b24bcbd294d004d3a","artifact_metadata");
need(a.artifact.name==="huntersgates-modern-journeys-e364ce3f7ebe90ebcf2b4b6fe0626b9a91fc9f4f"&&a.artifact.workflow_run.head_sha==="157af49f3f8073843c6bb5a89d70df3dc34ec2a5","head_vs_merge_artifact_roles");
need(lines[10325].includes(a.artifact.digest.slice(7))&&lines[10328].includes("13365829 bytes")&&lines[10328].includes("15927887128"),"upload_log_matches_artifact_metadata");
const frozen=JSON.parse(lines[10251].split("Native passenger frozen timetable ")[1]);
need(frozen.progress.length===1&&frozen.schedule_revalidations===1&&frozen.boarding_wall_elapsed_millis===0,"charter_first_read_scope");
need(frozen.progress[0].server_tick===71400&&frozen.entry_server_tick===71400&&frozen.progress[0].wall_elapsed_millis===0,"charter_first_read_clock");
need(frozen.budget_millis===2327350&&frozen.rotation_millis===1742527&&frozen.residual_millis===584814&&frozen.fixture_total_limit_millis===2700000,"charter_logged_bounds");
need(frozen.entry_native_millis===1796465077486&&frozen.deadline_native_millis===1796467404836&&frozen.deadline_native_millis-frozen.entry_native_millis===frozen.budget_millis,"charter_fixed_native_deadline");
function ns(line){const m=/^(\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d)\.(\d+)Z/.exec(line);if(!m)throw Error("timestamp");return BigInt(Date.parse(m[1]+"Z"))*1000000n+BigInt(m[2].padEnd(9,"0"));}
const waitDelta=ns(lines[10253])-ns(lines[10250]);need(waitDelta===35197100800n,"charter_log_interval_exact_ns");
const serialized=JSON.stringify(term);need(serialized.includes('"failure"')&&serialized.includes("145615714970")&&serialized.includes("47501304718"),"terminal_identity_present");
return {schema:1,kind:"current_journey_original_episode_literal_source_proof",original:H.identity(raw),literal:H.identity(input.literal),artifact:H.identity(input.artifact),terminal:H.identity(input.terminal),check_count:checks.length,checks,logged_step_starts:994,frozen_timetable_messages:6,charter_log_interval_ns:String(waitDelta),original_bytes_rewritten:false,original_fetched_by_checker:false,artifact_acquired:false,native_or_behavior_execution:false,scope:"Exact saved-original and source literal checks; no acceptance or terminal nested-snapshot claim."};
}
