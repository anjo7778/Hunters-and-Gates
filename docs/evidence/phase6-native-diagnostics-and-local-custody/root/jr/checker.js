(function verifyJourneyMovementOriginalReader(input, identity) {
"use strict";
const checks=[];function need(x,label){checks.push({label,passed:!!x});if(!x)throw Error(label);}
const doc=JSON.parse(input.derivation),spec=JSON.parse(input.spec);
const bodies={producer:input.producer,decoder:input.decoder,workflow:input.workflow};
const bases={producer:input.baseProducer,decoder:input.baseDecoder,workflow:input.baseWorkflow};
for(const kind of Object.keys(bodies)){
 need(JSON.stringify(identity(bodies[kind]))===JSON.stringify(doc.candidates[kind]),kind+" candidate identity");
 need(JSON.stringify(identity(bases[kind]))===JSON.stringify(doc.baselines[kind]),kind+" baseline identity");
 let forward=bases[kind];
 for(const edit of doc.edits[kind]){need(edit.spans.length===edit.expected_count,kind+" indexed count "+edit.label);for(const span of edit.spans){need(forward.slice(span.start,span.start+span.before.length)===span.before,kind+" indexed old span "+edit.label);forward=forward.slice(0,span.start)+span.after+forward.slice(span.start+span.before.length);}}
 need(forward===bodies[kind],kind+" complete forward");
 let reverse=bodies[kind];
 for(const edit of [...doc.edits[kind]].reverse())for(const span of [...edit.spans].reverse()){need(reverse.slice(span.start,span.start+span.after.length)===span.after,kind+" indexed new span "+edit.label);reverse=reverse.slice(0,span.start)+span.before+reverse.slice(span.start+span.after.length);}
 need(reverse===bases[kind],kind+" complete reverse");
}
function blocks(raw){const lines=raw.split("\n"),result={};for(let i=0;i<lines.length;i++){const m=/^(?:def|class) ([A-Za-z_][A-Za-z_0-9]*)[(:]/.exec(lines[i]);if(!m)continue;let end=i+1;while(end<lines.length&&!/^\S/.test(lines[end]))end++;result[m[1]]=lines.slice(i,end).join("\n");}return result;}
const before=blocks(input.baseProducer),after=blocks(input.producer);
need(JSON.stringify(Object.keys(before))===JSON.stringify(Object.keys(after)),"all Python definitions retained");
const changed=new Set(["validate_spec","derive_protocol_export","main"]),unchanged=[];
for(const name of Object.keys(before))if(!changed.has(name)){need(before[name]===after[name],"unchanged custody definition "+name);unchanged.push(name);}
need(input.producer.includes("MAX_ZIP, MAX_MEMBER, MAX_TOTAL, MAX_MEMBERS = 128 << 20, 16 << 20, 512 << 20, 512"),"archive bounds unchanged");
need(input.producer.includes("PORTABLE_TOTAL = 4 << 20"),"aggregate bound unchanged");
need((input.producer.match(/zip_identity = download_original\(/g)||[]).length===1,"one original ZIP invocation");
need(!/fetch_workflow_job_logs|\/logs(?:["']|\b)/.test(input.producer),"no original job-log request");
need(spec.ready===false&&spec.source_commit===spec.event_head&&spec.source_event==="push","pending exact push source");
need(spec.source_commit==="286959d27d47b25adcb912190cd5af2ab163de9c"&&spec.source_tree==="6315a25ab697cc6a78342d46e3ac91d97c30f6cd","exact original commit/tree");
need(spec.source_parent==="d285f20293a1d60d08a8604749ab5467f4c59d6c"&&spec.helper_parent===spec.source_commit,"exact original and helper parents");
need(spec.run_id===47478348972&&spec.job_id===145543057965&&spec.run_attempt===1,"exact original run/job/attempt");
need(spec.artifact_id===15916250395&&spec.artifact_bytes===5731656&&spec.artifact_sha256==="dccff0133e92a23df9b6706e68fe0b2a75158ca9e9b0bf1acadf21e139e34172","exact original archive");
need(spec.job_name==="rendered-journeys"&&spec.run_conclusion==="failure"&&spec.job_conclusion==="failure","exact terminal failure");
need(spec.expected_seed===24&&spec.expected_country_size===1024,"original journey fixture");
need(spec.original_full_job_log.git_blob==="865326ece447969faee1ac0250bf1d2be59363a2"&&spec.original_full_job_log.bytes===650253,"saved original log provenance only");
need(input.workflow.includes("        "+JSON.stringify(spec)+"\n"),"exact pending spec embedded");
need(input.workflow.includes(input.producer.trimEnd().split("\n").map(x=>"          "+x).join("\n")),"exact producer embedded");
need((input.workflow.match(/^      - (?:name:|uses:)/gm)||[]).length===5,"same five reader steps");
for(const literal of ["timeout-minutes: 15","contents: read","actions: read","cancel-in-progress: false","persist-credentials: false","retention-days: 90","fetch-depth: 1"])need(input.workflow.includes(literal),"original reader plumbing "+literal);
need(!/^\s*-\s*(?:run:\s*.*gradle|uses:\s*actions\/setup-java)/m.test(input.workflow),"no Java or native step");
need(input.producer.includes('key = "journey_movement_chunk_observation"'),"whole actual movement section selected");
need(!input.producer.includes("first-leg native-schedule boarding")&&input.producer.includes("step deadline at border_taxi travelled checkpoint 256m"),"actual saved log failure scope");
need(input.producer.includes('original.get("fixture") == "modern_complete"'),"actual source fixture summary");
need(input.decoder.includes('derived.section_key==="journey_movement_chunk_observation"'),"decoder exact whole section");
need(input.decoder.includes('report.fixture==="modern_complete"'),"decoder raw fixture replay");
need(input.canonicalRows.length===17,"seventeen actual source pins");
for(const row of input.canonicalRows){const found=identity(input.inputBodies[row.sha]);need(found.git_blob===row.sha&&found.size_bytes===row.identity.bytes&&found.sha256===row.identity.sha256,"full pinned body "+row.path);need(input.producer.includes(JSON.stringify(row.path)+": "+JSON.stringify(row.sha)),"producer pin "+row.path);need(input.decoder.includes(JSON.stringify(row.path)+":"+JSON.stringify(row.identity)),"decoder pin "+row.path);}
need(typeof eval(input.decoder)==="function","decoder JavaScript parses");
return {schema:1,kind:"root_journey286_original_reader_preservation_proof",passed:true,checks_passed:checks.length,source_pins:17,unchanged_python_definitions:unchanged,changed_python_definitions:[...changed],definitions_scope:"Exact static custody-code preservation and metadata/value-target rebinding only; no Python/native execution or artifact acceptance.",checks};
})
