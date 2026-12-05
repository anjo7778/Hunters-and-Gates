function verifyFerryPreparationPreservation(base,source,patch,indexed,planner,H){
 const must=(v,c)=>{if(!v)throw new Error("FERRY_PREP_PEER_"+c);};
 const pins={base:"b8d399dc173ea37414ffce3f4c9c44796b6d6e2a",source:"80ffc0f45a90187ec178e5febd05187f184dc074",patch:"e2187ac4aafdb600760672002840d3f645773b0c",indexed:"ac22cf09f3105969d2ea2ba945e2ccecdcdabb25",planner:"c6efb9b63eae6a4a19d939bb70f09158f75ec603"};
 for(const [k,t] of Object.entries({base,source,patch,indexed,planner}))must(H.blob(t)===pins[k],"HASH_"+k);
 const d=JSON.parse(indexed);must(d.edits.length===10,"TEN_EDITS");
 function indexedApply(t,reverse){let shift=0;for(const e of d.edits){const at=(reverse?e.after_offset_utf16:e.before_offset_utf16)+shift,old=reverse?e.new:e.old,n=reverse?e.old:e.new;must(t.slice(at,at+old.length)===old,"INDEX_OLD");t=t.slice(0,at)+n+t.slice(at+old.length);shift+=n.length-old.length;}return t;}
 must(indexedApply(base,false)===source&&indexedApply(source,true)===base,"WHOLE_INDEXED");
 const parts=t=>t.match(/[^\n]*\n|[^\n]+$/g)||[];
 const lines=parts(patch),hunks=[];let i=0;
 must(lines[i++].startsWith("diff --git "),"PATCH_START");
 must(lines[i++]===`index ${pins.base}..${pins.source} 100644\n`,"PATCH_INDEX");
 must(lines[i++]==="--- a/"+d.path+"\n"&&lines[i++]==="+++ b/"+d.path+"\n","PATCH_PATHS");
 while(i<lines.length){
  const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@\n$/.exec(lines[i++]);must(h,"HUNK");const body=[];
  while(i<lines.length&&!lines[i].startsWith("@@ ")){must(" +-".includes(lines[i][0]),"LINE");body.push(lines[i++]);}
  hunks.push({os:+h[1],oc:+h[2],ns:+h[3],nc:+h[4],body});
 }
 must(hunks.length===10,"TEN_HUNKS");
 function apply(t,rev){const a=parts(t),out=[];let p=0;for(const h of hunks){const st=rev?h.ns:h.os,count=rev?h.nc:h.oc,ts=rev?h.os:h.ns,tc=rev?h.oc:h.nc;const at=count?st-1:st;must(at>=p,"ORDER");out.push(...a.slice(p,at));p=at;must(out.length===(tc?ts-1:ts),"TARGET_LINE");let old=0,newCount=0;for(const l of h.body){let op=l[0];if(rev)op=op==="+"?"-":op==="-"?"+":op;const b=l.slice(1);if(op!="+"){must(a[p++]===b,"CONTEXT");old++;}if(op!="-"){out.push(b);newCount++;}}must(old===count&&newCount===tc,"COUNTS");}out.push(...a.slice(p));return out.join("");}
 must(apply(base,false)===source&&apply(source,true)===base,"WHOLE_UNIFIED");
 const tail="    /** Native client entry can precede its ordinary position packet.";
 const bt=base.slice(base.indexOf(tail)),nt=source.slice(source.indexOf(tail));must(base.includes(tail)&&source.includes(tail)&&bt===nt,"ALL_FOLLOWING_METHODS");
 const start="    private void append(Ride ride,Ride reverse){",end="    void abandonEndpointExploration(){";
 const ba=base.slice(base.indexOf(start),base.indexOf(end)),sa=source.slice(source.indexOf(start),source.indexOf(end));must(ba===sa&&ba.length>10000,"PAID_JOURNEY_LEGS_ENDPOINTS");
 must(source.includes('boolean rail=ride.filter.equals("RAIL")||ride.filter.equals("METRO");'),"RAIL_SCOPE");
 must(source.includes("prepared.player==mc.player&&prepared.level==mc.level&&prepared.ticket!=null&&prepared.ticket.equals(ride.ticket)"),"ACTOR_TICKET");
 must(source.includes("vehicle.getId()!=prepared.door.vehicle")&&source.includes("if(multiplier<=0)"),"POSITIVE_SAME_VEHICLE_CLOSURE");
 return {schema:1,kind:"independent_ferry_preparation_exact_source_proof",base:H.identity(base),candidate:H.identity(source),patch:H.identity(patch),indexed:H.identity(indexed),planner:H.identity(planner),indexed_spans:10,unified_hunks:10,whole_forward_reverse_exact:true,original_tail_after_insertion:{bytes:H.identity(bt).size_bytes,identity:H.identity(bt),unchanged:true},original_paid_journey_legs_endpoints:{bytes:H.identity(ba).size_bytes,identity:H.identity(ba),unchanged:true},scope:"Static full-file reconstruction and literal preservation only; no Java compilation, controller execution, native geometry test, original request or ref."};
}
