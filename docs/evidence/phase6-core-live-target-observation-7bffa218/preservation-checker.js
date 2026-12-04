(function auditCoreTarget(files, patch, diffApi, identity, baseLeaves) {
  const need=(ok,label)=>{if(!ok)throw Error(label);};
  const one=(s,a,b)=>{const i=s.indexOf(a);need(i>=0&&s.indexOf(a,i+a.length)<0,"unique start "+a);const j=s.indexOf(b,i+a.length);need(j>=0,"end "+b);return s.slice(i,j);};
  const find=suffix=>{const f=files.find(x=>x.path.endsWith(suffix));need(!!f,"file "+suffix);return f;};
  const rows=files.map(f=>{
    const leaf=baseLeaves.find(x=>x.path===f.path);
    need(f.base_blob?leaf?.sha===f.base_blob&&identity(f.base).git_blob===f.base_blob:!leaf,"base "+f.path);
    const p=diffApi.diff(f);
    need(diffApi.apply(f.base,p)===f.source,"forward "+f.path);
    need(diffApi.apply(f.source,p,true)===f.base,"reverse "+f.path);
    return {path:f.path,base_blob:f.base_blob,...identity(f.source),hunks:(p.match(/^@@ /gm)||[]).length};
  });
  need(files.map(f=>diffApi.diff(f)).join("")===patch,"whole patch");
  const h=find("/NativeCoreCollectionObservation.java"), n=find("/NativeSocietyNpcAegisAcquisitionGameTests.java");
  const e=find("/NativeCoreEscrowObservationMixin.java"), m=find("/NativeSocietyCoreTargetObservationGameTests.java");
  const protectedRanges=[
    ["original_Watch_constructor","        Watch(HunterEntity body,","    public static final class Call"],
    ["original_begin_end_observe_fact_results_authority_observations","    public static Call begin(","    public static void target("],
    ["original_query_collection_owner_scope_and_loaded_identity","    public static void query(","    public static void finish("]
  ].map(([label,a,b])=>{const before=one(h.base,a,b),after=one(h.source,a,b);need(before===after,label);return {label,...identity(before)};});
  const oldTarget=one(h.base,"    public static void target(","    public static void query(");
  const newTarget=one(h.source,"    public static void target(","    public static void targetAlive(").replace("        call.lastReturnedTarget=value;\n","");
  need(oldTarget===newTarget,"target original fact preserved");
  const oldFinish=one(h.base,"    public static void finish(","    public static void close(");
  const newFinish=one(h.source,"    public static void finish(","    public static void close(").replace("            reportFirstLiveTarget(watch,trigger);\n","");
  need(oldFinish===newFinish,"finish original collection report and finally");
  need(n.source.replace(",commerce,now,boss,hunter.player,nativeHelpers);",",commerce,now);")===n.base,"entire NPC fixture reversal");
  need(e.source.replace("NativeCoreCollectionObservation.targetAlive(target,value);","NativeCoreCollectionObservation.result(\"target_alive\",value);")===e.base,"entire escrow wrapper reversal");
  need((m.source.match(/original\.call\(target\)/g)||[]).length===1,"setter original once");
  need(m.source.includes("try{original.call(target);returned=true;}\n        finally{NativeCoreCollectionObservation.endTargetAssignment(assignment,returned);}"),"setter finally result/exception fidelity");
  need(m.source.includes('@Mixin(Mob.class)')&&m.source.includes('method="setTarget(Lnet/minecraft/world/entity/LivingEntity;)V",require=1'),"exact setter target");
  need(h.source.includes('if(alive&&call.ownerDepth==0)captureFirstLiveTarget(call,value);'),"actual result trigger");
  need(h.source.includes('if(watch.liveTargetAttempted)return;\n        watch.liveTargetAttempted=true;'),"one attempt");
  need(h.source.includes('}else row.put("original_reference_relations","unavailable");'),"unknown relation on failed context");
  need(h.source.includes('no noninitializing existing-field accessor bound')&&!h.source.includes('getPersistentData('),"no unbound NBT getter");
  const added=patch.split("\n").filter(l=>l.startsWith("+")&&!l.startsWith("+++")).map(l=>l.slice(1)).join("\n");
  for(const forbidden of ["getPersistentData(", ".getTarget(", ".setTarget(", ".teleportTo(", ".getChunk(", ".getChunkNow(", ".npcParty(", ".npcCoreOwner(", ".isAlive(", ".getGameTime(", ".nanoTime(", ".currentTimeMillis("])need(!added.includes(forbidden),"no added native query/mutation "+forbidden);
  const plugin=find("/NativeCoreObservationPlugin.java").source;
  need(plugin.includes('Boolean.getBoolean("huntersgates.npcAegisAcquisition")')&&plugin.includes('!mixin.endsWith(".NativeSocietyCoreTargetObservationGameTests")')&&plugin.includes('Boolean.getBoolean("huntersgates.npcCoreTargetAssignments")'),"two gates");
  const truthTable=[];
  for(const npc of [false,true])for(const setter of [false,true])for(const isNew of [false,true]){
    const result=npc&&(!isNew||setter);
    need(isNew?result===(npc&&setter):result===npc,"gate truth table");
    truthTable.push({npc,setter,isNew,result});
  }
  need(h.source.includes("json.getBytes(StandardCharsets.UTF_8).length>4096||json.lines().anyMatch(line->line.length()>512)"),"new 4KiB bound");
  need(h.source.includes("json.getBytes(StandardCharsets.UTF_8).length>8192||json.lines().anyMatch(line->line.length()>512)"),"old 8KiB bound");
  need(h.source.includes("MAX_CALLS=256")&&h.source.includes("MAX_TARGET_SETTER_STACKS=32,MAX_TARGET_STACK_FRAMES=8,MAX_HELPER_REFERENCES=16"),"finite bounds");
  return {schema:1,kind:"V8_static_source_preservation_checks",files:rows,patch:identity(patch),hunks:rows.reduce((n,x)=>n+x.hunks,0),protectedRanges,whole_fixture_reversal:true,whole_escrow_reversal:true,original_finish_and_finally:true,original_setter_call_once:true,property_truth_table:truthTable,no_new_native_selection_authority_world_clock_or_mutation_calls:true,scope:"Exact source/patch and bounded V8 models only; no Java compilation, Mixin execution, native/runtime qualification or causal result."};
})
