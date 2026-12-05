(function checkCoreTournamentChallenge(input,H){
"use strict";
const EXPECTED={"absenceXml":{"size_bytes":71973,"sha256":"52b8162751e07fd4b8355f8123706488019d2e22a61e795e2c94b6c9aef6cfe0","git_blob":"28026bb50867d089ee3fa2a647b31bfe1afc44bc"},"fullXml":{"size_bytes":120419,"sha256":"dfc3b67e6fb84c3b7b69948a7d1c033d1a3a41caa1fce09db39fe456c629a3c5","git_blob":"958483c2fc62fae1ac94b5071e776bb60e107769"},"originalMap":{"size_bytes":21643,"sha256":"ec9ea7a55df97b2b5e627e87293cf2637aec9d1efbed2ea1253807eb1912e247","git_blob":"9707a63538403a4d7f8fe1552840b6ef5149b5b7"},"inspection":{"size_bytes":112937,"sha256":"303ab3d31f0d0e701f4545081fa2a28353e6fd7abc90489cf561d9f16a043021","git_blob":"9893ed06219efaa59eeb860bca31a454f7a34fd7"},"recovery":{"size_bytes":3493,"sha256":"237970345bf1d18c38c4472819b78041203df77ca8b90b04da8368dc780cef1a","git_blob":"76f5665d4af4c784512d502c78c91d0d4be2eea3"},"fixture":{"size_bytes":18450,"sha256":"2e1baea4c83007c78c49388bada256ade82b1d4401e8a5a05961792dbb862ffa","git_blob":"4be061794c037345f35c520408aed7abbe61ceac"},"cleanup":{"size_bytes":4170,"sha256":"46ec96b1ff2a9d4cbd32ac1a58544c29cb4c2a54ea6908362f431638e3f5fe91","git_blob":"6fac6258331d6a768b2cd1adbe2effe68f266b73"},"service":{"size_bytes":66933,"sha256":"f993d562ca27d95d325b06097ee9db1fa6ec9947998953192eec824e48f47d16","git_blob":"fb059a033900815af2e840c31cce582f92faf576"},"powerTargets":{"size_bytes":10106,"sha256":"65a3090cd48060426b0aa7b91d478505b445d3af155ef9f0f2fd507dc3440129","git_blob":"476de68a0b597f9bfac6e6ef6e0145bb6f64f176"},"collector":{"size_bytes":10550,"sha256":"ca24316a95807048c72524dc6c8b667d96d0f858a1e6bd32a87e9aba2d049925","git_blob":"51bfa843c00751b05250c4a5889e7e6470ee90e6"},"platformDirectory":{"size_bytes":18469,"sha256":"6ddb8ed45a55d04cba245683a5ba0dc3c7f44414c4538c62d1d59de532dd04f6","git_blob":"78935144043d852f0657b1e69cb0c80988629f46"},"tournamentDirectory":{"size_bytes":13470,"sha256":"a64f17932c6f4dba62eae4121fa7622928cba112a9102878ce9402568dc49dca","git_blob":"fb47e65ef6e75fe8f48bb27d5c1ab7fb30450e58"},"fixtureDirectory":{"size_bytes":347448,"sha256":"674d892ff6188fe6c243a89ee5f3bb2b3a3e4b333c45c0540df6de02256f5060","git_blob":"46f8252b073a397529081e87a85c7e713886324d"}};
const checks=[];
function ok(name,value){if(!value)throw new Error(name);checks.push(name);}
function eq(a,b){return JSON.stringify(a)===JSON.stringify(b);}
for(const [key,id] of Object.entries(EXPECTED)){
 const raw=input.documents[key];ok(key+" whole text available",typeof raw==="string");
 const got=H.identity(raw);for(const field of ["size_bytes","sha256","git_blob"])ok(key+" "+field,got[field]===id[field]);
}
const literal=input.literal;
ok("literal input identities exact",eq(literal.documents,EXPECTED));
for(const span of literal.spans){
 const raw=input.documents[span.key];
 ok(span.label+" exact indexed slice",raw.slice(span.start_char,span.end_char)===span.text);
 ok(span.label+" exact numbered lines",raw.split("\n").slice(span.first_line-1,span.last_line).join("\n")===span.text);
 ok(span.label+" UTF8 offset",H.utf8(raw.slice(0,span.start_char)).length===span.start_utf8_byte);
 ok(span.label+" complete selection identity",eq(H.identity(span.text),span.selection_identity));
}
const parseCases=raw=>[...raw.matchAll(/<testcase\b[^>]*\/>|<testcase\b[^>]*>[\s\S]*?<\/testcase>/g)].map(m=>m[0]);
const a=parseCases(input.documents.absenceXml),f=parseCases(input.documents.fullXml);
ok("absence all testcase elements accounted",a.length===(input.documents.absenceXml.match(/<testcase\b/g)||[]).length);
ok("full all testcase elements accounted",f.length===(input.documents.fullXml.match(/<testcase\b/g)||[]).length);
ok("595 absence cases",a.length===595);ok("one absence failure",a.filter(x=>/<failure\b/.test(x)).length===1);
const select=x=>x.filter(v=>v.includes('name="'+literal.xml.test_name+'"'));
ok("exact complete absence selected element",eq(select(a),literal.xml.absence_selected_case)&&select(a).length===1);
ok("absence selected case actually fails",/<failure\b/.test(select(a)[0]));
ok("1011 full cases",f.length===1011);
ok("exact complete full selected element",eq(select(f),literal.xml.full_selected_case)&&select(f).length===1);
ok("same full case has no failure element",!/<failure\b/.test(select(f)[0]));
const inspection=JSON.parse(input.documents.inspection),map=JSON.parse(input.documents.originalMap);
const member=inspection.members.find(x=>x.name==="gametest-without-society/logs/latest.log");
const selected=inspection.selected_original_exports.find(x=>x.name===member.name);
ok("exact saved original member row",eq(member,literal.retained_archive_evidence.member));
ok("exact saved omitted export row",eq(selected,literal.retained_archive_evidence.selected_export));
ok("9740984 byte existing absence log",member.bytes===9740984);
ok("8MiB original portable ceiling",selected.limit===8388608&&member.bytes>selected.limit);
ok("explicit individual-bound omission",selected.status==="portable_omitted"&&selected.reason==="individual_export_bound"&&selected.retained_in_original_zip===true);
ok("no tournament JSON archive member",inspection.members.filter(x=>/tournament-return-failure-observation\.json$/.test(x.name)).length===0);
ok("computed-only log is not an exported saved blob",!map.files.some(x=>x.git_blob===member.git_blob));
ok("full XML is a saved and readback-verified export",map.files.some(x=>x.git_blob===EXPECTED.fullXml.git_blob&&x.full_saved_readback_exact===true));
function rows(key){const j=JSON.parse(input.documents[key]);return Array.isArray(j)?j:(Array.isArray(j.content)?j.content:j.entries);}
for(const [key,dir]of [["fixture","fixtureDirectory"],["cleanup","platformDirectory"],["powerTargets","platformDirectory"],["service","tournamentDirectory"]]){
 const row=rows(dir).find(x=>x.path===literal.source_paths[key]);
 ok(key+" current merge path",!!row);
 ok(key+" actual directory SHA",row.sha===EXPECTED[key].git_blob);
 ok(key+" actual directory byte size",row.size===EXPECTED[key].size_bytes);
}
const required={
 fixture:['timeoutTicks = 100','h.runAfterDelay(1,','snapshot_reads_are_not_atomic','snapshot_conjuncts_are_post_predicate_reads','bytes.length > 8192','line.length() > 512','HG_NATIVE_TOURNAMENT_RETURN_FAILURE_BEGIN','HG_NATIVE_TOURNAMENT_RETURN_FAILURE_END'],
 cleanup:['new IdentityHashMap<>()','Owner { COMBAT, TOURNAMENT }','work.actions.putIfAbsent(owner, cleanup)','public static void tick(ServerTickEvent.Post event) { drain(event.getServer()); }'],
 service:['public static void restoreReturn(LivingEntity actor)','actor.distanceToSqr(pos) < 128 * 128','PowerTargets.standable(actor, pos)) move(actor, pos);','actor.getPersistentData().remove(RETURN);','if (EntityDepartureCleanup.pending(actor)) return;'],
 powerTargets:['PowerCombat.isLoadedAndUnobstructed(level,actor,body)','!level.hasChunkAt(feet.below())','level.containsAnyLiquid(body)','isFaceSturdy(level,feet.below(),Direction.UP)'],
 collector:['if source.stat().st_size <= 16 * 1024 * 1024:','target.write_text(scrub(source.read_text(encoding="utf-8", errors="replace")), encoding="utf-8")']
};
for(const[key,needles]of Object.entries(required))for(const needle of needles)ok(key+" exact source fact "+needle,input.documents[key].includes(needle));
ok("collector does not select modern-native-evidence",!input.documents.collector.includes("modern-native-evidence"));
const s=input.documents.service;
const start=s.indexOf("public static void restoreReturn(LivingEntity actor)");
const end=s.indexOf("private static Result spectate",start);
ok("RETURN removal follows closed dimension guard in complete method",/\n        }\n        actor\.getPersistentData\(\)\.remove\(RETURN\);\n    }/.test(s.slice(start,end)));
ok("no causal conclusion invented",literal.limits.no_failed_conjunct_identified===true);
return {schema:1,kind:"read_only_core_tournament_challenge_static_proof",checks_passed:checks.length,checks,source:literal.source,documents:EXPECTED,source_spans:literal.spans.length,scope:"Complete saved-byte identities, exact literal reconstruction, actual narrow source bindings and read-only logical/source constraints. No native execution or determination of the failed conjunct.",original_requests:0,source_mutations:0,native_acceptance:false};
})
