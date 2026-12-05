(function verifyPickupGuard(input,H){
"use strict";
function require_(condition,message){if(!condition)throw Error(message);}
function same(actual,expected,label){require_(actual===expected,label);}
function identity(text,expected,label){const actual=H.identity(text);for(const k of ["size_bytes","sha256","git_blob"])same(actual[k],expected[k],label+" "+k);return actual;}
function lineArray(text){if(text==="")return [];require_(text.endsWith("\n"),"source missing final newline");return text.slice(0,-1).split("\n");}
function parsePatch(text){
 const rows=text.split("\n"),files=[];let file=null;
 for(let i=0;i<rows.length;){
  const row=rows[i];
  if(row.startsWith("diff --git ")){const m=/^diff --git a\/(.+) b\/(.+)$/.exec(row);require_(m&&m[1]===m[2],"patch path");file={path:m[1],hunks:[]};files.push(file);i++;continue;}
  if(row.startsWith("@@ ")){
   require_(file!==null,"hunk without file");const m=/^@@ -(\d+)(?:,(\d+))? \+(\d+)(?:,(\d+))? @@.*$/.exec(row);require_(m,"hunk header");
   const h={oldStart:Number(m[1]),oldCount:m[2]===undefined?1:Number(m[2]),newStart:Number(m[3]),newCount:m[4]===undefined?1:Number(m[4]),before:[],after:[]};i++;
   while(i<rows.length&&!rows[i].startsWith("diff --git ")&&!rows[i].startsWith("@@ ")){
    const p=rows[i];if(p===""){require_(i===rows.length-1,"empty patch record");break;}
    require_(" +-".includes(p[0]),"unexpected hunk record");
    if(p[0]!="+")h.before.push(p.slice(1));
    if(p[0]!="-")h.after.push(p.slice(1));i++;
   }
   same(h.before.length,h.oldCount,"old hunk count");same(h.after.length,h.newCount,"new hunk count");file.hunks.push(h);continue;
  }
  require_(row===""||row.startsWith("--- ")||row.startsWith("+++ ")||row.startsWith("new file mode ")||row.startsWith("index "),"unexpected patch metadata");i++;
 }
 return files;
}
function applyPatch(text,file,reverse){
 const source=lineArray(text);const output=[];let cursor=0;
 for(const h of file.hunks){
  const start=reverse?h.newStart:h.oldStart, count=reverse?h.newCount:h.oldCount, before=reverse?h.after:h.before,after=reverse?h.before:h.after;
  const at=count===0?start:start-1;require_(at>=cursor&&at<=source.length,"patch overlap/range");
  output.push(...source.slice(cursor,at));same(JSON.stringify(source.slice(at,at+count)),JSON.stringify(before),"strict context");
  output.push(...after);cursor=at+count;
 }
 output.push(...source.slice(cursor));return output.length?output.join("\n")+"\n":"";
}
function definition(text,signature){
 const from=text.indexOf(signature);require_(from>=0&&text.indexOf(signature,from+1)<0,"unique definition "+signature);
 let i=text.indexOf("{",from),depth=0,state="code";require_(i>=0,"definition body");
 for(;i<text.length;i++){const c=text[i],n=text[i+1];
  if(state==="line"){if(c==="\n")state="code";continue;}
  if(state==="block"){if(c==="*"&&n==="/"){state="code";i++;}continue;}
  if(state==="string"||state==="char"){if(c==="\\"){i++;continue;}if(c===(state==="string"?'"':"'"))state="code";continue;}
  if(c==="/"&&n==="/"){state="line";i++;continue;}if(c==="/"&&n==="*"){state="block";i++;continue;}
  if(c==='"'){state="string";continue;}if(c==="'"){state="char";continue;}
  if(c==="{")depth++;if(c==="}"&&--depth===0)return text.slice(from,i+1);
 }
 throw Error("definition end");
}
const manifest=JSON.parse(input.manifest),derivation=JSON.parse(input.derivation),api=JSON.parse(input.api),patch=parsePatch(input.patch),checks=[],protectedDefinitions=[];
same(manifest.base_commit,"67576bde56cdad99d6653fc2a381e1e422b69bcf","parent binding");same(manifest.files.length,5,"five files");same(derivation.files.length,5,"five derivations");same(patch.length,5,"five patch files");
for(let i=0;i<5;i++){
 const f=manifest.files[i],d=derivation.files[i],p=patch[i],before=input.baselines[i],after=input.candidates[i];
 same(f.path,d.path,"derivation path");same(f.path,p.path,"patch path");
 identity(before,f.baseline,"baseline"+i);identity(after,f.candidate,"candidate"+i);
 let value=before;for(const e of d.edits){same(value.slice(e.index,e.index+e.before.length),e.before,"indexed forward");value=value.slice(0,e.index)+e.after+value.slice(e.index+e.before.length);}
 same(value,after,"complete indexed candidate");
 for(let j=d.edits.length-1;j>=0;j--){const e=d.edits[j];same(value.slice(e.index,e.index+e.after.length),e.after,"indexed reverse");value=value.slice(0,e.index)+e.before+value.slice(e.index+e.after.length);}
 same(value,before,"complete indexed baseline");
 same(applyPatch(before,p,false),after,"unified forward");
 same(applyPatch(after,p,true),before,"unified reverse");
 checks.push({path:f.path,baseline:f.baseline,candidate:f.candidate,indexed_spans:d.edits.length,unified_hunks:p.hunks.length,full_forward_and_reverse:true});
}
const protectedGroups=[
 {file:0,names:["public static UUID npcCoreOwner(","@SubscribeEvent public static void npcTick(","private static ItemEntity addDrop(","public static boolean authentic("]},
 {file:1,names:["public static Watch arm(","public static Call begin(","public static void end(","private static void observe(","public static void close(","private static void armDropObservation(","private static boolean unregisterDropListeners(","private static void observeDropEvent(","private static Map<String,Object> dropRows(","private static void finishDropObservation(","private static void closeDropObservation("]}
];
for(const group of protectedGroups)for(const name of group.names){
 const before=definition(input.baselines[group.file],name),after=definition(input.candidates[group.file],name);same(before,after,"protected "+name);
 protectedDefinitions.push({path:manifest.files[group.file].path,signature:name,identity:H.identity(after)});
}
const hook=input.candidates[4],helper=input.candidates[1];
require_(hook.includes('@Mixin(value=EventHooks.class,remap=false)'),"exact target");
require_(hook.includes('method="fireItemPickupPre(Lnet/minecraft/world/entity/item/ItemEntity;Lnet/minecraft/world/entity/player/Player;)Lnet/neoforged/neoforge/event/entity/player/ItemEntityPickupEvent$Pre;"'),"descriptor");
require_(hook.includes('at=@At("RETURN"),require=1)'),"RETURN requirement");
require_(hook.includes("private static void huntersgates$pickupReturned(ItemEntity item,Player player,"),"static callback");
require_(hook.includes("NativeCoreCollectionObservation.pickupPreReturned(item,player,result.getReturnValue());"),"actual returned reference");
require_(!hook.includes("cancellable="),"no cancellable annotation");
const callback=definition(hook,"private static void huntersgates$pickupReturned(");
for(const forbidden of [".cancel(",".setReturnValue(","fireItemPickupPre(",".setCanPickup(","Operation<","original.call("])require_(!callback.includes(forbidden),"callback mutation/substitution "+forbidden);
for(const [key,path]of [["eventHooks","upstream/EventHooks.java"],["event","upstream/ItemEntityPickupEvent.java"],["itemPatch","upstream/ItemEntity.java.patch"]]){
 const pin=api.files.find(f=>f.retained_path===path);require_(pin,"primary pin");identity(input[key],pin,"primary "+key);
}
const originalHook=definition(input.eventHooks,"public static ItemEntityPickupEvent.Pre fireItemPickupPre(");
same(originalHook,"public static ItemEntityPickupEvent.Pre fireItemPickupPre(ItemEntity itemEntity, Player player) {\n        return NeoForge.EVENT_BUS.post(new ItemEntityPickupEvent.Pre(player, itemEntity));\n    }","complete original public method");
require_(input.event.includes("public TriState canPickup() {\n            return this.canPickup;\n        }"),"pure captured result getter");
require_(input.itemPatch.includes("+            var result = net.neoforged.neoforge.event.EventHooks.fireItemPickupPre(this, p_32040_).canPickup();\n+            if (result.isFalse()) {\n+                return;\n+            }"),"actual returned FALSE consumption");
const returned=definition(helper,"public static void pickupPreReturned(");
for(const fact of ["item!=watch.drop||player!=watch.originalPlayer","event.getItemEntity()!=item||event.getPlayer()!=player","watch.thread!=Thread.currentThread()","item.level()!=state.level||player.level()!=state.level","if(sequence>state.pre.limit)","event.canPickup()!=TriState.FALSE||item.hasPickUpDelay()","catch(Throwable unavailable)","stream.skip(1).limit(9)","Math.min(8,frames.size())"])require_(returned.includes(fact),"callback required literal "+fact);
for(const forbidden of [".setCanPickup(",".setItem(",".discard(",".playerTouch(",".setTarget(","npcCoreOwner(","getInventory(","Thread.sleep(",".join(",".getChunk("])require_(!returned.includes(forbidden),"callback authority/mutation "+forbidden);
const remembrance=definition(helper,"private static void rememberOriginalCollection(");
require_(remembrance.includes('!Boolean.TRUE.equals(call.facts.get("collect.drop_same_object"))'),"actual original-call fact");require_(remembrance.includes("catch(Throwable unavailable)"),"remembrance containment");
const finish=definition(helper,"private static void finishPickupVerdicts(");
require_(finish.includes("getBytes(StandardCharsets.UTF_8).length>4096"),"4KiB");
require_(finish.includes("json.lines().anyMatch(line->line.length()>512)"),"line cap");
require_(finish.includes('HG_NPC_CORE_PICKUP_VERDICT_UNAVAILABLE payload_bound'),"explicit payload refusal");
require_(finish.includes('?"none_observed":"observed"'),"honest absent state");
same(checks.reduce((n,f)=>n+f.indexed_spans,0),11,"11 edits");
same(checks.reduce((n,f)=>n+f.unified_hunks,0),10,"10 hunks");
return {schema:1,kind:"independent_static_pickup_guard_api_call_and_byte_preservation",result:"CLEAR_WITH_RUNTIME_AND_PROVENANCE_LIMITS",files:checks,protected_definitions:protectedDefinitions,public_hook:H.identity(originalHook),static_checks:{five_file_complete_reconstruction:true,indexed_spans:11,unified_hunks:10,static_exact_RETURN_signature:true,original_single_dispatch_unchanged:true,no_return_override_or_cancellation:true,public_returned_FALSE_consumption:true,observer_exception_containment:true,explicit_unobserved_and_payload_failure_states:true},execution_scope:"Pure V8 source reconstruction and lexical assertions only; no Java, Mixin, native, decoder factory, original endpoint, ref or hosted execution."};
})