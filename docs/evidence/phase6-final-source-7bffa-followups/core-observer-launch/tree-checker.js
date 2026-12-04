function auditNpcTargetTree(input, sha1, utf8){
  const must=(ok,msg)=>{if(!ok)throw new Error(msg);};
  const cmp=(a,b)=>{const aa=utf8(a),bb=utf8(b);for(let i=0;i<Math.min(aa.length,bb.length);i++)if(aa[i]!==bb[i])return aa[i]-bb[i];return aa.length-bb.length;};
  const tuple=x=>({path:x.path,mode:x.mode,type:x.type,sha:x.sha});
  const eq=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
  const normal=x=>x.map(tuple).sort((a,b)=>cmp(a.path,b.path));
  function inspect(api){
    must(api.truncated===false,"truncated API tree");
    must(/^[0-9a-f]{40}$/.test(api.sha),"root SHA");
    const entries=new Map(), children=new Map([["",[]]]), dirs=new Map([["",api.sha]]);
    for(const x of api.tree){
      must(typeof x.path==="string"&&x.path!==""&&!x.path.startsWith("/")&&!x.path.includes("\0")&&!x.path.split("/").some(z=>z==="."||z===".."||z===""),"unsafe tree path");
      must(!entries.has(x.path),"duplicate path");must(/^[0-9a-f]{40}$/.test(x.sha),"entry SHA");
      must((x.type==="tree"&&x.mode==="040000")||(x.type==="blob"&&["100644","100755","120000"].includes(x.mode))||(x.type==="commit"&&x.mode==="160000"),"entry mode/type");
      entries.set(x.path,x);if(x.type==="tree"){dirs.set(x.path,x.sha);children.set(x.path,[]);}
    }
    for(const x of api.tree){const at=x.path.lastIndexOf("/"),parent=at<0?"":x.path.slice(0,at);must(children.has(parent),"missing parent directory");children.get(parent).push(x);}
    const hashes=new Map();
    const ordered=[...dirs.keys()].sort((a,b)=>b.split("/").length-a.split("/").length||cmp(a,b));
    // Explicitly place the repository root last; one-segment directories otherwise tie it.
    ordered.splice(ordered.indexOf(""),1);ordered.push("");
    for(const path of ordered){
      const list=children.get(path).slice().sort((a,b)=>cmp(a.path.slice(a.path.lastIndexOf("/")+1)+(a.type==="tree"?"/":""),b.path.slice(b.path.lastIndexOf("/")+1)+(b.type==="tree"?"/":"")));
      const parts=[];let length=0;
      for(const x of list){
        const name=x.path.slice(x.path.lastIndexOf("/")+1),sha=x.type==="tree"?hashes.get(x.path):x.sha;
        must(typeof sha==="string","child not yet reconstructed");
        const nameBytes=utf8((x.type==="tree"?"40000":x.mode)+" "+name+"\0"),raw=new Uint8Array(20);
        for(let i=0;i<20;i++)raw[i]=parseInt(sha.slice(i*2,i*2+2),16);
        parts.push(nameBytes,raw);length+=nameBytes.length+20;
      }
      const header=utf8("tree "+length+"\0"),all=new Uint8Array(header.length+length);all.set(header);let n=header.length;for(const part of parts){all.set(part,n);n+=part.length;}
      const hash=sha1(all);must(hash===dirs.get(path),"directory hash mismatch "+path);hashes.set(path,hash);
    }
    return {entries,dirs,hashes,leaves:normal(api.tree.filter(x=>x.type!=="tree"))};
  }
  const base=inspect(input.baseTree),actual=inspect(input.candidateTree),plan=input.plan;
  must(input.baseCommit.sha===plan.base_commit&&input.baseCommit.tree.sha===input.baseTree.sha,"base commit/tree");
  must(input.commit.sha===plan.candidate_commit&&input.commit.tree.sha===input.candidateTree.sha,"candidate commit/tree");
  must(eq(input.commit.parents.map(x=>x.sha),plan.ordered_parents),"ordered parents");
  must(eq(plan.ordered_parents,[plan.base_commit]),"sole baseline parent");
  must(plan.base_tree===input.baseTree.sha&&plan.expected_tree===input.candidateTree.sha,"plan roots");
  must(eq(actual.leaves,normal(plan.expected_leaves)),"all planned tuples");
  must(actual.dirs.size===Object.keys(plan.expected_directories).length,"plan directory count");
  for(const [path,sha] of actual.hashes)must(plan.expected_directories[path]===sha,"plan directory mismatch "+path);
  const old=new Map(base.leaves.map(x=>[x.path,x])),now=new Map(actual.leaves.map(x=>[x.path,x]));
  const additions=[],replacements=[],removals=[];let preserved=0;
  for(const [path,x] of old){if(!now.has(path))removals.push(x);else if(eq(x,now.get(path)))preserved++;else replacements.push(now.get(path));}
  for(const [path,x] of now)if(!old.has(path))additions.push(x);
  must(removals.length===0,"leaf removal");must(eq(normal([...additions,...replacements]),normal(plan.elements)),"exact delta plan");
  must(additions.length===2&&replacements.length===5,"delta counts");
  const source=normal(input.sourceMap);must(source.length===6,"source count");
  const wrapperPath=".github/workflows/phase6-npc-target-observation.yml";
  must(eq(normal(plan.elements),normal([...source,{path:wrapperPath,mode:"100644",type:"blob",sha:input.workflowBlob}])),"source and wrapper only");
  const prod=base.leaves.filter(x=>x.path.startsWith("addon/src/main/"));
  const workflows=base.leaves.filter(x=>x.path.startsWith(".github/workflows/"));
  const clients=base.leaves.filter(x=>x.path.startsWith("addon/src/clientTest/"));
  for(const list of [prod,workflows,clients])for(const x of list)must(eq(x,now.get(x.path)),"protected leaf changed "+x.path);
  must(prod.length===2653&&workflows.length===19,"protected counts");
  const canonical=Object.entries(input.canonical);must(canonical.length===50,"canonical count");
  for(const [path,sha]of canonical)must(old.get(path)?.sha===sha&&now.get(path)?.sha===sha,"canonical mismatch "+path);
  const specRegex=/SPEC = json\.loads\(r'''(.*?)'''\)/g;
  const before=[...input.pendingWorkflow.matchAll(specRegex)],after=[...input.filledWorkflow.matchAll(specRegex)];
  must(before.length===1&&after.length===1,"single workflow spec");
  must(input.filledWorkflow.replace(after[0][0],before[0][0])===input.pendingWorkflow,"whole workflow reversal");
  const beforeSpec=JSON.parse(before[0][1]),filled=JSON.parse(after[0][1]);
  must(beforeSpec.ready===false&&beforeSpec.reviewed_observer_sources===null,"pending source binding");
  must(filled.ready===true&&Object.keys(filled).sort().join(",")==="ready,reviewed_observer_sources","filled source binding keys");
  const f=filled.reviewed_observer_sources;must(Object.keys(f).length===6,"filled source count");
  for(const source of input.manifest.files){
    const got=f[source.path];must(got&&got.git_blob===source.git_blob&&got.bytes===source.size_bytes&&got.sha256===source.sha256,"filled source identity "+source.path);
    must(now.get(source.path)?.sha===source.git_blob,"source tree leaf "+source.path);
  }
  return {
    base:{commit:input.baseCommit.sha,tree:input.baseTree.sha,leaves:base.leaves.length,directories_reconstructed:base.dirs.size},
    candidate:{commit:input.commit.sha,tree:input.candidateTree.sha,ordered_parents:input.commit.parents.map(x=>x.sha),leaves:actual.leaves.length,directories_reconstructed:actual.dirs.size},
    delta:{preserved,additions:normal(additions),replacements:normal(replacements),removals},
    preservation:{production_leaves:prod.length,canonical_workflows:workflows.length,client_test_leaves:clients.length,canonical_source_import_asset_files:canonical.length,all_true:true},
    filled_workflow:{git_blob:input.workflowBlob,ready:true,reviewed_sources:6,whole_pending_workflow_reproduced_by_spec_reversal:true},
    journey:now.get("addon/src/clientTest/java/com/huntersandgates/test/client/RenderedModernTransitJourneys.java")
  };
}
