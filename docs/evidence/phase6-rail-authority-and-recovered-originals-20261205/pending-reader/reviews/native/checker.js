function verifyPendingC5526Producer(H,I){
 let checks=0;function ok(v,l){checks++;if(!v)throw Error(l);}const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
 const anchors={"hash_utility":{"size_bytes":4917,"sha256":"c7aae0dbca9a5eec876f82ceb8e94e7e8ee71944fe0cc61242c5b9263af55256","git_blob":"28038afa3843be48e4a18ebed257a9790242d5a4"},"base_producer":{"size_bytes":30701,"sha256":"c1495a3cbdac5fd245e88d12b3345eb3e6d3e15b807ec75cf02980b68d9ce874","git_blob":"240bf04ea2449efb407de58ba1c8448b5d8aa7bc"},"base_workflow":{"size_bytes":39355,"sha256":"43a64ec1de406672a280447b531464ee563772614abdd01ae360a72ef28830d9","git_blob":"07917e044216b166cb1691a6c8e1e665e606e362"},"base_spec":{"size_bytes":1883,"sha256":"49b7c232a50aff52c3e63ccde425cb75923034696220c80fc6bafdf548a6cb98","git_blob":"947d2fe3c3ea647c4181da44b6639f5bc1263f88"},"producer":{"size_bytes":32498,"sha256":"b7dd8ab2e68b0e52086acebf4ea14667d7445e01f1a2c1bc03455b01254dd965","git_blob":"6c8f2f330911e8b5618e5bfaedd1937e0985947b"},"workflow":{"size_bytes":40781,"sha256":"eb41dbb521173626fb2e2855dd0c39d4737fe0aabf4104bfe526c9bb0502b29f","git_blob":"6f6b720ea86331be07588491eb2bf8c78115ac6b"},"spec":{"size_bytes":1400,"sha256":"430b3e4742a270674022e4d554765996995657145e267e5caa1404507f3707fe","git_blob":"3b8fcbd0874308369b92ae9518b55ce170912fbd"},"derivation":{"size_bytes":60525,"sha256":"35f5679d71edf3f299a41359fb6fe7d228467fb5f52c7f98252887dcf80bf722","git_blob":"e11e36a9d02f27b3115f95d2b28ce4a109466f62"},"binding":{"size_bytes":39052,"sha256":"29b0c2878b484cdf018952af160eaa3e0d89a21ecc5e3774b69a43d1a1bf0a32","git_blob":"56f34d9109a88531ef52199d5c17d3dad55c35a3"},"contract":{"size_bytes":6633,"sha256":"527f5ecc9f4a11b37fdd22f2ea7788cf4b78ca85fe2e76b2e9762c3a647478c5","git_blob":"f7aaba546a75a48525a2e503b1e9f4bf19da9181"},"map":{"size_bytes":3943,"sha256":"2f38bb786297e0b590f805f384ca4ab6ef4786d9c622f2e1694e3c4dac53fc51","git_blob":"38e370fdd5a698cdee3f2bfcebc698661ff51114"},"registration":{"size_bytes":20863,"sha256":"e107f2b34170d183276465e82051145450ece9bccab89cf464f9d1d6582c3fbd","git_blob":"3b6173879eb1dca7383c8f13bb2404cb9c69bf14"}};for(const[k,id]of Object.entries(anchors))ok(eq(H.identity(I[k]),id),"full input identity "+k);
 const p=I.producer,b=I.base_producer,w=I.workflow,S=JSON.parse(I.spec),D=JSON.parse(I.derivation),B=JSON.parse(I.binding),C=JSON.parse(I.contract),M=JSON.parse(I.map),R=JSON.parse(I.registration);
 const reconstruction=[];
 for(const role of["producer","workflow","spec"]){
  const fs=D.files.filter(x=>x.role===role);ok(fs.length===1,"unique derivation "+role);const f=fs[0],before=I["base_"+role],after=I[role];
  ok(eq(H.identity(before),f.before),"baseline "+role);ok(eq(H.identity(after),f.after),"candidate "+role);let v=before;
  for(const e of f.edits){ok(Number.isSafeInteger(e.at)&&e.at>=0,"offset "+role);ok(v.slice(e.at,e.at+e.before.length)===e.before,"forward preimage "+role);v=v.slice(0,e.at)+e.after+v.slice(e.at+e.before.length);}
  ok(v===after,"whole forward "+role);
  for(const e of[...f.edits].reverse()){ok(v.slice(e.at,e.at+e.after.length)===e.after,"inverse preimage "+role);v=v.slice(0,e.at)+e.before+v.slice(e.at+e.after.length);}
  ok(v===before,"whole inverse "+role);reconstruction.push({role,spans:f.edits.length,before:f.before,after:f.after});
 }
 ok(eq(reconstruction.map(x=>x.spans),[8,14,1]),"23 first-three indexed edits");
 function defs(t){const l=t.split("\n"),out={};for(let i=0;i<l.length;i++){const m=/^(def|class) ([A-Za-z_][A-Za-z_0-9]*)\b/.exec(l[i]);if(!m)continue;let j=i+1;while(j<l.length&&(!l[j]||/^\s/.test(l[j])))j++;while(j>i+1&&l[j-1]==="")j--;ok(!Object.hasOwn(out,m[2]),"unique declaration "+m[2]);out[m[2]]={kind:m[1],raw:l.slice(i,j).join("\n")+"\n"};}return out;}
 const bd=defs(b),pd=defs(p),preserved=[];ok(eq(Object.keys(bd),Object.keys(pd)),"declaration names/order");
 for(const[n,d]of Object.entries(bd)){if(n==="main")continue;ok(d.raw===pd[n].raw,"whole non-main "+n);preserved.push({name:n,kind:d.kind,...H.identity(d.raw)});}ok(preserved.length===19,"19 non-main definitions");
 const pe=D.files.find(x=>x.role==="producer").edits;
 ok(pe[0].at===0&&pe[0].after.startsWith('"""')&&pe[0].after.endsWith('"""'),"opening docstring only");
 ok(pe[1].before.startsWith("CANONICAL_SOURCES = {")&&pe[1].after.startsWith("CANONICAL_SOURCES = {"),"source constant change");
 ok(pe[2].before.startsWith("FIXED = {")&&pe[2].after.startsWith("FIXED = {"),"fixed constant change");
 let main=pd.main.raw;
 for(const e of[...pe.slice(3)].reverse()){ok(!e.before.includes("\n")&&!e.after.includes("\n")&&!e.before.includes('"')&&!e.after.includes('"')&&!e.before.includes("\\")&&!e.after.includes("\\"),"main literal text only");ok(main.split(e.after).length===2,"one main literal occurrence");main=main.replace(e.after,e.before);}
 ok(main===bd.main.raw,"whole main after five string inverses");
 const suffix=t=>t.slice(t.indexOf("\ntry:\n    main()\n")),sel=t=>t.slice(t.indexOf("REPORT_LIMIT = "),t.indexOf("def capture_binding"));
 ok(suffix(p)===suffix(b),"complete exception footer");ok(sel(p)===sel(b),"complete selected originals/constants");
 for(const n of["MAX_ZIP","PORTABLE_TOTAL"])ok(p.match(new RegExp("^"+n+".*$","m"))[0]===b.match(new RegExp("^"+n+".*$","m"))[0],"bounds "+n);
 const start=w.indexOf('          """Prepare fixed c5526'),end=w.indexOf("      - name: Retain complete original journey ZIP",start);
 ok(start>=0&&end>start,"producer embedding boundaries");
 ok(w.slice(start,end).split("\n").map(x=>x.startsWith("          ")?x.slice(10):x).join("\n")===p,"whole exact embedded producer");
 const sm=w.match(/TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/);ok(!!sm&&eq(JSON.parse(sm[1]),S),"exact embedded spec");
 const validation=t=>t.slice(t.indexOf("      - name: Validate the fixed terminal-evidence specification"),t.indexOf("      - uses: actions/setup-python@"));
 ok(validation(w)===validation(I.base_workflow),"whole first validation step");
 ok(validation(w).includes("assert spec.get('ready') is True")&&validation(w).includes("'artifact_id', 'artifact_bytes'")&&validation(w).includes("type(spec.get(key)) is int and spec[key] > 0"),"ready-only flip rejects unbound artifact");
 const upload=t=>t.slice(t.indexOf("      - name: Retain complete original journey ZIP"));
 ok(upload(w)===upload(I.base_workflow),"whole always-upload suffix");
 for(const s of["timeout-minutes: 15","cancel-in-progress: false","persist-credentials: false","retention-days: 90"])ok(w.includes(s),"workflow control "+s);
 ok(S.ready===false&&C.ready===false&&M.ready===false,"all readiness false");
 ok(eq(C.spec,S),"contract complete spec agrees");
 for(const role of["producer","workflow","spec"]){const rows=M.files.filter(x=>x.role===role);ok(rows.length===1,"one source map row "+role);const id=H.identity(I[role]);ok(rows[0].git_blob===id.git_blob&&rows[0].sha256===id.sha256&&rows[0].size_bytes===id.size_bytes,"source map identity "+role);ok(eq(C.code[role],id),"contract source identity "+role);}
 ok(C.helper_parent===S.helper_parent&&M.helper_parent===S.helper_parent&&C.helper_branch===S.helper_branch&&M.helper_branch===S.helper_branch,"pending helper role consistent");
 ok(w.includes("branches: ['"+S.helper_branch+"']")&&w.includes("\n  inspect-original-c5526-rail:\n"),"exact pending helper trigger/job");

 for(const k of["run_conclusion","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256","terminal_metadata_blob","artifact_metadata_blob"])ok(S[k]===null,"unbound "+k);
 for(const k of["git_blob","bytes","sha256","retrieval_receipt_blob"])ok(S.original_full_job_log[k]===null,"unbound original log "+k);
 ok(!C.original_budget.allocated&&C.original_budget.artifact_id===null&&C.original_budget.requests_by_preparer===0,"no original budget allocation");
 for(const k of["candidate_commit","candidate_tree","helper_run_id","helper_job_id"])ok(C[k]===null,"unbound helper "+k);
 const fixed=JSON.parse(p.match(/FIXED = (\{[\s\S]*?\n\})\n/)[1].replace(/:\s*(True|False|None)(?=,?\n)/g,(_,v)=>": "+({True:"true",False:"false",None:"null"}[v])));
 for(const[k,v]of Object.entries(fixed))ok(eq(S[k],v),"fixed spec "+k);
 ok(S.source_commit==="c5526fa75a0f7e34846b0f512a47be13b93b1da6"&&S.event_head===S.source_commit&&S.helper_parent===S.source_commit,"push source/event/helper parent");
 ok(S.source_tree==="6ecc300e4ea175bbc49881cb1e4c173f1090a40a"&&S.source_parent==="f205fd1c8b3f6332983616c77af81b6957345a85","exact source tree/parent");
 ok(S.run_id===47535042505&&S.job_id===145720480230&&S.run_attempt===1&&S.run_terminal_required===true,"current run/job/attempt and terminal required");
 ok(S.source_event==="push"&&S.source_role==="push_head"&&S.job_name==="rendered-journeys","push role");
 ok(S.source_commit===R.run.head_sha&&S.run_id===R.run.id&&S.source_workflow===R.run.path&&S.source_branch===R.run.head_branch&&R.run.event==="push"&&R.run.run_attempt===1,"frozen root run identity");
 ok(S.job_id===R.job.id&&R.job.run_id===S.run_id&&R.job.head_sha===S.source_commit&&R.job.name===S.job_name&&R.job.run_attempt===1,"frozen root job identity");
 ok(R.source.commit===S.source_commit&&R.source.tree===S.source_tree&&R.original_endpoint_requests===0&&!R.native_acceptance,"registration source/no acceptance");
 ok(B.source_commit.sha===S.source_commit&&B.source_commit.tree.sha===S.source_tree&&eq(B.source_commit.parents.map(x=>x.sha),[S.source_parent]),"complete bound commit metadata");
 const pins=JSON.parse(p.match(/CANONICAL_SOURCES = (\{[\s\S]*?\n\})\n/)[1]),oldPins=JSON.parse(b.match(/CANONICAL_SOURCES = (\{[\s\S]*?\n\})\n/)[1]);
 ok(Object.keys(pins).length===38&&B.sources.length===38,"38 source closure");
 let bytes=0,retained=0,updated=0,added=0;
 for(const s of B.sources){
  const id=H.identity(I["source:"+s.path]);ok(id.git_blob===s.git_blob&&id.sha256===s.sha256&&id.size_bytes===s.bytes,"complete source bytes "+s.path);bytes+=id.size_bytes;ok(pins[s.path]===s.git_blob,"canonical pin "+s.path);
  const dir=s.path.slice(0,s.path.lastIndexOf("/")),rows=JSON.parse(I["directory:"+dir]),found=rows.filter(x=>x.path===s.path);
  ok(found.length===1&&found[0].type==="file"&&found[0].sha===s.git_blob&&found[0].size===s.bytes,"fresh narrow actual leaf "+s.path);
  ok(s.actual_directory_row.path===s.path&&s.actual_directory_row.type==="file"&&s.actual_directory_row.sha===s.git_blob&&s.actual_directory_row.size===s.bytes,"author selected row matches "+s.path);
  if(!Object.hasOwn(oldPins,s.path))added++;else if(oldPins[s.path]===pins[s.path])retained++;else updated++;
 }
 for(const path of Object.keys(oldPins))ok(Object.hasOwn(pins,path),"old pin retained "+path);
 ok(bytes===951323&&retained===21&&updated===4&&added===13,"whole source counts and bytes");
 const directories=[];ok(B.source_directory_scope.length===8,"eight directories");
 for(const d of B.source_directory_scope){const id=H.identity(I["directory:"+d.path]);ok(eq(id,d.complete_response_identity),"fresh complete directory identity "+d.path);directories.push({path:d.path,...id});}
 const client="addon/src/clientTest/java/com/huntersandgates/test/client/",cfg=JSON.parse(I["source:addon/src/clientTest/resources/huntersgates.client_test.rail_protocol_observation.mixins.json"]),mixins=[...cfg.mixins,...cfg.client];
 ok(mixins.length===7,"seven listed rail mixins");for(const m of mixins)ok(Object.hasOwn(pins,client+"mixin/"+m+".java"),"config mixin pinned "+m);
 ok(Object.hasOwn(pins,client+"mixin/RailProtocolObservationPlugin.java")&&cfg.plugin==="com.huntersandgates.test.client.mixin.RailProtocolObservationPlugin","config plugin pinned");
 const actual=I["source:"+S.source_workflow],build=I["source:addon/build.gradle"];
 for(const flag of["journeyCharterAvailabilityObservation","railProtocolObservation","railAdmissionBoundaryObservation","railBoardingControllerObservation"]){ok(actual.split("-P"+flag+"=true").length===2,"one actual flag "+flag);ok(build.includes("systemProperty 'huntersgates."+flag+"', providers.gradleProperty('"+flag+"').getOrElse('false')"),"default-false JVM forward "+flag);}
 ok(!actual.includes("-PjourneyMovementChunkObservation")&&!actual.includes("JAVA_TOOL_OPTIONS"),"no movement opt-in inferred");
 ok(actual.includes("path: addon/build/modern-test-world/modern-evidence/")&&actual.includes("name: huntersgates-modern-journeys-"+"$"+"{{ github.sha }}"),"source artifact directory and name template");
 const world=I["source:"+client+"RenderedModernWorldSmoke.java"],parent=I["source:"+client+"RailPassengerProtocolObservation.java"],controller=I["source:"+client+"RailBoardingControllerObservation.java"],watchdog=I["source:"+client+"CityFixtureWatchdog.java"];
 ok(world.includes('evidence.put("native_rail_protocol_observation",railProtocol)')&&world.includes("RailBoardingControllerObservation.appendFrozen(evidence,watchdog);"),"source report bridges");
 ok(parent.includes('out.put("rail_admission_boundaries",boundary)')&&controller.includes('evidence.put("rail_boarding_controller_observation",com.google.gson.JsonParser.parseString(json))'),"new source report keys");
 ok(watchdog.includes('output.resolve("result.json")')&&watchdog.includes('"diagnostic-watchdog-" + fixture.label + ".txt"'),"original report/watchdog writer paths");
 ok(!p.includes("rail_admission_boundaries")&&!p.includes("rail_boarding_controller_observation"),"new components transported opaquely");
 ok(p.includes('key = "journey_movement_chunk_observation"')&&pd.derive_protocol_export.raw===bd.derive_protocol_export.raw,"existing optional whole derived export unchanged");
 ok(C.pending_compatibility_action.includes("failure-only")&&C.pending_compatibility_action.includes("success")&&C.gates.includes("Do not flip ready"),"future terminal compatibility gate explicit");
 return {schema:1,kind:"independent_pending_c5526_producer_source_pre_review",result:"CONDITIONAL_CLEAR",checks,reconstruction,protected_declarations:preserved,source_closure:{files:38,bytes,retained,updated,added,directories},readiness:{ready:false,unbound_terminal_artifact_fields:8,unbound_original_log_fields:4,ready_only_activation:false},source:{commit:S.source_commit,tree:S.source_tree,parent:S.source_parent,run:S.run_id,job:S.job_id,registration_snapshot_at_utc:R.at_utc},scope:"Static complete source/metadata review only. No Python, decoder factory, archive, original log/ZIP/copy request, native runtime, tree, ref or launch. Exact terminal fill and any outcome compatibility delta require separate final review.",native_acceptance:false};
}
