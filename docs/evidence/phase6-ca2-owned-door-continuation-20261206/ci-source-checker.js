function checkCA2OwnerContinuation(I,G){
 const passed=[],need=(n,v)=>{if(!v)throw Error(n);passed.push(n);},eq=(a,b)=>a.git_blob===b.git_blob&&a.sha256===b.sha256&&a.size_bytes===b.size_bytes;
 for(const[k,p]of Object.entries({base:"119961b5e91bf9f214569ef95bcdb0183ae30da0",source:"09240dc4eed5e9c862ffe8adacd934ecbe4aa81b",derivation:"286a7b1763d35038b27d366d688209a288e988f1",actual_analysis:"c9c3b965dd7abbf71ef43b318aa23c76a0117acf"}))need("complete input "+k,I[k].full_readback===true&&eq(G.identity(I[k].content),I[k].identity)&&I[k].identity.git_blob===p);
 const b=I.base.content,s=I.source.content,d=JSON.parse(I.derivation.content);need("six sequential source spans",d.edits.length===6&&d.sequential_utf16_indices===true&&eq(d.baseline,I.base.identity)&&eq(d.candidate,I.source.identity));
 let f=b;for(const e of d.edits){need("forward "+e.label,f.slice(e.at,e.at+e.before.length)===e.before);f=f.slice(0,e.at)+e.after+f.slice(e.at+e.before.length);}need("whole forward",f===s);
 let r=s;for(const e of [...d.edits].reverse()){need("reverse "+e.label,r.slice(e.at,e.at+e.after.length)===e.after);r=r.slice(0,e.at)+e.before+r.slice(e.at+e.after.length);}need("whole reverse",r===b);
 const method=(text,sig)=>{
  const begin=text.indexOf("    "+sig);if(begin<0)throw Error(sig);
  const open=text.indexOf("{",begin);let depth=0,quote=null,line=false,block=false,escape=false;
  for(let i=open;i<text.length;i++){const c=text[i],n=text[i+1];if(line){if(c==="\n")line=false;continue;}if(block){if(c==="*"&&n==="/"){block=false;i++;}continue;}if(quote){if(escape)escape=false;else if(c==="\\")escape=true;else if(c===quote)quote=null;continue;}if(c==="/"&&n==="/"){line=true;i++;continue;}if(c==="/"&&n==="*"){block=true;i++;continue;}if(c==='"'||c==="'"){quote=c;continue;}if(c==="{")depth++;if(c==="}"&&--depth===0)return text.slice(begin,i+1);}throw Error("unclosed "+sig);
 };
 const signatures=[
 "private boolean railClosedContextMatches(","private boolean railClosedScanMatches(","private void resetClosedRailApproach(","private void reconcileClosedRailVisit(","private boolean guideClosedRailApproach(","private boolean guideRailApproach(Ride ride,Leg leg,Door door){","private boolean guideRailApproach(Ride ride,Leg leg,Door door,boolean preparationOnly){","private void holdRailPreparedWindow(","private void observePreparedRailClosure(","private static boolean sameRailDoor(","private static void invalidateRailPath(","private static boolean onRailApproachSegment("
 ];
 const protectedDefinitions=[];for(const sig of signatures){const a=method(b,sig),c=method(s,sig);need("whole preserved "+sig,a===c);protectedDefinitions.push({signature:sig,identity:G.identity(c)});}
 const has=(n,t)=>need(n,s.includes(t));
 const originalOpen="boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&vehicle.persistentVehicleData.checkCanOpenDoors();";
 const changedOpen="boolean doorPermissionDenied=false;\n            boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&!(doorPermissionDenied=!vehicle.persistentVehicleData.checkCanOpenDoors());";
 need("exact lazy assignment erases to original open expression",b.includes(originalOpen)&&s.includes(changedOpen)&&changedOpen.replace("boolean doorPermissionDenied=false;\n            ","").replace("!(doorPermissionDenied=!vehicle.persistentVehicleData.checkCanOpenDoors())","vehicle.persistentVehicleData.checkCanOpenDoors()")===originalOpen);
 need("permission and multiplier call-site counts retained",(b.match(/\.checkCanOpenDoors\(\)/g)||[]).length===2&&(s.match(/\.checkCanOpenDoors\(\)/g)||[]).length===2&&(b.match(/\.getDoorMultiplier\(\)/g)||[]).length===6&&(s.match(/\.getDoorMultiplier\(\)/g)||[]).length===6);
 has("no second permission query in collector","observeClosedRailVisit(ride,leg,vehicle,doorPermissionDenied);");
 const collector=method(s,"private void observeClosedRailVisit("),oldCollector=method(b,"private void observeClosedRailVisit(");
 need("collector does not query permission",!collector.includes("checkCanOpenDoors"));
 need("original closed gate getter order retained",oldCollector.includes("||vehicle.isMoving()||!(extra.getDoorMultiplier()<=0))return;")&&collector.includes("||vehicle.isMoving())return;\n        double multiplier=extra.getDoorMultiplier();\n        boolean closedVisit=multiplier<=0;"));
 has("positive extension needs actual denial, positivity and current valid owner","if(!closedVisit&&(!doorPermissionDenied||!(multiplier>0)||scan.owner==null\n                ||scan.owner!=leg.railClosedApproach||!railClosedContextMatches(ride,leg,scan.owner)))return;");
 need("closed geometry body changes only accept-mode argument",collector.slice(collector.indexOf("        var cars=")).replace(",closedVisit);",");")===oldCollector.slice(oldCollector.indexOf("        var cars=")));
 const accept=method(s,"void accept(Door door,boolean closedVisit)"),oldAccept=method(b,"void accept(Door door)");
 need("accept retains original thread and exact owner match",accept.includes("if(!collecting||Thread.currentThread()!=thread)return;")&&accept.includes("if(owner!=null&&sameRailDoor(owner.door,door))current=door;"));
 need("positive current-only returns before nearest",accept.indexOf("current=door;")<accept.indexOf("if(!closedVisit)return;")&&accept.indexOf("if(!closedVisit)return;")<accept.indexOf("int distance=nearest"));
 need("closed-mode accept is complete original body",accept.replace("void accept(Door door,boolean closedVisit)","void accept(Door door)").replace("            // A denied positive-door visit may continue only the existing owner.\n            if(!closedVisit)return;\n","")===oldAccept);
 need("only one updated accept caller",(s.match(/scan\.accept\(new Door\(/g)||[]).length===1&&s.includes("scan.accept(new Door(vehicle.getId(),model.getId(),car,box,target,distance),closedVisit);"));
 need("mode effectively final in resource callback",(collector.match(/\bclosedVisit\s*=/g)||[]).length===1);
 need("same door preserves full identity excluding refreshed distance",method(s,"private static boolean sameRailDoor(").includes("a.vehicle==b.vehicle&&a.car==b.car&&a.model.equals(b.model)\n                &&a.box.equals(b.box)&&a.target.equals(b.target)"));
 const walk=method(s,"private boolean walkIntoVehicle("),oldWalk=method(b,"private boolean walkIntoVehicle("),restoreWalk=walk.replace(changedOpen,originalOpen).replace("observeClosedRailVisit(ride,leg,vehicle,doorPermissionDenied);","observeClosedRailVisit(ride,leg,vehicle);");
 need("whole original boarding method restores after two local edits",restoreWalk===oldWalk);
 has("same scan finally cleanup retained","}finally{\n            if(railScan!=null){\n                railScan.collecting=false;\n                if(leg.railClosedVisitScan==railScan)leg.railClosedVisitScan=null;");
 need("preparation collector cannot publish entry or vehicle",!/\bleg\.(?:vehicle|entryReached)\s*=/.test(collector)&&!/\bleg\.(?:vehicle|entryReached)\s*=/.test(accept));
 need("canonical source has no JV1 packet insertion",!s.includes("recordRailVisitFailure")&&!s.includes("compact_json_fragments"));
 const table=[
 {range:"multiplier<=0 (including both zero signs)",closed:true,extension_evaluated:false,result:"unchanged original closed path"},
 {range:"multiplier>0",closed:false,extension_evaluated:true,result:"actual denial AND nonnull still-current valid owner; exact current door only"},
 {range:"NaN",closed:false,extension_evaluated:true,result:"explicit multiplier>0 is false; rejected"}
 ];
 need("NaN cannot satisfy either multiplier classification",!(NaN<=0)&&!(NaN>0));
 return{schema:1,kind:"CA2_independent_owner_and_entry_source_proof",status:"PASS_SOURCE_ONLY",base:I.base.identity,source:I.source.identity,derivation:I.derivation.identity,checks:passed.length,passed,whole_source_forward_inverse:true,protected_complete_definitions:protectedDefinitions,classification:table,logical_permission_identity:"For an evaluated primitive p, !(doorPermissionDenied=!p) returns p and records !p. The existing && reaches that expression at exactly the original lazy point; a throw propagates before an assignment completes.",limits:"No Java/JVM/native execution. Counts are source call sites, not a claim of unchanged runtime geometry/resource queries on the newly admitted continuation path.",native_qualification:false};
}
