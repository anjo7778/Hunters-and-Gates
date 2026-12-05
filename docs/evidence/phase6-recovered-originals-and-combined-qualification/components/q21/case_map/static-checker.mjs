/* Pure-text Phase6 candidate case-inventory and final21 retarget pre-review.
 * No source/reader/decoder factory is executed. No I/O, native invocation or allocation.
 * Call verify(metadataText, bodiesByGitBlob, reviewedHashHelper).
 */
(function verify(metadataText, bodies, G) {
"use strict";
const checks=[];
function need(ok,name,detail){if(!ok)throw new Error("FINAL21_PREREVIEW "+name);checks.push({name,passed:true,...(detail===undefined?{}:{detail})});}
function same(a,b){if(a===b)return true;if(Array.isArray(a)||Array.isArray(b))return Array.isArray(a)&&Array.isArray(b)&&a.length===b.length&&a.every((x,i)=>same(x,b[i]));if(a&&b&&typeof a==="object"&&typeof b==="object"){const x=Object.keys(a).sort(),y=Object.keys(b).sort();return same(x,y)&&x.every(k=>same(a[k],b[k]));}return false;}
function eq(a,b,name,detail){need(same(a,b),name,detail);}
const metadataIdentity=G.identity(metadataText);
eq(metadataIdentity.git_blob,"7c7fb2355bed683fc3468ce13fff26f7a3e66c6a","fixed input identity");
const M=JSON.parse(metadataText);
const refs=M.references;
const expectedBodies=new Map();
for(const [role,id] of Object.entries(refs))expectedBodies.set(id.git_blob,{id,role});
for(const row of M.source_blobs)expectedBodies.set(row.git_blob,{id:{git_blob:row.git_blob,size_bytes:row.size_bytes,sha256:row.sha256},role:row.path});
for(const [sha,{id,role}] of expectedBodies){need(typeof bodies[sha]==="string","body present "+sha);eq(G.identity(bodies[sha]),id,"whole body identity "+sha,role);}
const body=role=>bodies[refs[role].git_blob];
const O=JSON.parse(body("overlay")),T=JSON.parse(body("readiness_template")),S=JSON.parse(body("old_spec"));
const oldInventory=JSON.parse(body("old_inventory")),oldProof=JSON.parse(body("inventory_proof"));
const composition=JSON.parse(body("composition_peer")),writer=body("writer"),parser=body("parser"),workflow=body("reader_workflow");
eq(M.observed_candidate.commit,"157af49f3f8073843c6bb5a89d70df3dc34ec2a5","candidate commit");
eq(M.observed_candidate.tree,"ca4794a21569a009b603cb62645822dd3f20840b","candidate tree");
eq(M.observed_candidate.ordered_parents,["0dba9ac0d9b471cc8ed5aad0a1b1a89ad0b71b0b"],"candidate sole parent");
eq(composition.candidate,{commit:M.observed_candidate.commit,tree:M.observed_candidate.tree,ordered_parents:M.observed_candidate.ordered_parents},"separate complete-tree peer candidate");
eq(composition.authenticated_inputs.inventory.git_blob,refs.overlay.git_blob,"complete-tree peer inventory");
eq(composition.verification.counts,{base_leaves:7504,candidate_leaves:7532,base_directories:941,candidate_directories:941,source_paths:46,document_paths:2,preserved:7484,replacements:20,additions:28,deletions:0},"separate complete-tree peer counts");
need(composition.qualification.inventory_ready===false&&composition.qualification.inventory_outcome_ready===false,"complete-tree peer qualification hold");
need(O.ready===false&&O.outcome_ready===false&&O.source_elements.length===46,"overlay remains preparation");
const cp=new Map(M.actual_selected_candidate_tuples.map(x=>[x.path,x])),bp=new Map(M.actual_selected_baseline_tuples.map(x=>[x.path,x]));
function bind(path,sha,name){eq(cp.get(path)?.sha,sha,name||"actual candidate path "+path);}
const canonical=JSON.parse(writer.match(/CANONICAL = json\.loads\(r'''([\s\S]*?)'''\)/)[1]);
eq(Object.keys(canonical).length,50,"canonical source count");
eq(canonical,oldProof.canonical50.entries,"canonical map unchanged from historical source boundary");
for(const [path,sha]of Object.entries(canonical)){bind(path,sha);need(!O.source_elements.some(x=>x.path===path),"canonical path outside source overlay "+path);}
const wfRows=T.canonical_workflows;
eq(wfRows.length,12,"canonical qualifying workflow bodies");
for(const row of wfRows){eq(canonical[row.path],row.git_blob,"canonical workflow template binding "+row.path);need(typeof bodies[row.git_blob]==="string","complete workflow read "+row.path);need(!/npcCoreTargetAssignments|npcCoreDamageObservation|nativeAsyncReadinessObservation|ferryProtocolObservation|journeyMovementChunkObservation/.test(bodies[row.git_blob]),"no new diagnostic opt-in in canonical workflow "+row.path);}
const changedGame=O.source_elements.filter(x=>x.path.includes("/gameTest/"));
eq(changedGame.length,25,"gameTest overlay paths");
for(const e of changedGame){bind(e.path,e.sha);need(typeof bodies[e.sha]==="string","whole changed gameTest source "+e.path);}
const javaEntries=changedGame.filter(x=>x.path.endsWith(".java")),addedJava=javaEntries.filter(x=>x.operation==="add");
eq(javaEntries.length,21,"gameTest Java overlay count");eq(addedJava.length,14,"new gameTest Java count");
eq(javaEntries.filter(x=>x.operation==="replace").length,7,"modified gameTest Java count");
eq(changedGame.filter(x=>!x.path.endsWith(".java")&&x.operation==="add").length,2,"new gameTest resource count");
eq(changedGame.filter(x=>!x.path.endsWith(".java")&&x.operation==="replace").length,2,"modified gameTest resource count");
function maskJava(text){
 let out=text.split(""),mode="normal";
 for(let i=0;i<text.length;i++){
  const c=text[i],n=text[i+1];
  if(mode==="line"){if(c==="\n")mode="normal";else out[i]=" ";continue;}
  if(mode==="block"){if(c==="*"&&n==="/"){out[i]=out[i+1]=" ";i++;mode="normal";}else if(c!=="\n"&&c!=="\r")out[i]=" ";continue;}
  if(mode==="string"||mode==="char"){if(c!=="\n"&&c!=="\r")out[i]=" ";if(c==="\\"){if(i+1<text.length){i++;if(text[i]!=="\n"&&text[i]!=="\r")out[i]=" ";}}else if(c===(mode==="string"?'"':"'"))mode="normal";continue;}
  if(c==="/"&&n==="/"){out[i]=out[i+1]=" ";i++;mode="line";}else if(c==="/"&&n==="*"){out[i]=out[i+1]=" ";i++;mode="block";}else if(c==='"'){out[i]=" ";mode="string";}else if(c==="'"){out[i]=" ";mode="char";}
 }
 return out.join("");
}
function endBrace(mask,start){let n=0;for(let i=start;i<mask.length;i++){if(mask[i]==="{")n++;else if(mask[i]==="}"&&!--n)return i+1;}throw new Error("unclosed source method");}
function span(text,start,end){const raw=text.slice(start,end);return{start_utf16:start,end_utf16:end,start_line:text.slice(0,start).split("\n").length,end_line:text.slice(0,end).split("\n").length,identity:G.identity(raw),text:raw};}
function registration(text){
 const mask=maskJava(text),rows=[];
 const re=/@(GameTestGenerator|GameTest|BeforeBatch|AfterBatch)\b/g;
 for(const m of mask.matchAll(re)){
  const open=mask.indexOf("{",m.index),start=text.lastIndexOf("\n",m.index)+1;
  if(open<0)throw new Error("registration body");
  const signature=mask.slice(m.index,open),name=[...signature.matchAll(/([A-Za-z_$][\w$]*)\s*\(/g)].at(-1)?.[1];
  if(!name)throw new Error("registration method name");
  rows.push({kind:m[1],name,header:span(text,start,open+1),whole:span(text,start,endBrace(mask,open))});
 }
 return rows;
}
const regPattern=/@(?:GameTest(?:Generator|Holder)?|Test|ParameterizedTest|RepeatedTest|TestFactory|BeforeBatch|AfterBatch)\b|\bnew\s+TestFunction\b|\bRegisterGameTestsEvent\b|\bGameTestRegistry\s*\./;
for(const e of addedJava)need(!regPattern.test(maskJava(bodies[e.sha])),"no test registration in added Java "+e.path);
const fixtureNames=["NativeSocietyGodAcquisitionGameTests","NativeSocietyNpcAegisAcquisitionGameTests","NativeTransportLandmarkGameTests","RoadFurnitureGameTests"];
const registrationProof=[];
for(const name of fixtureNames){
 const e=changedGame.find(x=>x.path.endsWith("/"+name+".java")),before=bodies[e.baseline_sha],after=bodies[e.sha];
 need(typeof before==="string","full fixture baseline "+name);
 eq(bp.get(e.path)?.sha,e.baseline_sha,"fixture baseline narrow path "+name);
 const a=registration(after),b=registration(before);
 eq(a.map(x=>[x.kind,x.name]),b.map(x=>[x.kind,x.name]),"same registered methods "+name);
 for(let i=0;i<a.length;i++){eq(a[i].header.text,b[i].header.text,"same registration annotation and signature "+name+"."+a[i].name);if(a[i].kind!=="GameTest")eq(a[i].whole.text,b[i].whole.text,"same complete generator/batch method "+name+"."+a[i].name);}
 const classLines=x=>x.split("\n").filter(s=>/^\s*@(?:GameTestHolder|PrefixGameTestTemplate)\b|^\s*(?:public|private) static final String (?:PROPERTY|TEST|BATCH)\b/.test(s));
 eq(classLines(after),classLines(before),"same fixture names/profile properties "+name);
 registrationProof.push({path:e.path,baseline:e.baseline_sha,current:e.sha,class_and_property_lines:classLines(after),registrations:a.map((x,i)=>({kind:x.kind,name:x.name,header_identical:true,complete_method_identical:x.kind==="GameTest"?null:true,current_header:x.header,complete_generator_or_batch:x.kind==="GameTest"?null:x.whole,baseline_header_identity:b[i].header.identity,baseline_complete_identity:x.kind==="GameTest"?null:b[i].whole.identity}))});
}
eq(registrationProof.reduce((n,x)=>n+x.registrations.length,0),10,"total selected registration methods including batch hooks");
for(const e of javaEntries.filter(x=>!fixtureNames.some(n=>x.path.endsWith("/"+n+".java"))))need(!regPattern.test(maskJava(bodies[e.sha])),"remaining changed helper has no test registration "+e.path);
const buildSha="e4172ae4e3eb149f5d0996e7318ea86e73e56ac3",build=bodies[buildSha];
bind("addon/build.gradle",buildSha);eq(bp.get("addon/build.gradle")?.sha,buildSha,"same complete build profile baseline");
for(const value of ["java.exclude '**/NativeSociety*GameTests.java'","if (!cityRuntime) java.exclude '**/LostCities*GameTests.java'","if (!transportRuntime) java.exclude '**/NativeTransport*GameTests.java'","systemProperty 'huntersgates.godAcquisition', 'true'","systemProperty 'huntersgates.npcAegisAcquisition', 'true'"])need(build.includes(value),"preserved profile rule "+value);
for(const path of ["addon/dependencies.lock.json","addon/gradle.properties","addon/settings.gradle","manifest.json","pack.lock.json"])eq(cp.get(path)?.sha,bp.get(path)?.sha,"same current baseline profile pin "+path);
const tomlOld=bodies["d77935f0d686ff0f1598fc3884906e591ee06212"],toml=bodies["37c2d3769b1c4aaf84cbd14974fd9f57039f778b"];
need(toml.startsWith(tomlOld),"entire base gameTest TOML prefix preserved");
eq(toml.slice(tomlOld.length),'\n[[mixins]]\nconfig="huntersgates.game_test.npc_core_damage_observation.mixins.json"\nrequiredMods=["hunter_society", "slrdungeons"]\n\n[[mixins]]\nconfig="huntersgates.game_test.async_readiness.mixins.json"\n',"only reviewed two appended registrations");
const corePlugin=bodies["6c01e10fb00c79e44a663bc809554217785e98b8"],asyncPlugin=bodies["3196bea1fd08c80e896fac3e9113c67c9b9a14e3"];
need(corePlugin.includes('Boolean.getBoolean("huntersgates.npcAegisAcquisition")')&&corePlugin.includes('Boolean.getBoolean("huntersgates.npcCoreTargetAssignments")')&&corePlugin.includes('Boolean.getBoolean("huntersgates.npcCoreDamageObservation")'),"core existing and optional property gates retained");
need(asyncPlugin.includes('return Boolean.getBoolean("huntersgates.nativeAsyncReadinessObservation");'),"async registration remains explicit opt-in");
need(!O.source_elements.some(x=>x.path.startsWith("addon/src/test/")||x.path.startsWith("addon/src/testSupport/")||x.path.startsWith("addon/src/nativeTestSupport/")||x.path.startsWith("addon/src/main/resources/")||x.path.startsWith("wukong-")||x.path.startsWith("tools/")||x.path.startsWith(".github/workflows/")),"no case-count profile/support/verifier/workflow overlay");
const workshop=bodies["fa833cdff410db72f37397105ffa53f116e2cdb9"],requiredBlock=workshop.match(/REQUIRED = \{([\s\S]*?)\n\}/)[1];
const required=[...requiredBlock.matchAll(/"([^"]+)"\s*:\s*\(([\s\S]*?)\),?/g)].map(m=>({class_name:m[1],methods:[...m[2].matchAll(/"([^"]+)"/g)].map(x=>x[1])}));
eq(required.length,15,"workshop owner classes");eq(required.reduce((n,x)=>n+x.methods.length,0),55,"workshop required case count");
const workshopProof=[];
for(const r of required){
 const path="addon/src/gameTest/java/com/huntersandgates/test/"+r.class_name+".java",sha=cp.get(path)?.sha;
 eq(sha,bp.get(path)?.sha,"workshop source identical to baseline "+path);
 const text=bodies[sha];need(typeof text==="string","whole workshop owner read "+path);
 const declared=[...text.matchAll(/@GameTest\s*\([^)]*\)\s*public\s+static\s+void\s+(\w+)\(/g)].map(m=>({name:m[1],line:text.slice(0,m.index).split("\n").length,header:m[0]}));
 for(const name of r.methods)eq(declared.filter(x=>x.name===name).length,1,"workshop declaration exactly once "+name);
 workshopProof.push({path,git_blob:sha,required:r.methods.map(name=>declared.find(x=>x.name===name))});
}
const windows=bodies["ff071835fe65d190c18e6490257e317d37f07ed7"],unitBlock=windows.match(/UNIT_REQUIRED = \{([\s\S]*?)\n\}/)[1];
const unitRequired=[...unitBlock.matchAll(/"([^"]+)"\s*:\s*\(([\s\S]*?)^\s*\),?/gm)].map(m=>({suite:m[1],methods:[...m[2].matchAll(/"([^"]+)"/g)].map(x=>x[1])}));
eq(unitRequired.reduce((n,x)=>n+x.methods.length,0),9,"Windows exact selected unit cases");
const windowsProof=[];
for(const r of unitRequired){const path="addon/src/test/java/"+r.suite.replaceAll(".","/")+".java",sha=cp.get(path)?.sha,text=bodies[sha];need(typeof text==="string","whole Windows unit source "+path);for(const name of r.methods){const simple=name.slice(0,-2);eq([...text.matchAll(new RegExp("\\bvoid\\s+"+simple+"\\s*\\(\\s*\\)","g"))].length,1,"Windows unit declaration "+name);}windowsProof.push({path,git_blob:sha,methods:r.methods});}
const restart=bodies["5580aff33a5d73cbf289020b4b8f8822c59c5d07"],cuts=[...restart.match(/CUTS = \(([^\n]*)\)/)[1].matchAll(/"([^"]+)"/g)].map(m=>m[1]);
eq(cuts,["furnishing_intent","fuel_witness","staged_witness","collecting_intent","capture_witness","released_markers"],"unchanged six native restart cuts");
need(restart.includes('len(cases) == 1 and cases[0].get("name") == "huntersgates:workshop_restart_resume"'),"one exact native XML record per restart cut");
const staff=bodies["7c92b9fe9ff7a92bdbb4b6db719410514a6b7606"],staffBlock=staff.match(/expected = \{name\.lower\(\) for name in \(([\s\S]*?)\)\}/)[1],staffNames=[...staffBlock.matchAll(/'([^']+)'/g)].map(x=>x[1].toLowerCase());
eq(staffNames.length,5,"staff exact canonical workflow case set");
const xmlGroups=[...writer.matchAll(/call\("([^"]+)", lambda: xml_group\(directory, (\[[^\n]*?\]), (\d+), derived \/ "([^"]+)"\)\)/g)].map(m=>({call:m[1],patterns:JSON.parse(m[2]),expected_records:Number(m[3]),derived_receipt:m[4],actual_records:null}));
eq(xmlGroups.map(x=>x.expected_records),[1052,5,951,1011,595,1111,681,1],"unchanged eight original XML record groups");
need(writer.includes("Original records; duplicate classname/name pairs are not rejected."),"record count is not deduplicated pair count");
need(writer.includes('require(records == expected, "Original XML record count differs from reviewed source inventory")'),"exact original record count gate retained");
const WL=JSON.parse(writer.match(/LANES = json\.loads\(r'''([\s\S]*?)'''\)/)[1]),PL=JSON.parse(parser.match(/const LANES=(\{[^\n]*\});/)[1]);
eq(WL,PL,"producer/parser lane roles and selectors identical");
eq(Object.keys(WL).length,21,"fixed lane count");
eq(T.required_jobs.map(x=>x.lane).sort(),Object.keys(WL).sort(),"template exact21 lanes");
for(const row of T.required_jobs){eq(row.job_name,WL[row.lane].job,"original job name "+row.lane);eq(row.checkout_role,WL[row.lane].role,"original checkout role "+row.lane);}
const roleCounts={};for(const v of Object.values(WL))roleCounts[v.role]=(roleCounts[v.role]||0)+1;
eq(roleCounts,{merge:15,head:4,head_and_base:1,no_checkout:1},"original source-role counts");
eq(T.required_run_groups.length,8,"eight run groups");
eq(T.required_run_groups.reduce((n,x)=>n+x.expected_required_jobs,0),21,"run group total21");
eq(T.expected_totals.artifact_slots,18,"eighteen artifact slots");
eq(S.lanes.reduce((n,x)=>n+x.artifacts.length,0),18,"old spec only a shape baseline with18 slots");
for(const lane of S.lanes)eq(lane.portable_png_members,WL[lane.key].png_candidates,"fixed optional PNG selector "+lane.key);
const archiveProfiles={
 standard:{zip_bytes_max:134217728,member_bytes_max:33554432,expanded_bytes_max:536870912,members_max:1024},
 client:{zip_bytes_max:268435456,member_bytes_max:33554432,expanded_bytes_max:1073741824,members_max:2048},
 restart:{zip_bytes_max:134217728,member_bytes_max:134217728,expanded_bytes_max:536870912,members_max:1024}};
const archiveProfileCounts={standard:0,client:0,restart:0};
for(const lane of S.lanes){const group=lane.key==="client"?"client":lane.key.startsWith("restart-")?"restart":"standard";for(const a of lane.artifacts){eq(a.bounds,archiveProfiles[group],"fixed archive slot bounds "+lane.key+"/"+a.role);archiveProfileCounts[group]++;}}
eq(archiveProfileCounts,{standard:15,client:1,restart:2},"all18 unchanged archive bound profiles");
const parserLimitLiteral=parser.match(/const LIMITS=Object\.freeze\((\{[^\n]+\})\);/)[1];
eq(parserLimitLiteral,'{logBytes:16*1024*1024,logLines:150000,headerChars:16384,payloadTotal:4*1024*1024,metadataBytes:1024*1024,pngBytes:2*1024*1024,frames:512,inventoryItems:4120,originalBytes:32*1024*1024,jsonDepth:64,jsonNodes:100000}',"all fixed parser structural limits");

const writerLimits=JSON.parse(writer.match(/LIMITS = json\.loads\(r'''([\s\S]*?)'''\)/)[1]);
eq(writerLimits,S.limits,"fixed writer/spec limits");eq(writerLimits,T.unchanged_reader_limits,"template same fixed limits");
eq(writerLimits,{portable_payload_bytes:4194304,portable_png_total_bytes:2097152,portable_png_member_bytes:4000000,original_logs_max_bytes:16777216,selected_text_member_bytes:33554432,replay_seconds_per_lane:300},"fixed processing values");
for(const token of ['TOTAL_ZIP_MAX = 2 << 30','original_file_keys','hosted_workspace_bytes_verified','replay_workspace_bytes_verified','No collector, JVM, Gradle, Minecraft, display, publishing or ref action.'])need(writer.includes(token),"retained replay/custody boundary "+token);
need(workflow.includes("timeout-minutes: 120")&&workflow.includes("retention-days: 90")&&workflow.includes("compression-level: 0")&&workflow.includes("if: always()"),"unchanged whole ZIP custody workflow requirements");
need(writer.includes('spec.get("head_branch") == "integration/phase6-native-closeout-20261204"')&&writer.includes('spec.get("helper_branch") == "diagnostic/phase6-final21-evidence-reader-20261204"'),"producer old branch hardcodes identified");
need(parser.includes('spec.head_branch==="integration/phase6-native-closeout-20261204"')&&parser.includes('spec.helper_branch==="diagnostic/phase6-final21-evidence-reader-20261204"'),"parser old branch hardcodes identified");
need(parser.includes('const WRITER_SCRIPT="b374fad0495a0d0f21d2b159e6f771e65bae1123";'),"parser old producer identity identified");
need(writer.includes('[x["sha"] for x in commits["merge"]["parents"]] == [base["commit"], head["commit"]]')&&writer.includes('merge["tree"] == head["tree"]')&&writer.includes('[x["sha"] for x in helper["parents"]] == [head["commit"]]'),"ordered merge and helper parent roles stay exact");
need(T.readiness_rules.some(x=>x.includes("old 0dba/D285 failed-head reader")),"retired source reader forbidden");
for(const [k,v]of Object.entries(M.runtime_binding))eq(v,null,"new runtime/allocation binding remains null "+k);
eq(M.actions,{full_tree_or_plan_reads:0,refs:0,original_endpoints:0,native_or_project_execution:0,reader_or_decoder_factory_execution:0},"pre-review actions remain bounded");
const readIdentities=[...expectedBodies.values()].map(x=>({...x.id,role:x.role})).sort((a,b)=>a.git_blob.localeCompare(b.git_blob));
return{
 schema:1,kind:"fresh_final21_candidate_inventory_static_proof",decision:"CLEAR for the reviewed immutable candidate's static inventory; future head/merge/event binding and runtime qualification remain pending",
 inputs:metadataIdentity,candidate:M.observed_candidate,complete_tree_composition_peer:refs.composition_peer,
 full_bodies_rehashed:readIdentities.length,full_body_bytes:readIdentities.reduce((n,x)=>n+x.size_bytes,0),body_identities:readIdentities,
 registration_proof:registrationProof,added_gameTest_Java_without_registration:addedJava.map(x=>({path:x.path,git_blob:x.sha})),
 source_groups_supported_by_historical_inventory_plus_exact_composition:[
 {group:"addon unit source/resource entries",baseline_count:253,candidate_expected:253,unchanged:true},
 {group:"shared testSupport",baseline_count:3,candidate_expected:3,unchanged:true},
 {group:"shared nativeTestSupport",baseline_count:3,candidate_expected:3,unchanged:true},
 {group:"gameTest Java",baseline_count:293,candidate_expected:307,added:14,replaced:7,preserved:286},
 {group:"gameTest resources",baseline_count:15,candidate_expected:17,added:2,replaced:2,preserved:13},
 {group:"main resources",baseline_count:1545,candidate_expected:1545,unchanged:true},
 {group:"staff module entries",baseline_count:17,candidate_expected:17,unchanged:true},
 {group:"canonical repository workflows",baseline_count:19,candidate_expected:19,unchanged:true},
 {group:"tools entries",baseline_count:139,candidate_expected:139,unchanged:true}],
 expected_original_XML_groups:xmlGroups,archive_profiles:archiveProfiles,archive_profile_slots:archiveProfileCounts,parser_limit_literal:parserLimitLiteral,workshop55:workshopProof,windows9:windowsProof,restart6:cuts,staff5:staffNames,
 dedicated_generator_scope:"Original God and NPC generators each emit zero cases without their original dedicated property and one original case when enabled; complete generator and batch methods are byte-identical.",
 runtime_inventory_verified:false,native_acceptance_granted:false,
 count_scope:"Expected XML records are carried from the prior source-reviewed contract because registration/profile/source-set inputs remain exact. They are not newly observed XML records or a deduplicated unique-case enumeration.",
 retarget_scope:"No new producer, parser, workflow, executable spec, reader helper or budget was authored. New source/event bindings and coordinated old branch/writer-identity literal replacements still require independent review; every processing and replay contract remains the reviewed baseline.",
 checks
};
})
