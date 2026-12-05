function checkModernPassivePackage(input,H) {
  const checks=[], bad=[];
  const check=(ok,label)=>{checks.push({label,pass:!!ok});if(!ok)bad.push(label);};
  const assert=(ok,label)=>{check(ok,label);if(!ok)throw Error(label);};
  const equalId=(actual,expected,label)=>{for(const k of ["size_bytes","sha256","git_blob"])assert(actual[k]===expected[k],label+" "+k);};
  const lines=t=>t===""?[]:t.endsWith("\n")?t.slice(0,-1).split("\n"):(()=>{throw Error("missing final LF");})();
  function apply(text,block,reverse){
    const src=lines(text), out=[];let cursor=0,pos=block.indexOf("\n@@ ")+1,hunks=0;
    if(pos===0)throw Error("no hunks");
    const rows=block.slice(pos).split("\n");let i=0;
    while(i<rows.length&&rows[i]!==""){
      const h=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(rows[i++]);
      if(!h)throw Error("bad hunk header");
      const oldStart=+h[reverse?3:1],oldCount=+h[reverse?4:2],newCount=+h[reverse?2:4];
      const expected=oldCount?oldStart-1:oldStart;
      if(expected<cursor||expected>src.length)throw Error("out-of-order hunk");
      out.push(...src.slice(cursor,expected));cursor=expected;
      let seenOld=0,seenNew=0;
      while(i<rows.length&&!rows[i].startsWith("@@ ")&&rows[i]!==""){
        let sign=rows[i][0],v=rows[i++].slice(1);if(reverse)sign=sign==="+"?"-":sign==="-"?"+":sign;
        if(sign!=="+"&&sign!=="-"&&sign!==" ")throw Error("invalid hunk row");
        if(sign!=="+"){if(src[cursor++]!==v)throw Error("literal hunk mismatch");seenOld++;}
        if(sign!=="-"){out.push(v);seenNew++;}
      }
      if(seenOld!==oldCount||seenNew!==newCount)throw Error("hunk counts");
      hunks++;
    }
    while(i<rows.length){if(rows[i++]!=="")throw Error("trailing rows");}
    out.push(...src.slice(cursor));return {text:out.length?out.join("\n")+"\n":"",hunks};
  }
  function lex(t){
    const stack=[];let mode="code";
    for(let i=0;i<t.length;i++){const c=t[i],n=t[i+1];
      if(mode==="line"){if(c==="\n")mode="code";continue;}
      if(mode==="block"){if(c==="*"&&n==="/"){mode="code";i++;}continue;}
      if(mode==="text"){if(t.slice(i,i+3)==='"""'){mode="code";i+=2;}continue;}
      if(mode==="string"||mode==="char"){if(c==="\\"){i++;continue;}if(c===(mode==="string"?'"':"'"))mode="code";continue;}
      if(c==="/"&&n==="/"){mode="line";i++;continue;}if(c==="/"&&n==="*"){mode="block";i++;continue;}
      if(t.slice(i,i+3)==='"""'){mode="text";i+=2;continue;}if(c==='"'){mode="string";continue;}if(c==="'"){mode="char";continue;}
      if("({[".includes(c))stack.push(c);else if(")}]".includes(c)){const p=stack.pop();if(p!=="({["[")}]".indexOf(c)])return false;}
    }return stack.length===0&&(mode==="code"||mode==="line");
  }
  assert(input.records.length===12,"12 source files");
  const blocks=input.patch.split(/(?=^diff --git )/m).filter(Boolean);
  assert(blocks.length===12,"12 patch blocks");
  let spanCount=0,hunkCount=0;
  const outputs=[];
  input.records.forEach((r,i)=>{
    const t=input.texts[i];assert(t.path===r.path,"path "+i);
    equalId(H.identity(t.before),r.baseline,r.path+" baseline");
    equalId(H.identity(t.after),r.candidate,r.path+" candidate");
    let f=t.before;for(const [j,e]of r.edits.entries()){
      assert(Number.isInteger(e.index)&&e.index>=0&&e.index<=f.length,r.path+" span index "+j);
      assert(f.slice(e.index,e.index+e.before.length)===e.before,r.path+" forward literal "+j);
      f=f.slice(0,e.index)+e.after+f.slice(e.index+e.before.length);spanCount++;
    }assert(f===t.after,r.path+" complete indexed forward");
    let rev=t.after;for(const [j,e]of r.edits.slice().reverse().entries()){
      assert(rev.slice(e.index,e.index+e.after.length)===e.after,r.path+" reverse literal "+j);
      rev=rev.slice(0,e.index)+e.before+rev.slice(e.index+e.after.length);
    }assert(rev===t.before,r.path+" complete indexed reverse");
    assert(blocks[i].startsWith("diff --git a/"+r.path+" b/"+r.path+"\n"),r.path+" patch path");
    const a=apply(t.before,blocks[i],false),b=apply(t.after,blocks[i],true);
    assert(a.text===t.after,r.path+" unified forward");assert(b.text===t.before,r.path+" unified reverse");
    assert(a.hunks===b.hunks,r.path+" symmetric hunk count");hunkCount+=a.hunks;
    if(r.path.endsWith(".java"))assert(lex(t.after),r.path+" lexical delimiters only");
    if(i<2){
      const annotation=/@[A-Za-z0-9_]*(?:GameTest|GameTests)[A-Za-z0-9_]*(?:\([^]*?\))?/g;
      assert(JSON.stringify(t.before.match(annotation))===JSON.stringify(t.after.match(annotation)),r.path+" GameTest annotations exact");
    }
    outputs.push({path:r.path,baseline:r.baseline,candidate:r.candidate,indexed_spans:r.edits.length,unified_hunks:a.hunks});
  });
  assert(spanCount===22,"22 indexed spans");assert(hunkCount===17,"17 unified hunks");
  const fixture=input.texts[1].after;
  assert(fixture.includes('if(!NativeAsyncReadinessObservation.signalOperand(asyncObservation[0],true,level.isPositionEntityTicking(vehicle))\n')&&fixture.includes('||!NativeAsyncReadinessObservation.signalOperand(asyncObservation[0],false,level.areEntitiesLoaded(position.toLong())))'),"signal original two-operand short-circuit call expressions");
  const wrapper=input.workflow;assert(wrapper.endsWith(input.candidateJob),"whole candidate job suffix");
  let job=input.candidateJob;
  for(const e of input.workflowEdits.slice().reverse()){assert(job.slice(e.index,e.index+e.after.length)===e.after,"workflow reverse literal");job=job.slice(0,e.index)+e.before+job.slice(e.index+e.after.length);}
  assert(job===input.canonicalJob,"whole original 7059-byte job reconstruction");
  assert(H.utf8(input.canonicalJob).length===7059,"canonical job byte count");
  assert((input.canonicalJob.match(/^      - /gm)||[]).length===10,"all ten original declared steps");
  assert(input.workflowEdits.length===2,"two runtime property edits only");
  return {schema:1,kind:"modern_passive_source_and_complete_workflow_preservation_proof",pass:bad.length===0,checks:checks.length,indexed_spans:spanCount,unified_hunks:hunkCount,source_files:outputs,patch:H.identity(input.patch),workflow:H.identity(input.workflow),canonical_job:H.identity(input.canonicalJob),results:checks,scope:"Pure text/hash/reconstruction and lexical delimiters only. Not Java compilation, Mixin application, native execution, current inventory/result acceptance, or causal validation."};
}
