(function verifyFerryRetentionWrapper(base,candidate,derivationRaw,patch,H){
 const checks=[];const need=(x,c)=>{if(!x)throw Error(c);checks.push(c);};const d=JSON.parse(derivationRaw);
 need(H.blob(base)==="45a413b108ce26512711380a5230b3a7716e48f5","FIXED_BASE");
 need(H.blob(candidate)==="fbab874036bc0a131130b3cd52b796264c9aba18","FIXED_CANDIDATE");
 need(JSON.stringify(H.identity(base))===JSON.stringify(d.base)&&JSON.stringify(H.identity(candidate))===JSON.stringify(d.candidate),"IDENTITIES");
 need(d.edits.length===3,"THREE_HEADER_EDITS");
 let f=base;for(const e of d.edits){need(f.slice(e.index,e.index+e.before.length)===e.before,"FORWARD_"+e.label);f=f.slice(0,e.index)+e.after+f.slice(e.index+e.before.length);}
 let r=candidate;for(const e of [...d.edits].reverse()){need(r.slice(e.index,e.index+e.after.length)===e.after,"REVERSE_"+e.label);r=r.slice(0,e.index)+e.before+r.slice(e.index+e.after.length);}
 need(f===candidate&&r===base,"WHOLE_INDEXED_BOTH_DIRECTIONS");
 function apply(raw,reverse){const ls=raw.split("\n");need(ls.pop()==="","FINAL_NEWLINE");const lines=patch.split("\n");let at=0,i=0,out=[],hunks=0;
  while(i<lines.length){const m=/^@@ -(\d+),(\d+) \+(\d+),(\d+) @@$/.exec(lines[i]);if(!m){i++;continue;}
   const start=+(reverse?m[3]:m[1])-1,oc=+(reverse?m[4]:m[2]),nc=+(reverse?m[2]:m[4]);need(start>=at,"HUNK_ORDER");out.push(...ls.slice(at,start));at=start;i++;let old=0,neo=0;
   while(i<lines.length&&!lines[i].startsWith("@@ ")){const l=lines[i++];if(!l){need(i===lines.length,"FINAL_PATCH_NEWLINE");break;}let tag=l[0],v=l.slice(1);if(reverse)tag=tag==="+"?"-":tag==="-"?"+":tag;
    if(![" ","+","-"].includes(tag))throw Error("PATCH_TAG");if(tag===" "||tag==="-"){if(ls[at++]!==v)throw Error("PATCH_LITERAL");old++;}if(tag===" "||tag==="+"){out.push(v);neo++;}}
   need(old===oc&&neo===nc,"HUNK_COUNTS");hunks++;
  }out.push(...ls.slice(at));return{raw:out.join("\n")+"\n",hunks};}
 const pf=apply(base,false),pr=apply(candidate,true);need(pf.raw===candidate&&pr.raw===base&&pf.hunks===1&&pr.hunks===1,"WHOLE_UNIFIED_BOTH_DIRECTIONS");
 const bi=base.indexOf("jobs:\n"),ci=candidate.indexOf("jobs:\n");need(bi>0&&ci>0,"JOBS_POSITION");
 const jobs=base.slice(bi);need(jobs===candidate.slice(ci)&&H.utf8(jobs).length===2466,"ENTIRE_2466_BYTE_JOB_EXACT");
 need([...jobs.matchAll(/^      - /gm)].length===9,"ALL_NINE_STEPS");
 need(d.edits.every(e=>e.index+e.after.length<ci),"ONLY_HEADER");
 need(candidate.includes("    branches: ['diagnostic/phase6-ferry-prepared-door-retention-20261205']"),"EXACT_ISOLATED_BRANCH");
 need(candidate.includes("  cancel-in-progress: false\n")&&candidate.includes("  contents: read\n"),"PERMISSIONS_AND_NONCANCELLING");
 for(const literal of ["timeout-minutes: 45","--kill-after=30s 35m","-Dhuntersgates.ferryProtocolObservation=true","-PnativeClockPauseProbe=true","-PmodernSeed=70","-PmodernCountrySize=4096","--require-clock-pause","--full-pack","if-no-files-found: warn","retention-days: 14"])need(jobs.includes(literal),"ORIGINAL_"+literal);
 return{schema:1,kind:"complete_original_ferry_wrapper_static_preservation_proof",status:"passed",base:H.identity(base),candidate:H.identity(candidate),whole_jobs:H.identity(jobs),complete_steps:9,indexed_edits:3,unified_hunks:1,all_forward_reverse:true,all_original_jobs_bytes_exact:true,source_parent:"b0c9d0e12c1b2c04067f71e6339641b45fa64a17",source_map:"6d9e01203c19c89cf370cc8ac7c3c5578009cbce",runtime_execution:"none",actual_commit:null,actual_tree:null,actual_run:null,checks};
})