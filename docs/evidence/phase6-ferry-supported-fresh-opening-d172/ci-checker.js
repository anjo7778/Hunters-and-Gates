(function reviewFerrySource(base,candidate,patch,derivation,manifest,sourceMap,G){
  function need(v,n){if(!v)throw new Error(n);}
  const baseId=G.identity(base),candidateId=G.identity(candidate);
  need(baseId.git_blob==="b8d399dc173ea37414ffce3f4c9c44796b6d6e2a","base identity");
  need(candidateId.git_blob==="80ffc0f45a90187ec178e5febd05187f184dc074","candidate identity");
  need(derivation.edits.length===10&&derivation.parent==="d17238bbd54c6a75834b05249d135f6175f77d0e","derivation scope");
  let f=base;for(const e of derivation.edits.slice().sort((a,b)=>b.before_offset_utf16-a.before_offset_utf16)){need(f.slice(e.before_offset_utf16,e.before_offset_utf16+e.old.length)===e.old,"indexed old "+e.label);f=f.slice(0,e.before_offset_utf16)+e.new+f.slice(e.before_offset_utf16+e.old.length);}
  let r=candidate;for(const e of derivation.edits.slice().sort((a,b)=>b.after_offset_utf16-a.after_offset_utf16)){need(r.slice(e.after_offset_utf16,e.after_offset_utf16+e.new.length)===e.new,"indexed new "+e.label);r=r.slice(0,e.after_offset_utf16)+e.old+r.slice(e.after_offset_utf16+e.new.length);}
  need(f===candidate&&r===base,"whole indexed forward/reverse");
  const lines=patch.split("\n"),hunks=[];let i=0;
  while(i<lines.length){const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(lines[i]);if(!m){i++;continue;}
    const h={oldStart:Number(m[1]),oldCount:m[2]===undefined?1:Number(m[2]),newStart:Number(m[3]),newCount:m[4]===undefined?1:Number(m[4]),old:[],new:[]};i++;
    while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){
      const l=lines[i];if(l==="")break;if(l[0]===" "){h.old.push(l.slice(1));h.new.push(l.slice(1));}
      else if(l[0]==="-")h.old.push(l.slice(1));else if(l[0]==="+")h.new.push(l.slice(1));else if(l.startsWith("\\ No newline"))throw Error("unexpected no newline");else throw Error("patch line");i++;
    }need(h.old.length===h.oldCount&&h.new.length===h.newCount,"hunk counts");hunks.push(h);
  }
  need(hunks.length===10,"ten unified hunks");
  function apply(text,reverse){const original=text.split("\n");const out=[];let at=0;for(const h of hunks){const start=(reverse?h.newStart:h.oldStart)-1,old=reverse?h.new:h.old,add=reverse?h.old:h.new;need(start>=at,"ordered hunk");out.push(...original.slice(at,start));need(JSON.stringify(original.slice(start,start+old.length))===JSON.stringify(old),"exact hunk context");out.push(...add);at=start+old.length;}out.push(...original.slice(at));return out.join("\n");}
  need(apply(base,false)===candidate&&apply(candidate,true)===base,"whole unified forward/reverse");
  function methods(text,name){const re=new RegExp("^    (?:private|public|protected) [^\\n{]*\\b"+name+"\\([^\\n{]*","gm");const matches=[...text.matchAll(re)],out=[];need(matches.length>0,"method exists "+name);for(const m of matches){const start=m.index,open=text.indexOf("{",start);let depth=0,state="code",end=-1;for(let j=open;j<text.length;j++){const c=text[j],n=text[j+1];if(state==="line"){if(c==="\n")state="code";continue;}if(state==="block"){if(c==="*"&&n==="/"){state="code";j++;}continue;}if(state==="str"||state==="char"){if(c==="\\"){j++;continue;}if(c===(state==="str"?'"':"'"))state="code";continue;}if(c==="/"&&n==="/"){state="line";j++;continue;}if(c==="/"&&n==="*"){state="block";j++;continue;}if(c==='"'){state="str";continue;}if(c==="'"){state="char";continue;}if(c==="{")depth++;else if(c==="}"&&--depth===0){end=j+1;break;}}need(end>=0,"method closes "+name);out.push(text.slice(start,end));}return out;}
  const preserved=[];
  for(const name of ["append","appendLeg","guideRailApproach","holdRailPreparedWindow","observePreparedRailClosure","sameRailDoor","onRailApproachSegment","railSupports","continueRailRiderInput","guideAirApproach","setRailWaitingCrouch","atAirDoorPad","stopWalking","nativeWait","nativeScene","observe"]){const old=methods(base,name),now=methods(candidate,name);need(JSON.stringify(old)===JSON.stringify(now),"preserved method "+name);preserved.push({name,overloads:now.length,identities:now.map(x=>G.identity(x))});}
  const newBlock=methods(candidate,"ferryContextMatches").join("")+methods(candidate,"resetFerryPreparation").join("")+methods(candidate,"resetFerryPath").join("")+methods(candidate,"ferrySupportMatches").join("")+methods(candidate,"holdFerryPreparation").join("")+methods(candidate,"observePreparedFerryClosure").join("")+methods(candidate,"releaseFerryEntry").join("")+methods(candidate,"guideFerryPreparation").join("")+methods(candidate,"recordFerryPreparation").join("");
  const forbidden=[/\.\s*teleportTo\s*\(/,/\.\s*setPos\s*\(/,/\.\s*setDeltaMovement\s*\(/,/\.\s*setHealth\s*\(/,/\.\s*setNoGravity\s*\(/,/\.\s*setGameMode\s*\(/,/\.\s*startRiding\s*\(/,/\.\s*sendUpdate\s*\(/,/sendPositionUpdateTime\s*=/,/ridingVehicleId\s*=/,/addRegionTicket\s*\(/,/setChunkForced\s*\(/];
  need(!forbidden.some(re=>re.test(newBlock)),"no new direct actor/native/ticket mutation");
  const literalPredicates=[
    'prepared.player==mc.player&&prepared.level==mc.level&&prepared.ticket!=null&&prepared.ticket.equals(ride.ticket)',
    'prepared.journey.equals(ride.name)&&prepared.leg==ride.legs.indexOf(leg)+1',
    '!ferryContextMatches(ride,leg,prepared)||!sameRailDoor(prepared.door,door)',
    'if(prepared.released)return releaseFerryEntry(ride,leg,prepared);',
    'if(!prepared.held||!prepared.closed)return false;',
    'vehicle.getId()!=prepared.door.vehicle',
    'double multiplier=vehicle.vehicleExtraData.getDoorMultiplier();',
    'if(multiplier<=0){',
    'mc.player.isShiftKeyDown()&&mc.player.isCrouching()',
    'if(leg.ferryPreparationHistory.size()==8)leg.ferryPreparationHistory.removeFirst();',
    'if(leg.ferryPreparationEvents<=8)LOG.info("HG_FERRY_FRESH_OPENING {}"',
    'if(ferry&&!guideFerryPreparation(ride,leg,selected))return false;',
    'if(ferry)resetFerryPreparation(ride,leg,"native_local_attachment_observed");',
    'if(prepared!=null&&prepared.released)resetFerryPreparation(ride,leg,"eligible_open_door_lost");'
  ];for(const s of literalPredicates)need(candidate.includes(s),"candidate predicate "+s);
  need(manifest.files.length===1&&manifest.files[0].base.git_blob===baseId.git_blob&&manifest.files[0].candidate.git_blob===candidateId.git_blob,"manifest exact one file");
  const elements=Array.isArray(sourceMap)?sourceMap:(sourceMap.elements||sourceMap.tree_elements);need(Array.isArray(elements)&&elements.length===1&&elements[0].sha===candidateId.git_blob,"source map one file");
  return {schema:1,kind:"independent_ferry_only_preparation_source_byte_and_preservation_proof",base:baseId,candidate:candidateId,patch:G.identity(patch),derivation:G.identity(JSON.stringify(derivation,null,2)+"\n"),
    unified_hunks:10,indexed_edits:10,whole_unified_forward_reverse_exact:true,whole_indexed_forward_reverse_exact:true,preserved_methods:preserved,
    fixed_predicates_checked:literalPredicates.length,no_new_forbidden_direct_mutation_in_added_methods:true,
    source_map_exact_one_client_test_file:true,new_receipt_history_limit:8,new_receipt_log_limit:8,
    scope:"Pure V8 exact source comparisons and literal structural checks. No Java compilation, behavior model, native run, original request, source mutation, tree/ref or runtime acceptance."};
})