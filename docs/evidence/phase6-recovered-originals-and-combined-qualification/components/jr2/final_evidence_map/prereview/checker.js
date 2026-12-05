(function ed600ExtractionPreflight(H,I){
"use strict";let n=0;const checks=[];function ok(label,v){n++;if(!v)throw Error(label);checks.push(label);}const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const C=JSON.parse(I.closure),L=JSON.parse(I.literals),map=JSON.parse(I.sourceMap),manifest=JSON.parse(I.manifest);
ok("fixed prior producer",H.blob(I.producer)==="664dd8e89578aed3ddc2db70605c567f5f456da3");
ok("fixed prior decoder",H.blob(I.decoder)==="69d6530cba77a84ca5b676af1a0f1d20f46366f0");
ok("fixed runtime source map",H.blob(I.sourceMap)==="dd244150fe18bf926e30547ee2653c00a54c9e76");
ok("fixed final source manifest",H.blob(I.manifest)==="eb3768b591d12cc3e8609998e4cc87d7f7ef6d03");
ok("exact ED600 source/tree/parent",C.source_commit==="ed600a3db3aa4094b83d755060bef2c96b2bcdf4"&&C.source_tree==="c81d0623d471cf68404e5cababeb5fb76612e10e"&&same(C.ordered_source_parents,["286959d27d47b25adcb912190cd5af2ab163de9c"]));
ok("actual narrow source metadata agrees",C.actual_commit.sha===C.source_commit&&C.actual_commit.tree===C.source_tree&&same(C.actual_commit.ordered_parents,C.ordered_source_parents));
ok("exact twenty-one current pins",C.count===21&&C.candidate_reader_pins.length===21&&Object.keys(I.bodies).length===21);
let bytes=0;
for(const pin of C.candidate_reader_pins){
 const id=H.identity(I.bodies[pin.path]);bytes+=id.size_bytes;
 ok("full current body "+pin.path,id.git_blob===pin.git_blob&&id.sha256===pin.sha256&&id.size_bytes===pin.bytes);
 const actual=C.fresh_narrow_directory_rows.filter(r=>r.path===pin.path);
 ok("actual path tuple "+pin.path,actual.length===1&&actual[0].type==="file"&&actual[0].sha===pin.git_blob&&actual[0].size===pin.bytes);
}
ok("all515280 complete source bytes",bytes===515280&&C.total_source_utf8_bytes===bytes);
for(const f of manifest.files){
 const pin=C.candidate_reader_pins.find(r=>r.path===f.path);
 ok("seven final source definitions "+f.path,pin&&pin.git_blob===f.candidate.git_blob&&pin.bytes===f.candidate.size_bytes&&pin.sha256===f.candidate.sha256&&map.some(r=>r.path===f.path&&r.sha===pin.git_blob));
}
ok("thirteen unchanged bindings",C.change.unchanged.length===13);
ok("three changed original source bindings",C.change.three_existing_source_replacements.length===3);
ok("four new source files plus executed wrapper",C.change.added_bindings.length===5);
ok("one former workflow binding retired without deletion claim",C.change.retired_executed_workflow_binding.length===1&&C.change.retired_executed_workflow_binding[0].path===".github/workflows/phase6-journey-movement-chunk-observation.yml");
for(const s of L.selections){
 const raw=s.input_key==="prior_producer"?I.producer:s.input_key==="prior_decoder"?I.decoder:I.bodies[s.input_key];
 ok("literal source identity "+s.label,H.blob(raw)===s.source_identity.git_blob);
 ok("literal full byte span "+s.label,raw.slice(s.start_character,s.end_character)===s.text&&H.blob(s.text)===s.selection_identity.git_blob);
}
const path="addon/src/clientTest/java/com/huntersandgates/test/client/",movement=I.bodies[path+"JourneyMovementChunkObservation.java"],vehicle=I.bodies[path+"JourneyVehicleTickingObservation.java"],world=I.bodies[path+"RenderedModernWorldSmoke.java"],watch=I.bodies[path+"CityFixtureWatchdog.java"];
for(const [label,raw,needle]of [
 ["nested vehicle whole snapshot",movement,'out.put("vehicle_ticking", JourneyVehicleTickingObservation.snapshot(w.step, w.stepNanos, now));'],
 ["unchanged parent output caps",movement,"PAYLOAD_BYTES = 65_536, PAYLOAD_LINES = 2_048"],
 ["whole parent bytes and lines checked",movement,"if (bytes > PAYLOAD_BYTES || lines > PAYLOAD_LINES)"],
 ["explicit whole payload fallback",movement,'"snapshot_state", "payload_bound"'],
 ["source coverage remains literal",vehicle,"Native sites not invoked, masked, before subject binding, after close, or beyond active scope capacity are not false predicate returns."],
 ["whole original parent added to report",world,'if(!movementChunks.isEmpty())evidence.put("journey_movement_chunk_observation",movementChunks);'],
 ["original result name",watch,'writeAtomically(output.resolve("result.json"), json);'],
 ["watchdog last published report",watch,"JsonParser.parseString(latestReport).getAsJsonObject()"],
 ["watchdog stale scope explicit",watch,'"last completed report; no post-timeout world queries"'],
 ["producer exact whole section key",I.producer,'key = "journey_movement_chunk_observation"'],
 ["producer opaque whole copy",I.producer,'document["section"] = original[key]'],
 ["raw selected bytes independent",I.producer,"raw = read_bounded(destination / original_name, limit)"],
 ["raw gzip without JSON reserialize",I.producer,"payload = gzip.compress(raw, compresslevel=9, mtime=0) if compress else raw"],
 ["lossless raw report check",I.producer,'require(not compress or gzip.decompress(payload) == raw, "Report compression is not lossless")'],
 ["whole nested equality",I.decoder,'if(present)need(same(document.section,report[row.section_key]),"WHOLE_SECTION_VALUE_REPLAY");'],
 ["raw bytes retained if strict parse unavailable",I.decoder,'raw_bytes_retained:true'],
 ["strict parse availability distinct",I.decoder,'state:"strict_parse_unavailable"'],
 ["raw member exact report limit",I.producer,'("result.json", "original-result.json.gz", 16777216, "original_report", None, True)'],
 ["optional original watchdog limit",I.producer,'("diagnostic-watchdog-modern-smoke.txt", "original-watchdog-modern-smoke.txt", 1048576, "original_watchdog", None, False)'],
 ["archive caps",I.producer,"MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512"],
 ["portable cap",I.producer,"PORTABLE_TOTAL = 4 << 20"],
 ["derived scope fixed whole same key",I.decoder,'derived.section_key==="journey_movement_chunk_observation"'],
 ["future subject schema not hardcoded",I.decoder,'same(document.section,report[row.section_key])']
])ok(label,raw.includes(needle));
ok("reader has no vehicle-field selector",!I.producer.includes('"vehicle_ticking"')&&!I.decoder.includes('"vehicle_ticking"'));
ok("recursive arrays compared in same",I.decoder.includes("a.every((x,i)=>same(x,b[i]))"));
ok("recursive object fields compared in same",I.decoder.includes("same(a[k],b[k])"));
ok("still no future acquisition specification",C.future_reader_spec_authored===false&&C.artifact_identity===null&&C.terminal_outcome===null);
return{schema:1,kind:"ed600_source_closure_and_whole_extraction_preflight_proof",passed:true,checks_passed:n,checks,
 source_commit:C.source_commit,source_tree:C.source_tree,ordered_source_parents:C.ordered_source_parents,
 current_source_pins:21,current_source_bytes:bytes,source_selections:L.selections.length,
 closure:H.identity(I.closure),literals:H.identity(I.literals),
 conclusion:"No new vehicle-specific decoding semantics are needed. Whole authoritative report bytes and whole parent-section recursive comparison already include the subsection when present; existing strict parse/cap/unavailable states remain.",
 limits:"No future terminal/artifact metadata or acquisition spec authored. No reader factory, actual/synthetic accepted log, Java/native execution, original endpoint, ref, source edit or whole-tree claim."
};
})
