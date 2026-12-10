package com.huntersandgates.families.sans.clienttest;

import com.huntersandgates.families.sans.*;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.power.NativeCastCommits;
import com.huntersandgates.power.PowerAbilities;
import com.huntersandgates.power.PowerProfiles;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.function.Supplier;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.solocraft.api.AbilityCooldowns;
import net.solocraft.api.HunterMana;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.SkillSlotHelper;

/** Explicit legacy-save setup in the disposable world. No cast, body, payment,
 * certificate or successful migration is manufactured by an evidence flag. */
public final class ColossusMenuClientFixture {
    private static final String ID=ColossusSkillRules.ID;
    private final List<NativeCastCommits.Receipt> commits=new ArrayList<>();
    private NativeCastCommits.Subscription watch;
    private boolean hadRoster,hadSettings;
    private String originalRoster,originalSettings,legacyRoster,legacySettings,originalLastSlot;
    private UUID owner;
    private CompoundTag progression;
    private ListTag inventory;
    private List<String> learned;
    private double mana;
    private MinecraftServer savedServer;
    private ServerPlayer savedPlayer;
    private volatile Map<String,Object> receipt=Map.of();

    public void prepare(ServerPlayer p){
        require(owner==null,"Retirement fixture cannot replace its original owner");owner=p.getUUID();
        require(noEffects(p)&&noSummons(p)&&HunterMana.current(p)>0&&!HunterMana.isFree(p),"Retirement needs a funded native owner without an existing summon");
        hadRoster=p.hasData(ColossusRecoveryStore.STATE);originalRoster=hadRoster?p.getData(ColossusRecoveryStore.STATE):"";
        hadSettings=p.hasData(settings());originalSettings=hadSettings?p.getData(settings()):"";
        legacyRoster=new ColossusRoster(2,List.of(new ColossusRecovery(.85f),new ColossusRecovery(.55f),ColossusRecovery.INITIAL)).encode();
        legacySettings=new ColossusRenewal.Settings(false,true,25,ColossusRenewal.Priority.NORMAL,ColossusRenewal.Beam.DISABLED).encode();
        p.setData(ColossusRecoveryStore.STATE,legacyRoster);p.setData(settings(),legacySettings);
        var ability=PowerAbilities.byId(ID);NativeHunterAccess.learn(p,ability.name());
        require(NativeHunterAccess.hasLearned(p,ability.name())&&HunterAbilityRegistry.byName(ability.name()).isPresent(),"Retired native compatibility identity must remain recognized and learned");
        var vars=vars(p);var slots=new ArrayList<String>();for(int slot=1;slot<=16;slot++)slots.add(NativeHunterAccess.equipped(p,slot));
        originalLastSlot=slots.get(15);SkillSlotHelper.setSlot(vars,16,ability.name());
        progression=p.getData(PowerProfiles.PROGRESSION).copy();inventory=p.getInventory().save(new ListTag());learned=List.copyOf(NativeHunterAccess.learned(p));mana=HunterMana.current(p);
        require(SansSummonRetirement.migrate(p),"Original stale slot did not migrate");
        require(!SansSummonRetirement.migrate(p),"Retirement migration was not idempotent");
        for(int slot=1;slot<=16;slot++){
            String old=slot==16?ability.name():slots.get(slot-1);
            require(NativeHunterAccess.equipped(p,slot).equals(old.equals(ability.name())?"":old),"Retirement changed an unrelated native slot");
        }
        require(p.server.getCommands().getDispatcher().getRoot().getChild("huntercolossus")==null,"Retired management command remains registered");
        watch=NativeCastCommits.observe(p,200,()->true,commits::add).orElseThrow();
        HunterAbilityRegistry.cast(p,ability.name());
        verify(p);
        var row=new LinkedHashMap<String,Object>();
        row.put("source_commit",System.getenv().getOrDefault("GITHUB_SHA","local"));row.put("owner_uuid",owner.toString());
        row.put("reason","retired player Colossus compatibility identity");row.put("native_dispatch_recognized",true);
        row.put("setup","explicit legacy learned identity, two-slot recovery record and stale native slot; not earned progression");
        row.put("migration_changed",true);row.put("migration_idempotent",true);row.put("unrelated_slots_preserved",true);
        row.put("server_command_absent",true);row.put("legacy_roster_sha256",hash(legacyRoster));row.put("legacy_settings_sha256",hash(legacySettings));
        row.put("progression_before_sha256",hash(progression.toString()));row.put("inventory_before_sha256",hash(inventory.toString()));
        receipt=Map.copyOf(row);publish(p);
    }
    public void verify(ServerPlayer p){
        require(owner.equals(p.getUUID())&&commits.isEmpty()&&HunterMana.current(p)==mana&&!AbilityCooldowns.isOnCooldown(p,"huntersgates",ID),
                "Retired input spent native mana, committed a cast or began a cooldown");
        require(noEffects(p)&&noSummons(p)&&ColossusMenuNetwork.snapshot(p).activeCount()==0&&ColossusSessions.earnedLimit(p)==0,"Retired player summon admitted a body, anchor or active slot");
        require(legacyRoster.equals(p.getData(ColossusRecoveryStore.STATE))&&legacySettings.equals(p.getData(settings())),"Retirement mutated the original recognized legacy save");
        require(progression.equals(p.getData(PowerProfiles.PROGRESSION))&&inventory.equals(p.getInventory().save(new ListTag()))
                &&learned.equals(NativeHunterAccess.learned(p)),"Retirement or menu input changed progression, inventory or learned identities");
    }
    public void finishDenial(ServerPlayer p){verify(p);if(watch!=null){watch.close();watch=null;}publish(p);
        if(!PowerAbilities.byId(ID).name().equals(originalLastSlot))SkillSlotHelper.setSlot(vars(p),16,originalLastSlot);vars(p).syncPlayerVariables(p);}
    private void publish(ServerPlayer p){
        var row=new LinkedHashMap<>(receipt);row.put("committed_casts",commits.size());row.put("mana_before",mana);row.put("mana_after",HunterMana.current(p));
        row.put("cooldown_started",AbilityCooldowns.isOnCooldown(p,"huntersgates",ID));row.put("owned_bodies",bodyCount(p));row.put("owned_anchors",anchorCount(p));
        row.put("active_slots",ColossusMenuNetwork.snapshot(p).activeCount());row.put("active_runtime",com.huntersandgates.platform.PowerRuntime.activeCount(p));row.put("active_operations",com.huntersandgates.platform.PowerOperations.activeCount(p));row.put("source_effects",sourceEffects(p));row.put("learned_id_preserved",NativeHunterAccess.hasLearned(p,PowerAbilities.byId(ID).name()));
        row.put("progression_after_sha256",hash(p.getData(PowerProfiles.PROGRESSION).toString()));row.put("inventory_after_sha256",hash(p.getInventory().save(new ListTag()).toString()));
        receipt=Map.copyOf(row);
    }
    public void beforeSave(ServerPlayer p){
        require(owner.equals(p.getUUID())&&legacyRoster.equals(p.getData(ColossusRecoveryStore.STATE))&&legacySettings.equals(p.getData(settings())),"Legacy save changed before actual disconnect");
        savedServer=p.server;savedPlayer=p;var row=new LinkedHashMap<>(receipt);row.put("save_prepared",true);receipt=Map.copyOf(row);
    }
    public void afterReconnect(ServerPlayer p){
        require(savedPlayer!=null&&p!=savedPlayer&&p.server!=savedServer&&owner.equals(p.getUUID()),"Retirement save proof needs the same UUID in a new native player and integrated server");
        require(legacyRoster.equals(p.getData(ColossusRecoveryStore.STATE))&&legacySettings.equals(p.getData(settings()))&&noSummons(p),"Reopen lost compatibility data or resumed a retired source");
        require(NativeHunterAccess.hasLearned(p,PowerAbilities.byId(ID).name()),"Reopen deleted the readable learned compatibility identity");
        for(int slot=1;slot<=16;slot++)require(!PowerAbilities.byId(ID).name().equals(NativeHunterAccess.equipped(p,slot)),"Reopen retained a retired casting slot");
        var row=new LinkedHashMap<>(receipt);row.put("saved_owner_uuid",p.getUUID().toString());row.put("server_player_changed",true);row.put("integrated_server_changed",true);
        row.put("reopened_roster_sha256",hash(p.getData(ColossusRecoveryStore.STATE)));row.put("reopened_settings_sha256",hash(p.getData(settings())));
        row.put("reopened_owned_bodies",bodyCount(p));row.put("reopened_owned_anchors",anchorCount(p));row.put("reopened_retired_slots",0);row.put("save_rejoin_verified",true);
        if(hadRoster)p.setData(ColossusRecoveryStore.STATE,originalRoster);else p.removeData(ColossusRecoveryStore.STATE);
        if(hadSettings)p.setData(settings(),originalSettings);else p.removeData(settings());
        vars(p).syncPlayerVariables(p);row.put("fixture_restored",p.hasData(ColossusRecoveryStore.STATE)==hadRoster&&p.hasData(settings())==hadSettings
                &&(!hadRoster||originalRoster.equals(p.getData(ColossusRecoveryStore.STATE)))&&(!hadSettings||originalSettings.equals(p.getData(settings()))));
        require(Boolean.TRUE.equals(row.get("fixture_restored")),"Legacy-save fixture restoration failed");receipt=Map.copyOf(row);
    }
    public Map<String,Object> evidence(){return receipt;}
    static int bodyCount(ServerPlayer p){int count=0;for(var level:p.server.getAllLevels())for(var entity:level.getAllEntities())
        if(entity instanceof ColossusBody&&entity.getPersistentData().getString("huntersgates_summoner").equals(p.getUUID().toString())&&!entity.isRemoved())count++;return count;}
    static int anchorCount(ServerPlayer p){int count=0;for(var level:p.server.getAllLevels())for(var entity:level.getAllEntities())
        if(entity instanceof ColossusLeaseAnchor anchor&&anchor.ownedBy(p)&&!anchor.isRemoved())count++;return count;}
    private static int sourceEffects(ServerPlayer p){int count=0;for(var level:p.server.getAllLevels())for(var entity:level.getAllEntities())
        if(!entity.isRemoved()&&(entity instanceof com.huntersandgates.entity.PowerEffectEntity effect&&ID.equals(effect.sourceAbility())
                ||entity instanceof com.huntersandgates.entity.PowerConstructEntity construct&&ID.equals(construct.sourceAbility())))count++;return count;}
    private static boolean noEffects(ServerPlayer p){return com.huntersandgates.platform.PowerRuntime.activeCount(p)==0&&com.huntersandgates.platform.PowerOperations.activeCount(p)==0&&sourceEffects(p)==0;}
    static boolean noSummons(ServerPlayer p){return bodyCount(p)==0&&anchorCount(p)==0;}
    private static SololevelingModVariables.PlayerVariables vars(ServerPlayer p){return p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElseThrow();}
    @SuppressWarnings("unchecked") private static Supplier<AttachmentType<String>> settings(){
        try{var field=ColossusRecoveryStore.class.getDeclaredField("SETTINGS");field.setAccessible(true);return (Supplier<AttachmentType<String>>)field.get(null);}
        catch(ReflectiveOperationException failure){throw new IllegalStateException("Cannot observe original serialized recovery settings",failure);}
    }
    private static String hash(String value){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));}
        catch(java.security.NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}}
    private static void require(boolean value,String reason){if(!value)throw new IllegalStateException(reason);}
}
