function checkCoreInteriorSource(input,H){
  const checks=[];
  function check(name,value){if(!value)throw new Error(name);checks.push(name);}
  function id(s){return H.identity(s);}
  function same(a,b){return JSON.stringify(a)===JSON.stringify(b);}
  const pins={base:"20d185b9eb119f73d64054209d195798aa3f29c9",
    candidate:"007a1a1863dee556b4691a09d5acbe7b637da7e1",
    derivation:"630015ecdcda1c0495a01e9adfbcffe4ed0ae22a",
    author_map:"5cb2779d1001e972b41ab173bf1cf225fa52a9b4",
    geometry_review:"d78e2833edff812d2d21571c893b6047a0f38b4b",
    geometry_proof:"9a92a5552321ae481e618b8a087b1702e58441bd"};
  const identities={};
  for(const [key,sha]of Object.entries(pins)){
    check("whole_input_"+key,typeof input[key]==="string"&&H.blob(input[key])===sha);
    identities[key]=id(input[key]);
  }
  const before=input.base,after=input.candidate,d=JSON.parse(input.derivation),
    map=JSON.parse(input.author_map),geo=JSON.parse(input.geometry_review),
    gp=JSON.parse(input.geometry_proof);
  check("ascii_before",/^[\x00-\x7f]*$/.test(before));
  check("ascii_after",/^[\x00-\x7f]*$/.test(after));
  check("sequential_index_contract",d.sequential_utf16_indices===true);
  check("base_identity",same(d.base,identities.base));
  check("after_identity",same(d.after,identities.candidate));
  check("one_file",d.files.length===1);
  const f=d.files[0];
  const path="addon/src/gameTest/java/com/huntersandgates/test/EntityDepartureGameTests.java";
  check("path",d.path===path&&f.path===path);
  check("source_parent",d.source_parent==="e210d901071405b682af9888d9efe6c5acc4f430");
  check("preparation_only",d.ready===false&&d.selected_for_runtime===false);
  check("three_edits",f.edits.length===3);
  const expected=[
    ["start.x - f.chunk.getMinBlockX() < 8 ? 10 : -10","start.x < f.arenaAnchor.getX() ? 10 : -10"],
    ["        final ChunkPos chunk;\n","        final ChunkPos chunk;\n        final BlockPos arenaAnchor;\n"],
    ["            var point = h.absolutePos(new BlockPos(16, 2, 16)); chunk = new ChunkPos(point);\n",
     "            var point = h.absolutePos(new BlockPos(16, 2, 16)); arenaAnchor = point; chunk = new ChunkPos(point);\n"]
  ];
  let text=before;
  for(let i=0;i<expected.length;i++){
    const e=f.edits[i],[old,replacement]=expected[i];
    check("edit_old_"+i,e.old===old);
    check("edit_new_"+i,e.new===replacement);
    check("edit_unique_"+i,text.indexOf(old)===text.lastIndexOf(old)&&text.indexOf(old)>=0);
    check("edit_index_"+i,e.index===text.indexOf(old));
    text=text.slice(0,e.index)+replacement+text.slice(e.index+old.length);
  }
  check("whole_forward",text===after);
  for(let i=expected.length-1;i>=0;i--){
    const e=f.edits[i];
    check("inverse_new_"+i,text.slice(e.index,e.index+e.new.length)===e.new);
    text=text.slice(0,e.index)+e.old+text.slice(e.index+e.new.length);
  }
  check("whole_reverse",text===before);
  let normalized=after;
  for(let i=expected.length-1;i>=0;i--){
    const[old,replacement]=expected[i];
    check("normalization_unique_"+i,normalized.indexOf(replacement)===normalized.lastIndexOf(replacement)&&normalized.indexOf(replacement)>=0);
    normalized=normalized.replace(replacement,old);
  }
  check("all_other_bytes_exact",normalized===before);
  check("map_single_source",map.files.length===1);
  const row=map.files[0];
  check("map_path",row.path===path);
  check("map_tuple",row.mode==="100644"&&row.type==="blob");
  check("map_candidate",row.git_blob===pins.candidate&&row.size_bytes===identities.candidate.size_bytes&&row.sha256===identities.candidate.sha256);
  check("geometry_review_pin",same(d.geometry_review,identities.geometry_review));
  check("geometry_review_status",geo.status==="CLEAR_CONDITIONAL_TEMPLATE_GEOMETRY_THEOREM");
  check("geometry_proof_pin",geo.geometry_proof.git_blob===pins.geometry_proof);
  check("geometry_complete_model",gp.scenario_count===1024&&gp.original_outside_footprint_cases===96);
  check("geometry_mapping_limit",gp.placement_contract.some(s=>s.includes("No exact GameTestHelper")));
  check("geometry_actual_collision_limit",geo.explicit_limits.some(s=>s.includes("collider remain unproved")));
  const count=(s,x)=>s.split(x).length-1;
  check("anchor_references_only_three",count(after,"arenaAnchor")===3&&count(before,"arenaAnchor")===0);
  check("retained_existing_absolute_position",count(before,"h.absolutePos(")===1&&count(after,"h.absolutePos(")===1);
  check("existing_BlockPos_import",before.includes("import net.minecraft.core.BlockPos;\n")&&after.includes("import net.minecraft.core.BlockPos;\n"));
  check("single_constructor",count(after,"Fixture(GameTestHelper h) {")===1);
  check("final_field_exact",count(after,"final BlockPos arenaAnchor;")===1);
  check("unconditional_assignment_before_chunk_and_actor",after.includes(expected[2][1]+'            actor = (HunterEntity) SololevelingModEntities.HUNTER.get().create(level);'));
  check("no_initial_observer_added",count(after,"StandableObservation")===0&&count(before,"StandableObservation")===0);
  const protectedText=[
    'var start = f.actor.position();',
    'h.assertTrue(!new ChunkPos(BlockPos.containing(destination)).equals(f.chunk), "Saved native return crosses a real section boundary");',
    'f.floor = floor; f.oldFloor = f.level.getBlockState(floor); f.level.setBlock(floor, Blocks.STONE.defaultBlockState(), 2);',
    'h.assertTrue(com.huntersandgates.platform.PowerTargets.standable(f.actor, destination),',
    'actor.setPos(chunk.getMinBlockX() + 8.5, point.getY(), chunk.getMinBlockZ() + 8.5);',
    'actor.setNoAi(true); actor.setNoGravity(true);',
    'if (floor != null) level.setBlock(floor, oldFloor, 2);',
    'h.runAfterDelay(1, () -> {',
    '@GameTest(template = "formation_arena", batch = "native_entity_departure", timeoutTicks = 100)'
  ];
  for(let i=0;i<protectedText.length;i++)check("protected_literal_"+i,count(before,protectedText[i])>0&&count(before,protectedText[i])===count(after,protectedText[i]));
  const start=after.indexOf('            h.assertTrue(!new ChunkPos(BlockPos.containing(destination))');
  const end=after.indexOf('\n    /** Original normal-return operands only;',start);
  check("complete_test_tail_exact",after.slice(start,end)===before.slice(before.indexOf('            h.assertTrue(!new ChunkPos(BlockPos.containing(destination))'),before.indexOf('\n    /** Original normal-return operands only;')));
  const close=after.indexOf('        @Override public void close() {');
  check("complete_cleanup_suffix_exact",after.slice(close)===before.slice(before.indexOf('        @Override public void close() {')));
  return{schema:1,status:"CLEAR_CORE_INTERIOR_FIXTURE_SOURCE_ONLY",check_count:checks.length,
    checks,identities,scope:"Exact three source edits and complete byte preservation outside them; syntax/source review, no Java/native execution.",
    geometry_gate:{review:pins.geometry_review,proof:pins.geometry_proof,placement_mapping_independently_proven:false,actual_failure_collider_identified:false},
    conclusion:"The final BlockPos field is assigned from the one existing absolutePos result before any later field use. Only the sign predicate changes. Both branches retain magnitude10, Y/Z0; native standability, section traversal, assertions, delayed guards, cleanup and all other source bytes remain exact."};
}

