function checkBoatObservationSources(input,G){
  const checks=[];
  function check(name,ok,detail){if(!ok)throw Error(name+(detail?": "+detail:""));checks.push({name,pass:true});}
  function masked(s){
    let out="",state="code";
    for(let i=0;i<s.length;i++){
      const c=s[i],n=s[i+1];
      if(state==="line"){if(c==="\n"){state="code";out+="\n";}else out+=" ";continue;}
      if(state==="block"){if(c==="*"&&n==="/"){out+="  ";i++;state="code";}else out+=c==="\n"?"\n":" ";continue;}
      if(state==="string"||state==="char"){out+=" ";if(c==="\\"){if(i+1<s.length){out+=" ";i++;}}else if(c===(state==="string"?'"':"'"))state="code";continue;}
      if(c==="/"&&n==="/"){out+="  ";i++;state="line";}
      else if(c==="/"&&n==="*"){out+="  ";i++;state="block";}
      else if(c==='"'||c==="'"){state=c==='"'?"string":"char";out+=" ";}
      else out+=c;
    }return out;
  }
  function match(s,at,open,close){
    const m=masked(s);let depth=0;
    for(let i=at;i<m.length;i++){if(m[i]===open)depth++;else if(m[i]===close&&--depth===0)return i;}
    throw Error("unbalanced "+open);
  }
  function method(s,signature){const at=s.indexOf(signature);check("unique method "+signature,at>=0&&s.indexOf(signature,at+1)<0);const open=s.indexOf("{",at),end=match(s,open,"{","}");return {at,open,end,text:s.slice(at,end+1),body:s.slice(open+1,end)};}
  function args(s,open,close){const m=masked(s);let depth=0,last=open+1,a=[];
    for(let i=open+1;i<close;i++){if("([{".includes(m[i]))depth++;else if(")]}".includes(m[i]))depth--;else if(m[i]===","&&depth===0){a.push(s.slice(last,i));last=i+1;}}
    a.push(s.slice(last,close));return a;
  }
  function eraseCalls(s,name,choose){
    let count=0;
    while(true){const m=masked(s);let at=m.lastIndexOf(name+"(");if(at<0)break;const open=at+name.length,end=match(s,open,"(",")"),a=args(s,open,end);
      s=s.slice(0,at)+choose(a)+s.slice(end+1);count++;}
    return {text:s,count};
  }
  function tokens(s){
    let out="",state="code";
    for(let i=0;i<s.length;i++){const c=s[i],n=s[i+1];
      if(state==="line"){if(c==="\n")state="code";continue;}
      if(state==="block"){if(c==="*"&&n==="/"){i++;state="code";}continue;}
      if(state==="string"||state==="char"){out+=c;if(c==="\\"){out+=s[++i]||"";}else if(c===(state==="string"?'"':"'"))state="code";continue;}
      if(c==="/"&&n==="/"){i++;state="line";}else if(c==="/"&&n==="*"){i++;state="block";}else if(c==='"'||c==="'"){out+=c;state=c==='"'?"string":"char";}else if(!/\s/.test(c))out+=c;
    }return out;
  }
  const paths=input.delta.files;
  check("three changed source paths",paths.length===3);
  let spans=0;
  for(const file of paths){
    const b=input.before[file.path]??"",a=input.after[file.path];check("target identity "+file.path,G.blob(a)===file.after.git_blob);
    check("baseline identity "+file.path,file.before===null?b==="":G.blob(b)===file.before.git_blob);
    let forward=b;for(const e of file.edits){check("forward old span "+(++spans),forward.slice(e.at,e.at+e.old.length)===e.old);forward=forward.slice(0,e.at)+e.new+forward.slice(e.at+e.old.length);}
    check("complete forward "+file.path,forward===a);
    let reverse=a;for(const e of [...file.edits].reverse()){check("reverse new span "+file.path+"@"+e.at,reverse.slice(e.at,e.at+e.new.length)===e.new);reverse=reverse.slice(0,e.at)+e.old+reverse.slice(e.at+e.new.length);}
    check("complete reverse "+file.path,reverse===b);
  }
  check("nine exact indexed spans",spans===9&&input.delta.sequential_utf16_indices===true);
  const ap=paths[0].path,fp=paths[1].path,hp=paths[2].path;
  const ab=method(input.before[ap],"public static boolean matches(Vehicle vehicle, Platform platform)");
  const aa=method(input.after[ap],"public static boolean matches(Vehicle vehicle, Platform platform, Observation observation)");
  let ae=eraseCalls(aa.body,"observed",a=>a[2]),ar=eraseCalls(ae.text,"result",a=>a[1]);
  check("whole original arrival body restored by primitive identity erasure",tokens(ar.text)===tokens(ab.body));
  check("arrival ordinary public API remains null-witness",input.after[ap].includes("return matches(vehicle,platform,null);"));
  check("no native object passed to witness",input.after[ap].includes("void observed(String field, String scalar);"));
  check("observer exceptions contained",input.after[ap].includes("try{observation.observed(field,value);}catch(Throwable ignored){}"));
  for(const type of ["boolean","long","int","float","double"]){
    const declaration=method(input.after[ap],"private static "+type+" observed(Observation observation,String field,"+type+" value)");
    check("typed primitive returned unchanged "+type,declaration.body.includes("return value;"));
  }
  const fb=method(input.before[fp],"private static void run(GameTestHelper helper,TransportMode mode,int x)");
  const fa=method(input.after[fp],"private static void run(GameTestHelper helper,TransportMode mode,int x)");
  check("fixture prefix before run exact",input.before[fp].slice(0,fb.at)===input.after[fp].slice(0,fa.at));
  check("fixture suffix after run exact",input.before[fp].slice(fb.end+1)===input.after[fp].slice(fa.end+1));
  let f=fa.body;
  const scaffolding=[
    "\n        var boatObservation=NativeBoatReturnObservation.create(mode==TransportMode.BOAT);",
    "            boolean observationTickNormal=false;\n            try{\n",
    "            NativeBoatReturnObservation.tick(boatObservation,ticks[0],stage[0]);\n",
    "                var observation=NativeBoatReturnObservation.begin(boatObservation,vehicle);boolean observationNormal=false;\n                try{\n",
    "                observationNormal=true;\n                }finally{NativeBoatReturnObservation.finish(observation,observationNormal);}\n",
    'NativeBoatReturnObservation.close(boatObservation,"success");',
    '            observationTickNormal=true;\n            }finally{if(!observationTickNormal)NativeBoatReturnObservation.close(boatObservation,"abrupt_tick");}\n'
  ];
  for(let i=0;i<scaffolding.length;i++){const s=scaffolding[i];check("unique scalar-only scaffold "+i,f.includes(s)&&f.indexOf(s)===f.lastIndexOf(s));f=f.replace(s,"");}
  const erasures={};
  for(const name of ["bool","number"]){const e=eraseCalls(f,"NativeBoatReturnObservation."+name,a=>a[2]);f=e.text;erasures[name]=e.count;}
  let e=eraseCalls(f,"NativeBoatReturnObservation.arrival",a=>"NativePlatformArrival.matches("+a.slice(2).join(",")+")");f=e.text;erasures.arrival=e.count;
  e=eraseCalls(f,"NativeBoatReturnObservation.failure",a=>a[2]);f=e.text;erasures.failure=e.count;
  check("whole original fixture run body restored by observation erasure",tokens(f)===tokens(fb.body));
  check("only two original arrival invocations",erasures.arrival===2);
  check("one original failure string identity wrapper",erasures.failure===1);
  for(const operand of ["timeoutTicks=4000","stage[0]=2","setMaxVehicles(1)","setIsManual(false)","setDwellTime(10000)","setFrequency(h,48)","mode==TransportMode.AIRPLANE?6900:3900"]){
    check("preserved bound or setup "+operand,input.before[fp].split(operand).length===input.after[fp].split(operand).length);
  }
  const h=input.after[hp];
  check("no native clock or world/entity query in witness",!/\.(getCurrentMillis|getId|getX|getY|getZ|isMoving|getIsOnRoute|getHeadPositionAndTiltAngle|getThisPlatformId|containsPos)\s*\(/.test(h));
  check("four bounded weak identity slots",h.includes("IDENTITIES=4")&&h.includes("List<WeakReference<Vehicle>>")&&!h.includes("List<Vehicle>"));
  check("null frame ordinary API exact",h.includes("if(frame==null)return NativePlatformArrival.matches(vehicle,platform);"));
  check("original arrival invocation guarded by normal/finally bookkeeping",h.includes("try{value=NativePlatformArrival.matches(vehicle,platform,call);normal=true;return value;}"));
  check("permanent close releases identities and active frame",h.includes('owner.active=null;owner.identities.clear();'));
  check("one failure attempt latch",h.includes("if(owner.failureAttempted)return original;owner.failureAttempted=true;"));
  check("all witness failures retain original message",h.includes("if(!boat)return original;")&&h.includes("return original;"));
  check("four retained roles",["first_destination","first_retained_origin","latest_retained_origin","latest_vehicle"].every(k=>h.includes('packet.put("'+k+'"')));
  check("original callback thread gate",h.includes("owner.thread!=Thread.currentThread()"));
  check("scalar fields fixed bound",h.includes("FIELDS=48")&&h.includes("values.size()<16"));
  check("ASCII escapes every non-ASCII UTF16 unit",h.includes('result.append("\\\\u")')&&h.includes("char c=text.charAt(i)")&&h.includes("if(c<128)"));
  check("nulls explicitly serialized",h.includes("new GsonBuilder().serializeNulls().disableHtmlEscaping().setPrettyPrinting()"));
  check("full component refuses over existing proposal bound",h.includes("BYTES=16_384,LINE=512")&&h.includes("if(size>BYTES||widest>LINE)")&&h.includes('packet.put("state","refused")'));
  check("new file never overwrites prior sidecar",h.includes("StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE"));
  check("failure-only existing upload path",h.includes('cwd.getParent().resolve("modern-native-evidence")')&&h.includes('profile+"-boat-return-observation.json"'));
  return {schema:1,kind:"source_only_boat_observation_static_proof",runtime_invoked:false,source_selected:false,passed:checks.length,spans,erased_calls:{arrival_operand_taps:ae.count,arrival_returns:ar.count,...erasures},checks};
}
