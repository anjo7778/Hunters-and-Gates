function independentRailSourcePeer(H,I,mode){
  let checks=0;const labels=[];const ok=(v,n)=>{checks++;if(!v)throw Error(n);labels.push(n);};
  const id=r=>H.identity(r),eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
  const count=(s,x)=>s.split(x).length-1;
  const lines=s=>s.match(/[^\n]*(?:\n|$)/g)?.filter(x=>x.length)||[];
  const off=(s,n)=>{const x=lines(s);ok(n>=0&&n<=x.length,"line index bound");return x.slice(0,n).join("").length;};
  const block=(s,mark)=>{
    const p=s.indexOf(mark);ok(p>=0&&s.indexOf(mark,p+1)<0,"unique block "+mark);
    const b=s.indexOf("{",p);let depth=0,q="",line=false,comment=false;
    for(let j=b;j<s.length;j++){
      const c=s[j],n=s[j+1];
      if(line){if(c==="\n")line=false;continue;}
      if(comment){if(c==="*"&&n==="/"){comment=false;j++;}continue;}
      if(q){if(c==="\\"){j++;continue;}if(c===q)q="";continue;}
      if(c==="/"&&n==="/"){line=true;j++;continue;}if(c==="/"&&n==="*"){comment=true;j++;continue;}
      if(c==='"'||c==="'"){q=c;continue;}
      if(c==="{")depth++;if(c==="}"&&--depth===0)return s.slice(p,j+1);
    }
    throw Error("unclosed "+mark);
  };
  function parsePatch(raw){
    const sections=[],ls=lines(raw);let cur=null,h=null;
    for(const line of ls){
      const head=line.match(/^diff --git a\/(\S+) b\/(\S+)\n?$/);
      if(head){ok(head[1]===head[2],"unified path equality");cur={path:head[1],hunks:[]};sections.push(cur);h=null;continue;}
      const m=line.match(/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@[^\n]*\n?$/);
      if(m){ok(!!cur,"hunk has section");h={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],items:[]};cur.hunks.push(h);continue;}
      if(h&&/^[ +\-]/.test(line)){h.items.push({tag:line[0],text:line.slice(1)});continue;}
      if(h&&line.startsWith("\\ No newline")){ok(h.items.length>0,"newline marker predecessor");const last=h.items.at(-1);last.text=last.text.replace(/\n$/,"");continue;}
      ok(!h||line.trim()===""||/^(?:index|new file mode|deleted file mode|---|\+\+\+)/.test(line),"only known patch metadata");
    }
    return sections;
  }
  function applyHunks(raw,section,reverse){
    const ls=lines(raw),out=[];let cursor=0;
    for(const h of section.hunks){
      const oc=reverse?h.newCount:h.oldCount,os=reverse?h.newStart:h.oldStart;
      const nc=reverse?h.oldCount:h.newCount;
      const start=oc===0?os:os-1;
      ok(start>=cursor&&start<=ls.length,"hunk ordered position");
      out.push(...ls.slice(cursor,start));cursor=start;
      const removed=[],inserted=[];
      for(const item of h.items){
        const tag=reverse?(item.tag==="+"?"-":item.tag==="-"?"+":" "):item.tag;
        if(tag!="+")removed.push(item.text);if(tag!="-")inserted.push(item.text);
      }
      ok(removed.length===oc&&inserted.length===nc,"hunk line counts");
      ok(ls.slice(cursor,cursor+removed.length).join("")===removed.join(""),"hunk whole source/context equality");
      out.push(...inserted);cursor+=removed.length;
    }
    out.push(...ls.slice(cursor));return out.join("");
  }
  const D=JSON.parse(I.derivation),sections=parsePatch(I.patch),mechanical=[],protectedBlocks=[];
  ok(sections.length===D.files.length,"exact patch file set");
  let spans=0,hunks=0;
  for(const f of D.files){
    const a=I.sources[f.path]?.before,b=I.sources[f.path]?.after;
    ok(typeof a==="string"&&typeof b==="string","complete source bodies "+f.path);
    const before=mode==="native"?f.before:f.base,after=mode==="native"?f.after:f.candidate;
    ok(before===null?a==="":eq(id(a),before),"whole baseline identity "+f.path);
    ok(eq(id(b),after),"whole candidate identity "+f.path);
    let forward=a,reverse=b;
    if(mode==="native"){
      let left=0,right=0,build="",back="";
      for(const e of f.spans){
        const ao=off(a,e.before_line_index),bo=off(b,e.after_line_index);
        ok(ao>=left&&bo>=right,"indexed spans ordered");
        ok(a.slice(ao,ao+e.before.length)===e.before&&b.slice(bo,bo+e.after.length)===e.after,"indexed whole removed/inserted bytes");
        ok(a.slice(left,ao)===b.slice(right,bo),"indexed untouched gap exact");
        build+=a.slice(left,ao)+e.after;back+=b.slice(right,bo)+e.before;
        left=ao+e.before.length;right=bo+e.after.length;spans++;
      }
      forward=build+a.slice(left);reverse=back+b.slice(right);
    }else{
      for(const e of f.edits){ok(forward.slice(e.at,e.at+e.before.length)===e.before,"sequential original span");forward=forward.slice(0,e.at)+e.after+forward.slice(e.at+e.before.length);spans++;}
      for(const e of f.edits.toReversed()){ok(reverse.slice(e.at,e.at+e.after.length)===e.after,"sequential inverse span");reverse=reverse.slice(0,e.at)+e.before+reverse.slice(e.at+e.after.length);}
    }
    ok(forward===b&&reverse===a,"whole indexed round trip "+f.path);
    const s=sections.find(x=>x.path===f.path);ok(!!s,"exact unified path");
    ok(applyHunks(a,s,false)===b&&applyHunks(b,s,true)===a,"whole unified round trip "+f.path);
    hunks+=s.hunks.length;
    mechanical.push({path:f.path,before:id(a),after:id(b),spans:(f.spans||f.edits).length,hunks:s.hunks.length});
  }
  function preserve(a,b,mark){
    const x=block(a,mark),y=block(b,mark);ok(x===y,"protected complete definition "+mark);protectedBlocks.push({marker:mark,identity:id(x)});
  }
  let projection,semantics;
  if(mode==="native"){
    ok(spans===28&&hunks===25,"native expected 28 spans/25 hunks");
    const helper=I.helper,parent=I.parent,old=I.oldParent,admission=I.admission,mutation=I.mutation,plugin=I.plugin;
    for(const mark of ["private static Context client(","private static Context server(","private static Map<String,Object> nativeState(","public static Call beginNative(","public static void nativeWrite(","private static void addFerryStartSnapshot(","public static Move beginMove(","private static Map<String,Object> floorOperands(","private static Map<String,Object> offsetOperands(","public static Clamp beginClamp(","public static void endClamp(","private static Object offsetPrefixComparison(","private static void moveClear(","public static void endMove(","private static void addFerryMoveSnapshot(","private static Packet packet(","public static Call beginPacket(","public static Consumer<byte[]> observeDispatch(","private static Call beginDispatch(","public static Call beginAdmission(","public static void admissionOperand(","public static void guide(","private static List<Map<String,Object>> guideSnapshots(","public static Call beginDisembark(","public static Call beginClientExit(","private static Call begin(Context","private static Call begin(long","private static Object finite(","private static void error(","public static void unavailable("])preserve(old,parent,mark);
    ok(parent.includes("CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024;"),"original global context/history/output caps");
    ok(parent.includes("OPERAND_LIMIT=24,GUIDE_CONTEXT_LIMIT=3,GUIDE_FIRST_LIMIT=2,GUIDE_LAST_LIMIT=6,GUIDE_PATH_LIMIT=32;"),"original operand and guide caps");
    ok(helper.includes("CONTEXT_LIMIT=2,ROLE_LIMIT=24,ACTIVE_PER_KIND=2,OUTPUT_BYTES=32768,TEXT_LIMIT=160;"),"new fixed limits");
    ok(!helper.includes("RailPassengerProtocolObservation.")&&!helper.includes("original.call")&&!helper.includes("ArrayDeque"),"no child-to-parent/native callback or null deque masks");
    ok(!/\b(?:getChunk|isRiding|getPlayerList|submit|join|whenComplete|thenApply|managedBlock|teleport|setPos|setDeltaMovement)\s*\(/.test(helper.replaceAll("String.join(", "StringJoin(")),"no new native/future/control query; scalar String.join excluded");
    ok(helper.includes('!Boolean.getBoolean("huntersgates.modernFerrySmoke")')&&helper.includes('Boolean.getBoolean("huntersgates.railProtocolObservation")'),"default-off rail subprofile excludes Ferry");
    ok(plugin.includes('boundary=!ferry&&Boolean.getBoolean("huntersgates.railAdmissionBoundaryObservation");')&&plugin.includes('return boundary;'),"new mixins rail-only plugin gate");
    ok(admission.includes('@Mixin(targets="com.huntersandgates.transport.service.MtrTicketGuard",remap=false)'),"correct exact dotted guard target");
    ok(count(admission,"original.call(")===2&&count(admission,"require=1,allow=1")===2,"two once-only operand forwards with exact counts");
    ok(admission.includes('target="Ljava/util/Optional;orElse(Ljava/lang/Object;)Ljava/lang/Object;",ordinal=1')&&admission.includes('target="Lorg/mtr/core/data/VehicleRidingEntity;isOnVehicle()Z"'),"exact original guard targets");
    const start=I.disassembly.indexOf("com/huntersandgates/transport/service/MtrTicketGuard.allowPacket(");
    const tail=I.disassembly.slice(start),firstBreak=tail.indexOf("\n")+1,nextRelative=tail.slice(firstBreak).search(/^[^\s].* code_sha256=/m),guard=nextRelative<0?tail:tail.slice(0,firstBreak+nextRelative);
    ok(start>=0&&count(guard,"java/util/Optional.orElse:(Ljava/lang/Object;)Ljava/lang/Object;")===8,"retained compiled eight Optional sites");
    ok(count(guard,"org/mtr/core/data/VehicleRidingEntity.isOnVehicle:()Z")===1,"retained compiled one on-vehicle site");
    ok(guard.includes("  76 invokevirtual")&&guard.includes(" 286 invokevirtual"),"retained exact target offsets");
    for(const [mark,arg] of [["private void huntersgates$ride(","original.call(player,vehicle);returned=true;"],["private void huntersgates$stopRiding(","original.call(player);returned=true;"]]){
      const b=block(mutation,mark);ok(count(b,"original.call(")===1&&b.includes(arg),"one exact mutation original "+mark);
      ok(b.includes("finally{RailAdmissionBoundaryObservation.cancelIfPending(capture);}")&&b.includes("endMutation(capture,returned)"),"mutation finally cleanup "+mark);
    }
    ok(mutation.includes('method="ride(Ljava/util/UUID;J)V",require=1,allow=1')&&mutation.includes('method="stopRiding(Ljava/util/UUID;)V",require=1,allow=1'),"both source-proven mutation descriptors");
    for(const desc of ["Simulator.ride(Ljava/util/UUID;J)V code_sha256=a062864f80551b2c279f67ce2a9acb9d72917070deffe0766468ccac79007bd2 bytes=11","Simulator.stopRiding(Ljava/util/UUID;)V code_sha256=2f4b6158426915bf0e50dcc9bdaef66ace4f66f3bb1063f417640e45899a961e bytes=10"])ok(I.disassembly.includes(desc),"retained native method "+desc.split(" ")[0]);
    const bm=block(helper,"private static Token beginMutation(");
    ok(bm.includes("!context.player.equals(player.toString())")&&bm.includes("simulator!=receiver")&&!bm.includes("context.vehicle"),"mutation scope exact current receiver/UUID, actual vehicle retained");
    ok(bm.includes('vehicle==null?player.toString():player+"|"+vehicle'),"remove has no fabricated vehicle argument");
    ok(helper.includes('return beginMutation(receiver,player,"stopRiding",null);')&&helper.includes('return beginMutation(receiver,player,"ride",Long.toString(vehicle));'),"operation-specific actual argument wrappers");
    ok(helper.includes('"authority_mutation_first","authority_mutation_latest"')&&!helper.includes('"ride_first","ride_latest"'),"shared fixed two authority mutation roles");
    ok(parent.includes("journey,next.leg,next.selectedVehicle,next.selectedCar,model"),"raw held context text reaches child truncation check");
    ok(helper.includes('toJson(Map.of("native_rail_protocol_observation",Map.of("rail_admission_boundaries",out)))'),"actual parent-depth32KiB check");
    ok(block(helper,"public static void unavailable(").includes("catch(Throwable ignored){}"),"no-throw error counter");
    ok(block(helper,"public static void cancelIfPending(").includes("catch(Throwable ignored){unavailable();}"),"no-throw cancellation");
    ok(block(helper,"private static Map<String,Object> row(").includes("return Map.copyOf(row);")&&block(helper,"private static Map<String,Object> snapshot(").includes("List.copyOf(encodedRecords)"),"immutable retained and serialized rows");
    ok(block(helper,"public static Map<String,Object> finishAndSnapshot(").includes("finally{abandonPending();currentContext=0;currentSession=0;CONTEXTS.clear();}"),"terminal reference/buffer cleanup");
    for(const mark of ["public static void endNative(","public static void endAdmission(","public static void end(Call"])ok(block(parent,mark).includes("finally{cancelBoundary(call);}"),"parent completion finally "+mark);
    const p=eval("("+I.projectionScript+")")(H,helper,I.priorProjection);
    ok(eq(p.proof,JSON.parse(I.projectionProof)),"full independent author projection replay");
    ok(p.artifacts.ordinary===I.projectionOrdinary&&p.artifacts.prior_complete_union===I.projectionUnion,"exact complete projection artifacts");
    const common=JSON.parse("["+helper.match(/RECORD_COMMON=\{([^}]+)\}/)[1]+"]");
    const colblock=helper.match(/RECORD_COLUMNS=\{([\s\S]*?)\n    \};/)[1];
    const cols=[...colblock.matchAll(/\{([^}]+)\}/g)].map(m=>JSON.parse("["+m[1]+"]"));
    const kinds=JSON.parse("["+helper.match(/KINDS=\{([^}]+)\}/)[1]+"]");
    const allFields=new Set([...common,...cols.flat()]);
    const putFields=[...helper.matchAll(/token\.facts\.put\("([^"]+)"/g)].map(m=>m[1]);
    ok(putFields.every(k=>allFields.has(k)),"every actual retained fact has serialization column");
    const projected=JSON.parse(I.projectionOrdinary).native_rail_protocol_observation.rail_admission_boundaries;
    const rows=projected.contexts.flatMap(c=>c.records.map(x=>JSON.parse(x)));
    ok(rows.length===48&&projected.contexts.every(c=>c.role_calls.split("|").length===24),"complete two-context48-record union");
    for(const row of rows)ok(row.length===common.length+cols[kinds.indexOf(row[2])].length,"typed row exact full kind field count");
    const mutations=rows.filter(r=>r[2]==="authority_mutation");
    ok(mutations.some(r=>r[7]==="ride"&&String(r[8]).includes("|"))&&mutations.some(r=>r[7]==="stopRiding"&&!String(r[8]).includes("|")),"both native mutation operation projections");
    projection=p.proof;semantics="Original forwarding, exact native descriptor/ordinal counts, current identity scope, no-throw cleanup, bounded immutable scalar retention and nested serialization reviewed. Installed application and native outcome remain unproved.";
  }else{
    ok(spans===24&&hunks===20,"controller expected24 spans/20 hunks");
    const helper=I.helper,t=I.transit,ot=I.oldTransit,w=I.watchdog,ow=I.oldWatchdog;
    for(const mark of ["private boolean nativeWait(","private void continueRailRiderInput(","private void recordRailRiderInput(","private boolean guideRailApproach(","private void holdRailPreparedWindow(","private void observePreparedRailClosure(","private void recordRailPreparation(","private void observeRailGuide(","private static boolean sameRailDoor(","private static void invalidateRailPath(","private static boolean onRailApproachSegment(","private List<RailSupport> railSupports(","private void recordRailApproach(","private boolean atAirDoorPad(","private boolean guideAirApproach(","private boolean ferryContextMatches(","private void resetFerryPreparation(","private boolean ferrySupportMatches(","private boolean holdFerryPreparation(","private boolean releaseFerryEntry("])preserve(ot,t,mark);
    for(const mark of ["static final class FrozenObservation {","FrozenObservation openCharterObservation(","void charterObservationUnavailable(","String charterObservationJson(","private void closeCharterObservation(","private void monitor()"])preserve(ow,w,mark);
    const suffix="    enum Phase {";
    ok(ow.slice(ow.indexOf(suffix))===w.slice(w.indexOf(suffix)),"whole original deadline state suffix exact");
    protectedBlocks.push({marker:"whole deadline state suffix",identity:id(ow.slice(ow.indexOf(suffix)))});
    const tail="    private void setRailWaitingCrouch(";
    ok(ot.slice(ot.indexOf(tail))===t.slice(t.indexOf(tail)),"entire original posture/native-wait/later acceptance tail exact");
    protectedBlocks.push({marker:"whole original posture/native-wait/later tail",identity:id(ot.slice(ot.indexOf(tail)))});
    for(const call of ["VehicleRidingMovement.isRiding(","server.submit(","leg.railPending.isDone(","leg.railPending.join("])ok(count(ot,call)===count(t,call),"original call count "+call);
    ok(t.includes("boolean controllerEvaluated=leg.vehicle!=0;\n        boolean controllerLocal=controllerEvaluated&&VehicleRidingMovement.isRiding(controllerRequested=leg.vehicle);"),"original lazy two field evaluations and one local query");
    const walk=block(t,"private boolean walkIntoVehicle(");
    ok(walk.indexOf("if(bounded&&!nativeWait")<walk.indexOf("boolean controllerEvaluated"),"original nativeWait before local query");
    ok(walk.indexOf('observeRailGuide(ride,leg,null,"invalidate_no_current_eligible_door"')<walk.indexOf('observeRailController(ride,leg,"selected_null_before_clear"')&&walk.indexOf('observeRailController(ride,leg,"selected_null_before_clear"')<walk.indexOf("invalidateRailPath(leg);leg.railApproachDoor=null"),"exact scalar-before-clear point");
    const posture=block(t,"private void observeRailBoarding(");
    ok(posture.includes("leg.railObserver.read(player,controllerRequested=leg.vehicle),railServerPosture(player,!trigger.isEmpty()),reason,trigger,\n                    controllerRequested,controllerScope"),"server read assignment remains original argument position before original posture");
    ok(posture.indexOf("var controllerScope=controllerPostureScope")>posture.indexOf("leg.railForcedClient=Map.of();")&&posture.indexOf("var controllerScope=controllerPostureScope")<posture.indexOf("leg.railPending=server.submit"),"opaque scope captured at original submission");
    ok(posture.indexOf("if(controllerObserved!=null)observeRailControllerReading")>posture.indexOf('sample.put("client_vehicle_ids"')&&posture.indexOf("if(controllerObserved!=null)observeRailControllerReading")<posture.indexOf("Map<String,Object> safe=Map.copyOf(sample)"),"returned Reading bridge after all original sample fields");
    ok(block(t,"private void observeRailControllerReading(").includes("catch(Throwable error)"),"passive returned getter/publication failures contained");
    ok(helper.includes("String journey,UUID ticket,int leg,long requested,")&&helper.includes("!scope.ticket.equals(ticket.toString())"),"corrected actual-consumption signature and scope guard");
    ok(!/\b(?:getChunk|isRiding|getPlayerList|submit|join|isDone|whenComplete|thenApply|managedBlock|teleport|setPos)\s*\(/.test(helper),"no helper native/future/control operation");
    ok(helper.includes("MAX_CONTEXTS=4,MAX_ROWS=6,MAX_CAPTURE=131072")&&helper.includes("MAX_BYTES=65536,MAX_LINE=512"),"unchanged approved scalar caps");
    ok(helper.includes('!Boolean.getBoolean("huntersgates.railBoardingControllerObservation")')&&I.world.includes("create(watchdog,!FERRY_ONLY&&orderProbe==null)"),"default-off complete-fixture-only ownership");
    const slot=block(w,"static final class RailControllerPublication {");
    ok(!slot.includes("RailBoardingControllerObservation.")&&!slot.includes("reportLock")&&!slot.includes("Supplier")&&!slot.includes("Runnable"),"pure slot has no observer/native/report-lock callback");
    ok(slot.includes("this.owner!=owner||this.context!=context||this.step!=step||version<=this.version")&&slot.includes("state.phase()!=Phase.ACTIVE"),"version/context/owner/phase reject late publication");
    ok(block(helper,"private Context accepts(").includes("scope.stepContext!=stepContext||scope.step!=step")&&block(helper,"private Context accepts(").includes("return find("),"late completion cannot create context");
    ok(block(helper,"static void close(").includes("observation.contexts.clear();")&&block(helper,"static void close(").includes("observation.publication.close(observation.owner)"),"helper close clears retained contexts and closes slot");
    ok(helper.includes('out.put("native_query_evaluated",requested!=0);')&&helper.includes('out.put("native_query_result",requested==0?null:ridingVehicle.equals(expected));'),"requested zero distinguished from false return");
    ok(helper.includes("json.getBytes(StandardCharsets.UTF_8).length+12L*lines+64>1536||maxLine+80>MAX_LINE"),"separate posture parent bound");
    ok(helper.includes("int parentBytes=json.getBytes(StandardCharsets.UTF_8).length+2*lines+64;")&&slot.includes(".length+2L*lines+64<=65536"),"producer and pure slot agree actual parent size reserve");
    ok(helper.includes("maxLine+66>MAX_LINE")&&slot.includes("maxLine+66<=512"),"producer and slot agree parent line reserve");
    const p=eval("("+I.projectionScript+")")(helper,H);
    ok(eq(p,JSON.parse(I.projection)),"complete final seven-case projection replay");
    const good=p.cases.find(c=>c.name==="full_24_role_ascii"),line=p.cases.find(c=>c.name==="single_row_line_refusal"),unicode=p.cases.find(c=>c.name==="single_row_surrogate_and_nonfinite");
    ok(good?.allowed&&good.rows===24&&good.actual_parent_added_bytes===62289&&good.all_decoded_fields_preserved,"full four-context24-row lossless parent projection");
    ok(line?.bound.bytes<65536&&line.bound.line>512&&!line.allowed&&line.refusal_explicit,"line-only refusal below byte cap");
    ok(unicode?.allowed&&unicode.all_decoded_fields_preserved,"surrogate/nonfinite accepted round trip");
    const decoded=JSON.parse(unicode.full_emitted_component).contexts.flatMap(c=>c.rows.map(r=>JSON.parse(r[1].join(""))));
    ok(decoded.length===1&&decoded[0][8]===false&&decoded[0][9]===false,"accepted incomplete identity/nonfinite flags preserved");
    ok(p.posture.copies===44&&p.posture.actual_all_copy_added_bytes===37224&&p.posture.all_copy_byte_bound===67584,"all original44 duplicated posture appearances projected separately");
    projection={source:p.source,scope:p.scope,cases:p.cases.map(c=>({name:c.name,rows:c.rows,allowed:c.allowed,raw:c.raw,bound:c.bound,emitted:c.actual_emitted_component,actual_parent_added_bytes:c.actual_parent_added_bytes,max_line:c.actual_parent_max_line_utf16,round_trip:c.all_decoded_fields_preserved,refusal:c.refusal_explicit})),posture:{copies:p.posture.copies,actual_added_bytes:p.posture.actual_all_copy_added_bytes,byte_bound:p.posture.all_copy_byte_bound,line_bound:p.posture.conservative_parent_line_utf16},combined_component_and_posture_bound:p.combined_new_component_and_posture_upper_bytes};
    semantics="Original local/read/posture evaluations, nativeWait and acceptance guards are preserved; passive returned-result accessors are separate. Context/step/owner-bound pure publication, scalar retention and actual-parent byte/line bounds reviewed. No installed/native runtime claim.";
  }
  return{schema:1,kind:"independent_rail_"+mode+"_source_peer_static_proof",checks,files:mechanical,spans,hunks,protected_blocks:protectedBlocks,projection,semantics,limits:"Static text/hash/reconstruction and JavaScript serialization projection only; no Java/native/factory execution, original endpoint, ref or tree action.",check_labels:labels};
}