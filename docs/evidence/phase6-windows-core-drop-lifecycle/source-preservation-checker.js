(function verifyDropWitness(input,H){
 const fail=m=>{throw Error("DROP_WITNESS_"+m);},check=(ok,m)=>{if(!ok)fail(m);};
 const {base,candidate,edits,patch,projectionCode}=input;
 check(H.blob(base)==="23bb3e48335c8dac49041152843f898a2d3f0cbb","BASE");
 let forward=base;for(const e of edits){check(forward.slice(e.index,e.index+e.before.length)===e.before,"INDEX_FORWARD");forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);}
 check(forward===candidate,"FULL_FORWARD");
 let reverse=candidate;for(const e of edits.slice().reverse()){check(reverse.slice(e.index,e.index+e.after.length)===e.after,"INDEX_REVERSE");reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
 check(reverse===base,"FULL_REVERSE");
 function apply(source,back){
  const lines=source.split("\n");check(lines.pop()==="","SOURCE_NEWLINE");const p=patch.split("\n");check(p.pop()==="","PATCH_NEWLINE");
  let cursor=0,out=[],hunks=0,k=0;
  while(k<p.length&&!p[k].startsWith("@@"))k++;
  while(k<p.length){
   const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(p[k++]);check(!!m,"HUNK_HEADER");
   const start=Number(m[back?3:1])-1,expected=Number(m[back?4:2]),target=Number(m[back?2:4]);
   check(start>=cursor,"HUNK_ORDER");out.push(...lines.slice(cursor,start));cursor=start;let consumed=0,added=0;
   while(k<p.length&&!p[k].startsWith("@@")){
    const tag=p[k][0],text=p[k++].slice(1);check([" ","-","+"].includes(tag),"TAG");
    const actual=back?(tag==="-"?"+":tag==="+"?"-":" "):tag;
    if(actual!="+"){check(lines[cursor]===text,"CONTEXT_OR_DELETE");cursor++;consumed++;}
    if(actual!="-"){out.push(text);added++;}
   }
   check(consumed===expected&&added===target,"HUNK_COUNTS");hunks++;
  }
  out.push(...lines.slice(cursor));return {text:out.join("\n")+"\n",hunks};
 }
 const pf=apply(base,false),pr=apply(candidate,true);
 check(pf.text===candidate&&pr.text===base,"PATCH_WHOLE");
 function method(source,name){
  const re=new RegExp("(?:public|private) static [^\\n{]+\\b"+name+"\\("),m=re.exec(source);check(!!m,"METHOD_"+name);
  const start=m.index,open=source.indexOf("{",start);let depth=0,quote="",line=false,block=false;
  for(let i=open;i<source.length;i++){
   const c=source[i],next=source[i+1];
   if(line){if(c==="\n")line=false;continue;}
   if(block){if(c==="*"&&next==="/"){block=false;i++;}continue;}
   if(quote){if(c==="\\"){i++;continue;}if(c===quote)quote="";continue;}
   if(c==="/"&&next==="/"){line=true;i++;continue;}
   if(c==="/"&&next==="*"){block=true;i++;continue;}
   if(c==='"'||c==="'"){quote=c;continue;}
   if(c==="{")depth++;if(c==="}"&&--depth===0)return source.slice(start,i+1);
  }fail("UNCLOSED_"+name);
 }
 const names=["begin","end","observe","fact","result","discovery","profile","commerce","target","targetAlive","captureFirstLiveTarget","beginTargetAssignment","endTargetAssignment","coordinate","bounded","reportFirstLiveTarget","query","enterCollect","enterOwner","leave","owner","party","loaded","position"];
 for(const name of names)check(method(base,name)===method(candidate,name),"PROTECTED_"+name);
 check(method(candidate,"arm").replace("armDropObservation(watch);","")===method(base,"arm"),"ARM_BRIDGE");
 check(method(candidate,"finish").replace("            finishDropObservation(watch,trigger);\n","")===method(base,"finish"),"FINISH_BRIDGE");
 check(method(candidate,"close").replace("        closeDropObservation(watch);\n","")===method(base,"close"),"CLOSE_BRIDGE");
 const added=edits.map(e=>e.after).join("\n");
 for(const forbidden of [".setCanPickup(",".setItem(",".setTarget(",".setPickUpDelay(",".setDefaultPickUpDelay(",".discard(",".teleportTo(",".getInventory(",".addFreshEntity(","EVENT_BUS.post("])
  check(!added.includes(forbidden),"MUTATOR_"+forbidden);
 check((candidate.match(/getOriginalStack\(\)/g)||[]).length===1&&(candidate.match(/getCurrentStack\(\)/g)||[]).length===1,"POST_SCALARS_ONCE");
 check(candidate.includes("if(item!=watch.drop)return;")&&candidate.includes("watch.thread!=Thread.currentThread()")&&candidate.includes("item.level()!=state.level"),"EXACT_SCOPE");
 check(candidate.includes("pre=new DropRows(64),post=new DropRows(16),leave=new DropRows(4)")&&candidate.includes("if(sequence>rows.limit){rows.omitted++;return;}"),"ROW_BOUNDS");
 check(candidate.includes("kind==2&&!state.stackRequested")&&candidate.includes("frames.skip(1).limit(25)")&&candidate.includes("Math.min(24,captured.size())"),"STACK_BOUNDS");
 check((candidate.match(/row\.put\("first_leave_stack"/g)||[]).length===1,"STACK_STORED_ONCE");
 check(candidate.includes("state.level=null;watch.dropObservation=null;"),"CLEAR_ADDED_REFERENCES");
 check(candidate.includes("disableHtmlEscaping().setPrettyPrinting()")&&candidate.includes('LogUtils.getLogger().warn("HG_NPC_CORE_DROP_UNAVAILABLE payload_bound")'),"COMPLETE_PAYLOAD_FALLBACK");
 const project=eval(projectionCode)(H);
 check(project.projection_bytes<=8192&&project.longest_line<=512,"SERIALIZED_ASCII_PROJECTION");
 const constructorProjection=project.json.replaceAll("s".repeat(128),"c".repeat(121)+"<init>:");
 check(H.utf8(constructorProjection).length===project.projection_bytes,"CONSTRUCTOR_LITERAL_SIZE");
 return {schema:1,status:"STATIC_SOURCE_PRESERVATION_AND_SERIALIZATION_PROJECTION_CLEAR",base:H.identity(base),candidate:H.identity(candidate),patch:H.identity(patch),indexed_edits:edits.length,strict_patch_hunks:pf.hunks,protected_original_methods:names,three_original_methods_exact_after_only_observer_bridge_removal:true,full_forward_reverse:true,full_patch_forward_reverse:true,
  bounds:{pre:64,post:16,leave:4,retained_first_latest_per_kind:true,first_leave_stack_requests:1,retained_stack_frames:24,frame_chars:128,payload_bytes:8192,line_chars:512,ascii_projection_bytes:project.projection_bytes,ascii_projection_longest_line:project.longest_line,ascii_headroom:8192-project.projection_bytes},
  projection_scope:"Pure V8 complete pretty-JSON shape with all six rows, 24 128-character frames, 128-character actor types/trigger, maximum digit widths and unknown-relation strings. New Gson disables HTML escaping; constructor angle brackets add no JSON expansion. This is not a JVM/Gson execution or a universal Unicode guarantee; complete runtime payload and line refusal remains.",
  no_java_compile:true,no_native_execution:true,no_original_endpoint_request:true,no_ref_change:true};
})