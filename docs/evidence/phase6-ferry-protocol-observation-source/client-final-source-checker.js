(function reviewFerrySources(H, manifestRaw, derivationRaw, patch, pairs) {
const req=(v,m)=>{if(!v)throw Error(m);};const M=JSON.parse(manifestRaw),D=JSON.parse(derivationRaw);
req(H.blob(manifestRaw)==="5d3a8efc5f75c295b4873adb5d474811615896ee"&&H.blob(derivationRaw)==="329832549f67f5b5865e67a82fb95106ccdd47b2"&&H.blob(patch)==="3dfcd747d28491682d074c1799f3cc381448f09a","fixed inputs");
req(M.parent==="a6b42e2a63462857a99d275f15708bdb5a57675f"&&D.parent===M.parent&&M.files.length===4&&pairs.length===4,"scope");
const lines=patch.split("\n"),parts=[];let i=0;
while(i<lines.length){
 if(lines[i]===""&&i===lines.length-1)break;
 const dm=/^diff --git a\/(.+) b\/(.+)$/.exec(lines[i++]);req(dm&&dm[1]===dm[2],"diff path");
 req(lines[i++]==="--- a/"+dm[1]&&lines[i++]==="+++ b/"+dm[1],"diff headers");
 const hunks=[];
 while(i<lines.length&&!lines[i].startsWith("diff --git ")){
  if(lines[i]===""&&i===lines.length-1)break;
  const hm=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@/.exec(lines[i++]);req(hm,"hunk header");
  const h={oldStart:+hm[1],oldCount:hm[2]===undefined?1:+hm[2],newStart:+hm[3],newCount:hm[4]===undefined?1:+hm[4],old:[],next:[]};
  while(i<lines.length&&!lines[i].startsWith("@@ ")&&!lines[i].startsWith("diff --git ")){
   if(lines[i]===""&&i===lines.length-1)break;
   const line=lines[i++],prefix=line[0];req([" ","+","-"].includes(prefix),"line prefix");
   if(prefix!=="+")h.old.push(line.slice(1));if(prefix!=="-")h.next.push(line.slice(1));
  }
  req(h.old.length===h.oldCount&&h.next.length===h.newCount,"hunk counts");hunks.push(h);
 }
 parts.push({path:dm[1],hunks});
}
function apply(text,hunks,reverse){
 req(text.endsWith("\n"),"newline");const src=text.slice(0,-1).split("\n"),out=[];let cursor=0;
 for(const h of hunks){const pos=(reverse?h.newStart:h.oldStart)-1,a=reverse?h.next:h.old,b=reverse?h.old:h.next;req(pos>=cursor,"ordered hunks");req(JSON.stringify(src.slice(pos,pos+a.length))===JSON.stringify(a),"exact context");out.push(...src.slice(cursor,pos),...b);cursor=pos+a.length;}out.push(...src.slice(cursor));return out.join("\n")+"\n";
}
const results=[];
for(let n=0;n<4;n++){
 const f=M.files[n],e=D.files[n],p=parts.find(x=>x.path===f.path),base=pairs[n].base,candidate=pairs[n].candidate;
 req(p&&e.path===f.path&&JSON.stringify(H.identity(base))===JSON.stringify(f.base)&&JSON.stringify(H.identity(candidate))===JSON.stringify(f.candidate),"full identities");
 let value=base;for(const x of e.edits){req(value.slice(x.index,x.index+x.before.length)===x.before,"indexed forward");value=value.slice(0,x.index)+x.after+value.slice(x.index+x.before.length);}req(value===candidate,"complete indexed forward");
 for(const x of e.edits.slice().reverse()){req(value.slice(x.index,x.index+x.after.length)===x.after,"indexed reverse");value=value.slice(0,x.index)+x.before+value.slice(x.index+x.after.length);}req(value===base,"complete indexed reverse");
 req(apply(base,p.hunks,false)===candidate&&apply(candidate,p.hunks,true)===base,"complete unified patch reversal");req(p.hunks.length===f.hunks,"declared hunk count");
 results.push({path:f.path,base:f.base,candidate:f.candidate,indexed_edits:e.edits.length,unified_hunks:p.hunks.length,complete_forward_reverse:true});
}
req(parts.length===4&&results.reduce((x,y)=>x+y.unified_hunks,0)===14,"four files fourteen hunks");
const helper=pairs[0].candidate,controller=pairs[1].candidate,oldController=pairs[1].base;
const gate='Boolean.getBoolean("huntersgates.railProtocolObservation")\n            &&Boolean.getBoolean("huntersgates.modernSmoke")&&!Boolean.getBoolean("huntersgates.modernFerrySmoke")\n            &&System.getProperty("huntersgates.modernOrder","").isEmpty();';
req(pairs[0].base.includes(gate)&&helper.includes(gate),"original rail activation condition exact");
req(controller.includes('boolean rail=ride.filter.equals("RAIL")||ride.filter.equals("METRO");'),"rail mode calculation exact");
const bodyStart=oldController.indexOf("    private boolean walkIntoVehicle"),bodyEnd=oldController.indexOf("    private ",bodyStart+5);
req(bodyStart>=0&&bodyEnd>bodyStart,"controller span");
const plugin=pairs[3].candidate;
req(plugin.includes('if(!"4.1.0-beta.2".equals(nativeMod.get().getVersion().toString()))')&&plugin.includes('if(!target.equals(TARGETS.get(mixin)))'),"version target guards");
req(helper.includes('CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024')&&helper.includes('private static final int START_CONTEXT_LIMIT=3;'),"finite caps");
req(!D.files[1].edits.some(x=>/setDown|setYRot|setXRot|teleport|startRiding|stopRiding/.test(x.after)),"controller inserts only observer selection");
return {schema:1,status:"CLEAR_STATIC_CONTROLLER_GATING_COMPOSITION_RETENTION",manifest:H.identity(manifestRaw),derivation:H.identity(derivationRaw),patch:H.identity(patch),files:results,hunks:14,controller_total_additional_bytes:H.utf8(controller).length-H.utf8(oldController).length,checks:{complete_whole_file_forward_reverse:true,unified_patch_independently_applied_both_directions:true,original_rail_gate_exact:true,controller_gameplay_reconstruction_exact:true,pinned_version_and_allowlist_retained:true,finite_retention_caps_present:true},scope:"Text/source preservation only. Native ABI/application and runtime acceptance are not established by this checker."};
})