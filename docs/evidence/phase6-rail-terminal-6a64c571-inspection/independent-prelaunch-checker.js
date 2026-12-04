(function checkFilledReader(get, hashes){
"use strict";
const need=(v,m)=>{if(!v)throw new Error("FILLED_READER_REVIEW_"+m);};
const obj=name=>JSON.parse(get(name));
const canon=v=>JSON.stringify(v,(k,x)=>x&&typeof x==="object"&&!Array.isArray(x)?Object.fromEntries(Object.keys(x).sort().map(k=>[k,x[k]])):x);
const spec=obj("spec"),run=obj("run-api"),jobs=obj("jobs-api").jobs,artifacts=obj("artifact-api").artifacts;
const commit=obj("commit"),parentCommit=obj("parent-commit"),candidate=obj("tree"),parent=obj("parent-tree"),plan=obj("plan");
const workflow=get("workflow"),template=get("template"),script=get("script");
need(spec.ready===true&&spec.schema===1&&spec.repository==="anjo7778/Hunters-and-Gates","SPEC_READY_REPO");
need(run.id===spec.run_id&&run.run_attempt===spec.run_attempt&&run.head_sha===spec.source_commit&&run.head_branch===spec.source_branch&&run.path===spec.source_workflow&&run.event==="push"&&run.status==="completed"&&run.conclusion==="failure","ORIGINAL_RUN");
const matches=jobs.filter(j=>j.id===spec.job_id);need(matches.length===1,"JOB_UNIQUE");const job=matches[0];
need(job.run_id===spec.run_id&&job.name===spec.job_name&&job.status==="completed"&&job.conclusion===spec.job_conclusion&&job.conclusion==="failure","ORIGINAL_JOB");
const step=n=>job.steps.find(s=>s.number===n);
need(step(7)?.conclusion==="failure"&&step(8)?.conclusion==="skipped"&&step(9)?.conclusion==="success"&&step(10)?.conclusion==="success","ORIGINAL_STEPS");
const am=artifacts.filter(a=>a.id===spec.artifact_id);need(am.length===1,"ARTIFACT_UNIQUE");const art=am[0];
need(art.name===spec.artifact_name&&art.size_in_bytes===spec.artifact_bytes&&art.digest==="sha256:"+spec.artifact_sha256&&art.expired===false,"ARTIFACT_FIELDS");
need(art.workflow_run.id===spec.run_id&&art.workflow_run.head_sha===spec.source_commit&&art.workflow_run.head_branch===spec.source_branch,"ARTIFACT_RUN");
need(spec.expected_seed===24&&spec.expected_country_size===1024,"GEOMETRY");
need(parentCommit.sha===spec.source_commit&&parentCommit.tree.sha===spec.source_tree&&parent.sha===spec.source_tree,"SOURCE_TREE");
need(commit.sha==="3cea3e58ac88a1d7fb137f85c657a4258fd7060a"&&commit.tree.sha===candidate.sha&&candidate.sha===plan.expected_tree,"CANDIDATE_TREE");
need(commit.parents.length===1&&commit.parents[0].sha===spec.source_commit&&plan.parent===spec.source_commit&&plan.base_tree===spec.source_tree,"SOLE_PARENT");
need(candidate.truncated===false&&parent.truncated===false,"COMPLETE_RECURSIVE_TREES");
const wl=workflow.split("\n"),tl=template.split("\n");need(wl.length===tl.length,"TEMPLATE_LINES");
const differences=wl.flatMap((l,i)=>l===tl[i]?[]:[i]);need(canon(differences)===canon([2,19]),"ONLY_TWO_TEMPLATE_SPANS");
need(wl[2]==="# Fixed completed original artifact; read-only evidence inspection and unchanged-verifier replay.","STATUS_COMMENT");
need(canon(JSON.parse(wl[19].trim()))===canon(spec),"EMBEDDED_SPEC");
const restored=[...wl];for(const i of differences)restored[i]=tl[i];need(restored.join("\n")===template,"TEMPLATE_EXACT_REVERSAL");
const start=wl.indexOf('          """Inspect one fixed original modern-journey artifact; never native qualification."""');
const end=wl.indexOf("      - name: Retain original text evidence and inspection receipts");
need(start>0&&end>start&&wl.slice(start,end).every(l=>l.startsWith("          ")),"SCRIPT_INDENT");
const embedded=wl.slice(start,end).map(l=>l.slice(10)).join("\n")+"\n";
need(embedded===script&&hashes.identity(embedded).git_blob==="aadfd6bdada2e705376ca3ccf1eb216ee4a155d2","SCRIPT_EXACT");
need(hashes.identity(workflow).git_blob==="5de5785583bdd037352bcf8bf525f314cd5f8437"&&hashes.identity(template).git_blob==="6da24cc6f4c797a1bb6624317077a91f54900f9b","WORKFLOW_IDENTITIES");
const leaves=tree=>tree.tree.filter(x=>x.type!=="tree");
const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
const map=entries=>{const m=new Map();for(const x of entries){need(!m.has(x.path),"DUPLICATE_PATH");m.set(x.path,tuple(x));}return m;};
const cm=map(leaves(candidate)),pm=map(leaves(parent)),em=map(plan.expected_leaves);
need(cm.size===5999&&pm.size===5998&&em.size===5999,"LEAF_COUNTS");
const changes=[],removals=[];let preserved=0;
for(const[p,v]of pm){if(!cm.has(p))removals.push(p);else if(canon(cm.get(p))!==canon(v))changes.push(p);else preserved++;}
const added=[...cm.values()].filter(x=>!pm.has(x.path));
need(preserved===5998&&changes.length===0&&removals.length===0&&added.length===1,"ONLY_ONE_ADDITION");
for(const[p,v]of cm)need(em.has(p)&&canon(em.get(p))===canon(v),"EXACT_PLANNED_FULL_TUPLE_"+p);
need(plan.elements.length===1&&canon(tuple(plan.elements[0]))===canon(added[0]),"EXACT_ELEMENT_PLAN");
need(added[0].path===".github/workflows/phase6-rail-terminal-evidence-reader.yml"&&added[0].mode==="100644"&&added[0].type==="blob"&&added[0].sha===hashes.identity(workflow).git_blob,"ADDED_WORKFLOW");
need(plan.workflow===added[0].path&&plan.branch==="diagnostic/phase6-rail-terminal-evidence-reader-20261204","PLAN_BRANCH");
function reencode(tree){
 const root={children:new Map()},apiDirs=new Map([["",tree.sha]]);
 for(const row of tree.tree)if(row.type==="tree")apiDirs.set(row.path,row.sha);
 for(const row of leaves(tree)){
  const parts=row.path.split("/");need(parts.every(p=>p&&p!=="."&&p!==".."),"TREE_PATH");let node=root;
  for(const part of parts.slice(0,-1)){if(!node.children.has(part))node.children.set(part,{children:new Map()});node=node.children.get(part);need(node.children,"TREE_COLLISION");}
  const name=parts[parts.length-1];need(!node.children.has(name),"TREE_LEAF_COLLISION");node.children.set(name,{leaf:row});
 }
 let dirs=0;
 const compare=(a,b)=>{const aa=hashes.utf8(a.name+(a.type==="tree"?"/":"")),bb=hashes.utf8(b.name+(b.type==="tree"?"/":""));for(let i=0;i<Math.min(aa.length,bb.length);i++)if(aa[i]!==bb[i])return aa[i]-bb[i];return aa.length-bb.length;};
 function hash(node,path){
  const es=[];for(const[name,child]of node.children){if(child.children)es.push({name,type:"tree",mode:"40000",sha:hash(child,path?path+"/"+name:name)});else es.push({name,type:child.leaf.type,mode:child.leaf.mode,sha:child.leaf.sha});}
  es.sort(compare);const body=[];for(const e of es){body.push(...hashes.utf8(e.mode+" "+e.name+"\0"));for(let i=0;i<40;i+=2)body.push(parseInt(e.sha.slice(i,i+2),16));}
  const actual=hashes.sha1([...hashes.utf8("tree "+body.length+"\0"),...body]);need(apiDirs.get(path)===actual,"REENCODED_DIRECTORY_"+path);dirs++;return actual;
 }
 const result=hash(root,"");need(dirs===apiDirs.size,"ALL_DIRECTORY_COUNT");return{root:result,directories:dirs};
}
const encodedParent=reencode(parent),encodedCandidate=reencode(candidate);
return{schema:1,kind:"independent_filled_reader_full_tree_proof",verdict:"CLEAR",
 commit:commit.sha,tree:candidate.sha,ordered_parents:commit.parents.map(p=>p.sha),
 original:{source:spec.source_commit,tree:spec.source_tree,run:spec.run_id,attempt:spec.run_attempt,job:spec.job_id,artifact:spec.artifact_id,artifact_bytes:spec.artifact_bytes,artifact_sha256_from_api:spec.artifact_sha256,native_step:"failure",hosted_strict_step:"skipped",collector_step:"success",upload_step:"success"},
 template_differences_one_based:differences.map(i=>i+1),template_reversal_exact:true,embedded_python:hashes.identity(embedded),
 parent_leaves:pm.size,candidate_leaves:cm.size,preserved,modifications:changes.length,removals:removals.length,additions:added,exact_full_planned_tuples:true,
 reencoded_parent:encodedParent,reencoded_candidate:encodedCandidate,
 all_existing_source_and_workflows_preserved:true,original_zip_bytes_downloaded:false,original_log_requested:false,native_acceptance_granted:false
};
})