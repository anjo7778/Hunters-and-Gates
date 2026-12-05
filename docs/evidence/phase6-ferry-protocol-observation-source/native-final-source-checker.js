(function checkFerryObserver(input,H){
"use strict";const need=(x,m)=>{if(!x)throw new Error(m);};
const equal=(a,b)=>JSON.stringify(a)===JSON.stringify(b);
function parsePatch(text){
const lines=text.split("\n"),files=[];let f=null,i=0;
while(i<lines.length){
const line=lines[i++];
if(line.startsWith("diff --git ")){const m=/^diff --git a\/(.+) b\/(.+)$/.exec(line);need(m&&m[1]===m[2],"file header");f={path:m[1],hunks:[]};files.push(f);continue;}
if(line.startsWith("--- ")||line.startsWith("+++ ")){need(f,"path without file");need(line.slice(6)===f.path,"patch path");continue;}
if(line.startsWith("@@ ")){
const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@.*$/.exec(line);need(f&&m,"hunk header");
const h={oldStart:+m[1],oldCount:m[2]===undefined?1:+m[2],newStart:+m[3],newCount:m[4]===undefined?1:+m[4],rows:[]};let a=0,b=0;
while(a<h.oldCount||b<h.newCount){const row=lines[i++];need(typeof row==="string"&&/^[ +-]/.test(row),"hunk row");h.rows.push(row);if(row[0]!=="+")a++;if(row[0]!=="-")b++;need(a<=h.oldCount&&b<=h.newCount,"hunk count overflow");}
need(a===h.oldCount&&b===h.newCount,"hunk exact count");f.hunks.push(h);continue;
}
need(line==="","unknown patch line");
}
return files;
}
function apply(source,hunks,reverse){
need(source.endsWith("\n"),"source newline");const lines=source.slice(0,-1).split("\n"),out=[];let cursor=0;
for(const h of hunks){
const start=(reverse?h.newStart:h.oldStart)-1,target=(reverse?h.oldStart:h.newStart)-1;
need(start>=cursor,"overlap");out.push(...lines.slice(cursor,start));need(out.length===target,"target offset");cursor=start;
for(const row of h.rows){
const op=reverse?(row[0]==="+"?"-":row[0]==="-"?"+":" "):row[0],text=row.slice(1);
if(op!=="+"){need(lines[cursor]===text,"hunk original bytes");cursor++;}
if(op!=="-")out.push(text);
}}
out.push(...lines.slice(cursor));return out.join("\n")+"\n";
}
const files=parsePatch(input.patch);need(files.length===4,"four files");
const actual=new Map(input.tree.tree.filter(e=>e.type!=="tree").map(e=>[e.path,e]));
need(input.tree.truncated===false&&input.tree.sha==="eafe1d4addeb8996501a2e5364d3bed31dedbbef","base tree");
const rows=[];
for(const m of input.manifest.files){
const a=input.baseline[m.path],b=input.candidate[m.path],p=files.find(x=>x.path===m.path),d=input.derivation.files.find(x=>x.path===m.path);
need(p&&d&&actual.get(m.path)?.sha===m.base.git_blob,"file source tree");
need(equal(H.identity(a),m.base)&&equal(H.identity(b),m.candidate),"source identities");
need(apply(a,p.hunks,false)===b&&apply(b,p.hunks,true)===a,"full unified patch reversal");
let s=a;for(const e of d.edits){need(s.slice(e.index,e.index+e.before.length)===e.before,"indexed forward");s=s.slice(0,e.index)+e.after+s.slice(e.index+e.before.length);}need(s===b,"whole indexed forward");
for(const e of d.edits.slice().reverse()){need(s.slice(e.index,e.index+e.after.length)===e.after,"indexed reverse");s=s.slice(0,e.index)+e.before+s.slice(e.index+e.after.length);}need(s===a,"whole indexed reverse");
rows.push({path:m.path,baseline:m.base,candidate:m.candidate,unified_hunks:p.hunks.length,indexed_edits:d.edits.length,complete_forward_reverse_exact:true});
}
need(rows.reduce((n,r)=>n+r.unified_hunks,0)===14,"fourteen hunks");
for(const e of input.manifest.unchanged_bindings)need(actual.get(e.path)?.sha===e.sha,"unchanged binding "+e.path);
const mixin=input.candidate["addon/src/clientTest/java/com/huntersandgates/test/client/mixin/RailNativeProtocolObservationMixin.java"];
for(const literal of [
'@WrapMethod(method="startRiding(Lorg/mtr/libraries/it/unimi/dsi/fastutil/objects/ObjectArrayList;JJJIDDDD)V",require=1)',
'target="Lorg/mtr/client/VehicleRidingMovement;canMountOn(J)Z"',
'target="Lorg/mtr/render/RenderVehicleHelper;boxContains(Lnet/minecraft/world/phys/AABB;DDD)Z"',
'original.call(floors,depot,siding,vehicle,car,x,y,z,yaw);returned=true;',
'boolean result=original.call(vehicle);',
'boolean result=original.call(box,x,y,z);',
'opcode=Opcodes.PUTSTATIC,ordinal=0,shift=At.Shift.AFTER),require=1,allow=1)',
'opcode=Opcodes.PUTSTATIC,ordinal=1,shift=At.Shift.AFTER),require=1,allow=1)'
])need(mixin.split(literal).length===2,"unique native site "+literal);
const helper=input.candidate["addon/src/clientTest/java/com/huntersandgates/test/client/RailPassengerProtocolObservation.java"];
need(helper.includes("CONTEXT_LIMIT=16,FIRST_LIMIT=16,LAST_LIMIT=80,OUTPUT_BYTES=128*1024")&&helper.includes("START_CONTEXT_LIMIT=3"),"retention caps");
need(helper.includes("List.of(calls.first,calls.latest,calls.firstFloorMatch)")&&helper.includes("STARTS.clear()"),"summary retention cleanup");
return{schema:1,kind:"independent_ferry_observer_exact_source_proof",base_commit:input.manifest.parent,base_tree:input.manifest.parent_tree,manifest:H.identity(input.manifestText),patch:H.identity(input.patch),derivation:H.identity(input.derivationText),files:rows,total_hunks:14,all_four_actual_base_tree_bindings:true,all_seven_unchanged_bindings:true,native_static_sites_and_original_argument_forwarding_exact:true,independent_native_site_review:"652e9aebea03dc50cefea47affa948cb775a8787",scope:"Source-byte and static target checks only. No Java compilation, Mixin application, native execution, model-floor computation or original request."};
})