package com.huntersandgates.families.sans.ranged;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.platform.PowerCatalog;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.api.skill.HunterAbilityRegistry;
import net.solocraft.api.skill.HunterSkills;
import net.solocraft.network.SololevelingModVariables;
import net.solocraft.procedures.SkillSlotHelper;

/** Read-only pre-migration inventory, not a migration or an admission token.
 * Never calls learn/forget/equip, synchronizes, restores a player, returns an
 * item, changes cooldowns, normalizes saved data or awards progression.
 * The complete offline world backup and original custody journals are still
 * required before a future migration can write anything. Staged/unwired. */
public final class RangedNativeSkillSnapshot {
    private static final int SLOTS=16,MAX_LIST_CHARS=65_536,MAX_LEARNED=2_048;
    private static final int MAX_ARCHIVE_BYTES=8*1024*1024;
    public enum Status { AVAILABLE,NOT_SERVER_OWNER,NATIVE_STATE_UNAVAILABLE,
        MALFORMED_NATIVE_LIST,REGISTRY_MISMATCH,SERIALIZATION_FAILED,TOO_LARGE }
    public record Read(Status status,Optional<Snapshot> snapshot){}
    /** Learned is only an observation of the original native list. A legacy
     * learned root does not prove a new trial, mastery, paid cast or Authority. */
    public record Root(String id,String nativeName,RangedLegacyRoutes.Destination destination,
                       boolean learned,List<Integer> occupiedSlots,boolean selected) {
        public Root { occupiedSlots=List.copyOf(occupiedSlots); }
    }
    public static final class Snapshot {
        private final ServerPlayer originalBody;
        private final ServerLevel originalWorld;
        private final int nativeServerTick;
        private final UUID owner;
        private final String world,catalogue;
        private final long tick;
        private final String rawLearned,rawSelected;
        private final double rawPage;
        private final List<String> nativeLearned,rawSlots;
        private final List<Root> roots;
        private final CompoundTag nativeArchive,entityArchive;
        private Snapshot(ServerPlayer p,SololevelingModVariables.PlayerVariables cap,
                         List<String> learned,List<String> slots,List<Root> roots,
                         CompoundTag nativeArchive,CompoundTag entityArchive){
            owner=p.getUUID();world=p.serverLevel().dimension().location().toString();
            originalBody=p;originalWorld=p.serverLevel();nativeServerTick=p.server.getTickCount();
            tick=p.serverLevel().getGameTime();catalogue=PowerCatalog.fingerprint();
            rawLearned=cap.Plist;rawSelected=cap.PselectedPower;rawPage=cap.PskillPage;
            nativeLearned=List.copyOf(learned);rawSlots=List.copyOf(slots);this.roots=List.copyOf(roots);
            this.nativeArchive=nativeArchive.copy();this.entityArchive=entityArchive.copy();
        }
        public UUID owner(){return owner;} public String world(){return world;}
        public long tick(){return tick;} public String catalogueFingerprint(){return catalogue;}
        public String rawLearnedList(){return rawLearned;}
        public String rawSelectedPower(){return rawSelected;}
        public double rawSkillPage(){return rawPage;}
        public List<String> nativeLearned(){return nativeLearned;}
        /** Exact native strings in slots1..16, including unrelated skills. */
        public List<String> rawSlots(){return rawSlots;}
        public List<Root> roots(){return roots;}
        /** Frozen native typed data, including stats/rank/SP/cooldown fields.
         * Returned copies cannot mutate this inventory or the original actor. */
        public CompoundTag nativeArchive(){return nativeArchive.copy();}
        /** Diagnostic archive only. Never load this onto a live player: doing
         * that could resurrect controllers or duplicate original item custody. */
        public CompoundTag entityArchive(){return entityArchive.copy();}
        /** One-shot archival preflight only, never cast/migration authority.
         * Both physical body and complete serialized state must still match
         * before an immutable disk-write intent can be prepared. */
        public boolean currentForArchive(ServerPlayer p){
            if(p!=originalBody||p.level()!=originalWorld||!p.server.isSameThread()||p.isRemoved()||!p.isAlive()
                    ||p.server.getTickCount()!=nativeServerTick||p.server.getPlayerList().getPlayer(owner)!=p
                    ||originalWorld.getEntity(owner)!=p||!PowerCatalog.fingerprint().equals(catalogue))return false;
            try{
                var cap=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
                return cap!=null&&nativeArchive.equals(cap.serializeNBT(p.registryAccess()))
                        &&entityArchive.equals(p.saveWithoutId(new CompoundTag()));
            }catch(RuntimeException invalid){return false;}
        }
    }
    private RangedNativeSkillSnapshot(){}
    private static Read denied(Status reason){return new Read(reason,Optional.empty());}
    public static Read capture(ServerPlayer p){
        if(p==null||!(p.level() instanceof ServerLevel level)||!level.getServer().isSameThread()
                ||p.isRemoved()||!p.isAlive()||level.getServer().getPlayerList().getPlayer(p.getUUID())!=p
                ||level.getEntity(p.getUUID())!=p)
            return denied(Status.NOT_SERVER_OWNER);
        var cap=p.getCapability(SololevelingModVariables.PLAYER_VARIABLES_CAPABILITY,null).orElse(null);
        if(cap==null)return denied(Status.NATIVE_STATE_UNAVAILABLE);
        if(cap.Plist==null||cap.Plist.length()>MAX_LIST_CHARS||cap.PselectedPower==null)
            return denied(Status.MALFORMED_NATIVE_LIST);
        try {
            // Keep raw Plist in the native archive. HunterSkills.learned is a
            // normalized, deduplicated view and cannot serve as that archive.
            var learned=HunterSkills.learned(p);
            if(learned.size()>MAX_LEARNED)return denied(Status.MALFORMED_NATIVE_LIST);
            var slots=new ArrayList<String>(SLOTS);
            for(int i=1;i<=SLOTS;i++){
                String value=SkillSlotHelper.getSlot(cap,i);
                if(value==null)return denied(Status.MALFORMED_NATIVE_LIST);
                slots.add(value);
            }
            var rows=new ArrayList<Root>(71);
            if(RangedLegacyRoutes.legacyIds().size()!=71)return denied(Status.REGISTRY_MISMATCH);
            for(String id:RangedLegacyRoutes.legacyIds().stream().sorted().toList()){
                var definition=PowerCatalog.get().abilities().get(id);
                if(definition==null||!definition.family().equals("sans"))return denied(Status.REGISTRY_MISMATCH);
                var registered=HunterAbilityRegistry.byName(definition.name()).orElse(null);
                if(registered==null||!registered.name().equals(definition.name())
                        ||!registered.id().equals(ResourceLocation.fromNamespaceAndPath(HuntersGates.ID,id))
                        ||!HunterAbilityRegistry.isContributed(definition.name()))return denied(Status.REGISTRY_MISMATCH);
                var occupied=new ArrayList<Integer>();
                for(int i=0;i<SLOTS;i++)if(slots.get(i).equals(registered.name()))occupied.add(i+1);
                rows.add(new Root(id,registered.name(),RangedLegacyRoutes.route(id).orElseThrow().destination(),
                        learned.contains(registered.name()),occupied,cap.PselectedPower.equals(registered.name())));
            }
            var nativeArchive=cap.serializeNBT(p.registryAccess());
            var entityArchive=p.saveWithoutId(new CompoundTag());
            long nativeSize=nativeArchive.sizeInBytes(),entitySize=entityArchive.sizeInBytes();
            if(nativeSize<0||entitySize<0||nativeSize+entitySize>MAX_ARCHIVE_BYTES)return denied(Status.TOO_LARGE);
            return new Read(Status.AVAILABLE,Optional.of(new Snapshot(p,cap,learned,slots,rows,nativeArchive,entityArchive)));
        }catch(RuntimeException invalid){
            // Preserve the original actor. This optional audit never substitutes
            // an empty list/default attachment for unreadable native state.
            return denied(Status.SERIALIZATION_FAILED);
        }
    }
}
