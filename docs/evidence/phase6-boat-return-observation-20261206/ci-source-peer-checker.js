function verifyBoatReturnPeer(R,H){
 const checks=[];const ok=(n,v)=>{if(!v)throw Error(n);checks.push(n);};
 const pins={arrival:"490822cd48c1c8d0e9a4d86aea43fbe6093dbc63",fixture:"d84ff6c4fb7d52f6ea4b0ce836a6bfafa0544b19",helper:"0765d76ab64dfa0c869bab118c5cde9c100f6b4b",base_arrival:"e181532bbf909b08ba305702571b2380f7ebc0ed",base_fixture:"1e5ccdb2715f6789aa63f5625775cd6d85a1dfc8",derivation:"36f0fdaa6247e5c4dbaf7e09f4de560311667985",initial_helper:"d2e50fe8954d31f747be954208a15ca7aafd833d",path_correction:"d7018c0bdbcaa0f88151a093a293fcb752ccbd2f",author_checker:"afde5d93bca54525ea0aad81bc0abac6475f9bfa",author_proof:"92a86e2b69983c001be944e13950ca9d34e1c755",output_script:"a2f681f939b3baee91ef4f622aef01fbfa2a7da9",output_proof:"3e6dc318755c3a380b1c50c76961397591c91f4f",workflow:"84b0c23d80a6663a253d389ebda7ca4f2ba0026d",build:"51cb07182a024ed56f8449ed9229aa0b5984a21e"};
 const bySHA=new Map();
 for(const[k,pin]of Object.entries(pins)){ok(k+":full_readback",R[k]?.full_readback===true&&typeof R[k].content==="string");ok(k+":all_identity_fields",H.blob(R[k].content)===pin&&JSON.stringify(H.identity(R[k].content))===JSON.stringify(R[k].identity));bySHA.set(pin,R[k].content);}
 const raw=k=>R[k].content,d=JSON.parse(raw("derivation"));
 ok("unselected_source_preparation",d.selected===false&&d.ready===false&&d.canonical_source==="e210d901071405b682af9888d9efe6c5acc4f430"&&d.test_source==="4249c1af89252c315faf63b328c1b3ab01365184");
 ok("three_files_nine_sequential_spans",d.files.length===3&&d.sequential_utf16_indices===true&&d.files.reduce((n,f)=>n+f.edits.length,0)===9);
 const authorInput={delta:d,before:{},after:{}};
 for(const f of d.files){
  let s=f.before?bySHA.get(f.before.git_blob):"",base=s;ok(f.path+":known_base",typeof s==="string");
  authorInput.before[f.path]=s;authorInput.after[f.path]=bySHA.get(f.after.git_blob);
  for(const[i,e]of f.edits.entries()){ok(f.path+":forward:"+i,s.slice(e.at,e.at+e.old.length)===e.old);s=s.slice(0,e.at)+e.new+s.slice(e.at+e.old.length);}
  ok(f.path+":whole_forward",s===bySHA.get(f.after.git_blob));
  for(const[i,e]of f.edits.slice().reverse().entries()){ok(f.path+":inverse:"+i,s.slice(e.at,e.at+e.new.length)===e.new);s=s.slice(0,e.at)+e.old+s.slice(e.at+e.new.length);}
  ok(f.path+":whole_inverse",s===base);
 }
 const c=JSON.parse(raw("path_correction"));ok("one_path_only_correction",c.edits.length===1&&c.before.git_blob===pins.initial_helper&&c.after.git_blob===pins.helper);
 const e=c.edits[0],old=raw("initial_helper"),helper=raw("helper");
 ok("profile_path_complete_forward",old.slice(e.at,e.at+e.old.length)===e.old&&old.slice(0,e.at)+e.new+old.slice(e.at+e.old.length)===helper);
 ok("profile_path_complete_inverse",helper.slice(e.at,e.at+e.new.length)===e.new&&helper.slice(0,e.at)+e.old+helper.slice(e.at+e.new.length)===old);
 const arrival=raw("arrival"),fixture=raw("fixture");
 ok("legacy_API_null_witness",arrival.includes("return matches(vehicle,platform,null);"));
 ok("primitive_only_observation_interface",arrival.includes("void observed(String field, String scalar);"));
 for(const type of ["boolean","long","int","float","double"])ok("primitive_overload:"+type,arrival.includes("private static "+type+" observed(Observation observation,String field,"+type+" value)"));
 ok("typed_original_result_no_replacement",arrival.includes("return observed(observation,\"returned\",value);"));
 ok("witness_exceptions_contained",arrival.includes("try{observation.observed(field,value);}catch(Throwable ignored){}"));
 ok("only_BOAT_owner_created",fixture.includes("NativeBoatReturnObservation.create(mode==TransportMode.BOAT)"));
 ok("no_added_native_query_to_helper",!/\.(getCurrentMillis|getId|getX|getY|getZ|isMoving|getIsOnRoute|getHeadPositionAndTiltAngle|getThisPlatformId|containsPos|setPos|setBlock|teleportTo|startRiding)\s*\(/.test(helper));
 ok("four_weak_reference_slots",helper.includes("IDENTITIES=4")&&helper.includes("List<WeakReference<Vehicle>>")&&!helper.includes("List<Vehicle>"));
 ok("no_native_reference_field_in_Frame_Call",!/\b(private|public|protected)\s+(?:final\s+)?(?:Vehicle|Platform)\s+\w+\s*[;=]/.test(helper));
 ok("exact_reference_token_not_native_id",helper.includes("owner.identities.get(i).get()==vehicle")&&helper.includes('"native_vehicle_id_observed",false'));
 ok("wrong_thread_declines",helper.includes("if(owner.thread!=Thread.currentThread()){owner.wrongThread=owner.inc(owner.wrongThread);return null;}"));
 ok("nested_frame_declines_without_outer_reuse",helper.includes("if(owner.active!=null){owner.nested=owner.inc(owner.nested);return null;}")&&helper.includes("if(frame==null)return NativePlatformArrival.matches(vehicle,platform);"));
 ok("all_Call_writes_require_live_token",helper.includes("if(!frame.live()||finished)return;")&&helper.includes("owner.active==this&&owner.thread==Thread.currentThread()"));
 ok("arrival_original_outside_lock_and_finally",helper.includes("try{value=NativePlatformArrival.matches(vehicle,platform,call);normal=true;return value;}")&&helper.includes("call.normal=normal;call.value=normal?Boolean.valueOf(value):null;call.finished=true;"));
 ok("finish_claims_once_and_detaches",helper.includes("if(owner.active!=frame||frame.finished)return;")&&helper.includes("frame.finished=true;owner.active=null;"));
 ok("closed_foreign_frame_never_published",helper.includes("if(owner.closed||owner.thread!=Thread.currentThread())return;"));
 ok("row_snapshot_is_copied",helper.includes('row.put("vehicle",new LinkedHashMap<>(values));')&&helper.includes('row.put("operands",new LinkedHashMap<>(values));'));
 ok("four_bounded_roles",["first_destination","first_retained_origin","latest_retained_origin","latest_vehicle"].every(k=>helper.includes('packet.put("'+k+'"')));
 ok("fixed_rank_and_unavailable_reasons",["initial_guard","doors_nonpositive","final_display_metadata","stopping_point_or_path","path_index","final_stop","direct_platform","abrupt","capture_unavailable"].every(k=>helper.includes('"'+k+'"')));
 ok("bounded_fields_and_saturating_counters",helper.includes("FIELDS=48")&&helper.includes("values.size()<16")&&helper.includes("if(n==Long.MAX_VALUE){saturated=true;return n;}"));
 ok("failure_attempt_claimed_before_packet",helper.indexOf("owner.failureAttempted=true;")<helper.indexOf("Map<String,Object> packet=new LinkedHashMap<>();"));
 ok("original_message_passed_back",helper.includes("if(!boat)return original;")&&helper.includes("return original;"));
 ok("close_releases_active_and_weak_identities",helper.includes("owner.active=null;owner.identities.clear();"));
 ok("normal_and_abrupt_fields_separate",helper.includes('row.put("completion",finished?(normal?"normal":"abrupt"):"unobserved")')&&helper.includes('row.put("result",value)'));
 ok("no_added_timer_thread_native_mutator",!/\bnew Thread\s*\(|Executors|Thread\.sleep|System\.nanoTime|System\.currentTimeMillis/.test(helper));
 ok("pretty_null_preserving_HTML_disabled",helper.includes("new GsonBuilder().serializeNulls().disableHtmlEscaping().setPrettyPrinting().create()"));
 ok("ASCII_utf16_escape_no_replacement",helper.includes('char c=text.charAt(i);')&&helper.includes('result.append("\\\\u");String hex=Integer.toHexString(c);'));
 ok("whole_component_cap16384_line512",helper.includes("BYTES=16_384,LINE=512")&&helper.includes("if(size>BYTES||widest>LINE)")&&helper.includes('"complete_component_bound"'));
 ok("exact_two_profile_mapping",helper.includes('case "gametest-world" -> "full";')&&helper.includes('case "gametest-without-society" -> "without-society";')&&helper.includes("default -> null;"));
 ok("profile_parent_matches_upload_directory",helper.includes('Path folder=cwd.getParent().resolve("modern-native-evidence");')&&raw("workflow").includes("path: addon/build/modern-native-evidence/"));
 ok("current_build_names_match_profiles",raw("build").includes("(withoutSociety ? 'gametest-without-society' : 'gametest-world')")&&raw("build").includes("gameDirectory = layout.buildDirectory.dir(gameTestDirectoryName).get().asFile"));
 ok("separate_profile_sidecars_no_overwrite",helper.includes('profile+"-boat-return-observation.json"')&&helper.includes("StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE"));
 ok("unknown_profile_does_not_write_file",helper.includes("if(profile!=null){"));
 ok("one_compact_log_attempt_separate_from_pretty_line_cap",helper.includes('System.out.println("HG_NATIVE_BOAT_RETURN "+compact)')&&helper.includes("String compact=ascii(compactGson.toJson(packet));"));
 const source=eval("("+raw("author_checker")+")")(authorInput,H);
 ok("author84_source_erasure_replay_exact",source.passed===84&&JSON.stringify(source,null,2)+"\n"===raw("author_proof"));
 ok("original_operation_erasure_inventory",JSON.stringify(source.erased_calls)===JSON.stringify({arrival_operand_taps:31,arrival_returns:7,bool:5,number:3,arrival:2,failure:1}));
 const output=eval("("+raw("output_script")+")")(helper,arrival,H);
 ok("author36_complete_output_replay_exact",output.checks===36&&JSON.stringify(output,null,2)+"\n"===raw("output_proof"));
 const v=output.results;
 ok("representative_four_roles_fit",v.representative_four_roles_max_counters.bytes_emitted===10466&&v.representative_four_roles_max_counters.line_emitted===206&&!v.representative_four_roles_max_counters.refused);
 ok("full_field_union_explicitly_refused",v.complete_max_field_union.bytes_before===18909&&v.complete_max_field_union.bytes_emitted===248&&v.complete_max_field_union.refused);
 ok("Unicode_and_line_bounds",!v.outer_unicode.refused&&v.outer_unicode.bytes_emitted<=16384&&v.long_original_failure.refused&&v.long_original_failure.bytes_emitted===248);
 return {schema:1,status:"PASS_BOAT_RETURN_INDEPENDENT_SOURCE_PEER",checks:checks.length,check_names:checks,source:Object.fromEntries(["arrival","fixture","helper"].map(k=>[k,R[k].identity])),derivation:R.derivation.identity,path_correction:R.path_correction.identity,replayed_source_checks:source.passed,replayed_output_checks:output.checks,output_results:v,limits:["No Java/native/parser/original/ref action; only complete saved source and pure source-shape model replay.","The 84/36 author checker gates are exact replays, distinguished from the independent checks above.","Missing operands are unobserved; normal versus abrupt and observer errors remain explicit. A local weak-reference token is not a native ID.","The complete four-row all-field union can refuse. The 512 limit covers pretty JSON lines; the compact log payload is bounded separately by the emitted complete pretty payload size, before log prefix.","Fixed per-profile CREATE_NEW output can be missing or already present; no absence or episode identity is inferred from the pathname alone."]};
}
