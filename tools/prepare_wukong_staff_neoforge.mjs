// Exact upstream staff-only source migration. No binary or asset publication.
import {readFileSync,writeFileSync,readdirSync} from "node:fs";
import {resolve,join,dirname} from "node:path";
import {fileURLToPath} from "node:url";
import {execFileSync} from "node:child_process";
import {createHash} from "node:crypto";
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
writeFileSync(main,s);
const manifest=JSON.parse(readFileSync(join(output,"MIGRATION_STAGE.json"),"utf8"));
Object.assign(manifest,{stage:"registry, configuration, typed skill data and direction-specific payload migration",playable:false,nativeDataKeys:keys.schema.length,
    migratedDataCalls:calls,migratedDataCallFiles:callFiles,migratedNativeRegistries:registryAudit,migratedConfig:true,registryIds:keys.schema.map(x=>x.id),
    remaining:["Exact Epic Fight animation/accessor and event listener port","Native stance and dodge synchronization","Skill argument/callback and capability APIs","Weapon moveset registration and GeckoLib client renderer","Staff-only reachability and native input authorization audit","Compile, dedicated server, real client and combat/state equivalence","Asset permissions before distribution"]});
writeFileSync(join(output,"MIGRATION_STAGE.json"),JSON.stringify(manifest,null,2)+"\n");
console.log("Migrated "+keys.schema.length+" original native keys and "+calls+" call sites across "+callFiles+" source files. Compile-stage only.");
