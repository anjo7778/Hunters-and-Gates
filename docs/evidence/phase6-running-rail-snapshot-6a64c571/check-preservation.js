(function checkRunningSnapshot(get, identity){
"use strict";
const need=(x,m)=>{if(!x)throw new Error("RUNNING_SNAPSHOT_CHECK_"+m);};
const before=get("helper-before"),after=get("helper-after"),wb=get("world-before"),wa=get("world-after"),addition=get("addition"),patch=get("patch"),replacements=get("world-replacements");
const oldComment="    /** Called only for passed/failed publication; running/step reports never serialize this observer. */\n";
const newComment="    /** Called only for passed/failed publication; closes observation and releases original actor references. */\n";
need(after.replace(addition+newComment,oldComment)===before,"WHOLE_HELPER_REVERSAL");
need(after.slice(after.indexOf("    public static Map<String,Object> finishAndSnapshot()"))===before.slice(before.indexOf("    public static Map<String,Object> finishAndSnapshot()")),"TERMINAL_BODY_EXACT");
let restored=wa;for(const[a,b]of replacements){need(restored.split(b).length===2,"UNIQUE_WORLD_REVERSAL");restored=restored.replace(b,a);}need(restored===wb,"WHOLE_WORLD_REVERSAL");
const fields=["CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024","OPERAND_LIMIT=24,GUIDE_CONTEXT_LIMIT=3,GUIDE_FIRST_LIMIT=2,GUIDE_LAST_LIMIT=6,GUIDE_PATH_LIMIT=32"];
for(const f of fields)need(before.includes(f)&&after.includes(f),"CAPS_EXACT");
need(!/\b(?:closed|active|session|observerErrors|eventsObserved|eventsDropped|callsCreated|contextsCreated|contextsDropped|sessionsCreated|guideContextsDropped)\s*=(?!=)/.test(addition),"NO_OBSERVER_FIELD_ASSIGNMENT");
need(!/\b(?:FIRST|LAST|CONTEXTS|GUIDES)\.(?:clear|add|remove|put)/.test(addition),"NO_BUFFER_MUTATION");
need(!/\b(?:getUUID|getSingleplayerServer|getGameTime|getBlockState|getChunk|submit|execute|send|startRiding|stopRiding|error|finishAndSnapshot)\s*\(/.test(addition),"NO_WORLD_NATIVE_OR_CLOSURE_CALL");
need(addition.includes('\n            }\n            byte[] encoded=new GsonBuilder()'),"ENCODE_AFTER_LOCK");
need(addition.includes('out.put("observation_closed",false);')&&addition.includes('out.put("snapshot_is_terminal",false);')&&addition.includes('out.put("snapshot_captured_nanos",Long.toString(System.nanoTime()));'),"EXPLICIT_NONTERMINAL_TIME");
need(addition.includes('if(encoded.length>OUTPUT_BYTES)')&&addition.includes('"output_cap_exceeded",true'),"OUTPUT_CAP");
need(wa.split("RailPassengerProtocolObservation.currentSnapshot()").length===2,"ONE_SNAPSHOT_CALL_SITE");
need(wa.includes('if(System.nanoTime()-memorySampleAt>=15_000_000_000L){\n                sampleMemory();\n                if(RailPassengerProtocolObservation.enabled())railProtocolEvidence=RailPassengerProtocolObservation.currentSnapshot();\n                report("running",null);'),"EXISTING_15S_ONLY");
need(wa.includes('?RailPassengerProtocolObservation.finishAndSnapshot():railProtocolEvidence;'),"STEP_REPORT_REUSES_CACHE");
need(wa.includes('if("passed".equals(status)||"failed".equals(status))ModernRuntimeCostProbe.finishSlowTickObservation();\n        evidence.put("runtime_cost",ModernRuntimeCostProbe.snapshot());'),"TERMINAL_SAMPLER_CLOSE_BOUNDARY");
function apply(source,section,reverse){
 const input=source.slice(0,-1).split("\n"),lines=section.split("\n"),output=[];let consumed=0,hunks=0;
 for(let i=0;i<lines.length;i++){
  if(!lines[i].startsWith("@@ "))continue;
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@/.exec(lines[i]);need(m,"HUNK_HEADER");
  const start=Number(m[reverse?3:1])-1,expectedOld=Number(m[reverse?4:2]),expectedNew=Number(m[reverse?2:4]);
  need(start>=consumed,"HUNK_ORDER");output.push(...input.slice(consumed,start));consumed=start;let oldCount=0,newCount=0;hunks++;
  for(i++;i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ");i++){
   const line=lines[i];if(line===""&&i===lines.length-1)continue;
   const mark=line[0],text=line.slice(1);need(mark===" "||mark==="+"||mark==="-","HUNK_LINE");
   const inputLine=mark===" "||mark===(reverse?"+":"-"),outputLine=mark===" "||mark===(reverse?"-":"+");
   if(inputLine){need(input[consumed]===text,"HUNK_EXACT_CONTEXT");consumed++;oldCount++;}
   if(outputLine){output.push(text);newCount++;}
  }
  need(oldCount===expectedOld&&newCount===expectedNew,"HUNK_COUNTS");i--;
 }
 output.push(...input.slice(consumed));return{source:output.join("\n")+"\n",hunks};
}
const sections=patch.split(/(?=^diff --git )/m).filter(Boolean);need(sections.length===2,"TWO_PATCH_FILES");
const hb=apply(before,sections[0],false),ha=apply(after,sections[0],true),wf=apply(wb,sections[1],false),wr=apply(wa,sections[1],true);
need(hb.source===after&&ha.source===before&&wf.source===wa&&wr.source===wb,"BIDIRECTIONAL_PATCH_EXACT");
return{schema:1,kind:"pure_v8_source_preservation_checks",status:"PASS",base_commit:"6a64c571c609a5d9c7c17ddfe90481d7fe7f669d",
 helper_before:identity(before),helper_after:identity(after),world_before:identity(wb),world_after:identity(wa),patch:identity(patch),
 whole_source_reversal:true,terminal_function_body_byte_identical:true,exact_forward_and_reverse_hunks:hb.hunks+wf.hunks,
 original_context_event_guide_operand_output_caps_preserved:true,no_observer_state_or_buffer_mutation_in_accessor:true,
 new_native_world_authority_queries:false,serialization_outside_observer_lock:true,one_accessor_call_at_existing_15s_cadence:true,
 step_reports_reuse_captured_snapshot:true,terminal_sampler_cleanup_only:true,
 composition_dependency:"ModernRuntimeCostProbe.finishSlowTickObservation() supplied by separately reviewed native peer delta.",
 limits:"Source preservation checks only, not Java compilation, native execution, real serialization timing or a universal payload-fit guarantee."};
})