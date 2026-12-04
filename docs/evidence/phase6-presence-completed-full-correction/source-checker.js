(function(c,H,D,baseline,tree,view,config,toml){
const need=(v,m)=>{if(!v)throw Error(m);};
need(H.blob(baseline)==="5a8229078b7d3b19777d480a48b9f443fed452b7","baseline identity");
need(H.blob(view)==="9c0bb9bcbe14f2904dd7ce57db4a80cc8c539659","full native view");
need(H.blob(config)==="cc1db6484d56261d12986aec0a2aea3ec8618dbd"&&H.blob(toml)==="f1a9864cf016f5f993489650b264122f7000a594","optional source identities");
need(!tree.truncated&&tree.sha==="eb93802788290244bbd828dc177cac9c4586bbc6","exact source tree");
need(c.files.length===2,"two files");
const results=[];
for(const f of c.files){
const prior=tree.tree.find(x=>x.path===f.path);
need(f.base_blob?prior&&prior.sha===f.base_blob:!prior,"source path baseline");
need(D.apply(f.base,f.patch)===f.source&&D.apply(f.source,f.patch,true)===f.base,"forward/reverse "+f.path);
results.push({path:f.path,baseline:f.base_blob,candidate:H.identity(f.source),hunks:(f.patch.match(/^@@ /gm)||[]).length});
}
need(c.files.map(f=>f.patch).join("")===c.patch,"whole patch concatenation");
const mixin=c.files[0].source,helper=c.files[1].source;
let reversed=mixin.replace(c.added_mixin_tail,"");
for(const line of ["import com.huntersandgates.society.NativePresenceChunks;\n","import com.llamalad7.mixinextras.sugar.Local;\n","import net.minecraft.core.BlockPos;\n","\nimport java.util.Random;\n"]){need(reversed.includes(line),"added import");reversed=reversed.replace(line,"");}
need(reversed===baseline,"entire original mixin after removing only additions");
need((c.added_mixin_tail.match(/@Inject/g)||[]).length===2,"two guards");
need(c.added_mixin_tail.includes("@Local(index = 7) int x, @Local(index = 8) int z"),"actual local slots");
need((c.added_mixin_tail.match(/require = 1, allow = 1, remap = false/g)||[]).length===2,"exact injection limits");
need(c.added_mixin_tail.includes("level != null && feet != null\n                && !NativePresenceChunks.available(level, feet.getX(), feet.getZ())"),"native null gate preservation");
need(!/\.(?:getChunk|getChunkNow|getChunkFuture|join|complete|cancel|nextInt|nextDouble|nextFloat|setChunkForced)\s*\(/.test(helper+c.added_mixin_tail),"no new world request/wait/mutation/RNG");
need(helper.includes("getVisibleChunkIfPresent(ChunkPos.asLong(blockX >> 4, blockZ >> 4))")&&helper.includes("holder.getFullChunkFuture().getNow(null)")&&helper.includes("result != null && result.orElse(null) != null"),"exact existing FULL lookup");
need(helper.includes("catch (CancellationException | CompletionException unavailable)")&&!/catch\s*\(\s*(?:Throwable|Exception|RuntimeException)\b/.test(helper),"narrow future exceptions");
need(config.includes('"HunterPresenceManagerMixin"')&&toml.includes('config="huntersgates.society.mixins.json"\nrequiredMods=["hunter_society"]'),"unchanged optional gate");
const lines=view.split("\n");const method=lines.slice(6764,6892).join("\n");
need((method.match(/invokevirtual\s+#1266\s+\/\/ Method net\/minecraft\/server\/level\/ServerLevel\.getHeight:/g)||[]).length===1,"one native height site");
need(method.includes("110: invokevirtual #1266")&&method.includes("86      56     7     x")&&method.includes("102      40     8     z"),"exact native call/LVT");
return{schema:1,kind:"two_presence_guards_static_preservation",files:results,full_patch:H.identity(c.patch),whole_original_mixin_preserved:true,all_original_native_bytecode_unmodified:true,optional_registration_unchanged:true,exact_height_callsite:110,local_slots:{x:7,z:8},checks:"Strict V8 whole-file/patch/target-text checks; no Java compiler, Mixin execution, native runtime or acceptance test.",limits:["New @Local index application must be proved by the hosted compiler/Mixin runtime; native LVT is independently source-bound.","First unavailable candidate aborts this invocation; only the already-consumed RNG prefix is preserved.","Dynamic collision-shape callbacks are not proven to query only the directly checked column."]};
})