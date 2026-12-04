package com.huntersandgates.test;

import com.huntersandgates.evolution.EvolutionPolicy;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.evolution.system.NpcSystemEnrollment;
import com.huntersandgates.evolution.system.NpcSystemState;
import com.huntersandgates.society.NativeGrowthCarrier;
import com.huntersandgates.society.NativeNpcSystemBridge;
import com.huntersandgates.society.NativeNpcSystemCarrier;
import com.huntersandgates.society.NativeNpcSystemSettings;
import com.huntersandgates.society.NativeSocietyGrowthBridge;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.data.SocietyHunterProfile;
import com.nexshey.huntersociety.guild.NpcGuildBootstrap;
import com.nexshey.huntersociety.hunter.HunterLifeSimulation;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import com.nexshey.huntersociety.simulation.HunterSocietySimulation;
import java.util.ArrayList;
import java.util.Random;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;

/** Controlled registration, real native training and native inline settlement; no fabricated XP callbacks. */
@GameTestHolder("huntersgates")
@PrefixGameTestTemplate(false)
public final class NativeNpcSystemGameTests {
    @GameTest(template="empty",batch="huntersgates_npc_system",timeoutTicks=100)
    public static void nativeEvolutionNpcSystemRegistrationAndActualTrainingReward(GameTestHelper helper) throws Exception {
        var server=helper.getLevel().getServer();
        var source=server.createCommandSourceStack().withPermission(4);
        var original=NativeNpcSystemSettings.snapshot(server);
        boolean originalGrowth=EvolutionPolicyServer.npcGrowthEnabled(server);
        NpcGuildBootstrap.ensureNpcGuildsNow(server);
        var data=HunterSocietySavedData.get(server.overworld());
        for(int cycles=0;cycles<366&&!data.isWorldAgeInitialized();cycles++)HunterSocietySimulation.tick(server);
        helper.assertTrue(data.isWorldAgeInitialized()&&NpcGuildBootstrap.isComplete(server),"Native Society must finish its real initialization");
        var created=new ArrayList<SocietyHunterProfile>();
        try {
            command(helper,"hunternpcsystem disable");
            command(helper,"hunternpcsystem chance 1000000");
            setGrowth(server,true);
            NativeSocietyGrowthBridge.start(server);
            NativeSocietyGrowthBridge.tick(server);
            var ordinary=profile(UUID.randomUUID(),data);
            data.putHunterProfile(ordinary);created.add(ordinary);
            helper.assertTrue(system(ordinary).hg$getNpcSystem()==null,"Disabled installation does not assign a System");
            boolean denied=false;
            try{server.getCommands().getDispatcher().execute("hunternpcsystem enable",source.withPermission(0));}
            catch(com.mojang.brigadier.exceptions.CommandSyntaxException expected){denied=true;}
            helper.assertTrue(denied&&!NativeNpcSystemSettings.snapshot(server).policy().enabled(),"Nonowner cannot enable NPC Systems");
            command(helper,"hunternpcsystem enable");
            helper.assertTrue(system(ordinary).hg$getNpcSystem()==null,"Enabling cannot retrofit the existing identity");
            var restoredOrdinary=SocietyHunterProfile.load(ordinary.save());
            helper.assertTrue(system(restoredOrdinary).hg$getNpcSystem()==null&&system(restoredOrdinary).hg$knownSystemRegistration(),
                "An old native record loaded after enabling is not a new awakening");
            var view=NativeNpcSystemSettings.snapshot(server);
            // Controlled native shell: canonical fields can be assigned after putHunterProfile.
            var lateCanonical=profile(UUID.randomUUID(),data);
            data.putHunterProfile(lateCanonical);created.add(lateCanonical);
            helper.assertTrue(system(lateCanonical).hg$getNpcSystem()==null,
                "An unfinished native registration cannot own a System before the bounded reconciliation");
            lateCanonical.canonical=true;
            NativeSocietyGrowthBridge.tick(server);
            helper.assertTrue(system(lateCanonical).hg$getNpcSystem()==null&&system(lateCanonical).hg$getPendingNpcSystem()==null,
                "Late canonical initialization withdraws the pending candidate rather than assigning a System");
            UUID candidate=null;
            for(int attempt=0;attempt<128;attempt++){
                var id=UUID.randomUUID();
                if(NpcSystemEnrollment.register(id,server.overworld().getSeed(),view.revision(),
                    view.policy(),new NpcSystemState.Counters(0,0,0)).state().selection()==NpcSystemState.Selection.TRAINING){candidate=id;break;}
            }
            helper.assertTrue(candidate!=null,"Find a controlled supported training selection within the finite fixture budget");
            var hunter=profile(candidate,data);
            data.putHunterProfile(hunter);created.add(hunter);
            helper.assertTrue(system(hunter).hg$getNpcSystem()==null&&system(hunter).hg$getPendingNpcSystem()!=null,
                "Selection remains provisional until native initialization finishes");
            NativeSocietyGrowthBridge.tick(server);
            var carrier=(NativeGrowthCarrier)(Object)hunter;
            var enrolled=system(hunter).hg$getNpcSystem();
            helper.assertTrue(enrolled!=null&&enrolled.state().selection()==NpcSystemState.Selection.TRAINING
                &&enrolled.state().quest().earned()==0&&enrolled.state().quest().target()==8,
                "A fresh native registration receives the deterministic supported quest under controlled rarity");
            helper.assertTrue(carrier.hg$getGrowth()!=null&&carrier.hg$getGrowth().evolution()!=null,
                "The same registered Hunter owns the continued native progression balance");
            // Pause future native XP awards while the independent System quest observes real training.
            // This isolates the later exact System bonus from unrelated native training XP.
            setGrowth(server,false);
            var guild=new GuildData(UUID.randomUUID(),"System native training",UUID.randomUUID(),"Test");
            guild.hunters.add(new GuildHunter(hunter.hunterId,hunter.name,hunter.rank,hunter.hunterClass));
            for(int n=1;n<=8;n++){
                long before=hunter.trainingSessions;
                int count=HunterLifeSimulation.runTraining(guild,data,new Random(42+n));
                helper.assertTrue(count==1&&hunter.trainingSessions==before+1,"Actual original training session "+n+" must increment its own native counter");
                NativeNpcSystemBridge.reconcile(server,data,hunter);
                var q=system(hunter).hg$getNpcSystem().state().quest();
                helper.assertTrue(q.earned()==n&&q.serial()==1,"Only actual native training reaches the one quest's progress");
            }
            var ready=system(hunter).hg$getNpcSystem();
            var before=carrier.hg$getGrowth().evolution();
            helper.assertTrue(ready.state().quest().status()==NpcSystemState.Status.READY&&ready.rewardXp(view.policy())==400,
                "Completed real training waits for the existing XP owner while continued growth is disabled");
            var serialized=hunter.save();
            var reopened=SocietyHunterProfile.load(serialized);
            helper.assertTrue(ready.equals(system(reopened).hg$getNpcSystem())
                &&carrier.hg$getGrowth().equals(((NativeGrowthCarrier)(Object)reopened).hg$getGrowth()),
                "The actual native profile codec retains both quest receipt and canonical XP in one record");
            setGrowth(server,true);
            NativeNpcSystemBridge.reconcile(server,data,hunter);
            var settled=system(hunter).hg$getNpcSystem();
            var after=carrier.hg$getGrowth().evolution();
            helper.assertTrue(settled.state().quest().status()==NpcSystemState.Status.SETTLED
                &&after.equals(before.award(400)),"The native XP owner commits the authored bonus and settled quest together");
            NativeNpcSystemBridge.reconcile(server,data,hunter);
            NativeNpcSystemBridge.reconcile(server,data,hunter);
            helper.assertTrue(after.equals(carrier.hg$getGrowth().evolution())
                &&system(hunter).hg$getNpcSystem().state().quest().serial()==2
                &&system(hunter).hg$getNpcSystem().state().quest().earned()==0,
                "Repeated observation does not replay XP and starts a new quest at current counters");
            var restored=SocietyHunterProfile.load(hunter.save());
            helper.assertTrue(system(restored).hg$getNpcSystem().equals(system(hunter).hg$getNpcSystem())
                &&((NativeGrowthCarrier)(Object)restored).hg$getGrowth().evolution().equals(after),
                "Settled XP and the later quest survive native profile serialization");
            var foreign=profile(UUID.randomUUID(),data);
            var copied=new CompoundTag();copied.put(NativeNpcSystemBridge.KEY,serialized.get(NativeNpcSystemBridge.KEY).copy());
            NativeNpcSystemBridge.readProfile(foreign,copied);
            helper.assertTrue(system(foreign).hg$getNpcSystem()==null
                &&system(foreign).hg$getQuarantinedNpcSystem().equals(copied.get(NativeNpcSystemBridge.KEY)),
                "Foreign native System payload is preserved but cannot grant ownership");
        } finally {
            for(var p:created){var current=data.getHunterProfile(p.hunterId);if(current!=null)data.allHunterProfiles().remove(current);}
            data.setDirty();
            try {
                command(helper,"hunternpcsystem chance "+original.policy().chancePerMillion());
                command(helper,"hunternpcsystem "+(original.policy().enabled()?"enable":"disable"));
            } finally {setGrowth(server,originalGrowth);}
        }
        helper.succeed();
    }
    @GameTest(template="empty",batch="huntersgates_npc_system_codec",timeoutTicks=40)
    public static void nativeEvolutionNpcSystemSettingsPreserveUnknownRecords(GameTestHelper helper){
        var registries=helper.getLevel().registryAccess();
        var defaults=new NativeNpcSystemSettings().save(new CompoundTag(),registries);
        helper.assertTrue(defaults.getInt("schema")==1&&!defaults.getBoolean("enabled")&&defaults.getInt("chance_per_million")==1000,
            "Default world policy is disabled with provisional one-per-thousand rarity");
        var candidate=defaults.copy();candidate.putBoolean("enabled",true);candidate.putLong("revision",9);candidate.putInt("chance_per_million",500);
        helper.assertTrue(NativeNpcSystemSettings.load(candidate,registries).save(new CompoundTag(),registries).equals(candidate),
            "Native policy codec preserves exact settings");
        var unknown=candidate.copy();unknown.putInt("schema",99);unknown.putString("future","preserve");
        helper.assertTrue(NativeNpcSystemSettings.load(unknown,registries).save(new CompoundTag(),registries).equals(unknown),
            "Unknown schema is retained instead of overwritten");
        var malformed=candidate.copy();malformed.putByte("enabled",(byte)2);
        helper.assertTrue(NativeNpcSystemSettings.load(malformed,registries).save(new CompoundTag(),registries).equals(malformed),
            "Malformed boolean is retained instead of enabling the world");
        helper.succeed();
    }
    private static NativeNpcSystemCarrier system(SocietyHunterProfile p){return (NativeNpcSystemCarrier)(Object)p;}
    private static SocietyHunterProfile profile(UUID id,HunterSocietySavedData data)throws ReflectiveOperationException{
        var p=new SocietyHunterProfile(id,null,"HG System disposable Hunter","S","Fighter");
        p.status=HunterLifeStatus.ACTIVE;p.canonical=false;p.markIndependent();
        p.level=100;p.xp=0;p.potential=50;p.awakeningPower=900_000;p.powerCeiling=1_200_000;
        // Disclosed controlled native registration-cycle prerequisite. No training/raid counter is assigned.
        var field=SocietyHunterProfile.class.getField("createdCycle");
        if(field.getType()==long.class)field.setLong(p,data.getSimulationCycle());
        else if(field.getType()==int.class)field.setInt(p,Math.toIntExact(data.getSimulationCycle()));
        else throw new IllegalStateException("Unsupported native createdCycle type");
        HunterProgressionRules.recalculatePower(p);return p;
    }
    private static void command(GameTestHelper h,String text)throws com.mojang.brigadier.exceptions.CommandSyntaxException{
        var server=h.getLevel().getServer();
        h.assertTrue(server.getCommands().getDispatcher().execute(text,server.createCommandSourceStack().withPermission(4))==1,"Owner command succeeds: "+text);
    }
    private static void setGrowth(MinecraftServer server,boolean enabled){
        var before=EvolutionPolicyServer.snapshot(server);
        EvolutionPolicyServer.edit(server.createCommandSourceStack().withPermission(4),before.policy().revision(),
            EvolutionPolicy.Feature.NPC_GROWTH,enabled);
    }
}
