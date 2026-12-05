(function checkFerryRetentionAndReadiness(base,candidate,patch,derivation,identity){
"use strict";
function need(ok,why){if(!ok)throw new Error(why);}
function unified(src,rev){
const sl=src.split("\n");need(sl.pop()==="","source newline");
const pl=patch.split("\n");need(pl.pop()==="","patch newline");
need(pl[0].startsWith("diff --git "),"diff header");need(pl[2].startsWith("--- a/")&&pl[3].startsWith("+++ b/"),"file headers");
let p=4,cursor=0,hunks=0;const out=[];
while(p<pl.length){
const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@(?:.*)$/.exec(pl[p++]);need(m,"hunk header");
const oldStart=Number(m[1]),oldCount=m[2]===undefined?1:Number(m[2]),newStart=Number(m[3]),newCount=m[4]===undefined?1:Number(m[4]);
const start=(rev?newStart:oldStart)-1;need(start>=cursor&&start<=sl.length,"hunk order");out.push(...sl.slice(cursor,start));cursor=start;
let removed=0,added=0;
while(p<pl.length&&!pl[p].startsWith("@@ ")){
 const l=pl[p++],kind=l[0],body=l.slice(1);need(kind===" "||kind==="+"||kind==="-","hunk line");
 if(kind!="+")removed++;if(kind!="-")added++;
 const consume=kind===" "||kind===(rev?"+":"-"),emit=kind===" "||kind===(rev?"-":"+");
 if(consume){need(sl[cursor]===body,"source/context exact");cursor++;}
 if(emit)out.push(body);
}
need(removed===oldCount&&added===newCount,"hunk line counts");hunks++;
}
out.push(...sl.slice(cursor));return {text:out.join("\n")+"\n",hunks};
}
const d=JSON.parse(derivation);need(d.edits.length===5,"five indexed edits");
need(identity(base).git_blob===d.base.git_blob&&identity(candidate).git_blob===d.candidate.git_blob,"whole identities");
let forward=base;for(const e of d.edits){need(forward.slice(e.index,e.index+e.before.length)===e.before,"forward index "+e.label);forward=forward.slice(0,e.index)+e.after+forward.slice(e.index+e.before.length);}
let reverse=candidate;for(const e of [...d.edits].reverse()){need(reverse.slice(e.index,e.index+e.after.length)===e.after,"reverse index "+e.label);reverse=reverse.slice(0,e.index)+e.before+reverse.slice(e.index+e.after.length);}
need(forward===candidate&&reverse===base,"indexed whole reconstruction");
const f=unified(base,false),r=unified(candidate,true);need(f.text===candidate&&r.text===base&&f.hunks===5&&r.hunks===5,"unified whole reconstruction");
function method(src,name){
const re=new RegExp("^    (?! )[A-Za-z][^\\n;{}]*\\b"+name+"\\([^\\n]*", "m"),m=re.exec(src);need(m,"method "+name);
const start=m.index,end=src.indexOf("\n    }",start);need(end>start,"method end");return src.slice(start,end+6);
}
const names=["ferryContextMatches","resetFerryPreparation","resetFerryPath","ferrySupportMatches","observePreparedFerryClosure","releaseFerryEntry","guideFerryPreparation","recordFerryPreparation","sameRailDoor","onRailApproachSegment","railSupports","atAirDoorPad","guideRailApproach","guideAirApproach","abandonEndpointExploration"];
const protectedMethods=names.map(name=>{const a=method(base,name),b=method(candidate,name);need(a===b,"protected method "+name);return {name,...identity(a)};});
const start="        for(VehicleExtension vehicle:MinecraftClientData.getInstance().vehicles){",end="        Door selected=doors.stream().min(Comparator.comparingDouble(Door::distance).thenComparingLong(Door::vehicle)).orElse(null);";
const block=s=>s.slice(s.indexOf(start),s.indexOf(end)+end.length);
need(block(base)===block(candidate),"entire original native selection reads and initial selection");
need(candidate.indexOf("if(recenteringFerry)return false;")>candidate.indexOf('LOG.info("Native passenger timetable diagnostic'),"diagnostics before recenter return");
return {schema:1,indexed_spans:5,unified_hunks:5,whole_forward_exact:true,whole_reverse_exact:true,protected_methods:protectedMethods,original_selector_block:identity(block(base)),base:identity(base),candidate:identity(candidate),scope:"Pure text reconstruction and preservation; no Java, native, decoder, runtime or acceptance execution"};
})
