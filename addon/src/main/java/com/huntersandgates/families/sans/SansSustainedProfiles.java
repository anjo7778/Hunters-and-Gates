package com.huntersandgates.families.sans;

import com.huntersandgates.platform.PowerCatalog;
import com.huntersandgates.platform.extensions.FamilyModule.SpendRule;
import com.huntersandgates.policy.PowerMastery;
import com.huntersandgates.progression.PowerProgression;
import java.util.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.solocraft.api.skill.HunterSkills;

/** Separately earned loadouts on existing roots. Preferences never change an allocated source. */
public final class SansSustainedProfiles {
    public enum Mode {
        NONE("",0,PowerMastery.BEGINNER,0,Map.of()),
        ARMOR("sans_bone_armor",45,PowerMastery.ADVANCED,4,Map.of("upkeep",new SpendRule(1,20))),
        GUARDIAN("sans_blaster_shield",61,PowerMastery.EXPERT,4,Map.of("upkeep",new SpendRule(.5,20),"intercept",new SpendRule(2,40))),
        ORBIT("sans_orbital_blasters",75,PowerMastery.EXPERT,8,Map.of("upkeep",new SpendRule(.5,20),"volley",new SpendRule(5,80))),
        BONE_BARRAGE("sans_autonomous_bone_manipulation",93,PowerMastery.MASTER,8,Map.of("volley",new SpendRule(2,40))),
        LEGION("sans_absolute_judgment",100,PowerMastery.TRANSCENDENT,8,Map.of("upkeep",new SpendRule(1,20),"volley",new SpendRule(5,80))),
        AUTHORITY("sans_authority",100,PowerMastery.TRANSCENDENT,4,Map.of());
        public final String root;public final int level,nodes;public final PowerMastery mastery;public final Map<String,SpendRule> spends;
        Mode(String root,int level,PowerMastery mastery,int nodes,Map<String,SpendRule> spends){this.root=root;this.level=level;this.mastery=mastery;this.nodes=nodes;this.spends=Map.copyOf(spends);}
        public String id(){return name().toLowerCase(Locale.ROOT);}
        public boolean stance(){return this==LEGION||this==AUTHORITY;}
    }
    public static final class Quote {
        private final UUID owner;private final Mode mode;
        private Quote(UUID owner,Mode mode){this.owner=owner;this.mode=mode;}
        public Mode mode(){return mode;}public boolean active(){return mode!=Mode.NONE;}
        public int nodes(){return mode.nodes;}
        public double admissionPercent(){return mode==Mode.AUTHORITY?18:0;}
        public int minimumCooldownTicks(){return mode==Mode.AUTHORITY?1800:0;}
        public int lifetimeTicks(){return mode==Mode.AUTHORITY?400:0;}
        public Map<String,SpendRule> spends(){return mode.spends;}
        public boolean eligible(LivingEntity actor){return actor!=null&&actor.getUUID().equals(owner)&&(!active()||actor instanceof ServerPlayer player&&available(player,mode));}
        public boolean mayBegin(LivingEntity actor){return eligible(actor)&&(!mode.stance()||actor instanceof ServerPlayer player&&SansCombatStates.safeExit(player));}
    }
    private static final String KEY="huntersgates_sans_refinements_v1";
    private SansSustainedProfiles(){}
    public static Mode forRoot(String id){return Arrays.stream(Mode.values()).filter(mode->mode!=Mode.NONE&&mode.root.equals(id)).findFirst().orElse(Mode.NONE);}
    /** Decode only a matching admitted source's visual mode; this never supplies a gameplay quote. */
    public static Mode presentedMode(String root,String encodedMode,boolean admitted){
        if(!admitted)return Mode.NONE;
        Mode expected=forRoot(root);
        return expected!=Mode.NONE&&expected.id().equals(encodedMode)?expected:Mode.NONE;
    }
    public static Quote local(LivingEntity actor){return new Quote(actor.getUUID(),Mode.NONE);}
    public static Quote snapshot(LivingEntity actor,PowerCatalog.Ability ability){
        if(!(actor instanceof ServerPlayer player)||ability==null||!ability.family().equals("sans"))return local(actor);
        Mode mode=forRoot(ability.id());boolean selected=player.getPersistentData().getCompound("PlayerPersisted").getCompound(KEY).getBoolean(mode.id());
        return new Quote(actor.getUUID(),selected?mode:Mode.NONE);
    }
    public static boolean available(ServerPlayer owner,Mode mode){
        if(owner==null||mode==Mode.NONE||!PowerProgression.owns(owner,"sans"))return false;
        var root=PowerCatalog.get().abilities().get(mode.root);
        if(root==null||!HunterSkills.hasLearned(owner,root.name()))return false;
        if(mode==Mode.AUTHORITY)return SansQualification.trueAuthority(owner);
        if(mode==Mode.LEGION)return SansQualification.newTranscendent(owner);
        return SansPassiveRules.qualified(owner,mode.level,mode.mastery);
    }
    public static boolean select(ServerPlayer owner,Mode mode,boolean enabled){
        if(owner==null||!owner.server.isSameThread()||mode==Mode.NONE||!PowerProgression.owns(owner,"sans")||enabled&&!available(owner,mode))return false;
        var persisted=owner.getPersistentData().getCompound("PlayerPersisted");var preferences=persisted.getCompound(KEY);
        preferences.putBoolean(mode.id(),enabled);persisted.put(KEY,preferences);owner.getPersistentData().put("PlayerPersisted",persisted);return true;
    }
}
