(function checkMismatchReaderSources(input,H){
"use strict";
const need=(c,m)=>{if(!c)throw Error(m);};
const names=["producer","workflow","spec","decoder"];
const expected={
 producer:["4eb4e5953b28ee3950d6ca46144bd11deda79bb0","568b1c21637ca3ea319f492e4f6cd3403ff7ac39"],
 workflow:["fdf0f09ff6f18c97a7c95e7fe2303751783929f3","e1f70bca8dbd435f8db22729e6c159658930eabd"],
 spec:["65c712d6b28540b336aa4b2a4f6e1d3f0d895243","730f621834e2a8598a5a1f21b373c7aa0f91708d"],
 decoder:["cbf2ada6ee726c450eb66020968152fff3a6beab","8cffe282713c9d5134b673eb6bb47999718e2ae9"]
};
const deriv=JSON.parse(input.derivation);need(deriv.files.length===4,"four derivation files");
function indexed(a,b,es){
 let f=a;for(const e of es){need(f.slice(e.index,e.index+e.before.length)===e.before,"indexed old span");f=f.slice(0,e.index)+e.after+f.slice(e.index+e.before.length);}need(f===b,"indexed forward");
 let r=b;for(const e of [...es].reverse()){need(r.slice(e.index,e.index+e.after.length)===e.after,"indexed new span");r=r.slice(0,e.index)+e.before+r.slice(e.index+e.after.length);}need(r===a,"indexed reverse");
}
const filePatches=input.patch.split(/(?=^diff --git )/m).filter(x=>x.startsWith("diff --git "));
need(filePatches.length===4,"four patch files");
function patch(source,part,back){
 const src=source.split("\n");need(src.pop()==="","source final newline");const lines=part.split("\n"),out=[];let pos=0,hunks=0;
 for(let i=0;i<lines.length;i++){
  const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@/.exec(lines[i]);if(!m)continue;
  const oldCount=+(back?m[4]:m[2]),newCount=+(back?m[2]:m[4]);
  const oldStart=+(back?m[3]:m[1])-(oldCount===0?0:1),newStart=+(back?m[1]:m[3])-(newCount===0?0:1);
  need(oldStart>=pos,"hunk ordering");out.push(...src.slice(pos,oldStart));pos=oldStart;need(out.length===newStart,"hunk target start");let removed=0,added=0;
  while(i+1<lines.length&&!lines[i+1].startsWith("@@")&&/^[ +\-]/.test(lines[i+1])){
   const row=lines[++i],k=back?(row[0]==="+"?"-":row[0]==="-"?"+":" "):row[0],text=row.slice(1);
   if(k!=="+"){need(src[pos]===text,"hunk original exact");pos++;removed++;}
   if(k!=="-"){out.push(text);added++;}
  }
  need(removed===oldCount&&added===newCount,"hunk counts");hunks++;
 }
 out.push(...src.slice(pos));return{value:out.join("\n")+"\n",hunks};
}
const proofs=[];
for(let i=0;i<names.length;i++){
 const name=names[i],f=input.files[name],d=deriv.files[i];
 need(d.name===name&&H.blob(f.before)===expected[name][0]&&H.blob(f.after)===expected[name][1],"full input identities");
 need(d.baseline.git_blob===expected[name][0]&&d.candidate.git_blob===expected[name][1],"derivation identities");
 indexed(f.before,f.after,d.edits);
 const forward=patch(f.before,filePatches[i],false),reverse=patch(f.after,filePatches[i],true);
 need(forward.value===f.after&&reverse.value===f.before&&forward.hunks===reverse.hunks,"unified full reconstruction");
 proofs.push({name,baseline:H.identity(f.before),candidate:H.identity(f.after),indexed_edits:d.edits.length,indexed_forward:true,indexed_reverse:true,unified_hunks:forward.hunks,unified_forward:true,unified_reverse:true});
}
function pydefs(s){const matches=[...s.matchAll(/^def ([A-Za-z_]\w*)\(/gm)];return Object.fromEntries(matches.map(m=>{const t=s.slice(m.index),next=t.slice(1).search(/\n\S/);return[m[1],next<0?t:t.slice(0,next+1)];}));}
const p=input.files.producer,b=pydefs(p.before),a=pydefs(p.after),protectedPy=[];
for(const name of Object.keys(b).filter(x=>x!=="main")){need(a[name]===b[name],"inherited Python "+name);protectedPy.push({name,...H.identity(a[name])});}
need(protectedPy.length===16,"sixteen Python definitions");
const ns=p.before.indexOf("class NoRedirect"),ne=p.before.indexOf("\ndef api",ns),no=p.before.slice(ns,ne);
need(p.after.includes(no),"NoRedirect exact");
const spec=JSON.parse(input.files.spec.after);need(spec.ready===false&&spec.historical_archive_recovered===false,"pending fixed spec");
const indentation=s=>s.split("\n").filter((_,i,all)=>i<all.length-1||all[i]!=="").map(x=>"          "+x).join("\n")+"\n";
need(input.files.workflow.after.includes(indentation(p.after))&&input.files.workflow.after.includes(JSON.stringify(spec)),"whole embedded producer and spec");
const decoder=input.files.decoder,ds=decoder.after.split("\n").find(x=>x.startsWith("const FIXED_SPEC="));
need(JSON.stringify(JSON.parse(ds.slice("const FIXED_SPEC=".length,-1)))===JSON.stringify(spec),"decoder fixed spec");
const protectedJs=[];
for(const name of ["need","obj","keys","int","same","checkId","rawFrame","validateExpected"]){
 const start=decoder.before.indexOf("function "+name+"("),end=decoder.before.indexOf("\nfunction ",start+1),block=decoder.before.slice(start,end);
 need(start>=0&&end>start&&decoder.after.includes(block),"unchanged JS "+name);protectedJs.push({name,...H.identity(block)});
}
const begin="function parseHostedLog(log,expected){",end=' return {schema:1,kind:';
const bs=decoder.before.indexOf(begin),as=decoder.after.indexOf(begin),prefix=decoder.before.slice(bs,decoder.before.indexOf(end,bs));
need(prefix===decoder.after.slice(as,decoder.after.indexOf(end,as)),"whole framing control prefix");
new Function("return ("+decoder.after+")"); // Source syntax only, no factory call.
return{schema:1,kind:"complete_mismatch_reader_author_preservation",files:proofs,protected_python_functions:protectedPy,no_redirect:H.identity(no),protected_javascript_blocks:protectedJs,framing_prefix:H.identity(prefix),workflow_embedding_exact:true,decoder_spec_exact:true,javascript_syntax_only:true,factory_called:false,original_requests:0,runtime_execution:false,scope:"Exact immutable source, full forward/reverse and source-syntax checks only. No hosted/synthetic log accepted or original acquired."};
})