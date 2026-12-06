function verifyCoreInitialStandabilityPeer(R,H) {
 const checks=[]; const require=(name,value)=>{if(!value)throw Error(name);checks.push(name);};
 const pins={
 helper:"9bf6133219bdb8044a6c9f190628159d2f5f7402",targets:"8ccac72d09e8d8b6af553c6c09cb8ee7cd875f26",combat:"73b5a1c5ae48d19b78341c3050224072942b96ed",fixture:"fb65378beee2e70a28e8936377d95d7a509f30c8",
 base_targets:"476de68a0b597f9bfac6e6ef6e0145bb6f64f176",base_combat:"0c02e9bfac0325fd81cb2ff3720f0597306dc6df",base_fixture:"20d185b9eb119f73d64054209d195798aa3f29c9",
 initial_helper:"1d8a9c26481844765f358ccaaebd9cfeba9aed48",helper_correction:"1be87827a5724abc3dd3e41888aef1da96a7606a",derivation:"b2418cb50963856c8a7c47a46bfa8448e7877f17",source_map:"e6211a924019e91b8fc530e13a2ebabaa7ca9146",
 author_checker:"84a7e12236ee4d730fea403f21ff877766d01d35",author_proof:"aa69164d76a15280ed5cf4c6754c7dda48e1fde4",output_script:"65efd3b0935211ed7ab428286159f4d3dbb4abad",output_proof:"a5ca5fd0b07745a916eecddbab214fc12a5b1f3b",output_precision:"7105e0bf0e3dfffc3c94e6a2d959afd74eee89b4",rationale:"60fe84416c24c9e83ebbefbeb85393256ab0c82d"
 };
 const byHash=new Map();
 for(const [k,pin] of Object.entries(pins)){
  const r=R[k];require(k+":complete_readback",r&&r.full_readback===true&&typeof r.content==="string");
  require(k+":full_content_identity",H.blob(r.content)===pin&&JSON.stringify(H.identity(r.content))===JSON.stringify(r.identity));
  byHash.set(pin,r.content);
 }
 const raw=k=>R[k].content;
 const d=JSON.parse(raw("derivation")),m=JSON.parse(raw("source_map"));
 require("four_paths_nine_sequential_spans",d.files.length===4&&d.sequential_utf16_indices===true&&d.files.reduce((n,f)=>n+f.edits.length,0)===9);
 require("four_unique_target_paths",m.files.length===4&&new Set(m.files.map(f=>f.path)).size===4);
 for(const f of d.files){
  const matches=m.files.filter(x=>x.path===f.path);
  require(f.path+":one_map_target",matches.length===1);
  const row=matches[0];require(f.path+":mode_type_before_target",row.mode==="100644"&&row.type==="blob"&&row.before===(f.base?.git_blob??null)&&row.git_blob===f.after.git_blob&&row.size_bytes===f.after.size_bytes&&row.sha256===f.after.sha256);
  let s=f.base?byHash.get(f.base.git_blob):"",base=s;require(f.path+":known_base",typeof s==="string");
  for(const [i,e]of f.edits.entries()){
   require(f.path+":forward:"+i,Number.isSafeInteger(e.index)&&e.index>=0&&s.slice(e.index,e.index+e.old.length)===e.old);
   s=s.slice(0,e.index)+e.new+s.slice(e.index+e.old.length);
  }
  require(f.path+":complete_forward",s===byHash.get(f.after.git_blob));
  for(const[i,e]of f.edits.slice().reverse().entries()){
   require(f.path+":inverse:"+i,s.slice(e.index,e.index+e.new.length)===e.new);
   s=s.slice(0,e.index)+e.old+s.slice(e.index+e.new.length);
  }
  require(f.path+":complete_inverse",s===base);
 }
 const c=JSON.parse(raw("helper_correction"));
 require("closed_parent_correction_exact_two_spans",c.edits.length===2&&c.sequential_utf16_indices===true&&c.base.git_blob===pins.initial_helper&&c.after.git_blob===pins.helper);
 let s=raw("initial_helper");
 for(const[i,e]of c.edits.entries()){require("helper_correction:forward:"+i,s.slice(e.index,e.index+e.old.length)===e.old);s=s.slice(0,e.index)+e.new+s.slice(e.index+e.old.length);}
 require("helper_correction:complete_forward",s===raw("helper"));
 for(const[i,e]of c.edits.slice().reverse().entries()){require("helper_correction:inverse:"+i,s.slice(e.index,e.index+e.new.length)===e.new);s=s.slice(0,e.index)+e.old+s.slice(e.index+e.new.length);}
 require("helper_correction:complete_inverse",s===raw("initial_helper"));
 const helper=raw("helper"),fixture=raw("fixture"),combat=raw("combat"),targets=raw("targets");
 const begin=helper.slice(helper.indexOf("public static Scope begin("),helper.indexOf("public static boolean supportWrite("));
 const release=helper.slice(helper.indexOf("private static void release("));
 const finish=helper.slice(helper.indexOf("public static Map<String, Object> finish("),helper.indexOf("private static Map<String, Object> observed("));
 require("begin_declines_closed_foreign_parent",begin.includes("if (parent != null && (parent.closed || parent.thread != Thread.currentThread())) parent = null;"));
 require("release_never_restores_closed_foreign_parent",release.includes("parent == null || parent.closed || parent.thread != Thread.currentThread()"));
 for(const literal of ["scope.actor = null;","scope.destination = null;","scope.level = null;","scope.expectedBody = null;","scope.parent = null;","scope.thread = null;"])
  require("release_before_TLS:"+literal,release.indexOf(literal)>=0&&release.indexOf(literal)<release.indexOf("if (CURRENT.get() == scope)"));
 require("release_disables_all_capture",release.includes("scope.trace.active = false; scope.trace.bodyActive = false; scope.trace.bodyArmed = false;"));
 require("exact_current_thread_token_guard",helper.includes("scope != null && !scope.closed && scope.thread == Thread.currentThread() && CURRENT.get() == scope"));
 require("actor_destination_reference_binding",helper.includes("scope.actor != actor || scope.destination != destination"));
 require("body_reference_level_binding",helper.includes("scope.actor != actor || scope.level != level || expected != body"));
 require("one_body_arm_consumed",helper.includes("trace.bodyArmed = false;\n            AABB expected = scope.expectedBody;\n            scope.expectedBody = null;"));
 require("publication_claim_before_allocation",finish.indexOf("scope.publicationClaimed = true;")>=0&&finish.indexOf("scope.publicationClaimed = true;")<finish.indexOf("new LinkedHashMap"));
 require("finish_always_releases",finish.includes("finally {\n            release(scope);"));
 require("finish_only_scalar_copy_no_native_getters",!/\.(getChunkNow|getChunkSource|getBoundingBox|getBlockState|getUUID|getId|position|level|hasChunkAt|setBlock|containsAnyLiquid)\s*\(/.test(finish));
 require("helper_no_new_native_queries_or_mutation",!/\.(getChunkNow|getChunkSource|getBoundingBox|getBlockState|getUUID|getId|position|level|hasChunkAt|setBlock|containsAnyLiquid|teleportTo|startRiding|setPos)\s*\(/.test(helper));
 require("no_extra_thread_or_monitor",!/\bsynchronized\b|\bnew Thread\s*\(|Executors|\.start\s*\(/.test(helper));
 require("fixture_scope_only_no_new_property",!/\b(Boolean\.getBoolean|System\.getProperty)\s*\(/.test(helper)&&fixture.includes("StandableObservation.begin(f.actor, destination)"));
 require("old_terrain_constructor_null_capture",combat.includes("LoadedTerrain(ServerLevel level) { this(level, null); }"));
 require("actual_liquid_operation_preserved",targets.includes("level.containsAnyLiquid(body)")&&!targets.includes("terrain.containsLiquid(body)"));
 require("explicit_successful_capture_limit",fixture.includes("Captured=false means no successful capture, not proof that a getter was uninvoked"));
 require("scope_ended_not_named_normal_return",finish.includes('"standable_scope_ended"')&&finish.includes('"body_helper_scope_ended"')&&!finish.includes('"body_helper_completed_normally"'));
 require("body_missing_decisions_not_blocker_proof",finish.includes('"original_view_unavailable_neighbour_decisions"')&&fixture.includes("Unavailable collision-view neighbors use the original barrier fallback"));
 require("normal_result_and_null_are_separate",finish.includes('originalReturned ? originalValue : null'));
 require("bounded_fixed_predicates_arrays",helper.includes("new boolean[NAMES.length]")&&helper.includes("new double[6]")&&helper.includes("if (value == Integer.MAX_VALUE)"));
 require("original_fixture_timeout100",fixture.includes("original_test_timeout_ticks\", \"100\""));
 require("fixture_full_writer_bounds",fixture.includes("bytes.length > 8192 || longLine")&&fixture.includes("line.length() > 512"));
 require("fixed_original_profile_files",fixture.includes('case "gametest-world" -> "full";')&&fixture.includes('case "gametest-without-society" -> "without-society";')&&fixture.includes('profile + "-tournament-initial-standability-observation.json"'));
 require("sidecar_full_byte_readback",fixture.includes("java.util.Arrays.equals(bytes, java.nio.file.Files.readAllBytes(path))"));
 require("same_normal_primitive_returns",fixture.includes("return original;")&&helper.includes("return value;"));
 const authorInput={};for(const k of ["helper","targets","combat","fixture","base_targets","base_combat","base_fixture","derivation"])authorInput[k]={raw:raw(k),identity:R[k].identity,full_readback:true};
 const author=eval("("+raw("author_checker")+")")(authorInput,H),authorRaw=JSON.stringify(author,null,2)+"\n";
 require("complete_author_source_proof_replay_exact",authorRaw===raw("author_proof")&&author.checks===143);
 const output=eval("("+raw("output_script")+")")(helper,fixture,H),outputRaw=JSON.stringify(output,null,2)+"\n";
 require("complete_output_proof_replay_exact",outputRaw===raw("output_proof")&&output.checks===36);
 require("whole_source_shape_output3394_partial3063",output.outputs[0].output.identity.size_bytes===3394&&output.outputs[1].output.identity.size_bytes===3063&&output.outputs[0].output.max_utf16_line===103);
 require("explicit_byte_and_line_refusal181_180",output.outputs[2].state==="refused"&&output.outputs[2].output.identity.size_bytes===181&&output.outputs[3].state==="refused"&&output.outputs[3].output.identity.size_bytes===180);
 require("Gson_equals_escape_in_exact_model",output.outputs[0].output.raw.includes("Captured\\u003dfalse")&&!output.outputs[0].output.raw.includes("Captured=false"));
 require("no_unbounded_dynamic_text_in_model",output.serialization_scope.includes("validated hexadecimal commit")&&output.numeric_width_scope.includes("not fabricated native observations"));
 return {schema:1,status:"PASS_CORE_INITIAL_STANDABILITY_INDEPENDENT_SOURCE_PEER",checks:checks.length,check_names:checks,
  source:Object.fromEntries(["helper","targets","combat","fixture"].map(k=>[k,R[k].identity])),
  derivation:R.derivation.identity,closed_parent_correction:R.helper_correction.identity,
  replayed_author_source_checks:author.checks,replayed_output_checks:output.checks,
  replayed_proofs:{source:R.author_proof.identity,output:R.output_proof.identity},
  output:{full_envelope_bytes:3394,partial_bytes:3063,max_retained_line_utf16:103,refusals_bytes:[181,180],caps:{utf8_bytes:8192,line_utf16:512}},
  limits:["Source-only complete byte identity, forward/inverse derivation and original-expression token erasure; no Java compilation/native execution.",
   "Author source/output checker bodies were read before the pure replays; the 143/36 replay gates are distinguished from the independent checks above.",
   "The diagnostic fixture explicitly opens the scope. There is no Boolean/property opt-in.",
   "No capture and absent output remain unavailable; successful-capture flags do not prove a native getter was uninvoked.",
   "Counter/view-fallback/normal-return distinctions remain separate; no terrain repair, blocker cause or qualification conclusion."]};
}
