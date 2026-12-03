// Exact upstream staff-only native source and resource migration.
import {readFileSync,writeFileSync,readdirSync,mkdirSync} from "node:fs";
import {resolve,join,dirname} from "node:path";
import {fileURLToPath} from "node:url";
import {execFileSync} from "node:child_process";
import {createHash} from "node:crypto";
import {migrateStaffRuntime} from "./migrate_wukong_staff_runtime.mjs";
import {prepareStaffResources} from "./prepare_wukong_staff_resources.mjs";
function migrateDataKeyRegistry(source){
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error("Unexpected registry anchor "+a);return s.replace(a,b);};
 const schema=[...source.matchAll(/RegistryObject<SkillDataKey<([^>]+)>>\s+(\w+)\s*=\s*DATA_KEYS\.register\("([^"]+)"/g)].map(m=>({type:m[1],field:m[2],id:m[3]}));
 if(schema.length!==80||new Set(schema.map(x=>x.id)).size!==80||new Set(schema.map(x=>x.field)).size!==80)throw Error("Unexpected source data key schema");
 let s=once(source,"import net.minecraft.resources.ResourceLocation;\nimport net.minecraftforge.registries.DeferredRegister;\nimport net.minecraftforge.registries.RegistryObject;\nimport yesman.epicfight.api.utils.PacketBufferCodec;\nimport yesman.epicfight.main.EpicFightMod;","import net.minecraft.network.codec.ByteBufCodecs;\nimport net.neoforged.neoforge.registries.DeferredRegister;\nimport net.neoforged.neoforge.registries.DeferredHolder;\nimport yesman.epicfight.registry.EpicFightRegistries;");
 s=once(s,'DeferredRegister.create(new ResourceLocation(EpicFightMod.MODID, "skill_data_keys"), WukongMoveset.MOD_ID)','DeferredRegister.create(EpicFightRegistries.Keys.SKILL_DATA_KEY, WukongMoveset.MOD_ID)');
 s=s.replace(/RegistryObject<SkillDataKey<(Integer|Boolean|Float)>>/g,"DeferredHolder<SkillDataKey<?>, SkillDataKey<$1>>")
     .replace(/PacketBufferCodec\.INTEGER\b/g,"ByteBufCodecs.INT").replace(/PacketBufferCodec\.BOOLEAN\b/g,"ByteBufCodecs.BOOL").replace(/PacketBufferCodec\.FLOAT\b/g,"ByteBufCodecs.FLOAT");
 if(/RegistryObject|PacketBufferCodec/.test(s))throw Error("Unmigrated data key");
 const converted=[...s.matchAll(/DeferredHolder<SkillDataKey<\?>, SkillDataKey<([^>]+)>>\s+(\w+)\s*=\s*DATA_KEYS\.register\("([^"]+)"/g)].map(m=>({type:m[1],field:m[2],id:m[3]}));
 if(JSON.stringify(schema)!==JSON.stringify(converted))throw Error("Native data keys changed");
 return {source:s,schema};
}
function javaMask(source){
 return source.replace(/"""[\s\S]*?"""|\/\*[\s\S]*?\*\/|\/\/[^\r\n]*|"(?:\\[\s\S]|[^"\\])*"|'(?:\\[\s\S]|[^'\\])*'/g,s=>s.replace(/[^\r\n]/g," "));
}
function migrateDataCalls(source,schema){
 const names=new Set(schema.map(x=>x.field));const mask=javaMask(source);
 const edits=[];let count=0;
 for(const m of mask.matchAll(/\.(getDataValueOptional|getDataValue|getRawDataValue|setDataSyncF|setDataSync|setDataF|setData|hasData|registerData|removeData)\s*\(/g)){
  const start=m.index+m[0].length;let round=1,brace=0,square=0,close=-1;const commas=[];
  for(let j=start;j<mask.length;j++){
   const ch=mask[j];if(ch==="(")round++;else if(ch===")"){round--;if(round===0){close=j;break;}}
   else if(ch==="{")brace++;else if(ch==="}")brace--;else if(ch==="[")square++;else if(ch==="]")square--;
   else if(ch===","&&round===1&&brace===0&&square===0)commas.push(j);
  }
  if(close<0)throw Error("Unbalanced skill data invocation");
  const first=mask.slice(start,commas[0]??close);const key=first.match(/^\s*(?:WukongSkillDataKeys\s*\.\s*)?([A-Za-z_$][\w$]*)\s*\.\s*get\s*\(\s*\)\s*$/);
  if(!key||!names.has(key[1]))continue;
  const get=first.match(/\.\s*get\s*\(\s*\)/);
  edits.push({from:start+get.index,to:start+get.index+get[0].length,value:""});
  if(m[1]==="setDataSync"||m[1]==="setDataSyncF"){
    if(commas.length!==2)throw Error("Unexpected sync signature: "+source.slice(start,close).slice(0,200));
    edits.push({from:commas[1],to:close,value:""});
  }
  count++;
 }
 edits.sort((a,b)=>b.from-a.from);let last=source.length;let out=source;
 for(const e of edits){if(e.to>last)throw Error("Overlapping edits in native data call");out=out.slice(0,e.from)+e.value+out.slice(e.to);last=e.from;}
 return {source:out,count};
}

// Pinned source mechanical registry/config conversion. No combat rule changes.
function migrateNativeRegistry(source,spec){
 const [path,sha,oldRegistry,newRegistry,base,count]=spec;
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error(path+": unexpected anchor "+a);return s.replace(a,b)};
 const ids=s=>[...s.matchAll(/(?:\.register|registerSoundEvent)\(\s*"([^"]+)"/g)].map(m=>m[1]);
 const originalIds=ids(source);
 let s=once(source,"import net.minecraftforge.registries.DeferredRegister;","import net.neoforged.neoforge.registries.DeferredRegister;");
 s=once(s,"import net.minecraftforge.registries.ForgeRegistries;",source.includes("import net.minecraft.core.registries.Registries;")?"":"import net.minecraft.core.registries.Registries;");
 s=once(s,"import net.minecraftforge.registries.RegistryObject;","import net.neoforged.neoforge.registries.DeferredHolder;");
 s=once(s,"ForgeRegistries."+oldRegistry,"Registries."+newRegistry);
 const prior=[...s.matchAll(/RegistryObject<(EntityType<[^>]+>|[A-Za-z]+)>/g)].map(m=>m[1]);
 if(prior.length===0||originalIds.length===0)throw Error(path+": missing registry identities");
 s=s.replace(/RegistryObject<(EntityType<[^>]+>|[A-Za-z]+)>/g,(_,type)=>"DeferredHolder<"+(type==="CreativeModeTab"?"CreativeModeTab":base)+", "+type+">");
 if(count!==null&&originalIds.length!==count)throw Error(path+": registry identity count mismatch");
 if(JSON.stringify(originalIds)!==JSON.stringify(ids(s)))throw Error(path+": changed registry identities");
 if(path==="client/WuKongSounds.java")s=once(s,"new ResourceLocation(WukongMoveset.MOD_ID, name)","ResourceLocation.fromNamespaceAndPath(WukongMoveset.MOD_ID, name)");
 if(path==="entity/WukongEntities.java")s=once(s,"net.minecraftforge.event.entity.EntityAttributeCreationEvent","net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent");
 if(path==="client/particle/WuKongParticles.java")s=once(s,"net.minecraftforge.client.event.RegisterParticleProvidersEvent","net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent");
 if(/ForgeRegistries|RegistryObject|net\.minecraftforge\.registries/.test(s))throw Error(path+": old registry API remains");
 return {source:s,holders:prior.length,ids:originalIds};
}
function migrateNativeConfig(source){
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error("Config: unexpected anchor "+a);return s.replace(a,b)};
 let s=once(source,"import net.minecraftforge.common.ForgeConfigSpec;","import net.neoforged.neoforge.common.ModConfigSpec;");
 s=s.replace(/\bForgeConfigSpec\b/g,"ModConfigSpec");
 s=once(s,"import net.minecraftforge.event.RegisterCommandsEvent;","import net.neoforged.neoforge.event.RegisterCommandsEvent;");
 s=once(s,"import net.minecraftforge.registries.ForgeRegistries;","import net.minecraft.core.registries.BuiltInRegistries;");
 s=once(s,"Mod.EventBusSubscriber.Bus.FORGE","Mod.EventBusSubscriber.Bus.GAME");
 s=once(s,'() -> List.of("minecraft:arrow"), Config::validateEntityName','() -> List.of("minecraft:arrow"), () -> "minecraft:arrow", Config::validateEntityName');
 s=once(s,"return obj instanceof final String itemName && ForgeRegistries.ENTITY_TYPES.containsKey(new ResourceLocation(itemName));","if (!(obj instanceof String itemName)) return false;\n        ResourceLocation id = ResourceLocation.tryParse(itemName);\n        return id != null && BuiltInRegistries.ENTITY_TYPE.containsKey(id);");
 return s;
}
const nativeRegistrySpecs=[
  [
    "item/WukongItems.java",
    "939ea644997922214958b0210275146e87f1573b",
    "ITEMS",
    "ITEM",
    "Item",
    9
  ],
  [
    "entity/WukongEntities.java",
    "03e758bb8c37d96d1be7273652cc83a4e86c97a0",
    "ENTITY_TYPES",
    "ENTITY_TYPE",
    "EntityType<?>",
    2
  ],
  [
    "client/WuKongSounds.java",
    "3c541613c173cfe70b99f320482801b48174c219",
    "SOUND_EVENTS",
    "SOUND_EVENT",
    "SoundEvent",
    null
  ],
  [
    "client/particle/WuKongParticles.java",
    "65219ad9503dc33105cc2bac828522d468e0d704",
    "PARTICLE_TYPES",
    "PARTICLE_TYPE",
    "ParticleType<?>",
    2
  ],
  [
    "client/particle/WuKongEffect.java",
    "db302def2683a78f5bcf071fd0d2fb900eb00cfc",
    "MOB_EFFECTS",
    "MOB_EFFECT",
    "MobEffect",
    1
  ]
];

function migrateStaffItemState(path,source){
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error(path+": missing or duplicate anchor "+a);return s.replace(a,b)};
 let s=source;
 const helper="com.p1nero.wukong.item.StaffItemState";
 if(path.endsWith("/WukongAnimations.java")){
  s=once(s,"import net.minecraftforge.event.TickEvent;","import net.neoforged.neoforge.event.tick.PlayerTickEvent;\nimport "+helper+";");
  const old=`        serverPlayer.getMainHandItem().getCapability(EpicFightCapabilities.CAPABILITY_ITEM).ifPresent((capabilityItem -> {
            if (capabilityItem.getWeaponCategory().equals(WukongWeaponCategories.WK_STAFF)) {
                serverPlayer.getMainHandItem().getOrCreateTag().putInt(WukongMoveset.ITEM_HAS_EFFECT_TIMER_KEY, leftTime);
            }
        }));`;
  s=once(s,old,`        var stack = serverPlayer.getMainHandItem();
        if (WukongWeaponCategories.isWeaponValid(stack)) StaffItemState.setEffectTimer(stack, leftTime);`);
  const reset=/CompoundTag tag = livingEntityPatch\.getOriginal\(\)\.getMainHandItem\(\)\.getOrCreateTag\(\);\s*tag\.putBoolean\("WK_shouldScaleItem", false\);\s*tag\.putBoolean\("WK_shouldTranslateItem", false\);/g;
  if([...s.matchAll(reset)].length!==2)throw Error("Unexpected visual reset count");
  s=s.replace(reset,"StaffItemState.clearVisual(livingEntityPatch.getOriginal().getMainHandItem());");
  const transform=/CompoundTag tag = livingEntityPatch\.getOriginal\(\)\.getMainHandItem\(\)\.getOrCreateTag\(\);\s*tag\.putBoolean\("WK_shouldScaleItem", true\);\s*tag\.putBoolean\("WK_shouldTranslateItem", true\);\s*tag\.putFloat\("WK_XScale", x\);\s*tag\.putFloat\("WK_YScale", y\);\s*tag\.putFloat\("WK_ZScale", z\);\s*tag\.putFloat\("WK_XTranslation", tx\);\s*tag\.putFloat\("WK_YTranslation", ty\);\s*tag\.putFloat\("WK_ZTranslation", tz\);/g;
  if([...s.matchAll(transform)].length!==1)throw Error("Unexpected transform count");
  s=s.replace(transform,"StaffItemState.setVisual(livingEntityPatch, staticAnimation, x, y, z, tx, ty, tz);");
  const start=s.indexOf("    public static void onPlayerTick(TickEvent.PlayerTickEvent event)");
  const tail=s.slice(start);
  if(start<0||!tail.includes("getOrCreateTag()")||!tail.includes("Math.max(0,"))throw Error("Unexpected tick handler");
  s=s.slice(0,start)+`    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            var stack = serverPlayer.getMainHandItem();
            if (WukongWeaponCategories.isWeaponValid(stack)) StaffItemState.tickEffectTimer(stack);
        }
    }

}
`;
 }else if(path.endsWith("/WukongScaleStaffAttackAnimation.java")){
  const old=/CompoundTag tag = entityPatch\.getOriginal\(\)\.getMainHandItem\(\)\.getOrCreateTag\(\);\s*tag\.putBoolean\("WK_shouldScaleItem", false\);\s*tag\.putBoolean\("WK_shouldScaleItem", false\);\s*tag\.putBoolean\("WK_shouldTranslateItem", false\);/g;
  if([...s.matchAll(old)].length!==1)throw Error("Unexpected animation end anchor");
  s=s.replace(old,"if (entityPatch.isLogicalClient()) "+helper+".clearVisual(entityPatch.getOriginal().getMainHandItem());");
 }else if(path.endsWith("/WukongChargedAttackAnimation.java")){
  for(const flag of ["true","false"])s=once(s,`livingEntityPatch.getOriginal().getMainHandItem().getOrCreateTag().putBoolean("playing_wk_charged", ${flag});`,`if (com.p1nero.wukong.epicfight.weapon.WukongWeaponCategories.isWeaponValid(livingEntityPatch)) ${helper}.setCharged(livingEntityPatch.getOriginal().getMainHandItem(), ${flag});`);
 }else if(path.endsWith("/ItemRendererMixin.java")){
  s=once(s,"itemStack.getCapability(EpicFightCapabilities.CAPABILITY_ITEM).ifPresent((capabilityItem) -> {","{");
  s=once(s,"capabilityItem.getWeaponCategory().equals(WukongWeaponCategories.WK_STAFF)","WukongWeaponCategories.isWeaponValid(itemStack)");
  s=once(s,"CompoundTag tag = itemStack.getOrCreateTag();","CompoundTag tag = "+helper+".readVisual(itemStack);");
  s=once(s,"        });\n    }","        }\n    }");
  s=once(s,'@Inject(method = "render", at = @At("HEAD"))',
      '@Inject(method = "render", at = @At(value="INVOKE", target="Lnet/neoforged/neoforge/client/ClientHooks;handleCameraTransforms(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemDisplayContext;Z)Lnet/minecraft/client/resources/model/BakedModel;", remap=false), require=1)');
  s=once(s,"p_270188_ == ItemDisplayContext.NONE || p_270188_ == ItemDisplayContext.GUI",
      "p_270188_ != ItemDisplayContext.FIRST_PERSON_LEFT_HAND && p_270188_ != ItemDisplayContext.FIRST_PERSON_RIGHT_HAND && p_270188_ != ItemDisplayContext.THIRD_PERSON_LEFT_HAND && p_270188_ != ItemDisplayContext.THIRD_PERSON_RIGHT_HAND");
 }else if(path==="WukongMoveset.java"){
  // Preserve the actual animation listener; the second legacy tick callback has no executable body.
  s=once(s,"import net.minecraftforge.event.TickEvent;\n","");
  s=once(s,"import net.minecraftforge.event.entity.living.LivingDeathEvent;","import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;");
  s=once(s,"import net.minecraftforge.event.entity.player.PlayerEvent;\n","");
  s=once(s,"        fg_bus.addListener(WukongMoveset::onPlayerTick);\n","");
  const start=s.indexOf("    @SubscribeEvent\n    public static void onPlayerTick(TickEvent.PlayerTickEvent event)");
  if(start<0||!s.slice(start).split("\n").filter(l=>l.trim()&&!l.trim().startsWith("//")).every(l=>/^\s*(?:@SubscribeEvent|public static void onPlayerTick\(TickEvent\.PlayerTickEvent event\) \{|\})\s*$/.test(l)))throw Error("Legacy tick body not empty");
  s=s.slice(0,start)+"}\n";
 }else if(path.endsWith("/StaffPassive.java")){
  s=once(s,"import net.minecraftforge.registries.ForgeRegistries;","import net.minecraft.core.registries.BuiltInRegistries;");
  s=once(s,".map( entityName -> ForgeRegistries.ENTITY_TYPES.getValue(new ResourceLocation(entityName)))",`.map(ResourceLocation::tryParse)
                    .filter(Objects::nonNull)
                    .filter(BuiltInRegistries.ENTITY_TYPE::containsKey)
                    .map(BuiltInRegistries.ENTITY_TYPE::get)`);
  // Staff spin is server admitted. Do not set the authoritative flag from the requesting client.
  s=once(s,"                container.getDataManager().setDataSync(PLAYING_STAFF_SPIN.get(), true, ((LocalPlayer) container.getExecutor().getOriginal()));\n","");
 }
 if(path!=="WukongMoveset.java"&&/getOrCreateTag\(|CAPABILITY_ITEM|ForgeRegistries/.test(s))throw Error(path+": legacy item state access remains");
 return s;
}
const itemStateSpecs={
  "epicfight/animation/WukongAnimations.java": "30121dda5ca77fe7aeb942c4cbe84aab53b124c3",
  "epicfight/animation/custom/WukongScaleStaffAttackAnimation.java": "cfd806be68d3d3003a411a433a9996539f699d8d",
  "epicfight/animation/custom/WukongChargedAttackAnimation.java": "76bd553dfdb7864775631e4270a0199b50c599cc",
  "mixin/ItemRendererMixin.java": "56172b571507bbfb2f71e2e87f05439591fa640c",
  "WukongMoveset.java": "f2c14b332c71064eb8408485e513b6e049c0153c",
  "epicfight/skill/custom/wukong/StaffPassive.java": "8e070cbff6b3753d4e0133dd0e2fd22d638dc5d6"
};
const staffItemStateSource="package com.p1nero.wukong.item;\n\nimport com.p1nero.wukong.WukongMoveset;\nimport java.util.Map;\nimport java.lang.ref.WeakReference;\nimport net.minecraft.world.entity.LivingEntity;\nimport net.minecraft.resources.ResourceLocation;\nimport yesman.epicfight.api.asset.AssetAccessor;\nimport yesman.epicfight.api.animation.types.StaticAnimation;\nimport yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;\nimport yesman.epicfight.world.capabilities.EpicFightCapabilities;\nimport java.util.WeakHashMap;\nimport net.minecraft.core.component.DataComponents;\nimport net.minecraft.nbt.CompoundTag;\nimport net.minecraft.world.item.ItemStack;\nimport net.minecraft.world.item.component.CustomData;\n\n/**\n * Server combat fields retain their original keys in 1.21.1 custom data.\n * Per-stack animation transforms stay local and do not change server inventory components.\n */\npublic final class StaffItemState {\n    private record Visual(WeakReference<LivingEntity> owner, ResourceLocation animation, CompoundTag tag) {}\n    private static final Map<ItemStack, Visual> VISUALS = new WeakHashMap<>();\n    private StaffItemState() {}\n\n    public static void setEffectTimer(ItemStack stack, int ticks) {\n        if (stack.isEmpty()) return;\n        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag ->\n                tag.putInt(WukongMoveset.ITEM_HAS_EFFECT_TIMER_KEY, Math.max(0, ticks)));\n    }\n\n    public static void tickEffectTimer(ItemStack stack) {\n        if (stack.isEmpty()) return;\n        int timer = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY)\n                .copyTag().getInt(WukongMoveset.ITEM_HAS_EFFECT_TIMER_KEY);\n        if (timer > 0) setEffectTimer(stack, timer - 1);\n    }\n\n    public static void setCharged(ItemStack stack, boolean charged) {\n        if (stack.isEmpty()) return;\n        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag ->\n                tag.putBoolean(\"playing_wk_charged\", charged));\n    }\n\n    public static synchronized void clearVisual(ItemStack stack) {\n        VISUALS.remove(stack);\n    }\n\n    public static synchronized void setVisual(LivingEntityPatch<?> patch, AssetAccessor<? extends StaticAnimation> animation,\n                                              float x, float y, float z, float tx, float ty, float tz) {\n        if (patch==null || !patch.isLogicalClient() || animation==null) return;\n        LivingEntity owner=patch.getOriginal();\n        ItemStack stack=owner.getMainHandItem();\n        if (stack.isEmpty() || !Float.isFinite(x) || !Float.isFinite(y) || !Float.isFinite(z)\n                || !Float.isFinite(tx) || !Float.isFinite(ty) || !Float.isFinite(tz)) return;\n        CompoundTag tag = new CompoundTag();\n        tag.putBoolean(\"WK_shouldScaleItem\", true);\n        tag.putBoolean(\"WK_shouldTranslateItem\", true);\n        tag.putFloat(\"WK_XScale\", x);\n        tag.putFloat(\"WK_YScale\", y);\n        tag.putFloat(\"WK_ZScale\", z);\n        tag.putFloat(\"WK_XTranslation\", tx);\n        tag.putFloat(\"WK_YTranslation\", ty);\n        tag.putFloat(\"WK_ZTranslation\", tz);\n        VISUALS.put(stack, new Visual(new WeakReference<>(owner),animation.registryName(),tag));\n    }\n\n    public static synchronized CompoundTag readVisual(ItemStack stack) {\n        Visual visual=VISUALS.get(stack);\n        if (visual==null) return new CompoundTag();\n        var owner=visual.owner().get();\n        if (owner==null || owner.isRemoved() || !owner.isAlive() || owner.getMainHandItem()!=stack) {\n            VISUALS.remove(stack); return new CompoundTag();\n        }\n        var patch=EpicFightCapabilities.getEntityPatch(owner,LivingEntityPatch.class);\n        if (patch==null || patch.getAnimator()==null) {\n            VISUALS.remove(stack); return new CompoundTag();\n        }\n        var player=patch.getAnimator().getPlayerFor(null);\n        var active=player==null?null:player.getRealAnimation();\n        if (active==null || !visual.animation().equals(active.registryName())) {\n            VISUALS.remove(stack); return new CompoundTag();\n        }\n        return visual.tag().copy();\n    }\n}\n";

function typedAnimationEvents(source, maskSource) {
 const mask=maskSource(source);
 const edits=[];let named=0;let ids=[];
 for(const m of mask.matchAll(/AnimationEvent\.(SimpleEvent|InTimeEvent|InPeriodEvent)\.create\s*\(/g)){
   const kind=m[1];const start=m.index+m[0].length;let depth=1,brace=0,square=0,close=-1;const comma=[];
   for(let j=start;j<mask.length;j++){
     const c=mask[j];if(c==="(")depth++;else if(c===")"){if(--depth===0){close=j;break;}}
     else if(c==="{")brace++;else if(c==="}")brace--;else if(c==="[")square++;else if(c==="]")square--;
     else if(c===","&&depth===1&&brace===0&&square===0)comma.push(j);
   }
   const n=kind==="SimpleEvent"?0:kind==="InTimeEvent"?1:2;
   if(close<0||comma.length!==n+1)throw Error("Unexpected "+kind+" argument shape at "+m.index);
   const from=n?comma[n-1]+1:start,to=comma[n];
   const arg=mask.slice(from,to);
   const lambda=arg.match(/^\s*\(*\s*\(\s*([A-Za-z_$][\w$]*)\s*,\s*([A-Za-z_$][\w$]*)\s*,\s*([A-Za-z_$][\w$]*)\s*\)\s*->/);
   if(!lambda){
     if(arg.includes("->"))throw Error("Unsupported callback shape: "+arg.slice(0,180));
     if(!/^\s*[\w$.]+\s*$/.test(arg))throw Error("Unrecognized named animation event");
     named++;continue;
   }
   const param=lambda[3];const escaped=param.replaceAll("$","\\$");
   if(new RegExp("(?<![\\w$])"+escaped+"(?![\\w$])").test(arg.slice(lambda[0].length)))throw Error("Callback uses old untyped arguments: "+param);
   const insert=m.index+m[0].indexOf("create");
   edits.push(insert);ids.push({kind,timing:mask.slice(start,from).trim(),side:mask.slice(to+1,close).trim()});
 }
 let result=source;
 for(const at of edits.reverse())result=result.slice(0,at)+"<AnimationEvent.E0>"+result.slice(at);
 return {source:result,typed:edits.length,named,identities:ids};
}
const animationEventSpecs={
  "epicfight/animation/WukongAnimations.java": "30121dda5ca77fe7aeb942c4cbe84aab53b124c3",
  "epicfight/animation/WukongGreatSageAnimations.java": "2c056f246c301227e3262936168d1a4215dd1f55",
  "epicfight/animation/custom/WukongDodgeAnimation.java": "e25ffb7a6048fb5fcf7aeb5d2ec9bed11aed0bb6",
  "epicfight/animation/custom/StaffSpinAttackAnimation.java": "999732f2154316eac975313712664eaa6a516a55",
  "epicfight/animation/custom/WukongChargedAttackAnimation.java": "76bd553dfdb7864775631e4270a0199b50c599cc"
};
function migrateStance(path,source){
 const one=(s,a,b)=>{if(s.split(a).length!==2)throw Error(path+": missing or duplicate anchor "+a);return s.replace(a,()=>b)};
 if(path.endsWith("/StaffStance.java")){
   return one(one(one(source,"import yesman.epicfight.skill.Skill;","import yesman.epicfight.skill.Skill;\nimport yesman.epicfight.api.event.EntityEventListener;"),"public void onInitiate(SkillContainer container)","public void onInitiate(SkillContainer container, EntityEventListener eventListener)"),"super.onInitiate(container);","super.onInitiate(container, eventListener);");
 }
 if(path.endsWith("/UpdateWeaponInnatePacket.java")){
  let s=one(source,"import com.p1nero.wukong.epicfight.skill.WukongSkills;","import com.p1nero.wukong.epicfight.skill.WukongSkills;\nimport com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;\nimport net.minecraft.server.level.ServerPlayer;\nimport net.minecraft.network.chat.Component;\nimport yesman.epicfight.skill.SkillDataManager;");
  s=one(s,"import yesman.epicfight.network.server.SPChangeSkill;\n","");
  const start=s.indexOf("    @Override\n    public void execute(Player player)");
  const end=s.indexOf("    private static Skill getStyle(",start);
  if(start<0||end<0||!s.slice(start,end).includes("patch.getSkillCapability().addLearnedSkill(selectedStyle);"))throw Error("Unexpected stance protocol");
  return s.slice(0,start)+`    public static boolean staffInnate(Skill skill) {
        return skill != null && (skill == WukongSkills.SMASH_HEAVY_ATTACK ||
                skill == WukongSkills.PILLAR_HEAVY_ATTACK || skill == WukongSkills.THRUST_HEAVY_ATTACK ||
                skill == WukongSkills.GREATSAGE_HEAVY_ATTACK);
    }
    public static boolean isCharging(SkillDataManager data) {
        return Boolean.TRUE.equals(data.getDataValue(WukongSkillDataKeys.IS_CHARGING))
                || Boolean.TRUE.equals(data.getDataValue(WukongSkillDataKeys.Thrust_IS_CHARGING));
    }
    private static int decay(SkillContainer container) {
        var key = container.getSkill() == WukongSkills.THRUST_HEAVY_ATTACK
                ? WukongSkillDataKeys.Thrust_CHARGED4_TIMER : WukongSkillDataKeys.CHARGED4_TIMER;
        Integer n = container.getDataManager().getDataValue(key);
        return n == null ? 0 : Math.max(0,n);
    }
    private static void restoreFocus(SkillContainer container, int stack, float resource, int timer) {
        Skill skill = container.getSkill();
        skill.setConsumptionSynchronize(container, Math.min(resource, container.getMaxResource()));
        skill.setStackSynchronize(container, Math.min(stack, skill.getMaxStack()));
        var data = container.getDataManager();
        var key = skill == WukongSkills.THRUST_HEAVY_ATTACK
                ? WukongSkillDataKeys.Thrust_CHARGED4_TIMER : WukongSkillDataKeys.CHARGED4_TIMER;
        if (data.hasData(key)) data.setDataSync(key,timer);
    }
    public static void syncSlot(ServerPlayerPatch patch, SkillContainer slot) {
        EpicFightNetworkManager.sendToPlayer(slot.createSyncPacketToLocalPlayer(), patch.getOriginal());
        EpicFightNetworkManager.sendToAllPlayerTrackingThisEntity(slot.createSyncPacketToRemotePlayer(), patch.getOriginal());
    }
    @Override
    public void execute(Player player) {
        if (!(player instanceof ServerPlayer p) || p.getServer()==null || !p.getServer().isSameThread()
                || !p.isAlive() || p.isSpectator() || p.isPassenger() || p.isUsingItem()) return;
        var patch = EpicFightCapabilities.getServerPlayerPatch(p);
        Skill selected = getStyle(styleIndex);
        Skill expected = switch(styleIndex) {
            case 0 -> WukongSkills.SMASH_HEAVY_ATTACK;
            case 1 -> WukongSkills.THRUST_HEAVY_ATTACK;
            case 2 -> WukongSkills.PILLAR_HEAVY_ATTACK;
            case 3 -> WukongSkills.GREATSAGE_HEAVY_ATTACK;
            default -> null;
        };
        if (patch==null || selected==null || expected==null || !patch.isEpicFightMode()
                || !WukongWeaponCategories.isWeaponValid(patch) || patch.isHoldingAny() || patch.isStunned()) return;
        var state=patch.getEntityState();
        if (state==null || state.inaction() || state.attacking() || state.hurt() || state.knockDown() || !state.canUseSkill()) return;
        var stance=patch.getSkill(WukongSkillSlots.STAFF_STYLE);
        var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
        var passive=patch.getSkill(SkillSlots.WEAPON_PASSIVE);
        if (stance==null || innate==null || innate.isEmpty() || innate.isDisabled() || !staffInnate(innate.getSkill())
                || passive==null || passive.getSkill()!=WukongSkills.STAFF_SPIN || stance.getSkill()==selected
                || isCharging(innate.getDataManager())
                || Boolean.TRUE.equals(passive.getDataManager().getDataValue(WukongSkillDataKeys.PLAYING_STAFF_SPIN))) return;
        ItemStack item=p.getMainHandItem();
        if (!WukongWeaponCategories.isWeaponValid(item)) return;
        CapabilityItem cap=EpicFightCapabilities.getItemStackCapability(item);
        int stack=innate.getStack(), timer=decay(innate);
        float resource=innate.getResource();
        if (stack<0 || stack>4 || !Float.isFinite(resource) || resource<0) return;
        Skill previous=stance.getSkill();
        if (!stance.setSkill(selected)) return;
        if (cap.getInnateSkill(patch,item)!=expected) { stance.setSkill(previous); return; }
        syncSlot(patch,stance);
        cap.changeWeaponInnateSkill(patch,item);
        var refreshed=patch.getSkill(SkillSlots.WEAPON_INNATE);
        if (refreshed==null || refreshed.getSkill()!=expected || refreshed.isDisabled()) {
            stance.setSkill(previous);
            syncSlot(patch,stance);
            cap.changeWeaponInnateSkill(patch,item);
            refreshed=patch.getSkill(SkillSlots.WEAPON_INNATE);
            if (refreshed!=null && staffInnate(refreshed.getSkill())) restoreFocus(refreshed,stack,resource,timer);
            return;
        }
        restoreFocus(refreshed,stack,resource,timer);
        p.displayClientMessage(Component.translatable("tips.wukong.style_change").append(selected.getDisplayName()),true);
    }

`+s.slice(end);
 }
 if(path.endsWith("/CommonForgeEvent.java")){
  let s=source;
  s=one(s,"import net.minecraftforge.event.TickEvent;","import net.neoforged.neoforge.event.tick.PlayerTickEvent;");
  s=one(s,"import net.minecraftforge.event.entity.living.LivingAttackEvent;","import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;");
  s=one(s,"import yesman.epicfight.world.capabilities.skill.CapabilitySkill;","import com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;");
  s=one(s,"import yesman.epicfight.network.server.SPChangeSkill;\n","");
  s=one(s,"onLivingAttack(LivingAttackEvent event)","onLivingAttack(LivingIncomingDamageEvent event)");
  s=one(s,"onPlayerTick(TickEvent.PlayerTickEvent event)","onPlayerTick(PlayerTickEvent.Post event)");
  s=one(s,"event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player)","!(event.getEntity() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator()");
  const start=s.indexOf("        player.getCapability(EpicFightCapabilities.CAPABILITY_SKILL)");
  if(start<0||!s.slice(start).includes("WukongSkills.SPELL_JUXINGSANQI"))throw Error("Unexpected default grant block");
  return s.slice(0,start)+`        initializeStaff(patch);
    }

    /** Synchronous native initialization; never advance the player or world clock. */
    public static boolean initializeStaff(ServerPlayerPatch patch) {
        if (patch==null || !patch.getOriginal().isAlive() || patch.getOriginal().isSpectator()
                || patch.getOriginal().getServer()==null || !patch.getOriginal().getServer().isSameThread()
                || !WukongWeaponCategories.isWeaponValid(patch) || !patch.isEpicFightMode()) return false;
        ServerPlayer player=patch.getOriginal();
        CapabilityItem itemCapability=EpicFightCapabilities.getItemStackCapability(player.getMainHandItem());
        if (itemCapability==null || itemCapability.isEmpty()) return false;
        // Only native staff stances are granted. No spell slots are equipped.
        for (Skill style : new Skill[]{WukongSkills.SMASH_STYLE, WukongSkills.THRUST_STYLE,
                WukongSkills.PILLAR_STYLE, WukongSkills.GREATSAGE_STYLE}) {
            if (style!=null && !patch.getPlayerSkills().hasLearned(style)) patch.getPlayerSkills().addLearnedSkill(style);
        }
        SkillContainer stance=patch.getSkill(WukongSkillSlots.STAFF_STYLE);
        if (stance!=null && stance.isEmpty() && WukongSkills.SMASH_STYLE!=null && stance.setSkill(WukongSkills.SMASH_STYLE)) {
            UpdateWeaponInnatePacket.syncSlot(patch,stance);
            if (itemCapability!=null) itemCapability.changeWeaponInnateSkill(patch,player.getMainHandItem());
        }
        if (stance==null || stance.isEmpty()) return false;
        var innate=patch.getSkill(yesman.epicfight.skill.SkillSlots.WEAPON_INNATE);
        var passive=patch.getSkill(yesman.epicfight.skill.SkillSlots.WEAPON_PASSIVE);
        if (innate==null || passive==null) return false;
        if (innate.getSkill()!=itemCapability.getInnateSkill(patch,player.getMainHandItem())
                || passive.getSkill()!=itemCapability.getPassiveSkill(patch) || innate.isDisabled() || passive.isDisabled())
            itemCapability.changeWeaponInnateSkill(patch,player.getMainHandItem());
        com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive.reconcileDodge(patch);
        return com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive.activeStaff(patch)
                && patch.getSkill(yesman.epicfight.skill.SkillSlots.DODGE).getSkill()==WukongSkills.WUKONG_DODGE;
    }
}
`;
 }
 if(!path.endsWith("/WukongKeyMappings.java"))throw Error("Unexpected stance path");
 let s=one(source,"import net.minecraftforge.event.TickEvent;","import net.neoforged.neoforge.client.event.ClientTickEvent;");
 s=one(s,"import net.minecraftforge.client.event.RegisterKeyMappingsEvent;","import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;");
 s=one(s,"import net.minecraftforge.client.event.InputEvent;","import net.neoforged.neoforge.client.event.InputEvent;");
 s=one(s,"import static net.minecraftforge.fml.loading.FMLEnvironment.dist;\n","");
 const start=s.indexOf("        @SubscribeEvent\n        public static void onClientTick(TickEvent.ClientTickEvent event)");
 const end=s.indexOf("        @SubscribeEvent\n        public static void onMouseInput(",start);
 if(start<0||end<0||!s.slice(start,end).includes("skillContainer.setSkill(skill);"))throw Error("Unexpected client stance block");
 return s.slice(0,start)+`        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            var mc=Minecraft.getInstance();
            var player=mc.player;
            if (player==null || mc.screen!=null || !player.isAlive() || player.isSpectator()) return;
            var patch=EpicFightCapabilities.getLocalPlayerPatch(player);
            if (patch==null || !patch.isEpicFightMode() || patch.isHoldingAny() || !WukongWeaponCategories.isWeaponValid(patch)) return;
            var state=patch.getEntityState();
            if (state==null || state.inaction() || state.attacking() || !state.canUseSkill()) return;
            var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            if (innate==null || innate.isEmpty() || innate.isDisabled()
                    || !UpdateWeaponInnatePacket.staffInnate(innate.getSkill())
                    || UpdateWeaponInnatePacket.isCharging(innate.getDataManager())) return;
            Skill selected;
            int index;
            if (SMASH_STYLE.isRelease()) {selected=WukongSkills.SMASH_STYLE;index=0;}
            else if (THRUST_STYLE.isRelease()) {selected=WukongSkills.THRUST_STYLE;index=1;}
            else if (PILLAR_STYLE.isRelease()) {selected=WukongSkills.PILLAR_STYLE;index=2;}
            else if (GREATSAGE_STYLE.isRelease()) {selected=WukongSkills.GREATSAGE_STYLE;index=3;}
            else return;
            var slot=patch.getSkill(WukongSkillSlots.STAFF_STYLE);
            if (slot!=null && selected!=null && slot.getSkill()!=selected)
                PacketRelay.sendToServer(PacketHandler.INSTANCE,new UpdateWeaponInnatePacket(index));
        }
`+s.slice(end);
}
const stancePins={
  "epicfight/skill/custom/wukong/UpdateWeaponInnatePacket.java": "493333ccb2af0095bb7ca777b1818a68f1a43e4f",
  "client/keymapping/WukongKeyMappings.java": "bbd2b10a80584c42219e74fbefebc1afdea79d7e",
  "listener/CommonForgeEvent.java": "cf13be33b7aedd9ff02203dffe470a0e2686a9c6",
  "epicfight/skill/custom/wukong/StaffStance.java": "d339100a3737f3a82b9e76a093879b56bf367585"
};
function migrateStaffCombat(path,source){
 const once=(s,a,b)=>{if(s.split(a).length!==2)throw Error(path+": missing/duplicate anchor "+a);return s.replace(a,()=>b)};
 let s=source;
 if(path.endsWith("/StaffPassive.java")){
  for(const old of ["import yesman.epicfight.api.data.reloader.SkillManager;","import yesman.epicfight.network.client.CPChangeSkill;","import yesman.epicfight.world.entity.eventlistener.ComboCounterHandleEvent;","import yesman.epicfight.world.entity.eventlistener.PlayerEventListener;"])s=once(s,old,"");
  s=once(s,"import yesman.epicfight.skill.*;","import yesman.epicfight.skill.*;\nimport yesman.epicfight.api.event.EntityEventListener;\nimport yesman.epicfight.api.event.EpicFightEventHooks;\nimport yesman.epicfight.api.event.types.player.ModifyComboCounter;\nimport yesman.epicfight.skill.common.ComboAttacks;\nimport yesman.epicfight.registry.EpicFightRegistries;\nimport net.neoforged.fml.common.EventBusSubscriber;\nimport net.neoforged.api.distmarker.Dist;\nimport net.neoforged.bus.api.SubscribeEvent;\nimport net.neoforged.neoforge.client.event.MovementInputUpdateEvent;");
  const a=s.indexOf("    @Override\n    public void onInitiate(SkillContainer container)");
  const b=s.indexOf("    public static boolean canBeBlocked(Entity entity)",a);
  if(a<0||b<0||!s.slice(a,b).includes("new CPChangeSkill")||!s.slice(a,b).includes("TAKE_DAMAGE_EVENT_ATTACK"))throw Error("Unexpected passive lifecycle");
  return s.slice(0,a)+`    private static final String EMPTY_DODGE = "wukong:empty_dodge_slot";

    public static boolean activeStaff(PlayerPatch<?> patch) {
        if (patch == null || !WukongWeaponCategories.isWeaponValid(patch)) return false;
        var passive = patch.getSkill(SkillSlots.WEAPON_PASSIVE);
        return WukongSkills.STAFF_SPIN != null && passive != null && !passive.isDisabled()
                && passive.getSkill() == WukongSkills.STAFF_SPIN;
    }

    /** Read-only native configuration used for dormant state projection. */
    public static float custodyChargingSpeed(ServerPlayerPatch patch) {
        if (patch==null || !activeStaff(patch) || !patch.isEpicFightMode()
                || patch.getOriginal().getServer()==null || !patch.getOriginal().getServer().isSameThread())
            return Float.NaN;
        return Config.CHARGING_SPEED.get().floatValue();
    }

    /** Read-only custody bridge; no attachment or skill mutation is exposed. */
    public static String previousDodgeIdentity(ServerPlayerPatch patch) {
        if (patch==null || !activeStaff(patch) || !patch.isEpicFightMode()) return "";
        var player=patch.getOriginal();
        if (player.getServer()==null || !player.getServer().isSameThread() || !player.isAlive()) return "";
        var slot=patch.getSkill(SkillSlots.DODGE);
        if (slot==null || slot.getSkill()!=WukongSkills.WUKONG_DODGE) return "";
        return player.getData(WKCapabilityProvider.WK_PLAYER).map(WKPlayer -> WKPlayer.getLastDodgeSkill()).orElse("");
    }

    /** Only the server may acquire or release this temporary native dodge slot. */
    public static void reconcileDodge(ServerPlayerPatch patch) {
        if (patch == null || WukongSkills.WUKONG_DODGE == null) return;
        var slot = patch.getSkill(SkillSlots.DODGE);
        if (slot == null) return;
        patch.getOriginal().getData(WKCapabilityProvider.WK_PLAYER).ifPresent(lease -> {
            Skill current = slot.getSkill();
            if (activeStaff(patch) && patch.isEpicFightMode() && patch.getOriginal().isAlive()) {
                if (current != WukongSkills.WUKONG_DODGE) {
                    String old = current == null ? EMPTY_DODGE : current.getRegistryName().toString();
                    String prior = lease.getLastDodgeSkill();
                    lease.setLastDodgeSkill(old);
                    if (slot.setSkill(WukongSkills.WUKONG_DODGE)) {
                        UpdateWeaponInnatePacket.syncSlot(patch, slot);
                        PacketRelay.syncPlayer(patch.getOriginal());
                    } else lease.setLastDodgeSkill(prior);
                }
                return;
            }
            String old = lease.getLastDodgeSkill();
            if (current != WukongSkills.WUKONG_DODGE) {
                if (!old.isEmpty()) lease.setLastDodgeSkill("");
                return; // another provider replaced the temporary slot; never overwrite it
            }
            // A missing lease cannot be safely interpreted as an empty original slot.
            if (old.isEmpty()) return;
            Skill restore = null;
            if (!EMPTY_DODGE.equals(old)) {
                var id = ResourceLocation.tryParse(old);
                if (id == null || !EpicFightRegistries.SKILL.containsKey(id)) return;
                restore = EpicFightRegistries.SKILL.get(id);
                if (restore == null || restore == WukongSkills.WUKONG_DODGE
                        || restore.getCategory() != SkillCategories.DODGE) return;
            }
            if (slot.setSkill(restore)) {
                lease.setLastDodgeSkill("");
                UpdateWeaponInnatePacket.syncSlot(patch, slot);
                PacketRelay.syncPlayer(patch.getOriginal());
            }
        });
    }

    @Override
    public void onInitiate(SkillContainer container, EntityEventListener eventListener) {
        super.onInitiate(container, eventListener);
        eventListener.registerEvent(EpicFightEventHooks.Entity.TAKE_DAMAGE_INCOME, event -> {
            if (!(event.getEntityPatch() instanceof ServerPlayerPatch patch) || !activeStaff(patch)) return;
            if (event.getDamageSource().is(DamageTypes.LIGHTNING_BOLT)
                    && WukongAnimations.STAFF_AUTO4.equals(patch.getAnimator().getPlayerFor(null).getAnimation())) {
                event.setResult(AttackResult.ResultType.MISSED);
                event.cancel();
                return;
            }
            if (!Boolean.TRUE.equals(container.getDataManager().getDataValue(PLAYING_STAFF_SPIN))
                    || !(canBeBlocked(event.getDamageSource().getDirectEntity())
                    || event.getDamageSource().is(DamageTypes.MOB_PROJECTILE))
                    || !isBlocked(event.getDamageSource(),patch.getOriginal())) return;
            event.setResult(AttackResult.ResultType.BLOCKED);
            event.cancel();
            var attacker = EpicFightCapabilities.getEntityPatch(event.getDamageSource().getEntity(), LivingEntityPatch.class);
            if (attacker != null) attacker.setLastAttackEntity(patch.getOriginal());
            Entity direct = event.getDamageSource().getDirectEntity();
            var directPatch = EpicFightCapabilities.getEntityPatch(direct, LivingEntityPatch.class);
            if (directPatch != null) directPatch.onAttackBlocked(event.getDamageSource(), patch);
            showBlockedEffect(patch, direct);
            var innate = patch.getSkill(SkillSlots.WEAPON_INNATE);
            if (innate != null && UpdateWeaponInnatePacket.staffInnate(innate.getSkill()))
                innate.getSkill().setConsumptionSynchronize(innate, innate.getResource()+Config.CHARGING_SPEED.get().floatValue());
        }, this);
        eventListener.registerEvent(EpicFightEventHooks.Entity.DELIVER_DAMAGE_POST, event -> {
            if (!(event.getEntityPatch() instanceof ServerPlayerPatch patch) || !activeStaff(patch)) return;
            var animation = event.getDamageSource().getAnimation();
            if (WukongAnimations.JUMP_ATTACK_LIGHT.equals(animation)) {
                patch.playAnimationSynchronized(typed(WukongAnimations.JUMP_ATTACK_LIGHT_HIT),0.0F);
                ComboAttacks.setComboCounterWithEvent(ModifyComboCounter.Causal.ANOTHER_ACTION_ANIMATION,
                        patch,patch.getSkill(SkillSlots.COMBO_ATTACKS),typedMain(WukongAnimations.JUMP_ATTACK_LIGHT_HIT),1);
                return;
            }
            if (WukongAnimations.STAFF_SPIN_ONE_HAND_LOOP.equals(animation) || WukongAnimations.STAFF_SPIN_TWO_HAND_LOOP.equals(animation)) {
                var innate = patch.getSkill(SkillSlots.WEAPON_INNATE);
                if (innate != null && UpdateWeaponInnatePacket.staffInnate(innate.getSkill()))
                    innate.getSkill().setConsumptionSynchronize(innate,innate.getResource()+Config.CHARGING_SPEED.get().floatValue()*3);
            }
        }, this);
    }

    @EventBusSubscriber(modid=WukongMoveset.MOD_ID,value=Dist.CLIENT)
    public static final class StaffMovement {
        @SubscribeEvent
        public static void movement(MovementInputUpdateEvent event) {
            if (!(event.getEntity() instanceof LocalPlayer player)) return;
            var patch=EpicFightCapabilities.getLocalPlayerPatch(player);
            if (!activeStaff(patch) || !patch.isEpicFightMode() || !WukongKeyMappings.STAFF_FLOWER.isDown()) return;
            Input input=event.getInput();
            input.forwardImpulse=0; input.leftImpulse=0;
            input.down=false; input.up=false; input.left=false; input.right=false;
            input.jumping=false; input.shiftKeyDown=false;
            player.setSprinting(false);
            player.sprintTriggerTime=-1;
            ControlEngine.setKeyBind(Minecraft.getInstance().options.keySprint,false);
        }
    }

`+s.slice(b);
 }
 if(path.endsWith("/WukongDodgeSkill.java")){
  for(const old of ["import net.minecraft.network.FriendlyByteBuf;","import net.minecraft.world.item.enchantment.EnchantmentHelper;","import yesman.epicfight.network.client.CPSkillRequest;","import yesman.epicfight.world.entity.eventlistener.ComboCounterHandleEvent;","import yesman.epicfight.world.entity.eventlistener.PlayerEventListener;","import static yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.STAMINA;"])s=once(s,old,"");
  s=once(s,"import yesman.epicfight.skill.*;","import yesman.epicfight.skill.*;\nimport yesman.epicfight.api.event.EntityEventListener;\nimport yesman.epicfight.api.event.EpicFightEventHooks;\nimport yesman.epicfight.api.event.types.player.ModifyComboCounter;\nimport yesman.epicfight.skill.common.ComboAttacks;\nimport yesman.epicfight.client.events.engine.ControlEngine;\nimport net.minecraft.nbt.CompoundTag;\nimport net.minecraft.world.entity.ai.attributes.Attributes;\nimport net.minecraft.world.item.component.ItemAttributeModifiers;\nimport com.p1nero.wukong.capability.WKCapabilityProvider;");
  const a=s.indexOf("    @Override\n    public void onInitiate(SkillContainer container)");
  const b=s.indexOf("    @Override\n    @OnlyIn(Dist.CLIENT)\n    public Object getExecutionPacket(",a);
  if(a<0||b<0||!s.slice(a,b).includes("DODGE_SUCCESS_EVENT"))throw Error("Unexpected dodge lifecycle");
  s=s.slice(0,a)+`    @Override
    public void onInitiate(SkillContainer container, EntityEventListener eventListener) {
        super.onInitiate(container,eventListener);
        eventListener.registerEvent(EpicFightEventHooks.Entity.ON_DODGE,event -> {
            if (!(event.getEntityPatch() instanceof ServerPlayerPatch patch)
                    || !StaffPassive.activeStaff(patch) || !patch.isEpicFightMode()) return;
            var data=container.getDataManager();
            if (!data.hasData(WukongSkillDataKeys.DODGE_PLAYED)
                    || Boolean.TRUE.equals(data.getDataValue(WukongSkillDataKeys.DODGE_PLAYED))) return;
            // Mark first: the replacement animation must not recursively grant another reward.
            data.setData(WukongSkillDataKeys.DODGE_PLAYED,true);
            patch.getOriginal().getData(WKCapabilityProvider.WK_PLAYER).ifPresent(state -> state.setPerfectDodge(true));
            patch.playSound(WuKongSounds.PERFECT_DODGE.get(),1,1);
            PacketRelay.sendToAll(PacketHandler.INSTANCE,new AddEntityAfterImageParticle(patch.getOriginal().getId()));
            var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
            if (innate!=null && UpdateWeaponInnatePacket.staffInnate(innate.getSkill()))
                innate.getSkill().setConsumptionSynchronize(innate,innate.getResource()+Config.CHARGING_SPEED.get().floatValue()*20);
            patch.setStamina(patch.getStamina()+3.0F);
            Integer direction=data.getDataValue(WukongSkillDataKeys.DIRECTION);
            patch.playAnimationSynchronized(this.animations[3][Mth.clamp(direction==null?0:direction,0,3)].get(),0.0F);
        },this);
    }

`+s.slice(b);
  s=once(s,"public Object getExecutionPacket(SkillContainer container, FriendlyByteBuf args)","public void gatherArguments(SkillContainer container, ControlEngine controlEngine, CompoundTag arguments)");
  s=once(s,"Mth.clamp(0.3F + EnchantmentHelper.getSneakingSpeedBonus(executer.getOriginal()), 0.0F, 1.0F)","Mth.clamp((float)executer.getOriginal().getAttributeValue(Attributes.SNEAKING_SPEED),0.0F,1.0F)");
  s=once(s,"        CPSkillRequest packet = new CPSkillRequest(container.getSlot());\n        packet.getBuffer().writeInt(vertic < 0 ? 1 : 0);\n        packet.getBuffer().writeFloat(degree);\n        return packet;","        arguments.putInt(\"direction\",vertic<0?1:0);\n        arguments.putFloat(\"yRot\",degree);");
  s=once(s,"ItemStack.ATTRIBUTE_MODIFIER_FORMAT","ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT");
  s=once(s,"public void executeOnServer(SkillContainer container, FriendlyByteBuf args) {\n        super.executeOnServer(container, args);\n        ServerPlayerPatch executer = container.getServerExecutor();\n        int i = Mth.clamp(args.readInt(), 0, 3);\n        float yaw = args.readFloat();","public void executeOnServer(SkillContainer container, CompoundTag args) {\n        ServerPlayerPatch executer=container.getServerExecutor();\n        if (!StaffPassive.activeStaff(executer) || !executer.isEpicFightMode() || args==null\n                || !args.contains(\"direction\",99) || !args.contains(\"yRot\",99)) return;\n        int i=args.getInt(\"direction\"); float yaw=args.getFloat(\"yRot\");\n        if (i<0 || i>3 || !Float.isFinite(yaw)) return;\n        yaw=Mth.wrapDegrees(yaw);\n        super.executeOnServer(container,args);");
  s=once(s,"        if(count != 0){\n            dataManager.setDataSync(WukongSkillDataKeys.RESET_TIMER.get(), RESET_TICKS, executer.getOriginal());","        dataManager.setDataSync(WukongSkillDataKeys.RESET_TIMER.get(), RESET_TICKS, executer.getOriginal());\n        if(count != 0){");
  s=once(s,"BasicAttack.setComboCounterWithEvent(ComboCounterHandleEvent.Causal.ANOTHER_ACTION_ANIMATION,","ComboAttacks.setComboCounterWithEvent(ModifyComboCounter.Causal.ANOTHER_ACTION_ANIMATION,");
  s=once(s,"executer.getSkill(SkillSlots.BASIC_ATTACK)","executer.getSkill(SkillSlots.COMBO_ATTACKS)");
  s=once(s,"        return !executer.isInAir() && playerState.canUseSkill()","        return StaffPassive.activeStaff(executer) && executer.isEpicFightMode() && !executer.isInAir() && playerState.canUseSkill()");
  s=once(s,"        super.updateContainer(container);\n        SkillDataManager manager","        super.updateContainer(container);\n        if (container.getExecutor().isLogicalClient()) return;\n        SkillDataManager manager");
  return s;
 }
 if(path.endsWith("/CommonForgeEvent.java")){
   // This path runs after the previously validated stance generator. Do not change default stance grants.
   s=once(s,"import com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;","import com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;\nimport com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive;");
   s=once(s,"        if (patch == null || !WukongWeaponCategories.isWeaponValid(patch)) {","        StaffPassive.reconcileDodge(patch);\n        if (patch == null || !WukongWeaponCategories.isWeaponValid(patch)) {");
   return s;
 }
 throw Error("Unknown staff combat source "+path);
}
const staffCombatPins={
  "epicfight/skill/custom/wukong/StaffPassive.java": "8e070cbff6b3753d4e0133dd0e2fd22d638dc5d6",
  "epicfight/skill/custom/wukong/WukongDodgeSkill.java": "afb7b0c8c243f478d249533b875badfb0814dda6",
  "listener/CommonForgeEvent.java": "cf13be33b7aedd9ff02203dffe470a0e2686a9c6"
};
function migrateHeavyListeners(path,source,maskJava) {
 const kind=path.split("/").pop().replace("HeavyAttack.java","");
 const one=(s,a,b)=>{if(s.split(a).length!==2)throw Error(path+": unexpected anchor "+a);return s.replace(a,()=>b)};
 let s=source;
 s=one(s,"import yesman.epicfight.world.entity.eventlistener.PlayerEventListener;","import yesman.epicfight.api.event.EntityEventListener;\nimport yesman.epicfight.api.event.EpicFightEventHooks;");
 if(s.includes("import yesman.epicfight.world.entity.eventlistener.ComboCounterHandleEvent;"))
   s=one(s,"import yesman.epicfight.world.entity.eventlistener.ComboCounterHandleEvent;","import yesman.epicfight.api.event.types.player.ModifyComboCounter;\nimport yesman.epicfight.skill.common.ComboAttacks;");
 if(s.includes("import yesman.epicfight.skill.BasicAttack;"))s=one(s,"import yesman.epicfight.skill.BasicAttack;\n","");
 const a=s.indexOf("public void onInitiate(SkillContainer container)");
 const b=s.indexOf("public void onRemoved(SkillContainer container)",a);
 if(a<0||b<0)throw Error("Missing lifecycle "+kind);
 const m=maskJava(s);
 const closeBrace=(p)=>{let n=1;for(let i=p+1;i<m.length;i++){if(m[i]==="{")n++;else if(m[i]==="}"&&--n===0)return i;}throw Error("Unbalanced brace "+kind)};
 const aBrace=m.indexOf("{",a), aEnd=closeBrace(aBrace), bBrace=m.indexOf("{",b), bEnd=closeBrace(bBrace);
 if(aEnd>=b)throw Error("Lifecycle overlap");
 const hookMap={TAKE_DAMAGE_EVENT_ATTACK:"Entity.TAKE_DAMAGE_INCOME",DEAL_DAMAGE_EVENT_ATTACK:"Entity.DELIVER_DAMAGE_INCOME",DEAL_DAMAGE_EVENT_DAMAGE:"Entity.DELIVER_DAMAGE_POST",ACTION_EVENT_SERVER:"Animation.START_ACTION"};
 const expected={Smash:5,Pillar:4,Thrust:3,GreatSage:3}[kind];
 const callbacks=[];
 const initMask=m.slice(aBrace+1,aEnd);
 const pattern=/container\.getExecutor\(\)\.getEventListener\(\)\.addEventListener\(\s*PlayerEventListener\.EventType\.([A-Z_]+),\s*EVENT_UUID,\s*(?:\(\s*)?event\s*->\s*\{/g;
 for(const x of initMask.matchAll(pattern)){
  const hook=x[1],open=aBrace+1+x.index+x[0].length-1,end=closeBrace(open);
  const tail=m.slice(end+1,aEnd).match(/^\s*\)?\s*\)\s*;/);
  if(!tail)throw Error("Unexpected listener close "+kind+" "+hook);
  callbacks.push({hook,body:s.slice(open+1,end)});
 }
 if(callbacks.length!==expected)throw Error(kind+": expected "+expected+" listeners, got "+callbacks.length);
 let movement=null, native=[];
 for(const c of callbacks){
  let body=c.body;
  if(c.hook==="MOVEMENT_INPUT_EVENT"){if(movement!==null)throw Error("Duplicate movement");movement=body.replaceAll("event.getPlayerPatch()","nativePatch").replaceAll("event.getMovementInput()","event.getInput()").replaceAll("LocalPlayer clientPlayer = nativePatch.getOriginal();","LocalPlayer clientPlayer = player;");continue;}
  if(!hookMap[c.hook])throw Error("Unmapped event "+c.hook);
  body=body.replaceAll("event.getPlayerPatch()","nativePatch")
    .replaceAll("event.setCanceled(true)","event.cancel()")
    .replaceAll("BasicAttack.setComboCounterWithEvent","ComboAttacks.setComboCounterWithEvent")
    .replaceAll("ComboCounterHandleEvent.Causal","ModifyComboCounter.Causal")
    .replaceAll("SkillSlots.BASIC_ATTACK","SkillSlots.COMBO_ATTACKS")
    .replaceAll("event.getAnimation() instanceof WukongDodgeAnimation","event.getAnimation().checkType(WukongDodgeAnimation.class)")
    .replaceAll("autoAnimations.get(i).get().equals(event.getAnimation())","autoAnimations.get(i).equals(event.getAnimation())")
    .replaceAll("event.getAttackDamage()","event.getOriginalDamage()")
    .replaceAll("event.getForgeEvent().getEntity()","event.getTarget()");
  body=body.replace(/(\s*event\.cancel\(\);)\s*event\.cancel\(\);/g,"$1");
  // Upstream contains a mojibake comment with a declaration on its text line,
  // followed by the live declaration. Do not deduplicate through Java comments.
  body=body.replace(/^([ \t]*var autoAnimations = (?:capabilityItem|capability)\.getAutoAttackMotion\([^;]+\);)/gm,"$1\n                    if (autoAnimations == null) return;");
  if(body.includes("event.getTarget().getCapability(EpicFightCapabilities.CAPABILITY_ENTITY).ifPresent")){
    const old=/event\.getTarget\(\)\.getCapability\(EpicFightCapabilities\.CAPABILITY_ENTITY\)\.ifPresent\(entityPatch -> \{\s*if\(entityPatch instanceof LivingEntityPatch<\?> livingEntityPatch\)\{\s*if\(livingEntityPatch\.getEntityState\(\)\.knockDown\(\)\)\{\s*event\.getDamageSource\(\)\.setStunType\(StunType\.NONE\);\s*\}\s*\}\s*\}\);/g;
    if([...body.matchAll(old)].length!==1)throw Error("Unexpected target attachment lookup");
    body=body.replace(old,"var targetPatch = EpicFightCapabilities.getEntityPatch(event.getTarget(), LivingEntityPatch.class);\n                    if (targetPatch != null && targetPatch.getEntityState().knockDown()) event.getDamageSource().setStunType(StunType.NONE);");
  }
  if(c.hook==="TAKE_DAMAGE_EVENT_ATTACK"){
    // The original one-shot protection is terminal, rather than continuing into a second damage dispatch.
    body=body.replace(/(container\.getDataManager\(\)\.setData\(WukongSkillDataKeys\.(?:THRUST_)?PROTECT_NEXT_FALL\.get\(\), false\);)(\s*\})/,"$1\n                return;$2");
    if(kind==="Smash")body=body.replace(/(deriveAnimation1\.get\(\), 2\);\s*event\.cancel\(\);)(\s*\})/,"$1\n                event.setResult(AttackResult.ResultType.MISSED);\n                return;$2");
  }
  const active=maskJava(body);
  if(/event\.getPlayerPatch\(|event\.setCanceled\(|event\.getForgeEvent\(|getCapability\(EpicFightCapabilities\.CAPABILITY_ENTITY\)|PlayerEventListener\.EventType/.test(active))throw Error("Unconverted native callback "+kind+" "+c.hook);
  native.push(`        eventListener.registerEvent(EpicFightEventHooks.${hookMap[c.hook]}, event -> {\n            if (!(event.getEntityPatch() instanceof ServerPlayerPatch nativePatch)\n                    || container.getSkill() != this || !StaffPassive.activeStaff(nativePatch)) return;${body}\n        }, this);`);
 }
 let replacement=`public void onInitiate(SkillContainer container, EntityEventListener eventListener) {\n        super.onInitiate(container, eventListener);\n`;
 if(kind==="Thrust")replacement+="        SkillDataManager dataManager = container.getDataManager();\n";
 replacement+=native.join("\n\n")+"\n    }\n\n    @Override\n    public void onRemoved(SkillContainer container) {\n        super.onRemoved(container);\n    }";
 if(movement!==null){
  const skill=kind==="Smash"?"SMASH_HEAVY_ATTACK":"PILLAR_HEAVY_ATTACK";
  replacement+=`\n\n    @net.neoforged.fml.common.EventBusSubscriber(modid="wukong",value=net.neoforged.api.distmarker.Dist.CLIENT)\n    public static final class NativeMovement {\n        @net.neoforged.bus.api.SubscribeEvent\n        public static void onMovement(net.neoforged.neoforge.client.event.MovementInputUpdateEvent event) {\n            if (!(event.getEntity() instanceof LocalPlayer player)) return;\n            var nativePatch=EpicFightCapabilities.getLocalPlayerPatch(player);\n            if (!StaffPassive.activeStaff(nativePatch)) return;\n            var innate=nativePatch.getSkill(SkillSlots.WEAPON_INNATE);\n            if (innate==null || innate.getSkill()!=com.p1nero.wukong.epicfight.skill.WukongSkills.${skill}) return;${movement}\n        }\n    }`;
 }
 s=s.slice(0,a)+replacement+s.slice(bEnd+1);
 if(kind==="Thrust"){
  s=one(s,"import static yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch.STAMINA;","");
  s=one(s,"        float currentStamina = livingentity.getEntityData().get(STAMINA);\n        float newStamina = Math.max(0.0F, currentStamina + staminaChange);\n        livingentity.getEntityData().set(STAMINA, newStamina);","        if (livingentity instanceof ServerPlayer player) {\n            var patch=EpicFightCapabilities.getServerPlayerPatch(player);\n            if (patch!=null) patch.setStamina(patch.getStamina()+staminaChange);\n        }");
 }
 if(/PlayerEventListener\.EventType|ComboCounterHandleEvent|SkillSlots\.BASIC_ATTACK/.test(maskJava(s)))throw Error("Old event symbols remain "+kind);
 return {source:s,originalListeners:callbacks.length,nativeListeners:native.length,movementListeners:movement===null?0:1};
}
const heavyListenerPins={
  "epicfight/skill/custom/wukong/SmashHeavyAttack.java": "ac4083e3d25e09a32fdd09b404c3f72802cfa472",
  "epicfight/skill/custom/wukong/PillarHeavyAttack.java": "3c7c4ac2fd49005808ebc0d316c04c65920eab53",
  "epicfight/skill/custom/wukong/ThrustHeavyAttack.java": "d0030b789d56f0ed8dcf4a75c3e17e24fa8e4494",
  "epicfight/skill/custom/wukong/GreatSageHeavyAttack.java": "89c1ebc1796e570f1a864e7f1970b0d9351e9d60"
};
function migrateHeavyExecution(path,source){
 const kind=path.split("/").pop().replace(".java","");
 const one=(s,a,b)=>{if(s.split(a).length!==2)throw Error(path+": unexpected anchor "+a);return s.replace(a,()=>b)};
 let s=source;
 s=one(s,"import net.minecraft.network.FriendlyByteBuf;","import net.minecraft.nbt.CompoundTag;");
 // This is after the existing registry/builder migration in the real generator.
 const oldBuilder="extends SkillBuilder<"+kind+">", intermediate="extends SkillBuilder<Builder>";
 if(s.includes(oldBuilder)){
   s=one(s,oldBuilder,intermediate);
   const declaration="public static class Builder extends SkillBuilder<Builder> {";
   s=one(s,declaration,declaration+"\n        public Builder() { super("+kind+"::new); }");
   if(kind!=="GreatSageHeavyAttack")s=one(s,"        public Builder() {\n        }\n","");
 }
 if(kind!=="GreatSageHeavyAttack"&&s.includes("        public Builder() {\n        }\n"))s=one(s,"        public Builder() {\n        }\n","");
 s=one(s,intermediate,"extends WeaponInnateSkill.Builder<Builder>");
 s=one(s,"public void executeOnServer(SkillContainer container, FriendlyByteBuf args)","public void executeOnServer(SkillContainer container, CompoundTag args)");
 const anchor="public void executeOnServer(SkillContainer container, CompoundTag args) {";
 s=one(s,anchor,anchor+`
        var active = container.getServerExecutor();
        if (!StaffPassive.activeStaff(active) || !active.isEpicFightMode()
                || active.getOriginal().isSpectator() || !active.getOriginal().isAlive()
                || active.getOriginal().isPassenger() || container.isDisabled()
                || active.getSkill(SkillSlots.WEAPON_INNATE) != container
                || container.getSkill() != this || container.getStack() < 0 || container.getStack() > 4) return;`);
 if(kind==="SmashHeavyAttack"){
    s=one(s,"dataManager.getDataValue(WukongSkillDataKeys.DERIVE_TIMER.get()) > 0  && !container.isFull()","dataManager.getDataValue(WukongSkillDataKeys.DERIVE_TIMER.get()) > 0 && stackConsumed && !container.isFull()");
 }
 if(kind==="GreatSageHeavyAttack"){
   s=one(s,"yesman.epicfight.skill.SkillDataKey<Integer> key, ServerPlayer player)","net.neoforged.neoforge.registries.DeferredHolder<yesman.epicfight.skill.SkillDataKey<?>, yesman.epicfight.skill.SkillDataKey<Integer>> key)");
   s=one(s,"data.setDataSync(key, value - 1, player);","data.setDataSync(key, value - 1);");
   for(const key of ["CAN_FIRST_TIMER","CAN_SECOND_TIMER","RED_TIMER"])s=one(s,"decrementTimer(data, WukongSkillDataKeys."+key+".get(), player);","decrementTimer(data, WukongSkillDataKeys."+key+");");
 }
 // Keep the original native hold/release boolean, but send it only when the local
 // physical input changes; never predict server-only Focus, charge flags or timers.
 const key=kind==="ThrustHeavyAttack"?"Thrust_KEY_PRESSING":"KEY_PRESSING";
 const holder="WukongSkillDataKeys."+key+".get()";
 if(kind==="GreatSageHeavyAttack"){
  const old=`            data.setDataSync(
                    ${holder},
                    keyDown,
                    (LocalPlayer) container.getExecutor().getOriginal()
            );`;
  s=one(s,old,`            if (data.hasData(${holder}) && !java.util.Objects.equals(data.getDataValue(${holder}), keyDown))
                data.setDataSync(${holder}, keyDown, (LocalPlayer) container.getExecutor().getOriginal());`);
 }else{
  const old=`            dataManager.setDataSync(${holder}, isKeyDown, ((LocalPlayer) container.getExecutor().getOriginal()));`;
  s=one(s,old,`            if (dataManager.hasData(${holder}) && !java.util.Objects.equals(dataManager.getDataValue(${holder}), isKeyDown))
                dataManager.setDataSync(${holder}, isKeyDown, ((LocalPlayer) container.getExecutor().getOriginal()));`);
 }
 return s;
}
const heavyExecutionPins={
  "epicfight/skill/custom/wukong/SmashHeavyAttack.java": "ac4083e3d25e09a32fdd09b404c3f72802cfa472",
  "epicfight/skill/custom/wukong/PillarHeavyAttack.java": "3c7c4ac2fd49005808ebc0d316c04c65920eab53",
  "epicfight/skill/custom/wukong/ThrustHeavyAttack.java": "d0030b789d56f0ed8dcf4a75c3e17e24fa8e4494",
  "epicfight/skill/custom/wukong/GreatSageHeavyAttack.java": "89c1ebc1796e570f1a864e7f1970b0d9351e9d60"
};
function migrateWeaponPreset(source) {
 const one=(s,a,b)=>{if(s.split(a).length!==2)throw Error("Unexpected preset anchor "+a);return s.replace(a,()=>b)};
 let s=source;
 for(const a of ["import net.minecraftforge.eventbus.api.SubscribeEvent;\n","import net.minecraftforge.fml.common.Mod;\n","import yesman.epicfight.gameasset.EpicFightSkills;\n"])s=one(s,a,"");
 s=one(s,"import yesman.epicfight.api.forgeevent.WeaponCapabilityPresetRegistryEvent;","import yesman.epicfight.api.event.types.registry.WeaponCapabilityPresetRegistryEvent;");
 s=one(s,"@Mod.EventBusSubscriber(modid = WukongMoveset.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)\n","");
 const oldIds=[...source.matchAll(/\.newStyleCombo\(WukongStyles\.([A-Z]+),([\s\S]*?)\)\s*\.innateSkill\(WukongStyles\.\1,\s*\(itemstack\) -> (WukongSkills\.\w+)\)/g)].map(m=>({style:m[1],motions:[...m[2].matchAll(/Wukong(?:GreatSage)?Animations\.\w+/g)].map(x=>x[0]),innate:m[3]}));
 if(oldIds.length!==7)throw Error("Unexpected upstream stance tables");
 s=s.replace(/Function<Item, CapabilityItem\.Builder>/g,"Function<Item, ? extends CapabilityItem.Builder<?>>").replace(/\(CapabilityItem\.Builder\) WeaponCapability\.builder\(\)/g,"WeaponCapability.builder()");
 s=one(s,"    @SubscribeEvent\n    public static void register(WeaponCapabilityPresetRegistryEvent event) {","    public static void register(WeaponCapabilityPresetRegistryEvent event) {");
 s=one(s,'event.getTypeEntry().put(new ResourceLocation(WukongMoveset.MOD_ID, "wk_staff"), STAFF);','event.getTypeEntry().put(ResourceLocation.fromNamespaceAndPath(WukongMoveset.MOD_ID, "wk_staff"), STAFF);');
 const newIds=[...s.matchAll(/\.newStyleCombo\(WukongStyles\.([A-Z]+),([\s\S]*?)\)\s*\.innateSkill\(WukongStyles\.\1,\s*\(itemstack\) -> (WukongSkills\.\w+)\)/g)].map(m=>({style:m[1],motions:[...m[2].matchAll(/Wukong(?:GreatSage)?Animations\.\w+/g)].map(x=>x[0]),innate:m[3]}));
 if(JSON.stringify(oldIds)!==JSON.stringify(newIds))throw Error("Native stance combo sequence changed");
 return {source:s,styles:newIds.map(x=>({style:x.style,motions:x.motions.length,innate:x.innate}))};
}
const nativePresetPath="epicfight/weapon/WukongWeaponCapabilityPresets.java";
const nativePresetPin="b185eccfabe3a547ff5db17fe74e7f4d7c81de80";
const inputGateSource="package com.p1nero.wukong.mixin;\n\nimport com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;\nimport com.p1nero.wukong.epicfight.skill.WukongSkills;\nimport com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive;\nimport com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;\nimport net.minecraft.server.level.ServerPlayer;\nimport net.neoforged.neoforge.network.handling.IPayloadContext;\nimport org.spongepowered.asm.mixin.Mixin;\nimport org.spongepowered.asm.mixin.injection.At;\nimport org.spongepowered.asm.mixin.injection.Inject;\nimport org.spongepowered.asm.mixin.injection.callback.CallbackInfo;\nimport yesman.epicfight.network.client.CPHandleSkillData;\nimport yesman.epicfight.skill.SkillSlots;\nimport yesman.epicfight.world.capabilities.EpicFightCapabilities;\n\n/** Authorizes only the original physical input bits in the pinned native packet format. */\n@Mixin(targets=\"yesman.epicfight.network.EpicFightServerBoundPayloadHandler\",remap=false)\npublic abstract class WukongNativeInputGateMixin {\n    @Inject(method=\"handleSkillData\",at=@At(\"HEAD\"),cancellable=true,require=1,remap=false)\n    private static void gate(CPHandleSkillData data, IPayloadContext context, CallbackInfo ci) {\n        var id = data.skillDataKey().unwrapKey().orElse(null);\n        if (id == null || !\"wukong\".equals(id.location().getNamespace())) return;\n        // Deny every Wukong key except the exact three original physical input bits.\n        // A client cannot write Focus, damage reduction, perfect dodge, timers, or charge flags.\n        if (!(context.player() instanceof ServerPlayer p) || p.getServer()==null || !p.getServer().isSameThread()\n                || !p.isAlive() || p.isSpectator() || p.isPassenger()\n                || data.skillSlot()!=SkillSlots.WEAPON_INNATE) {\n            ci.cancel(); return;\n        }\n        // Epic Fight 21.17.3.1 encodes the entire array of its default 256-byte\n        // buffer, although the native physical-input value writes only one Boolean.\n        // Admit that exact zero-padded shape and canonical one-byte input only.\n        int length=data.buffer().readableBytes();\n        if (length!=1 && length!=256) {ci.cancel(); return;}\n        int start=data.buffer().readerIndex();\n        if (data.buffer().getUnsignedByte(start)>1) {ci.cancel(); return;}\n        for (int offset=1;offset<length;offset++) {\n            if (data.buffer().getByte(start+offset)!=0) {ci.cancel(); return;}\n        }\n        var patch=EpicFightCapabilities.getServerPlayerPatch(p);\n        if (!StaffPassive.activeStaff(patch) || !patch.isEpicFightMode()) {ci.cancel(); return;}\n        var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);\n        if (innate==null || innate.isDisabled() || !UpdateWeaponInnatePacket.staffInnate(innate.getSkill())\n                || !innate.getDataManager().hasData(data.skillDataKey())) {ci.cancel(); return;}\n        var key=data.skillDataKey();\n        var skill=innate.getSkill();\n        boolean allowed=(key.is(WukongSkillDataKeys.KEY_PRESSING.getKey()) &&\n                (skill==WukongSkills.SMASH_HEAVY_ATTACK || skill==WukongSkills.PILLAR_HEAVY_ATTACK\n                 || skill==WukongSkills.GREATSAGE_HEAVY_ATTACK))\n                || ((key.is(WukongSkillDataKeys.Thrust_KEY_PRESSING.getKey())\n                     || key.is(WukongSkillDataKeys.IS_ATTACK_KEY_DOWN.getKey()))\n                     && skill==WukongSkills.THRUST_HEAVY_ATTACK);\n        if (!allowed) ci.cancel();\n    }\n}\n";
const inputGateConfig="{\n  \"required\": true,\n  \"minVersion\": \"0.8\",\n  \"compatibilityLevel\": \"JAVA_21\",\n  \"package\": \"com.p1nero.wukong.mixin\",\n  \"mixins\": [\n    \"WukongNativeInputGateMixin\"\n  ],\n  \"injectors\": {\n    \"defaultRequire\": 1\n  },\n  \"client\": [\n    \"ItemRendererMixin\"\n  ]\n}\n";
function migrateStaffRenderer(path,source){
 const one=(s,a,b)=>{if(s.split(a).length!==2)throw Error(path+": unexpected anchor "+a);return s.replace(a,()=>b)};
 let s=source;
 if(path.endsWith("/JinGuBang.java")||path.endsWith("/TestStaff.java")||path.endsWith("/RedTide.java")){
  s=one(s,"import net.minecraft.world.item.Tier;","import net.minecraft.world.item.Tier;\nimport net.minecraft.world.item.SwordItem;");
  s=one(s,"super(tier, damageIn, speedIn, builder);","super(builder.attributes(SwordItem.createAttributes(tier, damageIn, speedIn)));");
  if(!path.endsWith("/JinGuBang.java"))return s;
  s=one(s,"import net.minecraftforge.client.extensions.common.IClientItemExtensions;","import software.bernie.geckolib.animatable.client.GeoRenderProvider;");
  s=one(s,"import net.minecraft.world.level.Level;","import net.minecraft.world.item.Item;");
  s=s.replaceAll("software.bernie.geckolib.core.animatable.instance.","software.bernie.geckolib.animatable.instance.")
     .replaceAll("software.bernie.geckolib.core.animation.","software.bernie.geckolib.animation.")
     .replaceAll("software.bernie.geckolib.core.object.PlayState","software.bernie.geckolib.animation.PlayState");
  s=one(s,"@Nullable Level p_41422_","Item.TooltipContext context");
  s=one(s,"super.appendHoverText(itemStack, p_41422_, list, p_41424_);","super.appendHoverText(itemStack, context, list, p_41424_);");
  s=one(s,"public void initializeClient(Consumer<IClientItemExtensions> consumer)","public void createGeoRenderer(Consumer<GeoRenderProvider> consumer)");
  s=one(s,"new IClientItemExtensions()","new GeoRenderProvider()");
  s=one(s,"getCustomRenderer()","getGeoItemRenderer()");
  return s;
 }
 if(path.endsWith("/WukongItems.java")){
  const old=[...s.matchAll(/\.defaultDurability\((\d+)\)/g)].map(x=>x[1]);
  if(old.length!==7)throw Error("Unexpected durability schema");
  s=s.replaceAll(".defaultDurability(",".durability(");
  return s;
 }
 if(path.endsWith("/AnimationJudge.java")){
  // Preserve every animation membership and its order, but resolve after the registry loads.
  const groups=[...source.matchAll(/\b(Glow|ZERO_STOR|ONE_STOR|TWO_STOR|THREE_STOR|FOUR_STOR|GH)\s*=\s*Arrays\.asList\(([\s\S]*?)\);/g)];
  if(groups.length!==7)throw Error("Unexpected animation classification groups");
  const methods={Glow:"isGlow",ZERO_STOR:"isZero",ONE_STOR:"isQie",TWO_STOR:"isTwo",THREE_STOR:"isThree",FOUR_STOR:"isFour",GH:"isGh"};
  let out=`package com.p1nero.wukong.client;

import com.p1nero.wukong.epicfight.animation.WukongAnimations;
import com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;
import yesman.epicfight.api.animation.AnimationManager;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.skill.SkillSlots;

public final class AnimationJudge {
    private AnimationJudge() {}
    private static boolean contains(StaticAnimation animation, AnimationManager.AnimationAccessor<?>... accessors) {
        if (animation==null) return false;
        for (var accessor:accessors) if (accessor!=null && accessor.get()==animation) return true;
        return false;
    }
`;
  for(const g of groups){
    const entries=[...g[2].matchAll(/WukongAnimations\.\s*\w+/g)].map(x=>x[0].replace(/\s+/g,""));
    if(!entries.length)throw Error("Empty original animation group");
    out+=`    public static boolean ${methods[g[1]]}(StaticAnimation animation) {
        return contains(animation,${entries.join(", ")});
    }
`;
  }
  out+=`    public static boolean isCharging(LocalPlayerPatch patch) {
        if (patch==null) return false;
        var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
        return innate!=null && UpdateWeaponInnatePacket.staffInnate(innate.getSkill())
                && UpdateWeaponInnatePacket.isCharging(innate.getDataManager());
    }
}
`;
  return out;
 }
 if(path.endsWith("/JinGuBangRenderer.java")){
  if(!s.includes("textures/item/jingubang/jingubang6.png")||!s.includes("MAX_CZLT>4"))throw Error("Unexpected renderer source");
  return `package com.p1nero.wukong.item.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.p1nero.wukong.WukongMoveset;
import com.p1nero.wukong.client.AnimationJudge;
import com.p1nero.wukong.epicfight.WukongSkillSlots;
import com.p1nero.wukong.epicfight.WukongStyles;
import com.p1nero.wukong.epicfight.skill.custom.wukong.StaffPassive;
import com.p1nero.wukong.epicfight.skill.custom.wukong.StaffStance;
import com.p1nero.wukong.item.JinGuBang;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.model.DefaultedItemGeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import yesman.epicfight.api.animation.types.StaticAnimation;
import yesman.epicfight.client.world.capabilites.entitypatch.player.LocalPlayerPatch;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;

/** Native staff artwork identifiers retained; assets and remote rendering are separate acceptance gates. */
public class JinGuBangRenderer extends GeoItemRenderer<JinGuBang> {
    public static int MAX_CZLT=0;
    private static final int TOTAL_TEXTURES=20;
    public JinGuBangRenderer() {
        super(new DefaultedItemGeoModel<JinGuBang>(ResourceLocation.fromNamespaceAndPath(WukongMoveset.MOD_ID,"jingubang")));
    }

    private LocalPlayerPatch localHeldPatch() {
        var mc=Minecraft.getInstance();
        if (mc.player==null || getCurrentItemStack()==null || getCurrentItemStack()!=mc.player.getMainHandItem()) return null;
        if (renderPerspective!=ItemDisplayContext.FIRST_PERSON_LEFT_HAND
                && renderPerspective!=ItemDisplayContext.FIRST_PERSON_RIGHT_HAND
                && renderPerspective!=ItemDisplayContext.THIRD_PERSON_LEFT_HAND
                && renderPerspective!=ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return null;
        var patch=EpicFightCapabilities.getLocalPlayerPatch(mc.player);
        return StaffPassive.activeStaff(patch)?patch:null;
    }

    private static StaticAnimation activeAnimation(LocalPlayerPatch patch) {
        if (patch==null || patch.getAnimator()==null) return null;
        var player=patch.getAnimator().getPlayerFor(null);
        if (player==null) return null;
        var accessor=player.getRealAnimation();
        return accessor==null?null:accessor.get();
    }

    private static int focus(LocalPlayerPatch patch) {
        if(patch==null) return 0;
        var innate=patch.getSkill(SkillSlots.WEAPON_INNATE);
        return innate==null?0:Math.clamp(innate.getStack(),0,4);
    }

    private static boolean greatSage(LocalPlayerPatch patch) {
        if(patch==null) return false;
        var stance=patch.getSkill(WukongSkillSlots.STAFF_STYLE);
        return stance!=null && stance.getSkill() instanceof StaffStance style
                && style.getStyle(stance)==WukongStyles.GREATSAGE;
    }

    private static ResourceLocation texture(int n) {
        return ResourceLocation.fromNamespaceAndPath(WukongMoveset.MOD_ID,"textures/item/jingubang/jingubang"+n+".png");
    }

    @Override
    public ResourceLocation getTextureLocation(JinGuBang item) {
        var patch=localHeldPatch();
        if(greatSage(patch)) return texture(6);
        boolean glow=patch!=null && ((AnimationJudge.isCharging(patch)&&focus(patch)>=1)
                || AnimationJudge.isGlow(activeAnimation(patch)));
        // Derive the pulse from game ticks, not frame rate or number of rendered stacks.
        MAX_CZLT=glow?1+(int)((patch.getOriginal().level().getGameTime()/TOTAL_TEXTURES)%4):0;
        return texture(MAX_CZLT);
    }

    private static int tint(int original,int r,int g,int b) {
        return (original & 0xff000000)|(r<<16)|(g<<8)|b;
    }

    @Override
    public void actuallyRender(PoseStack poseStack,JinGuBang item,BakedGeoModel model,RenderType renderType,
            MultiBufferSource bufferSource,VertexConsumer buffer,boolean isReRender,float partialTick,
            int packedLight,int packedOverlay,int colour) {
        var patch=localHeldPatch();
        if(patch!=null) {
            var animation=activeAnimation(patch);
            int stack=focus(patch);
            boolean charging=AnimationJudge.isCharging(patch);
            boolean active=patch.getEntityState()!=null && patch.getEntityState().getLevel()!=3;
            if(greatSage(patch)) {
                colour=0x80ff461e;
                packedLight=LightTexture.FULL_BRIGHT;
            }
            if((active&&AnimationJudge.isGlow(animation))||(charging&&stack>=1)) packedLight=LightTexture.FULL_BRIGHT;
            if(active&&AnimationJudge.isQie(animation)) colour=tint(colour,255,222,200);
            if((active&&AnimationJudge.isTwo(animation))||(charging&&stack==2)) colour=tint(colour,255,215,50);
            if((active&&AnimationJudge.isThree(animation))||(charging&&stack==3)) colour=tint(colour,255,172,27);
            if((active&&AnimationJudge.isFour(animation))||(charging&&stack==4)) colour=tint(colour,255,70,30);
        }
        super.actuallyRender(poseStack,item,model,renderType,bufferSource,buffer,isReRender,partialTick,packedLight,packedOverlay,colour);
    }
}
`;
 }
 throw Error("Unknown renderer source "+path);
}
const staffRendererPins={
  "item/JinGuBang.java": "06fd823f48fc8aaf3addd59547e69d8d0554b990",
  "item/client/JinGuBangRenderer.java": "23d7c2bcfd669798d41629a6b4e084f47a0cfeb2",
  "client/AnimationJudge.java": "70edffc7cb89803840aefaf021c3ee6ac585b230",
  "item/TestStaff.java": "93fcbe162e57442520baf2e45d7f4cfe918b72a5",
  "item/RedTide.java": "ba045f9b7d4d740c134a08e8434c6259c9fe6007",
  "item/WukongItems.java": "939ea644997922214958b0210275146e87f1573b"
};
const replacements={
  "capability/WKCapabilityProvider.java": "package com.p1nero.wukong.capability;\n\nimport com.mojang.serialization.Codec;\nimport com.p1nero.wukong.WukongMoveset;\nimport java.util.Optional;\nimport net.neoforged.bus.api.IEventBus;\nimport net.neoforged.neoforge.attachment.AttachmentType;\nimport net.neoforged.neoforge.registries.DeferredHolder;\nimport net.neoforged.neoforge.registries.DeferredRegister;\nimport net.neoforged.neoforge.registries.NeoForgeRegistries;\n\n/** Only the original last-dodge identity persists. No transient combat state copies on death. */\npublic final class WKCapabilityProvider {\n    private static final DeferredRegister<AttachmentType<?>> TYPES=DeferredRegister.create(\n            NeoForgeRegistries.ATTACHMENT_TYPES,WukongMoveset.MOD_ID);\n    private static final Codec<Optional<WKPlayer>> CODEC=Codec.STRING.xmap(value->{\n        WKPlayer player=new WKPlayer();player.setLastDodgeSkill(value);return Optional.of(player);\n    },value->value.map(WKPlayer::getLastDodgeSkill).orElse(\"\"));\n    public static final DeferredHolder<AttachmentType<?>,AttachmentType<Optional<WKPlayer>>> WK_PLAYER=\n            TYPES.register(\"wk_player\",()->AttachmentType.builder(()->Optional.of(new WKPlayer()))\n                    .serialize(CODEC).copyOnDeath().build());\n    private WKCapabilityProvider(){}\n    public static void register(IEventBus bus){TYPES.register(bus);}\n}\n",
  "network/packet/BasePacket.java": "package com.p1nero.wukong.network.packet;\nimport net.minecraft.network.FriendlyByteBuf;\nimport net.minecraft.world.entity.player.Player;\n/** Original message bodies. Invocation is restricted by direction-specific native registration. */\npublic interface BasePacket {\n    void encode(FriendlyByteBuf buffer);\n    void execute(Player player);\n}\n",
  "network/PacketHandler.java": "package com.p1nero.wukong.network;\n\nimport com.p1nero.wukong.epicfight.skill.custom.wukong.UpdateWeaponInnatePacket;\nimport com.p1nero.wukong.network.packet.BasePacket;\nimport com.p1nero.wukong.network.packet.client.AddEntityAfterImageParticle;\nimport com.p1nero.wukong.network.packet.client.AddEntityAfterImageWithTextureParticle;\nimport com.p1nero.wukong.network.packet.client.ClientSyncPlayerCapabilityPacket;\nimport com.p1nero.wukong.network.packet.client.PillarFovPacket;\nimport com.p1nero.wukong.network.packet.server.PlayStaffFlowerPacket;\nimport io.netty.buffer.Unpooled;\nimport java.util.Optional;\nimport net.minecraft.network.FriendlyByteBuf;\nimport net.minecraft.network.RegistryFriendlyByteBuf;\nimport net.minecraft.network.codec.StreamCodec;\nimport net.minecraft.network.protocol.common.custom.CustomPacketPayload;\nimport net.minecraft.resources.ResourceLocation;\nimport net.minecraft.server.level.ServerPlayer;\nimport net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;\n\n/** Staff-only direction-specific payloads. Arbitrary client capability NBT is not registered.\n * Compile-stage migration; not permission to activate the provider.\n */\npublic final class PacketHandler {\n    public static final Object INSTANCE=new Object();\n    private static final int MAX=512;\n    private PacketHandler(){}\n    public record Request(int kind,byte[] body) implements CustomPacketPayload {\n        public static final Type<Request> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(\"wukong\",\"staff_request\"));\n        public static final StreamCodec<RegistryFriendlyByteBuf,Request> CODEC=StreamCodec.of(\n                (buffer,value)->{buffer.writeVarInt(value.kind);buffer.writeByteArray(value.body);},\n                buffer->new Request(buffer.readVarInt(),buffer.readByteArray(MAX)));\n        public Type<Request> type(){return TYPE;}\n    }\n    public record Feedback(int kind,byte[] body) implements CustomPacketPayload {\n        public static final Type<Feedback> TYPE=new Type<>(ResourceLocation.fromNamespaceAndPath(\"wukong\",\"staff_feedback\"));\n        public static final StreamCodec<RegistryFriendlyByteBuf,Feedback> CODEC=StreamCodec.of(\n                (buffer,value)->{buffer.writeVarInt(value.kind);buffer.writeByteArray(value.body);},\n                buffer->new Feedback(buffer.readVarInt(),buffer.readByteArray(MAX)));\n        public Type<Feedback> type(){return TYPE;}\n    }\n    public static void register(RegisterPayloadHandlersEvent event){\n        var registrar=event.registrar(\"staff-port-1\");\n        registrar.playToServer(Request.TYPE,Request.CODEC,(message,context)->{\n            if(context.player() instanceof ServerPlayer player&&player.getServer()!=null&&player.getServer().isSameThread()){\n                decodeRequest(message).ifPresent(packet->packet.execute(player));\n            }\n        });\n        registrar.playToClient(Feedback.TYPE,Feedback.CODEC,(message,context)->{\n            decodeFeedback(message).ifPresent(packet->packet.execute(context.player()));\n        });\n    }\n    private static byte[] encode(BasePacket value){\n        var buf=new FriendlyByteBuf(Unpooled.buffer(32,MAX));\n        try{value.encode(buf);byte[] bytes=new byte[buf.readableBytes()];buf.readBytes(bytes);return bytes;}\n        finally{buf.release();}\n    }\n    public static Optional<Request> request(BasePacket value){\n        int kind=value instanceof UpdateWeaponInnatePacket?0:value instanceof PlayStaffFlowerPacket?1:-1;\n        return kind<0?Optional.empty():Optional.of(new Request(kind,encode(value)));\n    }\n    public static Optional<Feedback> feedback(BasePacket value){\n        int kind=value instanceof AddEntityAfterImageParticle?0:value instanceof AddEntityAfterImageWithTextureParticle?1:\n                value instanceof PillarFovPacket?2:value instanceof ClientSyncPlayerCapabilityPacket?3:-1;\n        return kind<0?Optional.empty():Optional.of(new Feedback(kind,encode(value)));\n    }\n    private static Optional<BasePacket> decodeRequest(Request value){\n        if(value.body.length>MAX)return Optional.empty();\n        var buf=new FriendlyByteBuf(Unpooled.wrappedBuffer(value.body));\n        try{\n            BasePacket packet=switch(value.kind){\n                case 0 -> UpdateWeaponInnatePacket.decode(buf);\n                case 1 -> PlayStaffFlowerPacket.decode(buf);\n                default -> null;\n            };\n            return packet==null||buf.isReadable()?Optional.empty():Optional.of(packet);\n        }catch(RuntimeException malformed){return Optional.empty();}\n        finally{buf.release();}\n    }\n    private static Optional<BasePacket> decodeFeedback(Feedback value){\n        if(value.body.length>MAX)return Optional.empty();\n        var buf=new FriendlyByteBuf(Unpooled.wrappedBuffer(value.body));\n        try{\n            BasePacket packet=switch(value.kind){\n                case 0 -> AddEntityAfterImageParticle.decode(buf);\n                case 1 -> AddEntityAfterImageWithTextureParticle.decode(buf);\n                case 2 -> PillarFovPacket.decode(buf);\n                case 3 -> ClientSyncPlayerCapabilityPacket.decode(buf);\n                default -> null;\n            };\n            return packet==null||buf.isReadable()?Optional.empty():Optional.of(packet);\n        }catch(RuntimeException malformed){return Optional.empty();}\n        finally{buf.release();}\n    }\n}\n",
  "network/PacketRelay.java": "package com.p1nero.wukong.network;\n\nimport com.p1nero.wukong.capability.WKCapabilityProvider;\nimport com.p1nero.wukong.network.packet.BasePacket;\nimport com.p1nero.wukong.network.packet.client.ClientSyncPlayerCapabilityPacket;\nimport net.minecraft.client.player.LocalPlayer;\nimport net.minecraft.nbt.CompoundTag;\nimport net.minecraft.resources.ResourceKey;\nimport net.minecraft.server.level.ServerPlayer;\nimport net.minecraft.world.level.Level;\nimport net.neoforged.neoforge.network.PacketDistributor;\nimport net.neoforged.neoforge.server.ServerLifecycleHooks;\n\n/** Native NeoForge distribution with the original call shapes. */\npublic final class PacketRelay {\n    private PacketRelay(){}\n    public static void sendToPlayer(Object handler,BasePacket message,ServerPlayer player){\n        if(handler==PacketHandler.INSTANCE&&player!=null)PacketHandler.feedback(message).ifPresent(p->PacketDistributor.sendToPlayer(player,p));\n    }\n    public static void sendToNear(Object handler,BasePacket message,double x,double y,double z,double radius,ResourceKey<Level> dimension){\n        var server=ServerLifecycleHooks.getCurrentServer();var level=server==null?null:server.getLevel(dimension);\n        if(handler==PacketHandler.INSTANCE&&level!=null&&Double.isFinite(x+y+z+radius)&&radius>0&&radius<=128)\n            PacketHandler.feedback(message).ifPresent(p->PacketDistributor.sendToPlayersNear(level,null,x,y,z,radius,p));\n    }\n    public static void sendToAll(Object handler,BasePacket message){\n        if(handler==PacketHandler.INSTANCE)PacketHandler.feedback(message).ifPresent(PacketDistributor::sendToAllPlayers);\n    }\n    public static void sendToServer(Object handler,BasePacket message){\n        if(handler==PacketHandler.INSTANCE)PacketHandler.request(message).ifPresent(PacketDistributor::sendToServer);\n    }\n    public static void sendToDimension(Object handler,BasePacket message,ResourceKey<Level> dimension){\n        var server=ServerLifecycleHooks.getCurrentServer();var level=server==null?null:server.getLevel(dimension);\n        if(handler==PacketHandler.INSTANCE&&level!=null)PacketHandler.feedback(message).ifPresent(p->PacketDistributor.sendToPlayersInDimension(level,p));\n    }\n    public static void syncPlayer(ServerPlayer player){\n        player.getData(WKCapabilityProvider.WK_PLAYER).ifPresent(state->{\n            CompoundTag tag=new CompoundTag();state.saveNBTData(tag);\n            sendToPlayer(PacketHandler.INSTANCE,new ClientSyncPlayerCapabilityPacket(tag),player);\n        });\n    }\n    /** No arbitrary client-to-server persisted data. Dodge replacement still needs server ownership migration. */\n    public static void syncPlayer(LocalPlayer ignored){}\n}\n",
  "network/packet/server/PlayStaffFlowerPacket.java": "package com.p1nero.wukong.network.packet.server;\n\nimport com.p1nero.wukong.Config;\nimport com.p1nero.wukong.epicfight.animation.WukongAnimations;\nimport com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;\nimport com.p1nero.wukong.epicfight.skill.WukongSkills;\nimport com.p1nero.wukong.epicfight.weapon.WukongWeaponCategories;\nimport com.p1nero.wukong.network.packet.BasePacket;\nimport net.minecraft.network.FriendlyByteBuf;\nimport net.minecraft.server.level.ServerPlayer;\nimport net.minecraft.world.entity.player.Player;\nimport yesman.epicfight.skill.SkillSlots;\nimport yesman.epicfight.world.capabilities.EpicFightCapabilities;\n\n/** Original staff-spin animations and stamina cost. Admission is server-owned. */\npublic record PlayStaffFlowerPacket(boolean isTwoHand) implements BasePacket {\n    public void encode(FriendlyByteBuf buffer){buffer.writeBoolean(isTwoHand);}\n    public static PlayStaffFlowerPacket decode(FriendlyByteBuf buffer){return new PlayStaffFlowerPacket(buffer.readBoolean());}\n    public void execute(Player player){\n        if(!(player instanceof ServerPlayer p)||p.getServer()==null||!p.getServer().isSameThread()||!p.isAlive()\n                ||p.isSpectator()||p.isPassenger()||!p.onGround()||p.isUsingItem())return;\n        var patch=EpicFightCapabilities.getServerPlayerPatch(p);\n        if(patch==null||!patch.isEpicFightMode()||!WukongWeaponCategories.isWeaponValid(patch))return;\n        var state=patch.getEntityState();\n        if(state==null||patch.isStunned()||patch.isHoldingAny()||state.attacking()||state.inaction()||state.hurt()\n                ||state.knockDown()||!state.canUseSkill())return;\n        var passive=patch.getSkill(SkillSlots.WEAPON_PASSIVE);\n        if(passive==null||passive.isEmpty()||passive.getSkill()!=WukongSkills.STAFF_SPIN)return;\n        var manager=passive.getDataManager();var key=WukongSkillDataKeys.PLAYING_STAFF_SPIN;\n        if(!manager.hasData(key)||Boolean.TRUE.equals(manager.getDataValue(key)))return;\n        float cost=Config.STAFF_FLOWER_STAMINA_CONSUME.get().floatValue();\n        if(!Float.isFinite(cost)||cost<0||!patch.hasStamina(cost))return;\n        manager.setDataSync(key,true);\n        patch.setStamina(patch.getStamina()-(p.isCreative()?0:cost));\n        patch.playAnimationSynchronized(isTwoHand?WukongAnimations.STAFF_SPIN_TWO_HAND_LOOP:WukongAnimations.STAFF_SPIN_ONE_HAND_LOOP,0);\n    }\n}\n"
};
const sourceRoot="src/main/java/com/p1nero/wukong/";
const upstreamCommit="8fabccd3e2753907cbb102a8c0d6e84aa150f65c";
const root=dirname(fileURLToPath(import.meta.url));
const args=process.argv.slice(2);
if(args.length!==2)throw Error("Usage: node tools/prepare_wukong_staff_neoforge.mjs <exact-upstream-checkout> <new-output>");
const upstream=resolve(args[0]), output=resolve(args[1]);
const hash=b=>createHash("sha1").update("blob "+b.length+"\0").update(b).digest("hex");
const keyBytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+"epicfight/skill/WukongSkillDataKeys.java"]);
if(hash(keyBytes)!=="0ad1c2ca1b4f752ae4331dc7fc84282e1faaa8e0")throw Error("Unexpected native data schema");
execFileSync(process.execPath,[join(root,"prepare_wukong_staff_registry.mjs"),upstream,output],{stdio:"inherit"});
const files=(dir)=>readdirSync(dir,{withFileTypes:true}).flatMap(e=>e.isDirectory()?files(join(dir,e.name)):e.name.endsWith(".java")?[join(dir,e.name)]:[]);
const javaRoot=join(output,sourceRoot);
const registryAudit=[];
for(const spec of nativeRegistrySpecs){
 const [name,expectedHash]=spec;
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected upstream registry blob: "+name);
 const path=join(javaRoot,name);
 const result=migrateNativeRegistry(readFileSync(path,"utf8"),spec);
 writeFileSync(path,result.source);
 registryAudit.push({path:name,holders:result.holders,ids:result.ids});
}
const configPath=join(javaRoot,"Config.java");
const configBytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+"Config.java"]);
if(hash(configBytes)!=="07047336918c90d4f7906ab7f1b5f52ea9901046")throw Error("Unexpected upstream config blob");
writeFileSync(configPath,migrateNativeConfig(readFileSync(configPath,"utf8")));
const itemStateAudit=[];
for(const [name,expectedHash] of Object.entries(itemStateSpecs)){
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected upstream item/animation state blob: "+name);
 const path=join(javaRoot,name);
 const before=readFileSync(path,"utf8");
 const migrated=migrateStaffItemState(name,before);
 if(migrated===before)throw Error("Expected item/animation state migration: "+name);
 writeFileSync(path,migrated);
 itemStateAudit.push(name);
}
writeFileSync(join(javaRoot,"item/StaffItemState.java"),staffItemStateSource,{flag:"wx"});
const animationEventAudit=[];
for(const [name,expectedHash] of Object.entries(animationEventSpecs)){
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected animation event source blob: "+name);
 const path=join(javaRoot,name), before=readFileSync(path,"utf8");
 const migrated=typedAnimationEvents(before,javaMask);
 if(!migrated.typed||migrated.source.replaceAll("<AnimationEvent.E0>","")!==before)
   throw Error("Animation event body or timing changed: "+name);
 writeFileSync(path,migrated.source);
 animationEventAudit.push({path:name,typed:migrated.typed,named:migrated.named});
}
const stanceAudit=[];
for(const [name,expectedHash] of Object.entries(stancePins)){
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected stance source blob: "+name);
 const path=join(javaRoot,name),before=readFileSync(path,"utf8"),after=migrateStance(name,before);
 if(after===before)throw Error("Expected stance migration: "+name);
 writeFileSync(path,after);
 stanceAudit.push(name);
}
const staffCombatAudit=[];
for(const [name,expectedHash] of Object.entries(staffCombatPins)){
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected combat source blob: "+name);
 const path=join(javaRoot,name),before=readFileSync(path,"utf8"),after=migrateStaffCombat(name,before);
 if(after===before)throw Error("Expected staff combat migration: "+name);
 writeFileSync(path,after);
 staffCombatAudit.push(name);
}
const heavyListenerAudit=[];
for(const [name,expectedHash] of Object.entries(heavyListenerPins)){
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected heavy listener source blob: "+name);
 const path=join(javaRoot,name),before=readFileSync(path,"utf8"),result=migrateHeavyListeners(name,before,javaMask);
 writeFileSync(path,result.source);
 heavyListenerAudit.push({path:name,original:result.originalListeners,native:result.nativeListeners,movement:result.movementListeners});
}
const heavyExecutionAudit=[];
for(const [name,expectedHash] of Object.entries(heavyExecutionPins)){
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected heavy execution source blob: "+name);
 const path=join(javaRoot,name),before=readFileSync(path,"utf8"),after=migrateHeavyExecution(name,before);
 if([...after.matchAll(/public Builder\(\)/g)].length!==1||after.includes("FriendlyByteBuf"))throw Error("Incomplete heavy execution migration: "+name);
 writeFileSync(path,after);
 heavyExecutionAudit.push(name);
}
const presetBytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+nativePresetPath]);
if(hash(presetBytes)!==nativePresetPin)throw Error("Unexpected native preset source blob");
const presetFile=join(javaRoot,nativePresetPath);
const presetAudit=migrateWeaponPreset(readFileSync(presetFile,"utf8"));
writeFileSync(presetFile,presetAudit.source);
writeFileSync(join(javaRoot,"mixin/WukongNativeInputGateMixin.java"),inputGateSource,{flag:"wx"});
// The runtime resource stage below installs this required input guard explicitly.
const guardResources=join(output,"staff-port-required-resources");
mkdirSync(guardResources,{recursive:true});
writeFileSync(join(guardResources,"wukong.staff_input_guard.mixins.json"),inputGateConfig,{flag:"wx"});
const staffRendererAudit=[];
for(const [name,expectedHash] of Object.entries(staffRendererPins)){
 const bytes=execFileSync("git",["-C",upstream,"show",upstreamCommit+":"+sourceRoot+name]);
 if(hash(bytes)!==expectedHash)throw Error("Unexpected staff renderer source blob: "+name);
 const path=join(javaRoot,name),before=readFileSync(path,"utf8"),after=migrateStaffRenderer(name,before);
 if(after===before)throw Error("Expected staff renderer migration: "+name);
 writeFileSync(path,after);
 staffRendererAudit.push(name);
}
const registry=join(javaRoot,"epicfight/skill/WukongSkillDataKeys.java");
const keys=migrateDataKeyRegistry(readFileSync(registry,"utf8"));
writeFileSync(registry,keys.source);
let calls=0,callFiles=0;
for(const p of files(javaRoot)){
 if(p===registry)continue;
 const before=readFileSync(p,"utf8");
 const result=migrateDataCalls(before,keys.schema);
 let s=result.source;
 if(result.count){calls+=result.count;callFiles++;}
 s=s.replace(/\.getCapability\(\s*WKCapabilityProvider\.WK_PLAYER\s*\)/g,".getData(WKCapabilityProvider.WK_PLAYER)");
 s=s.replace(/net\.minecraftforge\.api\.distmarker\./g,"net.neoforged.api.distmarker.")
     .replace(/net\.minecraftforge\.eventbus\.api\./g,"net.neoforged.bus.api.")
     .replace(/net\.minecraftforge\.fml\.event\.lifecycle\./g,"net.neoforged.fml.event.lifecycle.")
     .replace(/net\.minecraftforge\.common\.MinecraftForge/g,"net.neoforged.neoforge.common.NeoForge")
     .replace(/\bMinecraftForge\.EVENT_BUS\b/g,"NeoForge.EVENT_BUS")
     .replace(/import net\.minecraftforge\.fml\.common\.Mod;/g,"import net.neoforged.fml.common.Mod;\nimport net.neoforged.fml.common.EventBusSubscriber;")
     .replace(/@Mod\.EventBusSubscriber\b/g,"@EventBusSubscriber")
     .replace(/Mod\.EventBusSubscriber\.Bus\b/g,"EventBusSubscriber.Bus");
 if(s!==before)writeFileSync(p,s);
}
for(const [name,content] of Object.entries(replacements))writeFileSync(join(javaRoot,name),content);
const main=join(javaRoot,"WukongMoveset.java");
let s=readFileSync(main,"utf8");
if(!s.includes("PacketHandler.register();"))throw Error("Unexpected old network registration");
s=s.replace("PacketHandler.register();","bus.addListener(PacketHandler::register);\n        com.p1nero.wukong.capability.WKCapabilityProvider.register(bus);");
const hookAnchor="bus.addListener(PacketHandler::register);";
if(s.split(hookAnchor).length!==2)throw Error("Native entrypoint hook anchor mismatch");
s=s.replace(hookAnchor,()=>hookAnchor+"\n        yesman.epicfight.api.event.EpicFightEventHooks.Registry.WEAPON_CAPABILITY_PRESET.registerEvent(com.p1nero.wukong.epicfight.weapon.WukongWeaponCapabilityPresets::register);");
writeFileSync(main,s);
const staffClosure=migrateStaffRuntime(output);
const staffResources=prepareStaffResources(upstream,output);
const manifest=JSON.parse(readFileSync(join(output,"MIGRATION_STAGE.json"),"utf8"));
Object.assign(manifest,{stage:"staff-only native source and resources; runtime acceptance required",playable:false,nativeDataKeys:keys.schema.length,
    migratedDataCalls:calls,migratedDataCallFiles:callFiles,migratedNativeRegistries:registryAudit,migratedConfig:true,migratedStaffItemState:itemStateAudit,migratedAnimationEvents:animationEventAudit,migratedStanceControl:stanceAudit,migratedStaffCombat:staffCombatAudit,migratedHeavyListeners:heavyListenerAudit,migratedHeavyExecution:heavyExecutionAudit,migratedWeaponPreset:presetAudit.styles,nativeInputGuardRequired:true,migratedStaffRenderer:staffRendererAudit,isolatedStaffVisualScope:true,registryIds:keys.schema.map(x=>x.id),
    staffClosure,staffResources,remaining:["Native dedicated server, real client and combat/state equivalence acceptance","Staff-only reachability and native input authorization runtime audit","Sans custody integration and provider admission after acceptance"]});
writeFileSync(join(output,"MIGRATION_STAGE.json"),JSON.stringify(manifest,null,2)+"\n");
console.log("Prepared native staff candidate: "+staffClosure.sourceFiles+" Java files, "+keys.schema.length+" original native keys, "+staffResources.assets+" source-pinned assets; runtime acceptance required.");
