function checkHunterGuardSource(input,H){
 const checks=[];function check(n,v){if(!v)throw Error(n);checks.push(n);}
 const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const pins={base:"ae6e18364cf9ce523c79da08d8b42d5abd674c04",candidate:"03ee59d339e19b9082534f41ebbad9678df16c59",
 derivation:"fa97737000ed3030bd5efdaab42a06b26f26b84f",build:"51cb07182a024ed56f8449ed9229aa0b5984a21e",
 workflow:"84b0c23d80a6663a253d389ebda7ca4f2ba0026d",transport_service:"c681aea7bfafe7a831542920ef127a9958396632"};
 const identities={};for(const[k,sha]of Object.entries(pins)){check("identity_"+k,H.blob(input[k])===sha);identities[k]=H.identity(input[k]);}
 const b=input.base,c=input.candidate,d=JSON.parse(input.derivation);
 check("ascii_source",/^[\x00-\x7f]*$/.test(b)&&/^[\x00-\x7f]*$/.test(c));
 check("source_path",d.source_path==="addon/src/gameTest/java/com/huntersandgates/test/NativeTransportHunterCityTravelGameTests.java");
 check("base_binding",same(d.baseline,identities.base));check("candidate_binding",same(d.candidate,identities.candidate));
 check("sequential_contract",d.coordinate_system==="sequential UTF-16 code unit offsets; each edit applies after preceding edits");
 check("two_spans",d.edits.length===2&&d.edits[1].before==="");
 let s=b;for(let i=0;i<d.edits.length;i++){const e=d.edits[i];check("before_span_"+i,s.slice(e.at,e.at+e.before.length)===e.before);
 s=s.slice(0,e.at)+e.after+s.slice(e.at+e.before.length);}
 check("complete_forward",s===c);
 for(let i=d.edits.length-1;i>=0;i--){const e=d.edits[i];check("reverse_span_"+i,s.slice(e.at,e.at+e.after.length)===e.after);
 s=s.slice(0,e.at)+e.before+s.slice(e.at+e.after.length);}
 check("complete_inverse",s===b);
 const original=d.edits[0].before,changed=d.edits[0].after,helper=d.edits[1].after;
 check("original_exact_guard",original=== '                    helper.assertTrue(rematerialized!=null&&rematerialized!=original&&rematerialized.getVehicle()==bus\n                            &&HunterPresenceManager.profileFor(fixture.data,rematerialized)==profile&&profile.marketGold==980,\n                            "Rematerialization reuses the exact saved UUID, profile and native wallet without a duplicate fare or Hunter");');
 check("helper_local_class",helper.startsWith("    /** Failure-only scalar witness")&&helper.includes("private static final class RematerializationObservation"));
 const callPrefix="RematerializationObservation.";
 function unwrap(text,method,arity){
   const prefix=callPrefix+method+"(";
   let count=0;
   while(text.includes(prefix)){
     const at=text.indexOf(prefix),start=at+prefix.length;let depth=0,end=-1,last=start,args=[];
     for(let p=start;p<text.length;p++){const ch=text[p];if(ch==="(")depth++;else if(ch===")"){if(depth===0){args.push(text.slice(last,p));end=p;break;}depth--;}else if(ch===","&&depth===0){args.push(text.slice(last,p));last=p+1;}}
     check(method+"_balanced_"+count,end>=0&&args.length===arity);
     check(method+"_owner_"+count,args[0]==="rematerializationObservation");
     if(method==="test")check("test_bit_"+count,["1","2","4","8","16"][count]===args[1]);
     text=text.slice(0,at)+args[arity-1]+text.slice(end+1);count++;
   }
   return{text,count};
 }
 const exprStart=changed.indexOf("boolean rematerializationValid=")+"boolean rematerializationValid=".length;
 const exprEnd=changed.indexOf(";\n                    helper.assertTrue",exprStart);
 check("expression_boundaries",exprStart>0&&exprEnd>exprStart);
 const expression=changed.slice(exprStart,exprEnd);
 let erased=unwrap(expression,"test",3);check("five_identity_taps",erased.count===5);
 erased=unwrap(erased.text,"wallet",2);check("one_wallet_identity_tap",erased.count===1);
 const baseExpr=original.slice(original.indexOf("helper.assertTrue(")+"helper.assertTrue(".length,original.indexOf(',\n                            "'));
 check("complete_expression_erasure",erased.text.replace(/\s/g,"")===baseExpr.replace(/\s/g,""));
 const message='"Rematerialization reuses the exact saved UUID, profile and native wallet without a duplicate fare or Hunter"';
 check("message_exact",changed.includes(message)&&changed.match(/"[^"]*"/g).length===1);
 check("message_position",changed.includes("helper.assertTrue(rematerializationValid,RematerializationObservation.message(rematerializationObservation,rematerializationValid,\n                            "+message+"));"));
 check("holder_before_expression",changed.startsWith("                    var rematerializationObservation=RematerializationObservation.create();\n"));
 const count=(s,x)=>s.split(x).length-1;
 for(const text of ["rematerialized.getVehicle()","HunterPresenceManager.profileFor(fixture.data,rematerialized)","profile.marketGold"]){
    check("original_read_count_"+text,count(original,text)===1&&count(changed,text)===1);
 }
 check("fields_primitive_only",helper.includes("private int evaluatedMask,trueMask;\n        private long walletValue;\n        private boolean walletObserved,observerError,emitted;"));
 check("no_extra_instance_fields",(helper.match(/^\s*private (?:static )?(?:int|long|boolean|String|Object|Entity|HunterEntity|Thread|java\.)[^\n;{]+;/gm)||[]).length===3);
 check("no_native_helper_queries",!/\b(?:getVehicle|profileFor|getUUID|getId|getEntity|level|server|entity|rematerialized|original|getHealth|getGameTime)\s*\(/.test(helper));
 check("no_thread_or_scope_retention",!/\b(?:ThreadLocal|Thread|synchronized|Executor|WeakReference)\b/.test(helper));
 check("boolean_original_return",helper.includes("catch(Throwable ignored){error(observation);}\n            return original;"));
 check("int_wallet_identity",helper.includes("private static int wallet(RematerializationObservation observation,int original){\n            rememberWallet(observation,original);return original;"));
 check("long_wallet_identity",helper.includes("private static long wallet(RematerializationObservation observation,long original){\n            rememberWallet(observation,original);return original;"));
 check("remember_is_contained",helper.includes("try{if(observation!=null){observation.walletValue=original;observation.walletObserved=true;}}\n            catch(Throwable ignored){error(observation);}"));
 check("allocation_is_contained",helper.includes("try{return new RematerializationObservation();}catch(Throwable ignored){return null;}"));
 check("success_no_publication",helper.includes("private static String message(RematerializationObservation observation,boolean valid,String original){\n            if(valid)return original;\n            try{"));
 check("publication_one_attempt_latch",helper.includes("if(observation!=null){if(observation.emitted)return original;observation.emitted=true;}"));
 check("message_returns_original_after_containment",helper.endsWith("            }catch(Throwable ignored){}\n            return original;\n        }\n    }\n"));
 check("one_message_call_site",count(c,"RematerializationObservation.message(")===1);
 check("one_holder_call_site",count(c,"RematerializationObservation.create()")===1);
 check("original_outer_cleanup_exact",c.includes('}catch(RuntimeException|Error failure){finished[0]=true;cleanup.run();throw failure;}')&&b.includes('}catch(RuntimeException|Error failure){finished[0]=true;cleanup.run();throw failure;}'));
 const balance='public static long balance(MinecraftServer server, Actor actor) {';
 const hunter='if (actor.kind() == ActorKind.HUNTER) { var p = SocietyServices.nativeData(server).getHunterProfile(actor.id()); return p == null ? 0 : Math.clamp(p.marketGold, 0, TransportState.MAX_MONEY); }';
 check("compiled_integral_boundary_source",input.transport_service.includes(balance)&&input.transport_service.includes(hunter));
 check("profile_directory_cases",helper.includes('case "gametest-world" -> "full";')&&helper.includes('case "gametest-without-society" -> "without-society";')&&helper.includes('default -> null;'));
 check("profile_directory_parent",helper.includes('var cwd=java.nio.file.Path.of("").toAbsolutePath().normalize();')&&helper.includes('var directory=cwd.getParent().resolve("modern-native-evidence");'));
 check("create_new_only",helper.includes('java.nio.file.StandardOpenOption.CREATE_NEW,java.nio.file.StandardOpenOption.WRITE'));
 check("one_file_write",count(helper,"java.nio.file.Files.writeString(")===1);
 check("one_console_write",count(helper,"System.out.println(")===1);
 check("isolated_output_failures",helper.includes('}catch(Throwable ignored){}\n                try{System.out.println('));
 check("build_game_profile_names",input.build.includes("(withoutSociety ? 'gametest-without-society' : 'gametest-world')"));
 check("build_game_directory",input.build.includes("gameDirectory = layout.buildDirectory.dir(gameTestDirectoryName).get().asFile"));
 check("workflow_upload",input.workflow.includes("path: addon/build/modern-native-evidence/"));
 check("runtime_bound",helper.includes("pretty.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>2048||widest>512"));
 const begin=helper.indexOf("String pretty=")+"String pretty=".length,end=helper.indexOf(";\n                int widest=",begin);
 check("whole_pretty_expression",begin>0&&end>begin);
 const raw=helper.slice(begin,end),expr=raw.replace("(observation!=null&&observation.observerError)","observerError");
 const residue=expr.replace(/"(?:\\.|[^"\\])*"/g,"").replace(/\b(state|evaluated|passed|walletObserved|wallet|observerError)\b/g,"").replace(/[\s+]/g,"");
 check("fixed_concatenation_grammar",residue==="");
 const render=Function("state","evaluated","passed","walletObserved","wallet","observerError","return "+expr+";");
 const marker="HG_NATIVE_HUNTER_REMATERIALIZATION ";
 check("exact_console_prefix",helper.includes('System.out.println("'+marker+'"+pretty.replace("\\n",""))'));
 const cases=[];
 for(const [name,args]of [
   ["first_false",["captured",'"1"','"0"',false,"null",false]],
   ["second_false",["captured",'"3"','"1"',false,"null",false]],
   ["third_false",["captured",'"7"','"3"',false,"null",false]],
   ["fourth_false",["captured",'"15"','"7"',false,"null",false]],
   ["fifth_false_long_min",["captured",'"31"','"15"',true,'"-9223372036854775808"',false]],
   ["fifth_false_int_min",["captured",'"31"','"15"',true,'"-2147483648"',false]],
   ["partial_width",["partial",'"31"','"31"',true,'"-9223372036854775808"',true]],
   ["allocation_unavailable",["unavailable","null","null",false,"null",false]],
   ["conservative_independent_field_width",["unavailable",'"31"','"31"',true,'"-9223372036854775808"',false]]
 ]){
   const pretty=render(...args),line=marker+pretty.replace(/\n/g,""),obj=JSON.parse(pretty);
   check("json_"+name,obj.kind==="native_hunter_rematerialization_original_operands"&&obj.guard_result===false);
   check("ascii_"+name,/^[\x00-\x7f]*$/.test(pretty));
   const row={name,pretty_bytes:H.utf8(pretty).length,pretty_max_line:Math.max(...pretty.split("\n").map(x=>x.length)),prefixed_console_bytes:H.utf8(line).length,prefixed_console_with_LF_bytes:H.utf8(line).length+1,prefixed_console_with_CRLF_bytes:H.utf8(line).length+2};
   check("body_bound_"+name,row.pretty_bytes<=2048);check("pretty_line_bound_"+name,row.pretty_max_line<=512);check("full_prefixed_console_bound_"+name,row.prefixed_console_with_CRLF_bytes<=512);
   cases.push(row);
 }
 const refusalMatch=helper.match(/pretty=("(?:\\.|[^"\\])*");\n                try\{/);
 check("fixed_refusal_literal",!!refusalMatch);
 const refusal=JSON.parse(refusalMatch[1]),refusalJSON=JSON.parse(refusal),refusalLine=marker+refusal.replace(/\n/g,"");
 check("refusal_shape",refusalJSON.state==="refused"&&refusalJSON.reason==="complete_component_bound");
 check("refusal_bounds",H.utf8(refusal).length<=2048&&Math.max(...refusal.split("\n").map(x=>x.length))<=512&&H.utf8(refusalLine).length+2<=512);
 check("bounded_masks",helper.includes("observation.evaluatedMask|=bit;if(original)observation.trueMask|=bit;")&&[...expression.matchAll(/Observation\.test\(rematerializationObservation,(\d+),/g)].map(x=>x[1]).join(",")==="1,2,4,8,16");
 return{schema:1,status:"CLEAR_HUNTER_REMATERIALIZATION_OBSERVATION_SOURCE_ONLY",check_count:checks.length,checks,identities,
 typing:{source:identities.transport_service,source_span:hunter,return_signature:balance,
 conclusion:"Existing compiled source constrains marketGold to an integral-compatible call/return boundary. Int/long overloads return the exact passed primitive; the installed field descriptor is not claimed."},
 output:{cases,conservative_max_pretty_bytes:Math.max(...cases.map(x=>x.pretty_bytes)),conservative_max_prefixed_console_bytes:Math.max(...cases.map(x=>x.prefixed_console_bytes)),conservative_max_prefixed_console_with_CRLF_bytes:Math.max(...cases.map(x=>x.prefixed_console_with_CRLF_bytes)),
 refusal:{pretty_bytes:H.utf8(refusal).length,prefixed_console_bytes:H.utf8(refusalLine).length,prefixed_console_with_CRLF_bytes:H.utf8(refusalLine).length+2},model_not_observation:true},
 limitations:["Evaluation bits describe successful original Boolean returns captured by the tap; partial/error/unavailable state must be respected.",
 "An abrupt original operand bypasses message publication and reaches the unchanged outer cleanup. No false-result packet is promised for an abrupt operand.",
 "CREATE_NEW preserves an existing file rather than overwrite it; file-write failure is contained and the one bounded console attempt remains independent.",
 "No installed field descriptor, Java compilation, JVM/native invocation, new original acquisition or runtime qualification is asserted."]};
}

