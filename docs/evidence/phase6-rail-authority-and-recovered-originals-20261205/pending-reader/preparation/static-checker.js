function checkPendingC552Reader(H,I){
let checks=0;const labels=[];function ok(v,l){checks++;if(!v)throw Error(l);labels.push(l);}const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
const D=JSON.parse(I.derivation),summaries=[];
for(const f of D.files){const b=I.base[f.role],a=I.current[f.role];ok(eq(H.identity(b),f.before),"base identity "+f.role);ok(eq(H.identity(a),f.after),"candidate identity "+f.role);let v=b;for(const e of f.edits){ok(v.slice(e.at,e.at+e.before.length)===e.before,"forward preimage "+f.role);v=v.slice(0,e.at)+e.after+v.slice(e.at+e.before.length);}ok(v===a,"full forward "+f.role);for(const e of f.edits.toReversed()){ok(v.slice(e.at,e.at+e.after.length)===e.after,"inverse preimage "+f.role);v=v.slice(0,e.at)+e.before+v.slice(e.at+e.after.length);}ok(v===b,"full reverse "+f.role);summaries.push({role:f.role,before:f.before,after:f.after,edits:f.edits.length});}
ok(D.files.reduce((n,f)=>n+f.edits.length,0)===26,"exact26 sequential edits");
const spec=JSON.parse(I.current.spec),decoder=I.current.decoder,producer=I.current.producer,wf=I.current.workflow;
ok(spec.ready===false,"pending readiness false");
for(const key of ["run_conclusion","job_conclusion","artifact_id","artifact_name","artifact_bytes","artifact_sha256","terminal_metadata_blob","artifact_metadata_blob"])ok(spec[key]===null,"explicit unresolved "+key);
for(const key of ["git_blob","bytes","sha256","retrieval_receipt_blob"])ok(spec.original_full_job_log[key]===null,"explicit unresolved original log "+key);
ok(spec.source_commit==="c5526fa75a0f7e34846b0f512a47be13b93b1da6"&&spec.event_head===spec.source_commit&&spec.helper_parent===spec.source_commit,"same fixed push/helper source");
ok(spec.source_tree==="6ecc300e4ea175bbc49881cb1e4c173f1090a40a"&&spec.source_parent==="f205fd1c8b3f6332983616c77af81b6957345a85","exact parent/tree");
ok(spec.run_id===47535042505&&spec.job_id===145720480230&&spec.run_attempt===1,"root supplied active run/job/attempt");
ok(spec.source_event==="push"&&spec.source_role==="push_head"&&spec.job_name==="rendered-journeys","push source roles");
ok(spec.run_terminal_required===true,"terminal still mandatory");
ok(spec.helper_branch==="diagnostic/phase6-c5526-rail-originals-20261205","exact proposed helper branch");
const ds=JSON.parse(decoder.match(/^const FIXED_SPEC=(.+);$/m)[1]);ok(eq(ds,spec),"decoder exact pending spec");
const ws=JSON.parse(wf.match(/^        (\{"schema":1,.*)$/m)[1]);ok(eq(ws,spec),"workflow exact pending spec");
const pyJson=t=>JSON.parse(t.replace(/: True/g,": true").replace(/: False/g,": false").replace(/: None/g,": null"));
const fixed=pyJson(producer.match(/^FIXED = (\{[\s\S]*?^\})/m)[1]);for(const [k,v] of Object.entries(fixed))ok(eq(v,spec[k]),"producer fixed value "+k);
const start=wf.indexOf("        run: |\n",wf.indexOf("- name: Preserve"))+"        run: |\n".length,end=wf.indexOf("      - name: Retain complete original");
ok(start>0&&end>start,"embedded producer bounds");
const embeddedLines=wf.slice(start,end).split("\n").slice(0,-1);ok(embeddedLines.every(l=>l.startsWith("          ")),"all embedded lines have exact ten-space prefix");const embedded=embeddedLines.map(l=>l.slice(10)).join("\n")+"\n";
ok(embedded===producer,"whole embedded producer exact");
const marker="const SELECTED=";ok(decoder.slice(decoder.indexOf(marker))===I.base.decoder.slice(I.base.decoder.indexOf(marker)),"complete decoder executable suffix exact");
const parser="function parseHostedLog(";ok(decoder.slice(decoder.indexOf(parser))===I.base.decoder.slice(I.base.decoder.indexOf(parser)),"complete parser/footer exact");
const limits="const LIMITS=";ok(decoder.match(/^const LIMITS=.+$/m)[0]===I.base.decoder.match(/^const LIMITS=.+$/m)[0],"all decoder limits exact");
function defs(text){const lines=text.match(/[^\n]*(?:\n|$)/g).filter(Boolean),out={};for(let i=0;i<lines.length;i++){const m=lines[i].match(/^(def|class) ([A-Za-z_][A-Za-z_0-9]*)/);if(!m)continue;let end=i+1;while(end<lines.length&&(!lines[end].trim()||/^[ \t]/.test(lines[end])))end++;out[m[2]]=lines.slice(i,end).join("");}return out;}
const bdefs=defs(I.base.producer),adefs=defs(producer),protectedDefs=[];
ok(eq(Object.keys(bdefs),Object.keys(adefs)),"all Python declaration names retained");
for(const name of Object.keys(bdefs)){if(name==="main")continue;ok(bdefs[name]===adefs[name],"whole original Python declaration "+name);protectedDefs.push({name,identity:H.identity(bdefs[name])});}
let main=adefs.main;for(const e of D.files.find(x=>x.role==="producer").edits.filter(x=>x.label.endsWith("prose")||["remove prior episode claim","push ancestry scope","current observation provenance"].includes(x.label))){ok(main.includes(e.after),"main prose included "+e.label);main=main.replace(e.after,e.before);}ok(main===bdefs.main,"whole main exact after only outcome-neutral prose inverses");
const pcan=JSON.parse(producer.match(/^CANONICAL_SOURCES = (\{[\s\S]*?^\})/m)[1]),dcan=JSON.parse(decoder.match(/^const CANONICAL=(.+);$/m)[1]);
ok(Object.keys(dcan).length===38&&eq(Object.keys(pcan),Object.keys(dcan)),"38 source closure paired");
let bytes=0;for(const [path,id] of Object.entries(dcan)){const raw=I.sources[path],computed=H.identity(raw);ok(eq({bytes:computed.size_bytes,sha256:computed.sha256,git_blob:computed.git_blob},id),"complete source hash "+path);ok(pcan[path]===id.git_blob,"producer source pin "+path);const dir=path.slice(0,path.lastIndexOf("/")),r=JSON.parse(I.directories[dir]).find(x=>x.path===path);ok(r?.type==="file"&&r.sha===id.git_blob,"fresh exact source directory binding "+path);bytes+=id.bytes;}
ok(bytes===951323,"complete source byte sum");
const commit=JSON.parse(I.commit);ok(commit.sha===spec.source_commit&&commit.tree.sha===spec.source_tree&&eq(commit.parents.map(p=>p.sha),[spec.source_parent]),"fresh actual commit/tree/ordered parent");
ok(wf.includes("assert spec.get('ready') is True, 'UNFILLED_TEMPLATE_NOT_RUNNABLE'"),"workflow first readiness gate retained");
ok(wf.includes("assert type(spec.get(key)) is int and spec[key] > 0"),"pending artifact integers rejected before producer");
ok(producer.includes('require(type(SPEC.get("schema")) is int and SPEC.get("ready") is True, "UNFILLED_TEMPLATE_NOT_RUNNABLE")'),"producer readiness gate unchanged");
ok(adefs.main.startsWith("def main():\n    validate_spec()\n"),"main readiness precedes source/API/archive operations");
ok(decoder.includes('r.original_job_conclusion==="failure"')&&decoder.includes('scope.original_job==="failure"'),"legacy exact failure-only gates preserved and explicitly pending terminal compatibility");
ok(wf.includes("retention-days: 90")&&wf.includes("timeout-minutes: 15"),"helper time/retention limits preserved");
ok(!producer.includes("rail_boarding_controller_observation")&&!decoder.includes("rail_boarding_controller_observation"),"no bespoke controller extraction/parser");
return{schema:1,kind:"pending_c5526_original_reader_static_preservation_proof",checks,files:summaries,protected_python_declarations:protectedDefs,decoder_preserved_suffix:H.identity(decoder.slice(decoder.indexOf(marker))),parser_footer:H.identity(decoder.slice(decoder.indexOf(parser))),source_count:38,complete_source_bytes:bytes,pending_conclusion_compatibility:"The unchanged two failure-only receipt comparisons require explicit terminal rebinding if the actual source job succeeds; legacy failure-named tags are protocol identifiers, not an asserted current outcome. No runnable or terminal-complete claim.",actions:{decoder_factory:false,original_endpoints:false,native_runtime:false,refs:false},check_labels:labels};
}