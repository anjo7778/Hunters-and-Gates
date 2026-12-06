(function verifyCoreInteriorFixture(inputs,H) {
 const checks=[];
 const need=(name,value)=>{if(!value)throw Error(name);checks.push(name);};
 const fixed={baseline:"20d185b9eb119f73d64054209d195798aa3f29c9",candidate:"007a1a1863dee556b4691a09d5acbe7b637da7e1",derivation:"630015ecdcda1c0495a01e9adfbcffe4ed0ae22a",geometry_review:"d78e2833edff812d2d21571c893b6047a0f38b4b",geometry_proof:"9a92a5552321ae481e618b8a087b1702e58441bd",template_summary:"952432b85fe3cd905c4d86a136f8f8c857cf95d8"};
 for(const[name,sha]of Object.entries(fixed)){
  const r=inputs[name];need(name+" complete content",typeof r?.raw==="string"&&r.full_readback===true);
  need(name+" exact whole identity",H.blob(r.raw)===sha&&JSON.stringify(H.identity(r.raw))===JSON.stringify(r.identity));
 }
 const base=inputs.baseline.raw,after=inputs.candidate.raw,d=JSON.parse(inputs.derivation.raw),g=JSON.parse(inputs.geometry_review.raw),gp=JSON.parse(inputs.geometry_proof.raw),t=JSON.parse(inputs.template_summary.raw);
 need("one canonical fixture and sole source parent",d.files.length===1&&d.path==="addon/src/gameTest/java/com/huntersandgates/test/EntityDepartureGameTests.java"&&d.source_parent==="e210d901071405b682af9888d9efe6c5acc4f430");
 need("three explicit sequential edits",d.sequential_utf16_indices===true&&d.files[0].edits.length===3);
 need("complete baseline and candidate bound",JSON.stringify(d.base)===JSON.stringify(inputs.baseline.identity)&&JSON.stringify(d.after)===JSON.stringify(inputs.candidate.identity));
 let forward=base;
 for(const[e,n]of d.files[0].edits.map((e,n)=>[e,n])){need("forward exact span "+n,forward.slice(e.index,e.index+e.old.length)===e.old);forward=forward.slice(0,e.index)+e.new+forward.slice(e.index+e.old.length);}
 need("whole forward candidate",forward===after);
 let reverse=after;
 for(const[e,n]of d.files[0].edits.map((e,n)=>[e,n]).reverse()){need("reverse exact span "+n,reverse.slice(e.index,e.index+e.new.length)===e.new);reverse=reverse.slice(0,e.index)+e.old+reverse.slice(e.index+e.new.length);}
 need("whole inverse canonical baseline",reverse===base);
 const oldSign="start.x - f.chunk.getMinBlockX() < 8 ? 10 : -10",newSign="start.x < f.arenaAnchor.getX() ? 10 : -10";
 need("only exact sign expression changed",after.includes(newSign)&&!after.includes(oldSign));
 let erased=after.replace(newSign,oldSign).replace("        final BlockPos arenaAnchor;\n","").replace(" arenaAnchor = point;","");
 need("independent three-change erasure restores whole file",erased===base);
 need("exact three anchor mentions",(after.match(/arenaAnchor/g)||[]).length===3);
 need("existing absolutePos invoked once",(after.match(/h\.absolutePos\(new BlockPos\(16, 2, 16\)\)/g)||[]).length===1);
 need("retain original return before original chunk construction",after.includes("var point = h.absolutePos(new BlockPos(16, 2, 16)); arenaAnchor = point; chunk = new ChunkPos(point);"));
 need("no production observer introduced",!after.includes("StandableObservation"));
 function method(src,sig){
  const at=src.indexOf(sig);need("unique complete signature "+sig,at>=0&&src.indexOf(sig,at+1)<0);
  const open=src.indexOf("{",at);let depth=0,state="code";
  for(let i=open;i<src.length;i++){
   const c=src[i],n=src[i+1];
   if(state==="line"){if(c==="\n")state="code";continue;}
   if(state==="block"){if(c==="*"&&n==="/"){state="code";i++;}continue;}
   if(state==="string"||state==="char"){if(c==="\\"){i++;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}
   if(c==="/"&&n==="/"){state="line";i++;continue;}if(c==="/"&&n==="*"){state="block";i++;continue;}
   if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}
   if(c==="{")depth++;
   if(c==="}"&&--depth===0)return src.slice(at,i+1+(src[i+1]==="\n"?1:0));
  }
  throw Error("Unclosed method "+sig);
 }
 const target="    public static void nativeTournamentReturnMovesOnlyAfterSectionTraversal(GameTestHelper h)";
 const beforeMethod=method(base,target),afterMethod=method(after,target);
 need("entire original test restored by sign erasure only",afterMethod.replace(newSign,oldSign)===beforeMethod);
 const ctor="        Fixture(GameTestHelper h)";
 const beforeCtor=method(base,ctor),afterCtor=method(after,ctor);
 need("entire original constructor restored by one assignment erasure",afterCtor.replace(" arenaAnchor = point;","")===beforeCtor);
 const preserved=[
  "    public static void chunkDemotionRetiresNpcEffectsAfterTraversalAndRejectsRapidReuse(GameTestHelper h)",
  "    private static void observeTournamentReturnFailure(",
  "    private static java.util.Map<String, Object> observedGuardOperand(",
  "    private static List<Object> observationPosition(",
  "    private static Object observationNumber(",
  "    private static String boundedObservationText(",
  "    static PersistentEntitySectionManager<Entity> manager(",
  "        PowerEffectEntity effect()",
  "        Entity witness()",
  "        void visibility(Visibility visibility)",
  "        @Override public void close()"
 ];
 const protectedMethods=[];
 for(const sig of preserved){const a=method(base,sig),b=method(after,sig);need("whole protected method exact "+sig,a===b);protectedMethods.push({signature:sig,identity:H.identity(a)});}
 need("all imports and annotations before first method unchanged",after.slice(0,after.indexOf("    public static void chunkDemotion"))===base.slice(0,base.indexOf("    public static void chunkDemotion")));
 const safety=[
  'h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk), "Saved native return crosses a real section boundary");',
  'f.floor = floor; f.oldFloor = f.level.getBlockState(floor); f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);',
  'h.assertTrue(com.huntersandgates.platform.PowerTargets.standable(f.actor, destination),',
  'actor.setPos(chunk.getMinBlockX() + 8.5, point.getY(), chunk.getMinBlockZ() + 8.5);',
  'actor.setNoAi(true); actor.setNoGravity(true);',
  'if (floor != null) level.setBlock(floor, oldFloor, 2);'
 ];
 for(const s of safety)need("exact original safety/setup literal "+s,base.includes(s)&&after.includes(s));
 need("both original100tick bounds",(after.match(/timeoutTicks = 100/g)||[]).length===2);
 need("both originalone-tick callbacks",(after.match(/h\.runAfterDelay\(1,/g)||[]).length===2);
 need("same ten-block magnitude and unchanged YZ",after.includes("var destination = start.add("+newSign+", 0, 0);"));
 need("conditional geometry peer status and exact baseline",g.status==="CLEAR_CONDITIONAL_TEMPLATE_GEOMETRY_THEOREM"&&g.canonical_fixture.git_blob===fixed.baseline);
 need("exact geometry proof identity",g.geometry_proof.git_blob===fixed.geometry_proof);
 need("independent1024-model geometry proof bound",gp.status==="PASS_CONDITIONAL_ALL_PLACEMENT_GEOMETRY"&&gp.checks===54639&&gp.scenario_count===1024&&gp.original_outside_footprint_cases===96);
 need("geometry uses exact proposed direction",gp.formula.proposed==="start.x < retainedAnchor.getX() ? +10 : -10");
 need("exact dense32x16x32 template",JSON.stringify(t.size)==="[32,16,32]"&&t.block_count===16384&&t.entity_count===0&&t.counts["minecraft:stone"]===1024&&t.counts["minecraft:air"]===15360);
 need("template original identity bound",g.template.git_blob===t.compressed_identity.git_blob&&t.compressed_identity.git_blob==="81fb312678bac757e7593419905fa0c4538bb135");
 need("native transform and actual cause limitations retained",gp.placement_contract.some(x=>x.includes("Model only"))&&g.explicit_limits.some(x=>x.includes("not located"))&&g.explicit_limits.some(x=>x.includes("actual block-versus-entity collider remain unproved")));
 need("runtime source preparation only",d.ready===false&&d.selected_for_runtime===false);
 return {schema:1,status:"PASS_CANONICAL_CORE_INTERIOR_FIXTURE_SOURCE_ONLY",checks:checks.length,check_names:checks,source_parent:d.source_parent,path:d.path,base:inputs.baseline.identity,candidate:inputs.candidate.identity,derivation:inputs.derivation.identity,
  original_target_method:H.identity(beforeMethod),original_constructor:H.identity(beforeCtor),protected_complete_methods:protectedMethods,
  geometry_review:inputs.geometry_review.identity,geometry_proof:inputs.geometry_proof.identity,template_summary:inputs.template_summary.identity,
  qualification:"No Java compilation or native execution. Source preservation is checked here; the independent geometry theorem is attributed and retains its explicit placement-contract/body-size limits. Actual collision freedom and previous collider identity are not asserted."};
})
