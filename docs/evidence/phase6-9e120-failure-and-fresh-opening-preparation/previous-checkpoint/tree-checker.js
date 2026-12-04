(function checkEvidence(get,H){
"use strict";
const need=(v,m)=>{if(!v)throw new Error("EVIDENCE_CHECKPOINT_"+m);};
const read=n=>JSON.parse(get(n)),c=read("commit"),parentCommit=read("parent-commit"),b=read("base-tree"),t=read("tree"),p=read("plan");
const leaf=x=>x.tree.filter(r=>r.type!=="tree"),tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const stable=x=>JSON.stringify(x,(k,v)=>v&&typeof v==="object"&&!Array.isArray(v)?Object.fromEntries(Object.keys(v).sort().map(k=>[k,v[k]])):v);
const map=rows=>{const m=new Map();for(const x of rows){need(!m.has(x.path),"DUPLICATE_PATH");m.set(x.path,tuple(x));}return m;};
need(c.sha==="40269b0bc495097153ccbdf3a19a5235267fd663"&&c.tree.sha==="63d44ccb5fb0a0823747740b01db22f2dca70232"&&t.sha===c.tree.sha,"CANDIDATE");
need(c.parents.length===1&&c.parents[0].sha==="8ae98e6465026fe1d833d483264914bc3ba11687","PARENT");
need(parentCommit.sha===c.parents[0].sha&&parentCommit.tree.sha===b.sha&&b.sha==="66c2dee23ea6bcd310774027c9ec1d9627735dd7","BASE");
need(b.truncated===false&&t.truncated===false,"FULL_TREES");
need(p.parent===parentCommit.sha&&p.base_tree===b.sha&&p.expected_tree===t.sha&&p.candidate_commit===c.sha,"PLAN");
const bm=map(leaf(b)),tm=map(leaf(t)),pm=map(p.expected_leaves),em=map(p.elements);
need(bm.size===7296&&tm.size===7376&&pm.size===7376&&em.size===80,"COUNTS");
for(const[path,row]of bm)need(tm.has(path)&&stable(tm.get(path))===stable(row),"PRESERVED_"+path);
for(const[path,row]of tm)need(pm.has(path)&&stable(pm.get(path))===stable(row),"PLANNED_"+path);
const added=[...tm.values()].filter(x=>!bm.has(x.path));need(added.length===80,"ADDITION_COUNT");
for(const x of added)need(x.path.startsWith("docs/evidence/")&&x.mode==="100644"&&x.type==="blob"&&stable(em.get(x.path))===stable(x),"ADDITIVE_DOC_"+x.path);
const known50=read("source-plan").elements.filter(x=>x.path.startsWith("docs/evidence/"));need(known50.length===50,"SOURCE50_COUNT");
for(const x of known50)need(stable(tm.get(x.path))===stable(tuple(x)),"SOURCE50_EXACT_"+x.path);
const draft=read("deferred-plan");need(draft.ready===false&&Object.values(draft.future).every(v=>v===null),"DEFERRED_PENDING");
need(H.identity(get("deferred-plan")).git_blob==="9b57f5c93885a3e651ef3a9d83dad86b83b9d06d","EXACT_DEFERRED");
const spec=read("reader-spec");need(spec.ready===false&&spec.source_commit==="9e12006541ef97a888b330ed24735e2aef48b819"&&spec.source_tree==="a63480f356db4746d90423724b29e82e8c55391c","UNFILLED_SOURCE");
for(const k of ["job_conclusion","artifact_id","artifact_bytes","artifact_sha256"])need(spec[k]===null,"TERMINAL_FIELD_PENDING_"+k);
const source=read("actual-source-tree"),closure=read("source-closure");need(source.sha===spec.source_tree&&source.truncated===false&&closure.source===spec.source_commit&&closure.tree===spec.source_tree&&closure.files.length===56,"CLOSURE_SOURCE");
const sm=new Map(source.tree.map(x=>[x.path,x]));for(const x of closure.files){const y=sm.get(x.path);need(y&&y.type==="blob"&&y.mode===x.mode&&y.sha===x.git_blob&&y.size===x.bytes,"CLOSURE_TUPLE_"+x.path);}
need(H.identity(get("README")).git_blob==="c7bb94790fe559bae7e62ec786d67b987e733c17","README_HASH");
need(H.identity(get("tree-hasher")).git_blob==="8c86df6b5d6e8011f45aa42553b5dc637c0d1539","HASHER_ID");
const hash=eval(get("tree-hasher")),baseHash=hash(leaf(b),H,b),candidateHash=hash(leaf(t),H,t);
return{schema:1,kind:"independent_evidence_checkpoint_full_tree_proof",verdict:"CLEAR",commit:c.sha,tree:t.sha,ordered_parents:c.parents.map(x=>x.sha),plan:H.identity(get("plan")),base_leaves:bm.size,candidate_leaves:tm.size,preserved_leaves:bm.size,additive_docs:added.length,replacements:0,removals:0,all_path_mode_type_blob_tuples_match_plan:true,all_existing_source_workflows_evidence_unchanged:true,source50_exact:true,deferred_ready:false,reader_ready:false,reader_terminal_fields_null:true,actual_source_closure_entries_checked:56,reencoded_parent:baseHash,reencoded_candidate:candidateHash,originals_requested:false,refs_changed:false,native_or_jvm_execution:false};
})