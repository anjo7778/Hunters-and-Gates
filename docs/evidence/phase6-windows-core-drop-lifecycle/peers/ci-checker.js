function auditDropWitness(input,G){
 const checks=[];function need(name,value,detail){checks.push({name,passed:Boolean(value),...(detail===undefined?{}:{detail})});if(!value)throw Error(name);}
 const {base,candidate,patch,indexed}=input;
 const expected={base:"23bb3e48335c8dac49041152843f898a2d3f0cbb",candidate:"b212dbacd6ddb971b5d91521b9dd4ec0ca058619",patch:"a4f04e0723af24f2d779677a6ba4404a76529713",indexed:"1e6b89cc78094fee501716fcc29acbc1f911fb26"};
 for(const k of Object.keys(expected))need(k+"_Git_identity",G.identity(input[k]).git_blob===expected[k]);
 const derivation=JSON.parse(indexed);need("seven_indexed_spans",derivation.edits.length===7);
 let current=base;for(const [i,e]of derivation.edits.entries()){need("indexed_forward_"+(i+1),current.slice(e.index,e.index+e.before.length)===e.before);current=current.slice(0,e.index)+e.after+current.slice(e.index+e.before.length);}
 need("indexed_whole_forward",current===candidate);
 for(let i=derivation.edits.length-1;i>=0;i--){const e=derivation.edits[i];need("indexed_reverse_"+(i+1),current.slice(e.index,e.index+e.after.length)===e.after);current=current.slice(0,e.index)+e.before+current.slice(e.index+e.after.length);}
 need("indexed_whole_reverse",current===base);
 function unified(source,reverse){
   const lines=source.split("\n");need("source_final_newline_"+reverse,lines.pop()==="");
   const patchLines=patch.split("\n"),out=[];let cursor=0,hunks=0;
   for(let i=0;i<patchLines.length;i++){
     const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(patchLines[i]);if(!m)continue;
     const os=Number(m[reverse?3:1])-1,oc=Number(m[reverse?4:2]??1),ns=Number(m[reverse?1:3])-1,nc=Number(m[reverse?2:4]??1);
     if(os<cursor)throw Error("patch overlaps");out.push(...lines.slice(cursor,os));if(out.length!==ns)throw Error("new coordinate mismatch");
     const before=[],after=[];let j=i+1;
     for(;j<patchLines.length;j++){const l=patchLines[j];if(l.startsWith("@@")||l.startsWith("diff --git"))break;if(l==="")break;if(l[0]==="\\")throw Error("unsupported non-newline patch");
       if(![" ","+","-"].includes(l[0]))throw Error("unexpected patch line");
       const sign=reverse?(l[0]==="+"?"-":l[0]==="-"?"+":" "):l[0];
       if(sign!=="+")before.push(l.slice(1));if(sign!=="-")after.push(l.slice(1));
     }
     if(before.length!==oc||after.length!==nc)throw Error("hunk counts mismatch");
     if(lines.slice(os,os+oc).join("\n")!==before.join("\n"))throw Error("literal hunk mismatch");
     out.push(...after);cursor=os+oc;hunks++;i=j-1;
   }
   out.push(...lines.slice(cursor));need("six_unified_hunks_"+reverse,hunks===6);return out.join("\n")+"\n";
 }
 need("unified_whole_forward",unified(base,false)===candidate);
 need("unified_whole_reverse",unified(candidate,true)===base);
 function method(source,name){
   const re=new RegExp("^[ \\t]*(?:public|private) static [^{;\\n]*\\b"+name+"\\(","mg");const matches=[...source.matchAll(re)];if(matches.length!==1)throw Error("method declaration "+name);
   const start=matches[0].index,brace=source.indexOf("{",start);let depth=0,quote="",line=false,block=false;
   for(let i=brace;i<source.length;i++){const c=source[i],n=source[i+1];if(line){if(c==="\n")line=false;continue;}if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}if(quote){if(c==="\\"){i++;continue;}if(c===quote)quote="";continue;}if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}if(c==='"'||c==="'"){quote=c;continue;}if(c==="{")depth++;if(c==="}"&&--depth===0)return source.slice(start,i+1);}
   throw Error("unclosed method "+name);
 }
 const protectedNames=["begin","end","observe","fact","result","discovery","profile","commerce","target","targetAlive","captureFirstLiveTarget","beginTargetAssignment","endTargetAssignment","coordinate","bounded","reportFirstLiveTarget","query","enterCollect","enterOwner","leave","owner","party","loaded","position"];
 for(const name of protectedNames)need("original_method_exact_"+name,method(base,name)===method(candidate,name));
 const bridges={arm:"armDropObservation(watch);",finish:"            finishDropObservation(watch,trigger);\n",close:"        closeDropObservation(watch);\n"};
 for(const[name,bridge]of Object.entries(bridges)){const now=method(candidate,name);need("single_bridge_"+name,now.split(bridge).length===2);need("original_method_after_bridge_"+name,now.replace(bridge,"")===method(base,name));}
 const added=derivation.edits[6].after;
 need("no_new_gameplay_mutators",!/\.(?:setCanPickup|setItem|setTarget|setPickUpDelay|setDefaultPickUpDelay|discard|remove|teleportTo|playerTouch|setHealth|setInvulnerable)\s*\(/.test(added));
 need("no_new_inventory_or_authority_lookup",!/\.(?:getInventory|npcParty|owner|collect|issue|awaken|setNoAi)\s*\(/.test(added));
 need("three_lowest_noncancelling_listeners",(added.match(/addListener\(EventPriority\.LOWEST,false,/g)||[]).length===3);
 need("caps_literal",added.includes("final DropRows pre=new DropRows(64),post=new DropRows(16),leave=new DropRows(4);")&&added.includes(".limit(25)")&&added.includes("Math.min(24,captured.size())")&&added.includes("line.length()>512")&&added.includes("length>8192"));
 need("activate_after_complete_registration",added.indexOf("state.registrationComplete=true;state.active=true;")>added.indexOf("EntityLeaveLevelEvent.class,DROP_LEAVE"));
 need("identity_thread_world_before_rows",added.indexOf("if(item!=watch.drop)return;")<added.indexOf("var rows=kind==0")&&added.indexOf("watch.thread!=Thread.currentThread()")<added.indexOf("var rows=kind==0")&&added.indexOf("item.level()!=state.level")<added.indexOf("var rows=kind==0"));
 need("attempt_cap_before_snapshot_allocations",added.indexOf("if(sequence>rows.limit)")<added.indexOf("long nano=System.nanoTime()")&&added.indexOf("if(sequence>rows.limit)")<added.indexOf("var row=new LinkedHashMap<String,Object>();"));
 need("new_refs_cleared",added.includes("state.level=null;watch.dropObservation=null;"));
 return {schema:1,status:"STATIC_INDEPENDENT_SOURCE_AND_API_REVIEW_CLEAR",checks,counts:{indexed_spans:7,unified_hunks:6,unchanged_methods:24,bridges:3},inputs:Object.fromEntries(Object.entries(input).filter(([k])=>Object.keys(expected).includes(k)).map(([k,v])=>[k,G.identity(v)])),scope:"Exact source reconstruction and literal/API review; no Java compilation, event-bus execution, synthetic native acceptance, original endpoint or ref action."};
}
