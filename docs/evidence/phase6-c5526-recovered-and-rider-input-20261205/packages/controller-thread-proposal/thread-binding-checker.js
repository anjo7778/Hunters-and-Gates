function checkControllerThreadProposal(I,G){
 "use strict";
 const checks=[];function ok(v,n){if(!v)throw Error("CONTROLLER_THREAD:"+n);checks.push(n);}
 const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const D=JSON.parse(I.derivation),A=JSON.parse(I.derived),C=A.original_components.rail_boarding_controller_observation;
 const expected={before:"2df0418a150d7c4fb1a154fd1a015adc22fca466",candidate:"70588b5b9351d49b1c4da0ca257b5d70f1d1315f",world:"37dd9dd1db03858a50a639d3e721d33f04b7d922",transit:"48c24b1671b01ea92fdc3a420f92bc0c83766e48",watchdog:"2463c834d44120840a6cbc40218e873d90739f9b",entrypoint:"42e59f96404639b0c34d2e3689e860913b497ef4",derived:"3567746561743b69ac169ca64e49a0c2a5a4b9b4"};
 for(const[k,sha]of Object.entries(expected))ok(G.identity(I[k]).git_blob===sha,"full_source_"+k);
 ok(D.edits.length===3,"exact_three_spans");
 let cur=I.before;
 for(const[i,e]of D.edits.entries()){ok(cur.slice(e.at,e.at+e.before.length)===e.before,"forward_span_"+i);cur=cur.slice(0,e.at)+e.after+cur.slice(e.at+e.before.length);}
 ok(cur===I.candidate,"whole_forward");
 for(let i=D.edits.length-1;i>=0;i--){const e=D.edits[i];ok(cur.slice(e.at,e.at+e.after.length)===e.after,"reverse_span_"+i);cur=cur.slice(0,e.at)+e.before+cur.slice(e.at+e.after.length);}
 ok(cur===I.before,"whole_reverse");
 function applyPatch(source,reverse){
  const a=source.split("\n"),out=[];let at=0;const lines=I.patch.split("\n");let hunks=0;
  for(let i=2;i<lines.length;i++){
   const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);if(!m)continue;hunks++;
   const start=Number(m[reverse?3:1])-1;ok(start>=at,"patch_order_"+reverse+"_"+hunks);out.push(...a.slice(at,start));at=start;let consumed=0,produced=0;
   while(++i<lines.length&&!lines[i].startsWith("@@ ")){
    const line=lines[i],mark=line[0];if(mark!=="-"&&mark!=="+"&&mark!==" ")continue;
    const consume=mark===" "||mark===(reverse?"+":"-"),produce=mark===" "||mark===(reverse?"-":"+");
    if(consume){ok(a[at]===line.slice(1),"patch_source_line_"+reverse+"_"+hunks+"_"+consumed);at++;consumed++;}
    if(produce){out.push(line.slice(1));produced++;}
   }
   i--;ok(consumed===Number(m[reverse?4:2])&&produced===Number(m[reverse?2:4]),"patch_counts_"+reverse+"_"+hunks);
  }
  ok(hunks===2,"two_patch_hunks_"+reverse);out.push(...a.slice(at));return out.join("\n");
 }
 ok(applyPatch(I.before,false)===I.candidate,"whole_unified_forward");
 ok(applyPatch(I.candidate,true)===I.before,"whole_unified_reverse");
 const a=I.before.indexOf("    private boolean current(){"),b=I.candidate.indexOf("    private boolean current(){");
 ok(I.before.slice(a)===I.candidate.slice(b),"entire_current_through_EOF_exact");
 ok(I.entrypoint.includes("if (modern) new RenderedModernWorldSmoke();"),"entrypoint_direct_constructor");
 ok(I.world.includes("railControllerObservation=RailBoardingControllerObservation.create(watchdog,!FERRY_ONLY&&orderProbe==null);"),"constructor_creates_observer");
 ok((I.world.match(/RailBoardingControllerObservation\.step\(/g)||[]).length===1,"single_World_step_bridge");
 ok(I.world.includes("private void tick(ClientTickEvent.Post e)")&&I.world.includes("if(step.done.getAsBoolean())"),"client_tick_owns_controller_step");
 ok((I.world.match(/armNextStep\(/g)||[]).length===3,"two_tick_calls_one_arm_definition");
 ok(I.candidate.includes("private long clientThread=-1;"),"unbound_before_client_step");
 const step=I.candidate.slice(I.candidate.indexOf("    static void step("),b);
 ok(step.indexOf("if(observation.closed)return;")<step.indexOf("long currentThread="),"closed_refuses_before_thread_binding");
 ok(step.indexOf("observation.clientThread!=currentThread")<step.indexOf("observation.stepContext=null"),"wrong_thread_cannot_replace_step_context");
 ok(step.indexOf("if(!observation.publication.bind(")<step.indexOf("if(observation.clientThread==-1)observation.clientThread=currentThread;"),"first_owner_requires_accepted_publication_bind");
 ok((I.candidate.match(/observation\.clientThread=currentThread/g)||[]).length===1,"only_one_assignment_site");
 ok(I.watchdog.includes("state.sequence()!=step||step<=this.step"),"existing_publication_sequence_guard");
 ok(I.transit.indexOf("var controllerScope=controllerPostureScope(ride,leg);")<I.transit.indexOf("leg.railPending=server.submit"),"posture_scope_captured_on_client_before_submit");
 ok(I.transit.includes("leg.railObserver.read(player,controllerRequested=leg.vehicle),railServerPosture"),"original_server_read_and_argument_order_unmodified");
 ok(A.original_report_identity.git_blob==="c10a599bf4ac7f2e117463e99beceb2f9af0cfbf"&&A.original_report_identity.bytes===881236,"actual_derived_report_binding");
 ok(A.issues.length===0&&C.closed===true&&C.step==="786"&&C.publication==="787"&&C.contexts.length===0,"actual_closed_empty_component");
 ok(same(C.counts,["0","0","0","51030","0","0"])&&C.last_error===null&&C.saturated===false,"actual_wrong_thread_counter_only");
 return{schema:1,kind:"controller_thread_binding_proposal_static_proof",passed:true,checks,check_count:checks.length,before:G.identity(I.before),candidate:G.identity(I.candidate),unchanged_current_through_EOF:G.identity(I.before.slice(a)),runtime_or_report_parser_invocations:0,scope:"Exact source/custody facts and reversible observation-only proposal; no gameplay correction or runtime success claim."};
}
