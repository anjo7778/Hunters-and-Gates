function checkCA2Source(i,H){
 const checks=[];const must=(n,c)=>{if(!c)throw Error(n);checks.push(n);};
 const d=JSON.parse(i.derivation),eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 must("exact canonical baseline",H.blob(i.before)==="119961b5e91bf9f214569ef95bcdb0183ae30da0");
 must("exact proposed candidate",H.blob(i.after)==="09240dc4eed5e9c862ffe8adacd934ecbe4aa81b");
 must("six sequential UTF16 edits",d.edits.length===6&&d.sequential_utf16_indices===true);
 let out=i.before;
 d.edits.forEach((e,n)=>{must("indexed forward "+n,out.slice(e.at,e.at+e.before.length)===e.before);out=out.slice(0,e.at)+e.after+out.slice(e.at+e.before.length);});
 must("whole indexed forward",out===i.after);
 [...d.edits].reverse().forEach((e,n)=>{must("indexed reverse "+n,out.slice(e.at,e.at+e.after.length)===e.after);out=out.slice(0,e.at)+e.before+out.slice(e.at+e.after.length);});
 must("whole indexed reverse",out===i.before);
 const split=s=>s.match(/[^\n]*\n|[^\n]+$/g)||[];
 const hunks=[];let h;
 for(const line of split(i.patch)){const m=line.match(/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/);if(m){h={old:+m[1],oc:+(m[2]??1),next:+m[3],nc:+(m[4]??1),rows:[]};hunks.push(h);}else if(h&&/^[ +\-]/.test(line))h.rows.push(line);else must("unified file header",line.startsWith("--- ")||line.startsWith("+++ "));}
 must("four unified hunks",hunks.length===4);
 function apply(source,reverse){const a=split(source),r=[];let p=0;for(let n=0;n<hunks.length;n++){const h=hunks[n],at=(reverse?h.next:h.old)-1;must("ordered hunk "+reverse+"/"+n,at>=p);r.push(...a.slice(p,at));p=at;let removed=0,added=0;for(const row of h.rows){const op=row[0],body=row.slice(1),rem=op===" "||op===(reverse?"+":"-"),add=op===" "||op===(reverse?"-":"+");if(rem){must("exact patch line "+reverse+"/"+p,a[p]===body);p++;removed++;}if(add){r.push(body);added++;}}must("hunk lengths "+reverse+"/"+n,removed===(reverse?h.nc:h.oc)&&added===(reverse?h.oc:h.nc));}r.push(...a.slice(p));return r.join("");}
 must("whole unified forward",apply(i.before,false)===i.after);must("whole unified reverse",apply(i.after,true)===i.before);
 const mask=s=>s.replace(/"(?:\\.|[^"\\])*"|'(?:\\.|[^'\\])*'|\/\/[^\n]*|\/\*[\s\S]*?\*\//g,x=>x.replace(/[^\n]/g," "));
 function endAt(m,start){let depth=0;for(let p=start;p<m.length;p++){if(m[p]==="{")depth++;else if(m[p]==="}"&&--depth===0)return p+1;}throw Error("Unclosed source declaration");}
 function definitions(s){const m=mask(s),rx=/^    (?:private|public|protected)\s+(?:(?:static|final|synchronized)\s+)*(?:[\w.$<>\[\],?]+\s+)+([A-Za-z_$][\w$]*)\([^{};=]*\)\s*\{/gm,rows=[];for(const hit of m.matchAll(rx)){const start=hit.index,open=start+hit[0].lastIndexOf("{"),end=endAt(m,open);rows.push({name:hit[1],key:s.slice(start,open).trim(),body:s.slice(start,end)});}return rows;}
 const old=definitions(i.before),next=definitions(i.after);
 must("same top-level method count",old.length===next.length);
 const changedNames=new Set(["walkIntoVehicle","observeClosedRailVisit"]),protectedRows=[];
 for(let n=0;n<old.length;n++){must("same declaration order "+n,old[n].name===next[n].name);if(!changedNames.has(old[n].name)){must("protected complete definition "+old[n].key,old[n].body===next[n].body);protectedRows.push({signature:old[n].key,git_blob:H.blob(old[n].body),size_bytes:H.utf8(old[n].body).length});}}
 must("exactly two changed top-level methods",old.filter(x=>changedNames.has(x.name)).length===2);
 const get=(rows,name)=>{const a=rows.filter(r=>r.name===name);must("unique method "+name,a.length===1);return a[0].body;};
 const oldWalk=get(old,"walkIntoVehicle"),newWalk=get(next,"walkIntoVehicle"),oldScan=get(old,"observeClosedRailVisit"),newScan=get(next,"observeClosedRailVisit");
 let restoredWalk=newWalk;
 for(const e of d.edits.slice(1,3)){must("walk exact changed span "+e.label,restoredWalk.includes(e.after));restoredWalk=restoredWalk.replace(e.after,e.before);}
 must("complete walk original after transparent capture erasure",restoredWalk===oldWalk);
 let restoredScan=newScan;
 for(const e of d.edits.slice(3)){must("collector exact changed span "+e.label,restoredScan.includes(e.after));restoredScan=restoredScan.replace(e.after,e.before);}
 must("complete collector original after intended-domain inverse",restoredScan===oldScan);
 const gateBefore=oldScan.slice(oldScan.indexOf("if(extra.getThisPlatformId()"),oldScan.indexOf("var cars="));
 const gateAfter=newScan.slice(newScan.indexOf("if(extra.getThisPlatformId()"),newScan.indexOf("var cars="));
 const calls=s=>[...mask(s).matchAll(/\b([A-Za-z_$][\w$]*(?:\.[A-Za-z_$][\w$]*)*)\s*\(/g)].map(x=>x[1]).filter(x=>x!=="if");
 must("original collector guard call order",eq(calls(gateBefore),calls(gateAfter).filter(x=>x!=="railClosedContextMatches")));
 must("single additional pure context call in extension",calls(gateAfter).filter(x=>x==="railClosedContextMatches").length===1);
 for(const name of ["getThisPlatformId","getNextPlatformId","getThisRouteId","getNextRouteId","getDoorMultiplier","isMoving","checkCanOpenDoors","getVehicleCarsAndPositions","getVehicleById","getCachedVehicleResource","canOpenDoors","getId","System.nanoTime","System.currentTimeMillis","getGameTime","startRiding","isRiding","getRidingVehicleCarNumberAndOffset"]){
  const count=s=>(s.match(new RegExp(name.replace(/[.*+?^${}()|[\]\\]/g,"\\$&")+"\\s*\\(","g"))||[]).length;
  must("unchanged syntactic original call sites "+name,count(i.before)===count(i.after));
 }
 const startScan=i.after.indexOf("private static final class RailClosedVisitScan"),endScan=i.after.indexOf("    /** One paid ferry leg",startScan),accept=i.after.slice(startScan,endScan);
 must("accept same original collection/thread gate",accept.includes("if(!collecting||Thread.currentThread()!=thread)return;"));
 must("current exact same-door gate",accept.includes("if(owner!=null&&sameRailDoor(owner.door,door))current=door;"));
 must("positive mode returns before nearest",accept.indexOf("if(!closedVisit)return;")>accept.indexOf("current=door;")&&accept.indexOf("if(!closedVisit)return;")<accept.indexOf("int distance=nearest"));
 must("positive never nearest override",accept.match(/nearest=door/g)?.length===1);
 for(const q of ["boolean doorPermissionDenied=false;","&&!(doorPermissionDenied=!vehicle.persistentVehicleData.checkCanOpenDoors())","double multiplier=extra.getDoorMultiplier();","boolean closedVisit=multiplier<=0;","if(!closedVisit&&(!doorPermissionDenied||!(multiplier>0)||scan.owner==null","scan.owner!=leg.railClosedApproach||!railClosedContextMatches(ride,leg,scan.owner)","scan.accept(new Door(vehicle.getId(),model.getId(),car,box,target,distance),closedVisit);"])must("material exact gate "+q,i.after.includes(q));
 must("collector cannot write native-selected vehicle",!/\bleg\.vehicle\s*=/.test(newScan));
 must("collector cannot write entry receipt",!/\bentryReached\s*=/.test(newScan));
 must("no observation-only packet copied",!i.after.includes("HG_RAIL_CURRENT_VISIT_FAILURE")&&!i.after.includes("RailVisitTrace"));
 must("no added time/input/authority invocation in spans",d.edits.every(e=>!/(?:System\.(?:nanoTime|currentTimeMillis)|setPos|teleport|keyUp|keyJump|setRailWaitingCrouch|startRiding|stopRiding)\s*\(/.test(e.after)));
 return {schema:1,kind:"CA2_owned_permission_gap_static_proof",status:"SOURCE_ONLY_CLEAR_NO_NATIVE_VALIDATION",baseline:H.identity(i.before),candidate:H.identity(i.after),indexed_spans:6,unified_hunks:hunks.length,protected_complete_definitions:protectedRows,protected_count:protectedRows.length,passed:checks.length,checks,semantic_scope:{main_boolean:"For an invoked permission result P, !(denied=!P)==P; when the lazy RHS is skipped denied remains false. Exceptions from the original call still propagate before later code.",closed_mode:"For multiplier<=0 the extension guard short-circuits and accept's nearest logic remains original.",positive_mode:"Only actual original permission false + explicit multiplier>0 + current context-valid owner can reach preparation geometry; exact sameRailDoor assigns current, never nearest.",query_qualification:"Call-site counts and original evaluation order are preserved. Additional geometry/resource evaluations are intentional in the newly admitted positive-denied continuation state; no blanket unchanged-runtime-query-count claim.",unchanged:"All original top-level methods except walkIntoVehicle and observeClosedRailVisit are byte-identical, including reconciliation, guide, support, closure, entry/admission/authority and deadlines."},native_execution:false,compile_claim:false,ref_or_workflow_action:false};
}
