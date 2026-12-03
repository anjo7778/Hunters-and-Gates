// Source-only migration stage, not a playable mod or a release builder.
// Uses Node.js 20+ and a local checkout of the exact upstream revision.
// Does not copy resources, compiled classes, binaries, or edit the upstream checkout.
import {readFileSync, writeFileSync, mkdirSync, existsSync} from "node:fs";
import {resolve, join, dirname} from "node:path";
import {execFileSync} from "node:child_process";
import {createHash} from "node:crypto";
const upstreamCommit="8fabccd3e2753907cbb102a8c0d6e84aa150f65c";
const sourceRoot="src/main/java/com/p1nero/wukong/";
const expected={
  "epicfight/skill/WukongSkills.java": "c1e66b63df53814a778e0fb9482b61372b7e0dd9",
  "epicfight/skill/custom/wukong/StaffStance.java": "d339100a3737f3a82b9e76a093879b56bf367585",
  "epicfight/skill/custom/wukong/SmashHeavyAttack.java": "ac4083e3d25e09a32fdd09b404c3f72802cfa472",
  "epicfight/skill/custom/wukong/PillarHeavyAttack.java": "3c7c4ac2fd49005808ebc0d316c04c65920eab53",
  "epicfight/skill/custom/wukong/ThrustHeavyAttack.java": "d0030b789d56f0ed8dcf4a75c3e17e24fa8e4494",
  "epicfight/skill/custom/wukong/GreatSageHeavyAttack.java": "89c1ebc1796e570f1a864e7f1970b0d9351e9d60",
  "epicfight/skill/custom/wukong/WukongDodgeSkill.java": "afb7b0c8c243f478d249533b875badfb0814dda6",
  "epicfight/skill/custom/wukong/StaffPassive.java": "8e070cbff6b3753d4e0133dd0e2fd22d638dc5d6",
  "client/keymapping/WukongKeyMappings.java": "bbd2b10a80584c42219e74fbefebc1afdea79d7e",
  "WukongMoveset.java": "f2c14b332c71064eb8408485e513b6e049c0153c"
};
function migrateStaffRegistry(sources) {
 const out={...sources};
 const replaceOnce=(s,old,value)=>{if(s.split(old).length!==2)throw new Error("Missing or duplicate migration anchor: "+old);return s.replace(old,value);};
 const prefix="epicfight/skill/custom/wukong/";
 for(const type of ["StaffStance","SmashHeavyAttack","PillarHeavyAttack","ThrustHeavyAttack","GreatSageHeavyAttack","WukongDodgeSkill"]){
  const p=prefix+type+".java";
  let s=out[p];
  s=replaceOnce(s,"extends SkillBuilder<"+type+">","extends SkillBuilder<Builder>");
  if(type==="WukongDodgeSkill"){
   s=replaceOnce(s,"public Builder() {\n        }","public Builder() {\n            super(WukongDodgeSkill::new);\n        }");
  }else{
   const declaration="public static class Builder extends SkillBuilder<Builder> {";
   s=replaceOnce(s,declaration,declaration+"\n        public Builder() { super("+type+"::new); }\n");
  }
  out[p]=s;
 }
 out[prefix+"StaffPassive.java"]=replaceOnce(out[prefix+"StaffPassive.java"],"SkillBuilder<? extends Skill> builder","SkillBuilder<?> builder");
 const skillPath="epicfight/skill/WukongSkills.java";
 let s=out[skillPath];
 s=replaceOnce(s,"import net.minecraftforge.eventbus.api.SubscribeEvent;\nimport net.minecraftforge.fml.common.Mod;\nimport yesman.epicfight.api.forgeevent.SkillBuildEvent;","import net.neoforged.neoforge.registries.DeferredRegister;\nimport yesman.epicfight.registry.EpicFightRegistries;");
 s=replaceOnce(s,"@Mod.EventBusSubscriber(modid = WukongMoveset.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD)\npublic class WukongSkills {","public class WukongSkills {\n    public static final DeferredRegister<Skill> REGISTRY = DeferredRegister.create(EpicFightRegistries.Keys.SKILL, WukongMoveset.MOD_ID);");
 s=replaceOnce(s,"                GREATSAGE_STYLE,\n                SPELL_JUXINGSANQI,\n                SPELL_TONGTOUTIEBI,\n                MAGI_ANSHENFA,\n                MAGI_DINGSHENFA,\n                SHEN_WAI_SHEN_FA","                GREATSAGE_STYLE");
 s=replaceOnce(s,"    @SubscribeEvent\n    public static void BuildSkills(SkillBuildEvent event) {\n        SkillBuildEvent.ModRegistryWorker registryWorker = event.createRegistryWorker(WukongMoveset.MOD_ID);","    static {");
 const spellStart="\n        SPELL_JUXINGSANQI = registryWorker.build(";
 if(s.split(spellStart).length!==2)throw new Error("Unexpected spell registry boundary");
 s=s.split(spellStart)[0]+"\n        // Spell implementations remain unregistered during this source-only migration.\n    }\n}\n";
 const re=/([A-Z_]+) = registryWorker\.build\("([a-z_]+)",\s*([A-Za-z]+)::new,\s*/g;
 let matched=0; let result="",pos=0;
 for(const match of s.matchAll(re)){
  const [whole,field,id,clazz]=match;
  const start=match.index+whole.length;
  // Expressions in the pinned registry are only constructor and animation builder chains.
  // Match through the statement terminator; preserve all original animation references.
  const end=s.indexOf(";",start);
  if(end<0)throw new Error("Missing registry terminator");
  let builder=s.slice(start,end).trimEnd();
  if(!builder.endsWith(")"))throw new Error("Unexpected registry statement");
  builder=builder.slice(0,-1).trimEnd();
  if(clazz==="StaffPassive")builder=replaceOnce(builder,"Skill.createBuilder()","Skill.createBuilder(StaffPassive::new)");
  result+=s.slice(pos,match.index)+`REGISTRY.register("${id}", key -> (${field} = ${builder}.build(key)));`;
  pos=end+1;matched++;
 }
 s=result+s.slice(pos);
 if(matched!==10||s.includes("registryWorker.build")||s.includes("SkillBuildEvent"))throw new Error("Expected exactly ten native staff registrations");
 // Epic Fight now provides typed player patch retrieval. Avoid the old Forge capability accessor for this read.
 const oldRead=`        AtomicInteger stack = new AtomicInteger(0);
        player.getCapability(EpicFightCapabilities.CAPABILITY_ENTITY).ifPresent(entityPatch -> {
            if (entityPatch instanceof PlayerPatch<?> patch) {
                stack.set(patch.getSkill(SkillSlots.WEAPON_INNATE).getStack());
            }
        });
        return stack.get();`;
 s=replaceOnce(s,oldRead,`        if (player == null) return 0;
        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        if (patch == null) return 0;
        var innate = patch.getSkill(SkillSlots.WEAPON_INNATE);
        return innate == null || innate.isEmpty() ? 0 : innate.getStack();`);
 s=replaceOnce(s,"import java.util.concurrent.atomic.AtomicInteger;\n","");
 out[skillPath]=s;
 let k=out["client/keymapping/WukongKeyMappings.java"];
 for(const field of ["MAGICARTS_SHENFA","MAGICARTS_FASHU","MAGICARTS_HAOMAO"]){
  k=replaceOnce(k,`        event.register(${field});\n`,"");
  const line=k.split("\n").find(l=>l.includes("public static final MyKeyMapping "+field+" ="));
  if(!line)throw new Error("Missing spell key definition");
  k=replaceOnce(k,line+"\n","");
 }
 // Remove the raw input paths as well as the visible key registration.
 const start=k.indexOf("        @SubscribeEvent\n        public static void onKeyInput(");
 const end=k.indexOf("        public static void heavyAttackKeyPressed(",start);
 if(start<0||end<0)throw new Error("Unexpected spell input boundary");
 k=k.slice(0,start)+k.slice(end);
 out["client/keymapping/WukongKeyMappings.java"]=k;
 let root=out["WukongMoveset.java"];
 root=replaceOnce(root,"import com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;","import com.p1nero.wukong.epicfight.skill.WukongSkillDataKeys;\nimport com.p1nero.wukong.epicfight.skill.WukongSkills;");
 root=replaceOnce(root,"import net.minecraftforge.eventbus.api.IEventBus;","import net.neoforged.bus.api.IEventBus;\nimport net.neoforged.fml.ModContainer;");
 root=replaceOnce(root,"import net.minecraftforge.fml.common.Mod;","import net.neoforged.fml.common.Mod;");
 root=replaceOnce(root,"import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;\n","");
 root=replaceOnce(root,"import net.minecraftforge.fml.ModLoadingContext;\n","");
 root=replaceOnce(root,"public WukongMoveset(){","public WukongMoveset(IEventBus bus, ModContainer container){");
 root=replaceOnce(root,"        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();\n","");
 root=replaceOnce(root,"        WukongSkillDataKeys.DATA_KEYS.register(bus);","        WukongSkillDataKeys.DATA_KEYS.register(bus);\n        WukongSkills.REGISTRY.register(bus);");
 root=replaceOnce(root,"ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, Config.SPEC);","container.registerConfig(ModConfig.Type.COMMON, Config.SPEC);");
 root=replaceOnce(root,"import net.minecraftforge.fml.config.ModConfig;","import net.neoforged.fml.config.ModConfig;");
 // Disable the old hard-coded guide grant; the 1.20.1 NBT implementation is not valid in 1.21.1.
 root=replaceOnce(root,"        fg_bus.addListener(WukongMoveset::onPlayerLoggedIn);\n","");
 const loginStart=root.indexOf("    public static void onPlayerLoggedIn(");
 const loginEnd=root.indexOf("    @SubscribeEvent\n    public static void onEntityDeath(",loginStart);
 if(loginStart<0||loginEnd<0)throw new Error("Unexpected guide boundary");
 root=root.slice(0,loginStart)+root.slice(loginEnd);
 out["WukongMoveset.java"]=root;
 return out;
}

const git=(repo,args)=>execFileSync("git",["-C",repo,...args],{maxBuffer:32*1024*1024});
const blobHash=bytes=>createHash("sha1").update("blob "+bytes.length+"\0").update(bytes).digest("hex");
const args=process.argv.slice(2);
if(args.length!==2)throw new Error("Usage: node tools/prepare_wukong_staff_registry.mjs <upstream-git-checkout> <new-output-directory>");
const upstream=resolve(args[0]), output=resolve(args[1]);
if(existsSync(output))throw new Error("Output must not already exist");
if(git(upstream,["rev-parse","--verify",upstreamCommit+"^{commit}"]).toString().trim()!==upstreamCommit)throw new Error("Missing exact upstream commit");
const inputs={};
for(const [name,hash] of Object.entries(expected)){
 const bytes=git(upstream,["show",upstreamCommit+":"+sourceRoot+name]);
 if(blobHash(bytes)!==hash)throw new Error("Upstream blob mismatch: "+name);
 inputs[name]=bytes.toString("utf8");
}
const outputs=migrateStaffRegistry(inputs);
const sourceFiles=git(upstream,["ls-tree","-r","--name-only",upstreamCommit,"--","src/main/java"]).toString().trim().split("\n").filter(p=>p.endsWith(".java"));
if(sourceFiles.some(p=>!/^src\/main\/java\/[A-Za-z0-9_./]+\.java$/.test(p)||p.split("/").includes("..")))throw new Error("Unexpected upstream source path");
mkdirSync(output,{recursive:true});
for(const path of sourceFiles){
 const relative=path.startsWith(sourceRoot)?path.slice(sourceRoot.length):null;
 const content=relative!==null&&Object.hasOwn(outputs,relative)?outputs[relative]:git(upstream,["show",upstreamCommit+":"+path]);
 const target=join(output,path);
 mkdirSync(dirname(target),{recursive:true});writeFileSync(target,content,{flag:"wx"});
}
for(const notice of ["LICENSE","LICENSE.txt","CREDITS.txt"]){
 writeFileSync(join(output,notice),git(upstream,["show",upstreamCommit+":"+notice]),{flag:"wx"});
}
writeFileSync(join(output,"MIGRATION_STAGE.json"),JSON.stringify({upstream:upstreamCommit,stage:"staff registry and skill-builder migration only",playable:false,staffRegistrations:10,spellRegistrations:0,remaining:["NeoForge capability and attachment migration","network payload and server authority migration","skill data codecs, listener and animation API migration","remaining client and rendering migration","resource rights review and native testing"],changedPaths:Object.keys(outputs).map(p=>sourceRoot+p)},null,2)+"\n",{flag:"wx"});
console.log("Prepared "+sourceFiles.length+" source files; migrated ten native combat registrations, omitted spell grants/inputs. This is NOT a compilable or playable port yet.");
