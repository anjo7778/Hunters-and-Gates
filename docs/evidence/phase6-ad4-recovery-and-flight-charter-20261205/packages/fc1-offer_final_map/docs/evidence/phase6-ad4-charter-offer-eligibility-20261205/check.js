function checkOfferProposal(I,H,M){
 const counts={},check=(group,label,ok)=>{counts[group]=(counts[group]||0)+1;if(!ok)throw Error(group+": "+label);},eq=(g,l,a,b)=>check(g,l,typeof a==="string"&&typeof b==="string"?a===b:JSON.stringify(a)===JSON.stringify(b));
 for(const [key,id]of Object.entries(M.inputs)){check("identities",key+" present",typeof I[key]==="string");eq("identities",key,H.identity(I[key]),id);}
 const d=JSON.parse(I.derivation),map=JSON.parse(I.source_map),projection=JSON.parse(I.projection_receipt);
 eq("map","pending flags",[map.ready,map.selected],[false,false]);eq("map","three paths",map.files.length,3);
 const stats=[];for(const x of d.files){
  const old=I[x.role+"_base"],next=I[x.role+"_new"],row=map.files.find(y=>y.path===x.path);
  eq("identities",x.role+" base",H.identity(old),x.before);eq("identities",x.role+" source",H.identity(next),x.after);
  check("map",x.role+" tuples",row&&row.beforeSha===x.before.git_blob&&row.sha===x.after.git_blob&&row.mode==="100644"&&row.type==="blob");
  let a=old;for(const [n,e]of x.edits.entries()){eq("indexed",x.role+" before "+n,a.slice(e.at,e.at+e.before.length),e.before);a=a.slice(0,e.at)+e.after+a.slice(e.at+e.before.length);}eq("indexed",x.role+" forward",a,next);
  for(let n=x.edits.length-1;n>=0;n--){const e=x.edits[n];eq("indexed",x.role+" after "+n,a.slice(e.at,e.at+e.after.length),e.after);a=a.slice(0,e.at)+e.before+a.slice(e.at+e.after.length);}eq("indexed",x.role+" reverse",a,old);
  stats.push({role:x.role,spans:x.edits.length});
 }
 const chunks=I.patch.split(/(?=^--- a\/)/m).filter(Boolean);eq("unified","three sections",chunks.length,3);
 const unified=[];
 function applyPatch(raw,lines,reverse,role){
  const src=raw.split("\n");check("unified",role+" terminal LF",src.pop()==="");
  let cursor=0,out=[],hunks=0;
  for(let n=2;n<lines.length;){
   if(lines[n]===""&&n===lines.length-1)break;
   const m=lines[n++].match(/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/);check("unified",role+" header",!!m);
   const oldStart=Number(m[1]),oldCount=Number(m[2]),newStart=Number(m[3]),newCount=Number(m[4]);
   const at=(reverse?newStart:oldStart)-1;check("unified",role+" order",at>=cursor);
   out.push(...src.slice(cursor,at));cursor=at;
   let oc=0,nc=0;
   while(n<lines.length&&!lines[n].startsWith("@@ ")&&!(lines[n]===""&&n===lines.length-1)){
    const line=lines[n++],tag=line[0],text=line.slice(1);check("unified",role+" tag"," +-".includes(tag)&&tag.length===1);
    if(tag!="+")oc++;if(tag!="-")nc++;
    const consume=tag===" "||tag===(reverse?"+":"-"),emit=tag===" "||tag===(reverse?"-":"+");
    if(consume)eq("unified",role+" original line",src[cursor++],text);if(emit)out.push(text);
   }
   eq("unified",role+" old count",oc,oldCount);eq("unified",role+" new count",nc,newCount);hunks++;
  }
  out.push(...src.slice(cursor));return {raw:out.join("\n")+"\n",hunks};
 }
 for(const x of d.files){const section=chunks.find(c=>c.startsWith("--- a/"+x.path+"\n"));check("unified",x.role+" path",!!section);const lines=section.split("\n");eq("unified",x.role+" next path",lines[1],"+++ b/"+x.path);const a=applyPatch(I[x.role+"_base"],lines,false,x.role),b=applyPatch(I[x.role+"_new"],lines,true,x.role);eq("unified",x.role+" forward",a.raw,I[x.role+"_new"]);eq("unified",x.role+" reverse",b.raw,I[x.role+"_base"]);unified.push({role:x.role,hunks:a.hunks});}
 function match(s,open,a,b){let level=0,state="code";for(let n=open;n<s.length;n++){const c=s[n],next=s[n+1];if(state==="line"){if(c==="\n")state="code";continue;}if(state==="block"){if(c==="*"&&next==="/"){state="code";n++;}continue;}if(state==="str"||state==="char"){if(c==="\\"){n++;continue;}if(c===(state==="str"?'"':"'"))state="code";continue;}if(c==="/"&&next==="/"){state="line";n++;continue;}if(c==="/"&&next==="*"){state="block";n++;continue;}if(c==='"'){state="str";continue;}if(c==="'"){state="char";continue;}if(c===a)level++;if(c===b&&--level===0)return n;}throw Error("unbalanced source");}
 function block(s,needle){const at=s.indexOf(needle);check("source","unique "+needle,at>=0&&s.indexOf(needle,at+1)<0);const start=s.indexOf("{",at);return s.slice(at,match(s,start,"{","}")+1);}
 function args(s){let out=[],at=0,depth=0,state="code";for(let n=0;n<s.length;n++){const c=s[n];if(state!=="code"){if(c==="\\"){n++;continue;}if(c===(state==="str"?'"':"'"))state="code";continue;}if(c==='"'||c==="'"){state=c==='"'?"str":"char";continue;}if("([{".includes(c))depth++;else if(")]}".includes(c))depth--;else if(c===","&&depth===0){out.push(s.slice(at,n));at=n+1;}}out.push(s.slice(at));return out;}
 function erase(s,name,pick){let count=0;while(s.includes(name+"(")){const at=s.indexOf(name+"("),open=at+name.length,end=match(s,open,"(",")"),aa=args(s.slice(open+1,end));check("source",name+" original argument",aa.length===3&&aa[0]==="observation");s=s.slice(0,at)+aa[pick]+s.slice(end+1);count++;}return {raw:s,count};}
 const method="    public static Offer offer(ServerPlayer player,String origin,String destination)";
 const before=block(I.service_base,method),after=block(I.service_new,method);
 let restored=after;
 for(const s of ["        var observation=offerObservation();\n        try{\n","        offerRoute(observation,link,nativeRoute);\n","            offerCount(observation,0);\n","        }finally{finishOfferObservation(observation);}\n"]){check("source","one scaffolding occurrence",restored.split(s).length===2);restored=restored.replace(s,"");}
 const returns=erase(restored,"offerResult",1),predicates=erase(returns.raw,"offerRejected",2);
 eq("source","return wrappers",returns.count,7);eq("source","predicate wrappers",predicates.count,8);
 restored=predicates.raw.replace("\n                    ||reservation(state,aircraft.getId())!=null","||reservation(state,aircraft.getId())!=null");
 eq("source","complete exact original Offer after observer erasure and one whitespace join",restored,before);
 eq("source","all original production methods after Offer",I.service_new.slice(I.service_new.indexOf("    public static TransportService.TripResult reserve(")),I.service_base.slice(I.service_base.indexOf("    public static TransportService.TripResult reserve(")));
 const decl=/^[ \t]*(?:(?:public|private|protected|static|final|synchronized)\s+)+(?:[\w<>,.?\[\]]+\s+)?([A-Za-z_$]\w*)\([^;{}]*\)\s*\{/gm;
 const protectedMethods=[];for(const m of I.helper_base.matchAll(decl)){if(["close","snapshot"].includes(m[1]))continue;const b=I.helper_base.indexOf("{",m.index),raw=I.helper_base.slice(m.index,match(I.helper_base,b,"{","}")+1);check("protected",m[1],I.helper_new.includes(raw));protectedMethods.push({name:m[1],...H.identity(raw)});}
 const closeNew=block(I.helper_new,"    static void close("),closeOld=block(I.helper_base,"    static void close(");
 eq("protected","close releases only new pure refs",closeNew.replace("observation.selectedQuote=null;observation.firstEligibility=null;observation.lastEligibility=null;","observation.selectedQuote=null;"),closeOld);
 const serviceSeam=I.service_new.slice(I.service_new.indexOf("    /** Caller-owned diagnostic scope."),I.service_new.indexOf(method));
 check("lifecycle","never-enabled short path",serviceSeam.includes("if(!offerObservationStarted)return null;"));
 check("lifecycle","both properties default off",serviceSeam.includes('!Boolean.getBoolean("huntersgates.modernSmoke")')&&serviceSeam.includes('!Boolean.getBoolean("huntersgates.journeyCharterAvailabilityObservation")'));
 check("lifecycle","one claim with owner thread",serviceSeam.includes("observation.closed||observation.entered")&&serviceSeam.includes("observation.thread!=Thread.currentThread()")&&serviceSeam.includes("observation.entered=true;return observation;"));
 check("lifecycle","no synchronized original body",!after.includes("synchronized"));
 check("lifecycle","no native references in seam",!/\b(ServerPlayer|ServerLevel|Simulator|Vehicle|TransportState|MtrNativeAdapter|MtrJourneyServer)\b/.test(serviceSeam));
 check("lifecycle","scope restores old or removes",serviceSeam.includes("if(previous==null)OfferObservationHolder.CURRENT.remove();")&&serviceSeam.includes("else OfferObservationHolder.CURRENT.set(previous);"));
 check("lifecycle","scope clears callback and prior",serviceSeam.includes("finally{closed=true;sink=null;previous=null;}"));
 check("lifecycle","unavailable callback contained",serviceSeam.includes("if(sink!=null)sink.accept(null);")&&serviceSeam.includes("catch(Throwable unavailable){}"));
 check("lifecycle","immutable copied counts",serviceSeam.includes("List.copyOf(counts)"));
 check("lifecycle","returned result identity",block(I.service_new,"    private static Offer offerResult(").endsWith("        return result;\n    }"));
 check("lifecycle","opaque caller guard",I.helper_new.includes('if(!observation.accepts(call)||!"offer".equals(call.kind))return null;'));
 check("lifecycle","stale completion guard",block(I.helper_new,"    private static void eligibility(").includes("if(!observation.accepts(call))return;"));
 check("lifecycle","finally closes sole explicit call",I.transit_new.includes("try{offer=PrivateAirService.offer(player,origin,destination);}\n                        finally{JourneyCharterAvailabilityObservation.endEligibility(eligibility);}"));
 check("bounds","ten saturating counters",serviceSeam.includes("new int[10]")&&serviceSeam.includes("observation.counts[index]<65535")&&serviceSeam.includes("else observation.saturated=true"));
 check("bounds","bounded route prefix",serviceSeam.includes("Math.min(48,link.length())")&&serviceSeam.includes("Character.isHighSurrogate")&&serviceSeam.includes("observation.omittedLinkUnits=link.length()-end;"));
 check("bounds","two completion roles",I.helper_new.includes("new Call[]{firstEligibility,lastEligibility}")&&I.helper_new.includes("(rows.isEmpty()||call!=firstEligibility)"));
 check("bounds","existing output caps",I.helper_new.includes("MAX_BYTES=8192,MAX_LINES=512,TEXT_LIMIT=48,ERROR_LIMIT=48"));
 const projector=eval("("+I.projection_script+")");
 const cases=[["actual_recovered_plus_max_ascii",I.actual_component,false,4711,false],["actual_recovered_plus_max_escaped",I.actual_component,true,5191,false],["old_all_fields_wide_ascii_plus_max",I.old_ascii,false,9227,true],["old_all_fields_wide_escaped_plus_max",I.old_escaped,true,20027,true]];
 const projections=[];for(const [name,raw,escaped,size,refused]of cases){const p=projector(I.helper_new,raw,escaped,H),r=projection.cases[name];eq("projection",name+" full",p.identity,r.value);eq("projection",name+" emitted",p.emitted_identity,r.emitted);eq("projection",name+" bytes",p.identity.size_bytes,size);eq("projection",name+" refusal",p.refused,refused);check("projection",name+" preserved",p.all_old_values_preserved);projections.push({name,identity:p.identity,refused,emitted:p.emitted_identity});}
 return {schema:1,kind:"charter_offer_eligibility_static_source_proof",state:"pass",checks:Object.values(counts).reduce((a,b)=>a+b,0),groups:counts,indexed:stats,unified,original_offer:H.identity(before),protected_helper_definitions:protectedMethods,projections,scope:"Static complete-source/derivation/projection verification only. No Java/Gson/native execution or invented observation. Source-only conditional proposal; unchanged refusal may omit complete component. No gameplay correction, ref or launch."};
}
