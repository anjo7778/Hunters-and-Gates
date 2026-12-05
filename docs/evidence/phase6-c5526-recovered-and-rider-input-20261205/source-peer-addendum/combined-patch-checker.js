(function(input,H){
 const expected={"combined_delta":{"size_bytes":35250,"sha256":"1b0bb03b448775c35edaf16b171f3c7907aaa1eff26adb4147927c1fa85ef572","git_blob":"4a74074f16ec7b932d95d4f996eadfa71173ae06"},"unified":{"size_bytes":25469,"sha256":"e0c3770f5d7e9102e416c8c8da7917676eee540ddcd34252353749e4cbf9f8bc","git_blob":"17b715b18f5e2eaa7854139d120dfca1350ebbb5"},"baseline_helper":{"size_bytes":22325,"sha256":"fc0e2287304eb44852cd5c8aee30912881e29e8001cb75bee0227d5ed4687f52","git_blob":"2df0418a150d7c4fb1a154fd1a015adc22fca466"},"baseline_transit":{"size_bytes":163071,"sha256":"3919c5861bfc8205a6bc6c3210eaece908e7470eb140f88a11c49d4e112f9f7e","git_blob":"48c24b1671b01ea92fdc3a420f92bc0c83766e48"},"candidate_helper":{"size_bytes":31775,"sha256":"a016d74a09f5e541f18662be8fa711fcc802e31511873f4651ea7c851dc145e0","git_blob":"5ec8fcef1238577d08e899420fa7e8dca94e80b6"},"candidate_transit":{"size_bytes":165831,"sha256":"75d977f839521752c374be3a3ccb4b37cc12f62ab852af640d60315ebd33af36","git_blob":"f14036dea84663e9c38dd83cbbaea23a77581dd4"}};
 let checks=0;function ck(v,m){if(!v)throw Error(m);checks++;}
 for(const [k,id] of Object.entries(expected))ck(JSON.stringify(H.identity(input[k]))===JSON.stringify(id),"identity "+k);
 function parseUnified(s){
 const lines=s.match(/[^\n]*\n|[^\n]+$/g)||[],files=[];let file=null,h=null;
 for(const line of lines){
  if(line.startsWith("diff --git ")){file={before:null,after:null,hunks:[]};files.push(file);h=null;continue;}
  if(line.startsWith("--- ")){file.before=line.slice(4).trim().replace(/^a\//,"");continue;}
  if(line.startsWith("+++ ")){file.after=line.slice(4).trim().replace(/^b\//,"");continue;}
  if(line.startsWith("@@ ")){
   const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(line);if(!m)throw Error("hunk");
   h={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],old:[],next:[]};
   file.hunks.push(h);continue;
  }
  if(h){
   const prefix=line[0],value=line.slice(1);
   if(prefix===" "){h.old.push(value);h.next.push(value);}
   else if(prefix==="-")h.old.push(value);
   else if(prefix==="+")h.next.push(value);
   else if(prefix==="\\")throw Error("newline marker unsupported in this LF-only source");
   else throw Error("unexpected patch line");
  }else if(line.trim()&&!line.startsWith("index "))throw Error("unexpected header");
 }
 return files;
}
function applyUnified(base,file,reverse){
 const lines=base.match(/[^\n]*\n|[^\n]+$/g)||[];let at=0,out=[];
 for(const h of file.hunks){
  const start=(reverse?h.newStart:h.oldStart)-1,old=reverse?h.next:h.old,next=reverse?h.old:h.next;
  if(h.old.length!==h.oldCount||h.next.length!==h.newCount)throw Error("declared hunk count");
  if(start<at||lines.slice(start,start+old.length).join("")!==old.join(""))throw Error("hunk whole match");
  out.push(...lines.slice(at,start),...next);at=start+old.length;
 }
 out.push(...lines.slice(at));return out.join("");
}
 const indexed=JSON.parse(input.combined_delta),files=parseUnified(input.unified);
 ck(files.length===2&&indexed.files.length===2,"two complete files");
 let spans=0,hunks=0;
 for(let i=0;i<2;i++){
  const f=indexed.files[i],p=files[i],isTransit=f.path.endsWith("RenderedModernTransitJourneys.java");
  const before=input[isTransit?"baseline_transit":"baseline_helper"],after=input[isTransit?"candidate_transit":"candidate_helper"];
  ck(p.before===f.path&&p.after===f.path,"same path "+i);
  ck(applyUnified(before,p,false)===after,"full unified forward "+i);
  ck(applyUnified(after,p,true)===before,"full unified reverse "+i);
  let s=before;for(const e of f.edits){ck(s.slice(e.at,e.at+e.before.length)===e.before,"indexed old span "+e.label);s=s.slice(0,e.at)+e.after+s.slice(e.at+e.before.length);}
  ck(s===after,"full indexed forward "+i);
  for(const e of [...f.edits].reverse()){ck(s.slice(e.at,e.at+e.after.length)===e.after,"indexed reverse span "+e.label);s=s.slice(0,e.at)+e.before+s.slice(e.at+e.after.length);}
  ck(s===before,"full indexed reverse "+i);
  spans+=f.edits.length;hunks+=p.hunks.length;
 }
 ck(spans===28&&hunks===12,"28 spans and12 hunks");
 return {schema:1,kind:"independent_combined_patch_addendum",status:"PASS",checks,whole_files:2,indexed_spans:spans,unified_hunks:hunks,inputs:expected,
 source_peer:"9de44b449aa0c9bc07350d7a4ac30173daef64c6",scope:"Additional full original-c5526 patch binding; final source bytes and the source-only CLEAR verdict are unchanged. No runtime or original endpoint."};
})
