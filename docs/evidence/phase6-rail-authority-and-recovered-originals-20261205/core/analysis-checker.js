function verifyCt157ObservedResult(I,H){
"use strict";
const EXPECTED={"xml":{"size_bytes":71830,"sha256":"1de3ba918fbd43a52a4207e29bc6af4b1f303c0a74049cec29bfac896ef7ac1c","git_blob":"4ffe22cc9f66dc50714e39a620b498cc74f1d0be"},"result":{"size_bytes":27298,"sha256":"e581540cb4104c64181f486085921ccbacf3259bb9bea7fae7be8f71cba90762","git_blob":"de154247af8de0d280c2cd174457a0e0e59bbe41"},"inspection":{"size_bytes":115699,"sha256":"7113b66f5153b9b63d0d71d6f467a7fd7f072cd05af1bdc1c49742b5644ff74e","git_blob":"26cdb6a3998f66da31060aa6ff7204efa4e391b9"},"fixture":{"size_bytes":19016,"sha256":"2d2bde6d395d3b1866a35d25c0ccbaf5d26076b78523ef04618f0fb81422c1d2","git_blob":"5b979c308d2ee20da8e22df126222bcaa487c6ea"},"collector":{"size_bytes":12165,"sha256":"4d6dda322ca9c45c29855f4a37317a4e74ce13bcbe1f3510a90541c9e1b64fcc","git_blob":"fdb5b6592d7d8424f95c1ff4ae8089145b3b252a"},"workflow":{"size_bytes":2422,"sha256":"eeedb4d32fc1eb4f9a89cb1b7d42d2cf8a2c041006ebd1c4eb4e04197803ada2","git_blob":"ceb8f5ebde42030cb98693bb5fe52aba5aeb7bf3"},"literal":{"size_bytes":27479,"sha256":"88aa7b07825b79c76c0f07c89647803f9a020cbc6acf75568823812658835666","git_blob":"ec0bc96e1c1c656c8f4ca7e132c7319a3a451cfc"},"last_log_chunk":{"size_bytes":259746,"sha256":"bbfc084da0d16af1a762850af498ea6ca24e4e2e3870ffe0b55d8ddf7816d562","git_blob":"62cbd4dd97bd08f4fa41283d75101e76389e9f12"},"chunk_manifest":{"size_bytes":15905,"sha256":"dae50a93119cb6633002ed2a7a4b905057d5e8ea4fb5d05b39dff93f81e2dc9f","git_blob":"a25432f61f620770acb14109bf370caef578fa71"},"preservation":{"size_bytes":4693,"sha256":"095bb2e74afbc3fbbb41a7690c525279ddb2f34a690aca51b3f694284893fc25","git_blob":"e872cdf82288481356384bceb851df26ebc1bebb"},"terminal":{"size_bytes":19807,"sha256":"b26d35d89a368e48ae79e02940af532eb3990749a920f6da094f6927500d260b","git_blob":"da3f9a345383e18b62bdbe6da4e93005079c7017"},"source_binding":{"size_bytes":3225,"sha256":"215efad48624543dba3e2e5c5bb53c98e07d844d8c9347ae3f0304172c2d5c3c","git_blob":"ab1b1a423ad0bb749c0bdfd9bfdfab4106737cbc"}};
const checks=[];const ck=(n,v)=>{if(!v)throw new Error(n);checks.push(n);};
const same=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
for(const[k,id]of Object.entries(EXPECTED)){ck("complete saved input "+k,same(H.identity(I[k]),id));}
const result=JSON.parse(I.result),receipt=JSON.parse(I.inspection),literal=JSON.parse(I.literal),cm=JSON.parse(I.chunk_manifest),pres=JSON.parse(I.preservation),terminal=JSON.parse(I.terminal),binding=JSON.parse(I.source_binding);
ck("source commit exact",result.commit==="0cc1c41f7aa546daf2376edcbe628e600a788ae8");
ck("absence result pass",result.without_optional_society.status==="pass");
ck("absence result counts",result.without_optional_society.tests===595&&result.without_optional_society.failed===0&&result.without_optional_society.skipped===0);
const rows=[...I.xml.matchAll(/<testcase\b([^>]*?)(?:\/>|>([\s\S]*?)<\/testcase>)/g)];
const attrs=s=>Object.fromEntries([...s.matchAll(/([A-Za-z_:][\w:.-]*)="([^"]*)"/g)].map(m=>[m[1],m[2]]));
const parsed=rows.map(m=>({attrs:attrs(m[1]),body:m[2]||"",raw:m[0],start:m.index}));
ck("595 complete testcase records",rows.length===595);
ck("595 opening testcase tokens",(I.xml.match(/<testcase\b/g)||[]).length===595);
ck("no failure tags",!/<failure\b/.test(I.xml));ck("no error tags",!/<error\b/.test(I.xml));ck("no skipped tags",!/<skipped\b/.test(I.xml));
ck("586 distinct class-name pairs",new Set(parsed.map(r=>r.attrs.classname+"\0"+r.attrs.name)).size===586);
const target=parsed.filter(r=>r.attrs.name==="nativetournamentreturnmovesonlyaftersectiontraversal");
ck("exact target occurs once",target.length===1);
ck("target template and reported time",target[0].attrs.classname==="huntersgates:formation_arena"&&target[0].attrs.time==="0.011");
ck("target has empty passing record",target[0].body===""&&target[0].raw.endsWith("/>"));
ck("target exact literal",target[0].raw===literal.xml_target.text&&target[0].start===literal.xml_target.char_start);
ck("target literal identity",same(H.identity(target[0].raw),literal.xml_target.text_identity));
ck("collector missing diagnostic",result.tournament_return_diagnostics.files["without-society"].status==="missing");
ck("collector diagnostic only",result.tournament_return_diagnostics.scope==="diagnostic_only_not_acceptance"&&result.tournament_return_diagnostics.member_limit_bytes===8192);
const sidecar="modern-native-evidence/without-society-tournament-return-failure-observation.json";
ck("sidecar absent from whole manifest",!receipt.members.some(m=>m.name===sidecar));
ck("selected sidecar status missing",receipt.selected_original_exports.filter(x=>x.name===sidecar).length===1&&receipt.selected_original_exports.find(x=>x.name===sidecar).status==="missing");
ck("whole archive member count238",receipt.members.length===238);
ck("verified decoder complete",pres.result==="COMPLETE"&&pres.frames===4&&pres.portable_omissions===0&&pres.native_acceptance_granted===false);
ck("originals3 with complete readback",pres.originals.length===3&&pres.originals.every(o=>o.complete_direct_readback||o.complete_content_readback));
ck("whole log size and identity",cm.original.size_bytes===9696930&&cm.original.git_blob==="90ce799bf0634fde5f79c30027f93b96d12545b4");
ck("whole log indirect complete readback",cm.original_whole_blob_created&&cm.complete_content_readback_exact&&!cm.direct_whole_blob_readback_attempted&&cm.strict_utf8_decoding_without_replacement&&cm.no_normalization_or_truncation);
ck("37 chunks",cm.chunks.length===37&&cm.chunk_count===37);
let end=0,chars=0;for(const r of cm.chunks){ck("chunk"+r.index+"readback",r.created&&r.full_readback);ck("chunk"+r.index+"continuous",r.byte_start===end&&r.char_start===chars);ck("chunk"+r.index+"bounds",r.byte_end_exclusive-r.byte_start===r.size_bytes&&r.size_bytes<=262144);end=r.byte_end_exclusive;chars=r.char_end_exclusive;}
ck("whole chunk coverage",end===9696930&&chars===9696930);
const last=cm.chunks[36];ck("last exact chunk",same(H.identity(I.last_log_chunk),{size_bytes:last.size_bytes,sha256:last.sha256,git_blob:last.git_blob}));
ck("three exact positive log lines",literal.original_file_log_literals.length===3);
for(const line of literal.original_file_log_literals){ck("log literal slice "+line.byte_start,I.last_log_chunk.slice(line.within_chunk_byte_start,line.within_chunk_byte_end_exclusive)===line.text);ck("log literal identity "+line.byte_start,same(H.identity(line.text),line.text_identity));ck("log literal global offset "+line.byte_start,line.byte_start===last.byte_start+line.within_chunk_byte_start&&line.byte_end_exclusive===last.byte_start+line.within_chunk_byte_end_exclusive);}
ck("595 completed native summary",literal.original_file_log_literals[0].text.includes("595 GAME TESTS COMPLETE"));
ck("595 required tests passed",literal.original_file_log_literals[1].text.includes("All 595 required tests passed"));
ck("normal stop line",literal.original_file_log_literals[2].text.includes("Stopping server"));
const roles={source_fixture:"fixture",source_collector:"collector",source_workflow:"workflow"};
for(const s of literal.source_spans){const raw=I[roles[s.role]];ck("source span exact "+s.label,raw.slice(s.char_start,s.char_end_exclusive)===s.text);ck("source span SHA "+s.label,same(H.identity(s.text),s.text_identity));ck("source byte offsets "+s.label,H.utf8(raw.slice(0,s.char_start)).length===s.byte_start&&H.utf8(raw.slice(0,s.char_end_exclusive)).length===s.byte_end_exclusive);}
ck("source pins bound by original receipt",literal.source_paths_from_actual_inspection.length===3&&literal.source_paths_from_actual_inspection.every(x=>receipt.canonical_collector_report_sources.some(y=>same(x,y))));
const test=literal.source_spans[0].text;
ck("original100tick bound",test.includes('timeoutTicks = 100'));
ck("original1tick callback",test.includes('h.runAfterDelay(1, () -> {'));
ck("five original clauses retain order",(()=>{const a=['(guardDistanceSquared = f.actor.position().distanceToSqr(destination)) < .001','!(guardReturnTagPresent = f.actor.getPersistentData().contains("huntersgates:tournament_return"))','!(guardPending = EntityDepartureCleanup.pending(f.actor))','(guardHealth = f.actor.getHealth()) <= health','witnesses.stream().noneMatch(Entity::isRemoved)'];let at=-1;for(const x of a){const n=test.indexOf(x);if(n<=at)return false;at=n;}return true;})());
ck("failure observer called only when false",(test.match(/if \(!safeReturn\) observeTournamentReturnFailure/g)||[]).length===1);
ck("original assertion in finally",test.includes('} finally {\n                        h.assertTrue(safeReturn,'));
ck("original explicit departure check remains",test.includes('TournamentService.departed(f.actor);')&&test.includes('"Explicit tournament departure remains synchronous outside native traversal"'));
ck("original close then success",test.includes('f.close(); h.succeed();'));
ck("observer declares failure not success",literal.source_spans[1].text.includes('report.put("frozen_original_guard_pass", false);'));
ck("observer strict cap retained",literal.source_spans[1].text.includes('bytes.length > 8192 || json.lines().anyMatch(line -> line.length() > 512)'));
ck("collector pre-existing replacement decoding explicit",I.collector.includes('errors="replace"'));
ck("original absence command",I.workflow.includes('./gradlew --no-daemon -PfullPackRuntime=true -PwithoutSociety=true :runGameTestServer'));
ck("original30minute job",I.workflow.includes('timeout-minutes: 30'));
ck("helper terminal binding",terminal.run.id===47524724301&&terminal.run.conclusion==="success"&&terminal.job.id===145688565569&&terminal.job.conclusion==="success");
ck("actual helper source parent",binding.candidate.sha==="f5dba36e4cfb244fc1e7cc533725f57ff6c2e678"&&binding.candidate.parents.length===1&&binding.candidate.parents[0].sha===result.commit);
return{schema:1,kind:"ct157_observed_absence_pass_static_proof",result:"PASS_OBSERVED_NO_REPAIR_INFERENCE",checks_passed:checks.length,checks,inputs:EXPECTED,findings:{testcase_records:595,unique_class_name_pairs:586,failures:0,errors:0,skipped:0,target:"nativetournamentreturnmovesonlyaftersectiontraversal",target_reported_seconds:0.011,sidecar:"missing",complete_log_pass_summary:true,original_guard_bounds:{timeout_ticks:100,callback_delay_ticks:1}},limits:["Successful assertion proves its original sequential conditions held in this episode; it does not supply exact scalar values or an atomic snapshot.","Earlier canonical failing conjunct and cause remain unidentified.","All37chunk readbacks are bound by the prior preservation proof; this analysis rehashes the complete final chunk containing its three positive log literals.","No source change, native rerun, original endpoint, diagnostic-as-repair or canonical21 acceptance."]};
}
