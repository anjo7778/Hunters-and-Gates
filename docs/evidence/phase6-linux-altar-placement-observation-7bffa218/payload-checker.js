(function(){
function need(ok,message){if(!ok)throw new Error(message);}
function execute(helper,geometryText,H){
 const geometry=JSON.parse(geometryText);
 const sourceId=H.identity(helper);need(sourceId.git_blob==="960566b89c7d38af5f1c28b83cd0b5a335deafb4","frozen helper");
 const v=geometry.boss_position,delta=[0.1234567890123456,-0.1234567890123456,0.1234567890123456];
 const frame=identity=>Object.assign({boss_tick:99999,boss_position:v,boss_delta_movement:delta,boss_health:1705.0277099609375,player_position:geometry.player_position,helper_position:geometry.npc_position},identity?{boss_uuid:geometry.boss,fixture_boss_assigned:true,same_as_assigned_boss:true,stage:4,cached_stage_tick:99999,player_uuid:geometry.player,helper_uuid:geometry.npc_body}:{});
 const attack={sequence:401,existing_home_tick:99999,returned_normally:true,actual_return:true,same_original_fixture_references_at_entry:true,before:frame(false),after:frame(false)};
 const spot={dx:-7,dz:-7,prior_chosen_count:3,actual_native_feet:[4126,98,3976],primary_evaluated:true,primary_return:[4116,97,3983],fallback_evaluated:true,fallback_return:[4116,97,3983],returned_normally:true,actual_return:geometry.altar_position,outside_original_room_at_set_entry:true,actual_spawn_record_present:true};
 const set={sequence:64,room_min:geometry.lair_min,room_max:geometry.lair_max,entry:frame(true),preceding_completed_fixture_attack:attack,native_returned_normally:true,native_return_count:4,boss_position_after:v,boss_tick_after:99999,find_spots:Array.from({length:4},()=>spot),selected_anchor_outside_known_original_room:true};
 const report={schema:1,status:"diagnostic_only",run_id:geometry.instance,bound_body_same_as_fixture_boss_at_finish:true,body_scope:"",arm_scope:"",placement_scope:"",attack_scope:"",time_scope:"",native_set_calls:70,uncaptured_sets:6,other_original_body_calls:1,uncaptured_spots:0,fixture_attack_calls:401,uncaptured_attacks:0,observation_errors:0,sets:[1,22,64].map(sequence=>({...set,sequence})),original_first_unavailable_altar_geometry:geometry};
 for(const name of ["body_scope","arm_scope","placement_scope","attack_scope","time_scope"]){
  const m=new RegExp('report\\.put\\("'+name+'","([^"]*)"\\);').exec(helper);need(m,"literal scope "+name);report[name]=m[1];
 }
 const actualKeys=[...helper.matchAll(/report\.put\("([^"]+)"/g)].map(m=>m[1]).sort();
 need(JSON.stringify(actualKeys)===JSON.stringify(Object.keys(report).sort()),"complete report-key model");
 const fits=text=>H.identity(text).size_bytes<=32768&&text.split("\n").every(line=>line.length<=512);
 const realistic=JSON.stringify(report,null,2);need(fits(realistic),"full three-set realistic-shaped report fits");
 function wide(value,key){
  if(typeof value==="number")return Number.isInteger(value)&&!(key||"").includes("health")?-2147483648:-1.7976931348623157e+308;
  if(Array.isArray(value))return value.map(x=>wide(x,key));
  if(value&&typeof value==="object")return Object.fromEntries(Object.entries(value).map(([k,x])=>[k,wide(x,k)]));
  return value;
 }
 const wideText=JSON.stringify(wide(report),null,2);need(fits(wideText),"wide-number-shaped report fits");
 need(!fits(JSON.stringify({...report,oversize:"x".repeat(32769)},null,2)),"oversized report is rejected");
 need(!fits(JSON.stringify({...report,long_line:"x".repeat(513)},null,2)),"long line is rejected");
 function retained(total,outside){
  let first=null,latest=null,firstOutside=null,captured=0,uncaptured=0;
  for(let sequence=1;sequence<=total;sequence++){
   if(sequence>64){uncaptured++;continue;}captured++;
   if(first===null)first=sequence;latest=sequence;if(outside.has(sequence)&&firstOutside===null)firstOutside=sequence;
  }
  const selected=[...new Set([first,latest,firstOutside].filter(x=>x!==null))].sort((a,b)=>a-b);
  return{captured,uncaptured,sequences:selected};
 }
 const beyond=retained(70,new Set([22,64,65]));
 need(JSON.stringify(beyond.sequences)==="[1,22,64]"&&beyond.captured===64&&beyond.uncaptured===6,"first/tail/outside retain captured scope only");
 need(JSON.stringify(retained(64,new Set([64])).sequences)==="[1,64]","deduplicate first-outside/latest");
 need(retained(0,new Set()).sequences.length===0,"no placement is not invented");
 const controls=["complete report keys from exact helper","three fully populated retained sets plus original geometry","wide numeric formatting model","oversized payload refusal model","long-line refusal model","first64-only retention with later calls counted","deduplicate retained first-outside/latest","zero captured calls"];
 return{schema:1,status:"pass",scope:"V8 data-shape/retention controls only; not Java/Gson execution or actual diagnostic output.",helper:sourceId,original_geometry:H.identity(geometryText),bounds:{captured_sets:64,spots_per_set:4,retained_sets_maximum:3,melee_pairs_maximum:401,output_bytes:32768,line_characters:512},realistic_shape:{bytes:H.identity(realistic).size_bytes,max_line:Math.max(...realistic.split("\n").map(x=>x.length))},wide_shape:{bytes:H.identity(wideText).size_bytes,max_line:Math.max(...wideText.split("\n").map(x=>x.length))},retention_control:beyond,controls,limits:["All four spots and a complete preceding attack pair are modeled in all three retained sets; both search return values are populated conservatively even though native fallback is short-circuited.","Wide numeric modeling is a headroom check, not a universal Gson or arbitrary-future-data guarantee; the actual Java byte/line guards remain authoritative.","Close-time output is not guaranteed after abnormal process termination; overflow/formatting failure uses the bounded unavailable marker.","Latest1 means latest captured within first64; later native sets are counted without reconstructing placement."]};
}
return{execute};
})()
