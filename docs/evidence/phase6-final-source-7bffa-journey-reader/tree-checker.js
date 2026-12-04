function inspectFixedJourneyReaderTree(input,G){
const require=(ok,msg)=>{if(!ok)throw Error(msg);};
const normal=x=>x.map(({path,mode,type,sha})=>({path,mode,type,sha})).sort((a,b)=>a.path<b.path?-1:a.path>b.path?1:0);
const equal=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
function checkTree(api){
 require(api.truncated===false&&Array.isArray(api.tree),"complete recursive API required");
 const leaves=normal(api.tree.filter(x=>x.type!=="tree")),unique=new Set(api.tree.map(x=>x.path));
 require(unique.size===api.tree.length,"duplicate tree path");
 const encoded=G.treeInfo(leaves);
 require(encoded.root===api.sha,"root re-encoding differs");
 const apiDirs={"":api.sha};for(const d of api.tree.filter(x=>x.type==="tree")){require(d.mode==="040000","directory mode");apiDirs[d.path]=d.sha;}
 require(Object.keys(encoded.directories).length===Object.keys(apiDirs).length,"directory count");
 for(const [path,sha]of Object.entries(apiDirs))require(encoded.directories[path]===sha,"directory re-encoding differs "+path);
 return {leaves,directories:encoded.directories,root:encoded.root};
}
const b=checkTree(input.baseTree),c=checkTree(input.candidateTree),p=input.plan,s=input.spec;
require(input.baseCommit.sha===s.source_commit&&input.baseCommit.tree.sha===b.root,"tested merge binding");
require(equal(input.baseCommit.parents.map(x=>x.sha),[s.base_commit,s.event_head]),"tested merge parents");
require(input.commit.sha===p.candidate_commit&&input.commit.tree.sha===c.root,"helper commit/root");
require(equal(input.commit.parents.map(x=>x.sha),[s.source_commit])&&equal(p.ordered_parents,[s.source_commit]),"sole tested-merge parent");
require(p.base_commit===s.source_commit&&p.base_tree===s.source_tree&&s.source_tree===b.root,"plan base");
require(p.expected_tree===c.root&&equal(c.leaves,normal(p.expected_leaves)),"all planned leaves");
require(Object.keys(c.directories).length===Object.keys(p.expected_directories).length,"plan directories");
for(const [path,sha]of Object.entries(c.directories))require(p.expected_directories[path]===sha,"planned directory "+path);
const bm=new Map(b.leaves.map(x=>[x.path,x])),cm=new Map(c.leaves.map(x=>[x.path,x]));
for(const [path,row]of bm)require(equal(cm.get(path),row),"baseline leaf changed/removed "+path);
const added=c.leaves.filter(x=>!bm.has(x.path));
const expected={path:".github/workflows/phase6-7bffa-journey-originals.yml",mode:"100644",type:"blob",sha:input.workflowIdentity.git_blob};
require(equal(added,[expected])&&equal(normal(p.elements),[expected]),"one exact wrapper addition");
require(b.leaves.length===7500&&c.leaves.length===7501,"expected leaf counts");
const productions=b.leaves.filter(x=>x.path.startsWith("addon/src/main/")),workflows=b.leaves.filter(x=>x.path.startsWith(".github/workflows/"));
require(productions.length===2653&&workflows.length===19,"protected source inventory");
require(Object.keys(input.canonical50).length===50,"canonical count");
for(const [path,sha]of Object.entries(input.canonical50))require(bm.get(path)?.sha===sha&&cm.get(path)?.sha===sha,"canonical source "+path);
const specMatch=input.workflow.match(/TERMINAL_SPEC_JSON: >-\n        ([^\n]+)\n/);
require(specMatch&&equal(JSON.parse(specMatch[1]),s),"exact fixed specification embedding");
const begin=input.workflow.indexOf('          """Inspect one fixed'),end=input.workflow.indexOf("      - name: Retain complete original ZIP",begin);
require(begin>=0&&end>begin,"script literal bounds");
const lines=input.workflow.slice(begin,end).split("\n");require(lines.pop()==="","literal trailing newline");
const embedded=lines.map(x=>{require(x.startsWith("          "),"literal indentation");return x.slice(10);}).join("\n")+"\n";
require(embedded===input.script,"entire embedded script equality");
require(s.ready===true&&s.run_id===47375370702&&s.run_attempt===1&&s.job_id===145188924073&&s.job_conclusion==="failure","fixed original job");
require(s.artifact_id===15872616582&&s.artifact_bytes===14331764&&s.artifact_sha256==="aa9c2036b80fd3abd507ce15cbe2c2950bb5a3603423ca2a2af2530e76c7fe40","fixed original artifact");
require(s.source_commit==="a4ddbb22b94804cec30a58550c6896834d661e34"&&s.event_head==="7bffa218beb0731a061711d7f33fb78bca28f635"&&s.base_commit==="86bfb6838065cc5703cf5fb989d1bc70b76e7c15","fixed source identities");
require(s.helper_branch===p.branch&&input.workflow.includes("branches: ['"+p.branch+"']"),"exact branch trigger");
return{base:{commit:input.baseCommit.sha,tree:b.root,leaves:b.leaves.length,directories:Object.keys(b.directories).length,ordered_merge_parents:input.baseCommit.parents.map(x=>x.sha)},candidate:{commit:input.commit.sha,tree:c.root,ordered_parents:input.commit.parents.map(x=>x.sha),leaves:c.leaves.length,directories:Object.keys(c.directories).length},delta:{preserved:7500,replacements:0,removals:0,additions:added},protected:{production:productions.length,canonical_workflows:workflows.length,canonical_inputs:50,all_baseline_sources_unchanged:true},embedding:{complete_script_exact:true,spec_exact:true,artifact_fixed:true},state:"static_tree_clear_no_launch_or_original_request"};
}
