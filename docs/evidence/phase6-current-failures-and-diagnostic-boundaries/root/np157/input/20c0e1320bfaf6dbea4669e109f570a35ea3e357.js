(function promotionProjection(hash) {
 const L=9000000000000000000, nano="9223372036854775807", key="-2147483648,-2147483648", label=-2147483648;
 const record={
 kind:"original_native_entity_promotion_v1",source_commit:"f".repeat(40),fixture:"roadside-recovery",fixture_origin:[-2147483648,-2147483648,-2147483648],
 close_reason:"original_readiness_bound_failed",armed_nano:nano,closed_nano:nano,
 limits:{active_scopes:2,authored_keys:64,owned_frames:2,sequence_inputs:25,unique_terminal_future_states:30,output_bytes:32768,text_chars:160},
 predicate_starts:L,predicate_observed:true,first_false_key:key,first_false_entities_loaded:true,first_false_ticking_operand_invoked:true,first_false_position_entity_ticking:false,
 terminal_coverage:"exact_current_visible_holder_and_assigned_entity_future",
 current_chain_snapshot:{key,existing_future_label:"completed_exception:"+"E".repeat(140),actual_visible_holder_identity_label:label,actual_entity_future_identity_label:label,same_observed_assigned_holder_and_future:true,
 chain:{ordinal:L,map_identity_label:label,holder_identity_label:label,factory_entered_nano:nano,factory_returned_nano:nano,field_assigned_nano:nano,snapshot_started_nano:nano,
 original_factory_returned:true,actual_assignment_matched:true,range_entries_returns_abrupt:[L,L,L],lookup_returns_or_abrupt_count:L,lookup_abrupt:L,status_returns_or_abrupt_count:L,status_abrupt:L,
 early_null_holder_observed:false,source_order_capture_exact:true,actual_sequence_list_size:25,input_holder_status_association_complete:true,
 sequence_entries_returns_abrupt:[L,L,L],promotion_entries_returns_abrupt:[L,L,L],thenRunAsync_returns_abrupt:[L,L],
 actual_lookup_status_prefix:Array.from({length:25},()=>({key,holder_identity_label:label,original_distance:2,original_status_was_full:true})),
 actual_sequence_inputs:Array.from({length:25},(_,i)=>({index:i,future_id:i+1,same_source_order_child_index:i})),
 sequence_future_id:26,range_future_id:27,assigned_entity_future_id:28,confirmation_bridge_id:29,registered_delivery_future_id:30,
 unique_future_states:Array.from({length:30},(_,i)=>({id:i+1,identity_label:label,read_started_nano:nano,state:"completed_normally_at_read",read_finished_nano:nano})),
 snapshot_finished_nano:nano},coverage:"exact_current_visible_holder_and_assigned_entity_future"},
 visible_holder_bridges:L,updating_holder_bridges:L,snapshot_attempts:L,snapshot_refusals:L,omitted_authored_keys:L,ambiguous_scope_refusals:L,owned_frame_refusals:L,nested_unowned_masks:L,
 unassigned_candidate_replacements:L,capture_errors:L,shared_hook_errors_since_arm:L,shared_unbound_assignments_since_arm:L,shared_counters_are_not_per_fixture_causality:true,
 future_state_scope:"Later non-atomic flags only; normal future completion does not prove a successful ChunkResult.",
 identity_scope:"Reference equality gates ownership; numeric identity labels may collide and are not the equality proof.",
 coverage_scope:"Pre-arm, replaced, unmatched, capped or ambiguous chains remain unavailable; no queue or eventual-completion inference.",
 key_counter_columns:"x,z|factories,returns,abrupt,assignments,unmatched,replacements|current_assignment",
 authored_key_coverage:Array.from({length:64},()=>key+"|"+[nano,nano,nano,nano,nano,nano].join(",")+"|false"),
 unassigned_candidates_at_close:2,owned_frames_at_close:2
 };
 const normal=JSON.stringify(record,null,2)+"\n";
 const error=JSON.parse(normal);for(const row of error.current_chain_snapshot.chain.unique_future_states){row.state="capture_error";row.error="E".repeat(160);}
 const errors=JSON.stringify(error,null,2)+"\n";
 const escaping=JSON.parse(errors);escaping.current_chain_snapshot.existing_future_label="\u0001".repeat(160);for(const row of escaping.current_chain_snapshot.chain.unique_future_states)row.error="\u0001".repeat(160);
 const escaped=JSON.stringify(escaping,null,2)+"\n";
 return {normal,errors,escaped,record,identities:{normal:hash.identity(normal),errors:hash.identity(errors),escaped:hash.identity(escaped)},
 limits:{native_or_java_execution:false,java_gson_exact_execution:false,ascii_string_and_numeric_width_projection:true,whole_record:true,keys:64,child_prefix:25,inputs:25,future_states:30,byte_guard:32768,
 normal_fits:hash.identity(normal).size_bytes<=32768,all_error_ascii_fits:hash.identity(errors).size_bytes<=32768,escaped_fits:hash.identity(escaped).size_bytes<=32768}};
})