(function verifyDropWitness(input,H){
 const fail=m=>{throw Error(m);};
 const expect=(x,m)=>{if(!x)fail(m);};
 const pins={base:"23bb3e48335c8dac49041152843f898a2d3f0cbb",candidate:"b212dbacd6ddb971b5d91521b9dd4ec0ca058619",patch:"a4f04e0723af24f2d779677a6ba4404a76529713",derivation:"1e6b89cc78094fee501716fcc29acbc1f911fb26",projection:"20db85bb2218e48796ff929841327c642674d9cc"};
 for(const [k,sha] of Object.entries(pins))expect(H.blob(input[k])===sha,"input hash "+k);
 const edit=JSON.parse(input.derivation);let forward=input.base;
 for(const [i,e] of edit.edits.entries()){
  expect(forward.slice(e.index,e.index+e.before.length)===e.before,"indexed forward "+i);
  forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);
 }
 expect(forward===input.candidate,"indexed whole forward");
 let reverse=input.candidate;
 for(const [i,e] of edit.edits.entries().toArray().reverse()){
  expect(reverse.slice(e.index,e.index+e.after.length)===e.after,"indexed reverse "+i);
  reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);
 }
 expect(reverse===input.base,"indexed whole reverse");
 function applyUnified(source,reverse){
  const original=source.split("\n");expect(original.pop()==="","source newline");
  const patch=input.patch.split("\n");expect(patch.pop()==="","patch newline");
  let cursor=0,out=[],hunks=0;
  for(let i=0;i<patch.length;){
   if(!patch[i].startsWith("@@ ")){expect(hunks===0||/^(?:diff --git|index |--- |\+\+\+ )/.test(patch[i]),"unexpected patch metadata");i++;continue;}
   const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(patch[i++]);expect(!!m,"hunk header");
   const start=Number(m[reverse?3:1])-1,need=Number(m[reverse?4:2]??1),gain=Number(m[reverse?2:4]??1);
   expect(start>=cursor,"hunk overlap");out.push(...original.slice(cursor,start));cursor=start;
   let consumed=0,produced=0;
   while(i<patch.length&&!patch[i].startsWith("@@ ")){
    const line=patch[i++];let sign=line[0];expect(sign===" "||sign==="+"||sign==="-","hunk line");
    if(reverse)sign=sign==="+"?"-":sign==="-"?"+":sign;
    const body=line.slice(1);
    if(sign!="+"){expect(original[cursor]===body,"hunk exact context "+cursor);cursor++;consumed++;}
    if(sign!="-"){out.push(body);produced++;}
   }
   expect(consumed===need&&produced===gain,"hunk cardinality");hunks++;
  }
  out.push(...original.slice(cursor));return{value:out.join("\n")+"\n",hunks};
 }
 const uf=applyUnified(input.base,false),ur=applyUnified(input.candidate,true);
 expect(uf.value===input.candidate&&ur.value===input.base,"unified whole reversal");
 function methods(source){
  const found=new Map(),rx=/^[ \t]*(?:public|private) static [\w<>,? \[\]]+\s+(\w+)\(/gm;let m;
  while((m=rx.exec(source))){
   const name=m[1],brace=source.indexOf("{",rx.lastIndex);expect(brace>=0,"method brace");
   let depth=0,state="code",escaped=false,end=-1;
   for(let i=brace;i<source.length;i++){
    const c=source[i],n=source[i+1];
    if(state==="line"){if(c==="\n")state="code";continue;}
    if(state==="block"){if(c==="*"&&n==="/"){state="code";i++;}continue;}
    if(state==="string"||state==="char"){if(escaped){escaped=false;continue;}if(c==="\\"){escaped=true;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}
    if(c==="/"&&n==="/"){state="line";i++;continue;}
    if(c==="/"&&n==="*"){state="block";i++;continue;}
    if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}
    if(c==="{")depth++;else if(c==="}"&&--depth===0){end=i+1;break;}
   }
   expect(end>brace,"method end "+name);expect(!found.has(name),"overloaded "+name);
   found.set(name,source.slice(m.index,end));rx.lastIndex=end;
  }
  return found;
 }
 const oldMethods=methods(input.base),newMethods=methods(input.candidate),bridges={
 arm:["NativeCoreDamageObservation.arm(watch);armDropObservation(watch);","NativeCoreDamageObservation.arm(watch);"],
 finish:["            finishDropObservation(watch,trigger);\n",""],
 close:["        closeDropObservation(watch);\n",""]
 };
 const preserved=[];
 for(const [name,body] of oldMethods){
  expect(newMethods.has(name),"missing method "+name);let value=newMethods.get(name);
  if(bridges[name]){const [a,b]=bridges[name];expect(value.split(a).length===2,"unique bridge "+name);value=value.replace(a,b);}
  else preserved.push(name);
  expect(value===body,"method preservation "+name);
 }
 expect(preserved.length===24,"protected method count");
 const candidate=input.candidate;
 function unique(s){expect(candidate.split(s).length===2,"unique literal "+s);}
 unique('row.put("first_leave_stack",state.firstLeaveStack);');
 unique('StackWalker.getInstance().walk(frames->frames.skip(1).limit(25)');
 expect(candidate.includes('if(kind==2&&!state.stackRequested){\n                    state.stackRequested=true;'),"stack once gate");
 expect(candidate.includes('if(item!=watch.drop)return;'),"exact item reference");
 expect(candidate.includes('if(watch.thread!=Thread.currentThread()){state.wrongThread++;return;}'),"thread gate");
 expect(candidate.includes('item.level()!=state.level||(kind==2&&((EntityLeaveLevelEvent)event).getLevel()!=state.level)'),"world gate");
 expect(candidate.includes('state.pre:kind==1?state.post:state.leave'),"separate event caps");
 expect(candidate.includes('final DropRows pre=new DropRows(64),post=new DropRows(16),leave=new DropRows(4);'),"capture bounds");
 expect(candidate.includes('if(sequence>rows.limit){rows.omitted++;return;}'),"cap before metadata/stack");
 expect(candidate.includes('if(!state.cleanupComplete)unregisterDropListeners(state);\n            var row='),"unregister before payload");
 expect(candidate.includes('if(json.getBytes(StandardCharsets.UTF_8).length>8192||json.lines().anyMatch(line->line.length()>512))'),"complete byte/line bound");
 expect(candidate.includes('new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create().toJson(row)'),"new record serializer");
 const newSection=candidate.slice(candidate.indexOf("    // Public event witness"),candidate.indexOf("    private static List<Double> position"));
 expect(!/\.setCanPickup\(|\.setCanceled\(|\.setItem\(|\.discard\(|\.setTarget\(|\.teleportTo\(|\.getInventory\(|\.getPersistentData\(|\.getChunk\(/.test(newSection),"new authority/mutation call");
 const project=new Function("return ("+input.projection+")")()(H);
 expect(project.projection_bytes===8079&&project.longest_line===152,"ASCII projection measurement");
 expect(!/[\u0080-\uffff]/.test(project.json),"projection ASCII");
 const finish=newMethods.get("finishDropObservation"),keys=[...finish.matchAll(/row\.put\("([^"]+)"/g)].map(m=>m[1]);
 expect(JSON.stringify(keys)===JSON.stringify(Object.keys(project.record)),"complete projected top-level fields");
 expect(project.record.first_leave_stack.length===24&&project.record.first_leave_stack.every(s=>s.length===128),"projection stack");
 const count=(s,t)=>s.split(t).length-1;
 expect(count(project.json,'"first_leave_stack"')===1,"projected stack once");
 return{schema:1,kind:"independent_original_drop_witness_exact_scope_proof",base:H.identity(input.base),candidate:H.identity(input.candidate),indexed_edits:edit.edits.length,unified_hunks:uf.hunks,full_forward_reverse_exact:true,protected_original_methods:preserved,arm_finish_close_restored_by_three_exact_bridges:true,exact_reference_thread_world_gates:true,actual_recipient_not_filtered:true,one_separate_stack_list:true,capture_caps_checked_before_retention:true,complete_payload_runtime_limits:{bytes:8192,line_characters:512},ascii_projection:{bytes:project.projection_bytes,longest_line:project.longest_line,top_level_fields:keys.length,retained_event_rows:6,stack_frames:24,stack_characters_per_frame:128,headroom_bytes:8192-project.projection_bytes,scope:"V8 sizing of the complete supplied ASCII shape only, not a universal bound for escaped or non-ASCII text and not Java/Gson execution; actual complete-payload runtime checks remain authoritative."},performed:"Saved source/hash/patch/index reconstruction plus explicit ASCII-size projection. No Java/native execution, original endpoint, accepted transport parse, or source mutation."};
})