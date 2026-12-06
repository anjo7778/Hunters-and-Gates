function checkCA2NativeBoundary(I,H){
 let checks=0;const need=(v,m)=>{checks++;if(!v)throw Error(m);};
 const idEq=(a,b)=>a.git_blob===b.git_blob&&a.size_bytes===b.size_bytes&&a.sha256===b.sha256;
 const B=I.before.raw,A=I.after.raw,D=JSON.parse(I.derivation.raw);
 for(const [n,r]of Object.entries(I))need(r.full_readback===true&&idEq(H.identity(r.raw),r.identity),"full saved "+n);
 need(I.before.identity.git_blob==="119961b5e91bf9f214569ef95bcdb0183ae30da0"&&I.after.identity.git_blob==="09240dc4eed5e9c862ffe8adacd934ecbe4aa81b","exact canonical and candidate");
 need(D.edits.length===6&&D.sequential_utf16_indices===true&&idEq(D.baseline,I.before.identity)&&idEq(D.candidate,I.after.identity),"six exact spans");
 let x=B;for(const e of D.edits){need(x.slice(e.at,e.at+e.before.length)===e.before,"forward span "+e.label);x=x.slice(0,e.at)+e.after+x.slice(e.at+e.before.length);}need(x===A,"complete forward source");
 for(const e of [...D.edits].reverse()){need(x.slice(e.at,e.at+e.after.length)===e.after,"reverse span "+e.label);x=x.slice(0,e.at)+e.before+x.slice(e.at+e.after.length);}need(x===B,"complete inverse source");
 const block=(s,anchor)=>{const at=s.indexOf(anchor);need(at>=0&&s.indexOf(anchor,at+anchor.length)<0,"one complete definition "+anchor);const start=s.indexOf("{",at);let depth=0,mode="code";for(let i=start;i<s.length;i++){const c=s[i],n=s[i+1];if(mode==="line"){if(c==="\n")mode="code";continue;}if(mode==="comment"){if(c==="*"&&n==="/"){mode="code";i++;}continue;}if(mode==="string"||mode==="char"){if(c==="\\"){i++;continue;}if(c===(mode==="string"?'"':"'"))mode="code";continue;}if(c==="/"&&n==="/"){mode="line";i++;continue;}if(c==="/"&&n==="*"){mode="comment";i++;continue;}if(c==='"'){mode="string";continue;}if(c==="'"){mode="char";continue;}if(c==="{")depth++;else if(c==="}"&&--depth===0)return s.slice(at,i+1);}throw Error("unclosed "+anchor);};
 const normalize=(s,ids)=>{for(const i of ids){const e=D.edits[i];need(s.split(e.after).length===2,"single method erasure "+i);s=s.replace(e.after,e.before);}return s;};
 const aw=block(A,"    private boolean walkIntoVehicle("),bw=block(B,"    private boolean walkIntoVehicle(");
 need(normalize(aw,[1,2])===bw,"complete original walk method after two explicit changes");
 const ac=block(A,"    private void observeClosedRailVisit("),bc=block(B,"    private void observeClosedRailVisit(");
 need(normalize(ac,[3,4,5])===bc,"complete original collector after three explicit changes");
 const as=block(A,"    private static final class RailClosedVisitScan"),bs=block(B,"    private static final class RailClosedVisitScan");
 need(normalize(as,[0])===bs,"complete original scan class after current-only change");
 const protectedAnchors=[
 "    private boolean railClosedContextMatches(","    private boolean railClosedScanMatches(","    private void resetClosedRailApproach(","    private void reconcileClosedRailVisit(","    private boolean guideClosedRailApproach(",
 "    private boolean guideRailApproach(Ride ride,Leg leg,Door door){","    private boolean guideRailApproach(Ride ride,Leg leg,Door door,boolean preparationOnly){",
 "    private void holdRailPreparedWindow(","    private void observePreparedRailClosure(","    private void recordRailPreparation(","    private static boolean sameRailDoor(","    private static void invalidateRailPath(","    private static boolean onRailApproachSegment(","    private List<RailSupport> railSupports(","    private void continueRailRiderInput(","    private void recordRailRiderInput(","    private void observeRailBoarding(","    private boolean nativeWait(","    private static boolean boundedNativeWait(","    private void stopWalking(","    private void setRailWaitingCrouch("];
 const protectedDefinitions=[];
 for(const anchor of protectedAnchors){const a=block(A,anchor),b=block(B,anchor);need(a===b,"protected complete bytes "+anchor);protectedDefinitions.push({anchor,identity:H.identity(a)});}
 const beforeOpen="boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&vehicle.persistentVehicleData.checkCanOpenDoors();";
 const afterOpen="boolean open=extra.getDoorMultiplier()>0&&!vehicle.isMoving()&&!(doorPermissionDenied=!vehicle.persistentVehicleData.checkCanOpenDoors());";
 need(bw.includes(beforeOpen)&&aw.includes(afterOpen)&&aw.includes("boolean doorPermissionDenied=false;"),"original lazy operand source");
 const counts=(s,t)=>s.split(t).length-1;
 for(const t of ["extra.getDoorMultiplier()","vehicle.isMoving()","vehicle.persistentVehicleData.checkCanOpenDoors()"]){need(counts(aw,t)===counts(bw,t),"unchanged walk original getter sites "+t);}
 need(counts(afterOpen,"checkCanOpenDoors()")===1,"one original eligibility permission call");
 const truth=[];
 for(const positive of [false,true])for(const moving of [false,true])for(const permission of [false,true]){
  const old=positive&&!moving&&permission;let denied=false;const next=positive&&!moving&&!(denied=!permission);
  need(old===next&&denied===(positive&&!moving&&!permission),"primitive Boolean/lazy denial equivalence");
  truth.push({positive,moving,permission,open:next,original_permission_evaluated:positive&&!moving,denied});
 }
 need(counts(ac,"extra.getDoorMultiplier()")===1&&counts(bc,"extra.getDoorMultiplier()")===1,"one original collector multiplier read");
 need(ac.includes("double multiplier=extra.getDoorMultiplier();\n        boolean closedVisit=multiplier<=0;"),"normal result copied at original gate");
 need(ac.includes("if(!closedVisit&&(!doorPermissionDenied||!(multiplier>0)||scan.owner==null\n                ||scan.owner!=leg.railClosedApproach||!railClosedContextMatches(ride,leg,scan.owner)))return;"),"explicit denied-positive existing-context owner only");
 for(const [multiplier,expectedMode]of [[-Infinity,"closed"],[-1,"closed"],[-0,"closed"],[0,"closed"],[0.5,"positive"],[1,"positive"],[Infinity,"positive"],[NaN,"neither"]]){
  const mode=multiplier<=0?"closed":multiplier>0?"positive":"neither";
  need(mode===expectedMode,"explicit numeric gate boundary "+String(multiplier));
 }
 const accept=block(A,"        void accept(Door door,boolean closedVisit)");
 need(accept.indexOf("if(!collecting||Thread.currentThread()!=thread)return;")<accept.indexOf("sameRailDoor(owner.door,door)"),"original synchronous/thread check before current");
 need(accept.includes("if(owner!=null&&sameRailDoor(owner.door,door))current=door;")&&accept.indexOf("if(!closedVisit)return;")<accept.indexOf("int distance="),"positive visits update only exact current, never nearest");
 const sameDoor=block(A,"    private static boolean sameRailDoor(");
 for(const part of ["a.vehicle==b.vehicle","a.car==b.car","a.model.equals(b.model)","a.box.equals(b.box)","a.target.equals(b.target)"])need(sameDoor.includes(part),"exact door identity "+part);
 const pos=ac.indexOf("        var cars=vehicle.getVehicleCarsAndPositions();");
 const normalizedSuffix=ac.slice(pos).replace(D.edits[5].after,D.edits[5].before);
 need(normalizedSuffix===bc.slice(bc.indexOf("        var cars=vehicle.getVehicleCarsAndPositions();")),"entire original geometry/callback suffix preserved");
 need(ac.includes("if(!scan.collecting||Thread.currentThread()!=scan.thread||!railClosedScanMatches(ride,leg,scan))return;"),"late callback existing rejection");
 need(ac.includes("model.getId().equals(pair.left().getVehicleId())")&&ac.includes("distance<=64*64&&Math.abs(target.y-mc.player.getY())<=2")&&ac.includes("RenderVehicleHelper.canOpenDoors(box,pose,ignored->{}))"),"original model geometry platform bounds");
 need(!ac.includes("doors.add")&&!ac.includes("leg.vehicle=")&&!ac.includes("startRiding(")&&!ac.includes("ride("),"collector never supplies entry/native authority");
 need(!D.edits.some(e=>/keyUp|keyJump|teleport|setPos|setDeltaMovement|deadline|timeout/.test(e.after)),"no changed input pose timer or deadline statement");
 need(counts(A,"catch(")===counts(B,"catch(")&&counts(A,"catch (")===counts(B,"catch ("),"no added exception catch");
 return{schema:1,status:"PASS_CA2_NATIVE_BOUNDARY_SOURCE_ONLY",checks,before:I.before.identity,after:I.after.identity,derivation:I.derivation.identity,complete_reversible_spans:6,complete_protected_definitions:protectedDefinitions,original_walk_identity:H.identity(bw),original_collector_identity:H.identity(bc),original_scan_identity:H.identity(bs),primitive_truth_table:truth,semantics:{permission_call:"Original eligibility call remains once, lazy, same Boolean and exception; unchanged diagnostic permission call is separate.",nonpositive_path:"Original conditions/getter order and geometry suffix preserved.",positive_extension:"Intentional additional preparation geometry only after explicit original denial, positive returned multiplier and existing current-context owner; only exact same-door current can be populated.",native_entry:"Original eligible-open list, guide entry suppression, held/closure/reopening/native admission and original clocks/inputs/bounds remain unchanged."},limitations:["This source review does not establish installed checkCanOpenDoors writer semantics, current actual body identity in the earlier packet, useful remaining dwell, or a completed journey.","The extension deliberately performs preparation geometry on a state previously skipped; no blanket unchanged geometry-query count is claimed.","No Java compilation, candidate execution, native runtime, source ref update or original acquisition occurred."]};
}
