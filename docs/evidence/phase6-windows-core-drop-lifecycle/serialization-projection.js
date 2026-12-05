(function projectDropRecord(H){
 const uuid="ffffffff-ffff-ffff-ffff-ffffffffffff",large=1234567890123456789;
 const common={seq:large,nano:"-9223372036854775808",body_tick:-2147483648,drop_tick:-2147483648,removed:false,alive:false,reason:"UNLOADED_WITH_PLAYER",current_count:2147483647};
 function event(kind){const row={...common};if(kind===1)row.original_count=2147483647;if(kind!==2){row.player_uuid=uuid;row.player_id=-2147483648;row.player_type="p".repeat(128);row.player_ref="unknown";row.player_uuid_match="unknown";if(kind===0){row.pre="DEFAULT";row.delay=false;row.target=uuid;}}return row;}
 function rows(kind,limit){return {limit,matched:large,omitted:large,first:{...event(kind),seq:limit-1},latest:{...event(kind),seq:limit}};}
 const record={
 schema:1,status:"diagnostic_only",trigger:"t".repeat(128),armed_tick:large,
 context:{body_uuid:uuid,drop_uuid:uuid,drop_id:-2147483648,expected_player_known:true,expected_player_uuid:uuid,expected_player_id:-2147483648},
 scope:"Exact item/thread/level. Pre is event-point state, Post follows Inventory.add true, leave is tracking end. No pickup verdict from leave.",
 rows_scope:"First/latest successful snapshots within event caps; empty latest means no later retained event. Delay/target are Pre-only.",
 registration_complete:false,registrations:3,registration_errors:large,cleanup_complete:false,unregister_attempts:large,unregister_errors:large,wrong_thread:large,wrong_world:large,errors:large,
 pre:rows(0,64),post:rows(1,16),leave:rows(2,4),
 stack_requested:true,stack_available:true,stack_more:true,stack_truncated_frames:24,
 stack_scope:"First leave only; 24 frames/128 chars after observer; deeper frames may be absent.",
 first_leave_stack:Array(24).fill("s".repeat(128))
 };
 const json=JSON.stringify(record,null,2);return{record,projection_bytes:H.utf8(json).length,longest_line:Math.max(...json.split("\n").map(s=>s.length)),json};
})