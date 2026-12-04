(function checkEyePreparation(H,base,candidate,patch){
"use strict";
const need=(v,m)=>{if(!v)throw Error(m);};
need(H.blob(base)==="27ee88c359c17b696304139044d57633a568b1cd","base");
need(H.blob(candidate)==="0116a784d3a0c4c74d2ac1681a4e3412a3799b88","candidate");
need(H.blob(patch)==="146e86fa33324409279b51871b3692231c9de981","patch");
const lines=patch.split("\n");const starts=[];
for(let i=0;i<lines.length;i++)if(lines[i].startsWith("@@ "))starts.push(i);
need(starts.length===1,"exact one hunk");
const at=starts[0], m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[at]);
need(m,"header");
const old=[],fresh=[];
for(const line of lines.slice(at+1)){
 if(line==="")continue;
 const kind=line[0];need(" +-".includes(kind),"hunk marker");
 if(kind!="+")old.push(line.slice(1));
 if(kind!="-")fresh.push(line.slice(1));
}
need(old.length===+m[2]&&fresh.length===+m[4],"line counts");
const apply=(text,start,before,after)=>{
 const a=text.split("\n"),i=start-1;
 need(a.slice(i,i+before.length).join("\n")===before.join("\n"),"exact old span");
 return [...a.slice(0,i),...after,...a.slice(i+before.length)].join("\n");
};
need(apply(base,+m[1],old,fresh)===candidate,"full forward");
need(apply(candidate,+m[3],fresh,old)===base,"full reverse");
const oldWait='        host.await("decoded Eye settings synchronize "+expected.encode(),()->matches(expected,nativeCombat));';
const newWait='        host.await("decoded Eye settings synchronize "+expected.encode(),()->matches(expected,nativeCombat)\n                &&(mode!=SansEyeSettings.Mode.COMBAT_ONLY||!nativeCombat||currentSteadyDrawReady()));';
const once=(s,q)=>s.split(q).length===2;
need(once(base,oldWait)&&once(candidate,newWait),"one wait");
const marker='    /** Prepare from actual submitted geometry before the next window; never reset a started window. */\n';
const end='    private void beginWindow(Host host,String reason)';
need(once(candidate,marker),"one helper marker");
const start=candidate.indexOf(marker),stop=candidate.indexOf(end,start);
need(stop>start,"helper end");
const helper=candidate.slice(start,stop);
need(candidate.replace(newWait,oldWait).replace(helper,"")===base,"entire remaining file exact");
need((candidate.match(/currentSteadyDrawReady\(/g)||[]).length===2,"one call and declaration");
const body=helper.replace(/\/\*\*[\s\S]*?\*\//g,"");
need(!/\bwindow\b/.test(body)&&!body.includes("host.")&&!body.includes("mc.")&&!body.includes("System.")&&!body.includes(".getLevel("),"no window/host/world/clock query");
return{base:H.identity(base),candidate:H.identity(candidate),patch:H.identity(patch),hunks:1,old_hunk_lines:old.length,new_hunk_lines:fresh.length,forward_exact:true,reverse_exact:true,whole_file_except_one_wait_and_helper_exact:true,one_helper_call:true,helper:H.identity(helper),new_wait:H.identity(newWait)};
})