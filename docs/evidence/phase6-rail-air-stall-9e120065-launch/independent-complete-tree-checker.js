(function reviewCombined(get,H){
"use strict";
const need=(x,m)=>{if(!x)throw new Error("COMBINED_REVIEW_"+m);};
const read=n=>JSON.parse(get(n));
const c=read("commit"),bc=read("base-commit"),t=read("tree"),b=read("base-tree"),p=read("plan");
const BASE="6a64c571c609a5d9c7c17ddfe90481d7fe7f669d",BT="0cedcdf4c9ab3ebf23e0984ba834586d1c69733f";
const COMMIT="9e12006541ef97a888b330ed24735e2aef48b819",TREE="a63480f356db4746d90423724b29e82e8c55391c";
const stable=v=>JSON.stringify(v,(k,x)=>x&&typeof x==="object"&&!Array.isArray(x)?Object.fromEntries(Object.keys(x).sort().map(k=>[k,x[k]])):x);
const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const leaves=x=>x.tree.filter(v=>v.type!=="tree");
function map(rows){const m=new Map();for(const x of rows){need(!m.has(x.path),"DUPLICATE_"+x.path);m.set(x.path,tuple(x));}return m;}
need(c.sha===COMMIT&&c.tree.sha===TREE&&t.sha===TREE,"CANDIDATE_IDENTITIES");
need(c.parents.length===1&&c.parents[0].sha===BASE,"ORDERED_SOLE_PARENT");
need(bc.sha===BASE&&bc.tree.sha===BT&&b.sha===BT,"BASE_IDENTITIES");
need(t.truncated===false&&b.truncated===false,"COMPLETE_TREES");
need(p.parent===BASE&&p.base_tree===BT&&p.expected_tree===TREE&&p.candidate_commit===COMMIT,"PLAN_IDENTITIES");
need(p.branch==="diagnostic/phase6-rail-air-stall-observation-20261204"&&p.workflow===".github/workflows/phase6-rail-air-stall-observation.yml","PLAN_BRANCH");
const bm=map(leaves(b)),tm=map(leaves(t)),pm=map(p.expected_leaves),em=map(p.elements);
need(bm.size===5998&&tm.size===6050&&pm.size===6050&&em.size===55,"COUNTS");
const modified=[],removed=[],added=[],preserved=[];
for(const[path,row]of bm){if(!tm.has(path))removed.push(row);else if(stable(tm.get(path))!==stable(row))modified.push({before:row,after:tm.get(path)});else preserved.push(row);}
for(const[path,row]of tm){if(!bm.has(path))added.push(row);need(pm.has(path)&&stable(pm.get(path))===stable(row),"FULL_PLAN_TUPLE_"+path);}
need(preserved.length===5995&&modified.length===3&&added.length===52&&removed.length===0,"EXACT_DELTA");
const am=map([...modified.map(x=>x.after),...added]);need(am.size===em.size,"ELEMENT_COUNT");
for(const[path,row]of am)need(em.has(path)&&stable(em.get(path))===stable(row),"DELTA_PLAN_"+path);
const root="addon/src/clientTest/java/com/huntersandgates/test/client/";
const exact=[
[root+"RailPassengerProtocolObservation.java","64368730f1ec37761289e5f31a929b47c9d0b919","RailPassengerProtocolObservation.java"],
[root+"RenderedModernWorldSmoke.java","5f88e379828f77953f1d3787cb11d54bd2a48624","RenderedModernWorldSmoke.java"],
[root+"ModernRuntimeCostProbe.java","78ad3bb6f6a9e92e3b9c4bb223ec84417d988ac0","ModernRuntimeCostProbe.java"],
[root+"ModernSlowTickObservation.java","92ed8dc275135acd6e50191d166c07599bd49efe","ModernSlowTickObservation.java"],
[".github/workflows/phase6-rail-air-stall-observation.yml","2f2034e707a38991158fd48447658462c61ba834","workflow"]];
const allowed=new Map();
for(const[path,sha,key]of exact){const row={path,mode:"100644",type:"blob",sha};allowed.set(path,row);need(am.has(path)&&stable(am.get(path))===stable(row),"FROZEN_SOURCE_"+path);need(H.identity(get(key)).git_blob===sha,"EXACT_SOURCE_BYTES_"+path);}
const docs=[];for(const[path,row]of am)if(!allowed.has(path)){need(!bm.has(path)&&path.startsWith("docs/evidence/")&&row.mode==="100644"&&row.type==="blob","ONLY_NEW_DOCS_"+path);docs.push(row);}
need(docs.length===50,"EVIDENCE_COUNT");
const production=[...bm.values()].filter(x=>x.path.startsWith("addon/src/main/"));
const workflows=[...bm.values()].filter(x=>x.path.startsWith(".github/workflows/")&&x.type==="blob");
need(production.length===2653&&workflows.length===22,"BASE_SCOPE_COUNTS");
for(const row of [...production,...workflows])need(stable(tm.get(row.path))===stable(row),"PRESERVED_SCOPE_"+row.path);
need([...tm.values()].filter(x=>x.path.startsWith(".github/workflows/")&&x.type==="blob").length===23,"FINAL_WORKFLOW_COUNT");
const world=get("RenderedModernWorldSmoke.java"),probe=get("ModernRuntimeCostProbe.java"),helper=get("ModernSlowTickObservation.java"),wrapper=get("workflow");
need(world.includes('if("passed".equals(status)||"failed".equals(status))ModernRuntimeCostProbe.finishSlowTickObservation();\n        evidence.put("runtime_cost",ModernRuntimeCostProbe.snapshot());'),"TERMINAL_CLEANUP_CALL");
need(probe.includes("public static void finishSlowTickObservation() { ModernSlowTickObservation.finish(); }"),"PUBLIC_ACCESSOR");
need(helper.includes("public static void finish() {")&&!helper.includes(".join("),"FINISH_NO_JOIN");
need(wrapper.includes("-Dhuntersgates.railProtocolObservation=true -Dhuntersgates.modernSlowTickObservation=true"),"BOTH_DIAGNOSTIC_PROPERTIES");
function reencode(tree){
 const root={children:new Map()},dirs=new Map([["",tree.sha]]);
 for(const row of tree.tree)if(row.type==="tree"){need(!dirs.has(row.path),"DUPLICATE_DIRECTORY");dirs.set(row.path,row.sha);}
 for(const row of leaves(tree)){need(/^[0-9a-f]{40}$/.test(row.sha),"VALID_LEAF_SHA");const parts=row.path.split("/");need(parts.every(x=>x&&x!=="."&&x!==".."),"VALID_TREE_PATH");let node=root;for(const part of parts.slice(0,-1)){if(!node.children.has(part))node.children.set(part,{children:new Map()});node=node.children.get(part);need(node.children,"TREE_PATH_COLLISION");}const name=parts[parts.length-1];need(!node.children.has(name),"TREE_LEAF_COLLISION");node.children.set(name,{leaf:row});}
 let count=0;
 const cmp=(a,b)=>{const aa=H.utf8(a.name+(a.type==="tree"?"/":"")),bb=H.utf8(b.name+(b.type==="tree"?"/":""));for(let i=0;i<Math.min(aa.length,bb.length);i++)if(aa[i]!==bb[i])return aa[i]-bb[i];return aa.length-bb.length;};
 function hash(node,path){const es=[];for(const[name,child]of node.children){if(child.children)es.push({name,type:"tree",mode:"40000",sha:hash(child,path?path+"/"+name:name)});else es.push({name,type:child.leaf.type,mode:child.leaf.mode,sha:child.leaf.sha});}es.sort(cmp);const body=[];for(const e of es){body.push(...H.utf8(e.mode+" "+e.name+"\0"));for(let i=0;i<40;i+=2)body.push(parseInt(e.sha.slice(i,i+2),16));}const sha=H.sha1([...H.utf8("tree "+body.length+"\0"),...body]);need(dirs.get(path)===sha,"DIRECTORY_HASH_"+path);count++;return sha;}
 const sha=hash(root,"");need(count===dirs.size,"ALL_DIRECTORIES");return{sha,directories:count};
}
return{schema:1,kind:"independent_combined_diagnostic_tree_proof",verdict:"CLEAR",commit:c.sha,tree:t.sha,ordered_parents:c.parents.map(x=>x.sha),plan:H.identity(get("plan")),parent_leaves:bm.size,candidate_leaves:tm.size,preserved_leaves:preserved.length,modifications:modified,source_workflow_additions:added.filter(x=>allowed.has(x.path)),evidence_additions:docs.length,removals:0,exact_planned_tuples:true,exact_delta_elements:am.size,unchanged_production_leaves:production.length,unchanged_existing_workflows:workflows.length,candidate_workflows:23,reencoded_parent:reencode(b),reencoded_candidate:reencode(t),public_cleanup_accessor_resolves:true,terminal_only_cleanup:true,source_blobs_independently_rehashed:exact.map(([path,sha,key])=>({path,...H.identity(get(key))})),new_original_requests:false,no_refs_mutated:true,no_jvm_or_native_execution:true};
})