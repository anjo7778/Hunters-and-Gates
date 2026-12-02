package com.huntersandgates.monster;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/** The colony's one living core/chieftain in its physical nest, not a newly minted monster. */
public final class MonsterSettlementEntity extends net.minecraft.world.entity.monster.Monster {
    private static final EntityDataAccessor<Integer> SPECIES = SynchedEntityData.defineId(MonsterSettlementEntity.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> STAGE = SynchedEntityData.defineId(MonsterSettlementEntity.class,EntityDataSerializers.INT);
    private MonsterSocietyState.Region home;
    private UUID coreId;
    private double committedIntegrity;
    public MonsterSettlementEntity(EntityType<? extends net.minecraft.world.entity.monster.Monster> type, Level level) { super(type,level); setNoAi(true); }
    public static AttributeSupplier.Builder attributes() {
        return net.minecraft.world.entity.monster.Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH,40).add(Attributes.MOVEMENT_SPEED,0).add(Attributes.KNOCKBACK_RESISTANCE,1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder); builder.define(SPECIES,0); builder.define(STAGE,1);
    }
    public static MonsterSettlementEntity create(ServerLevel level, MonsterSocietyState.Colony colony, MonsterCampaigns.Settlement settlement) {
        if (!settlement.home().equals(colony.region()) || settlement.integrity() <= 0 || colony.extinct()) throw new IllegalArgumentException("No living colony core");
        var core = new MonsterSettlementEntity(MonsterEntities.CORE.get(),level);
        core.home=colony.region(); core.coreId=settlement.id(); core.setUUID(settlement.id());
        core.entityData.set(SPECIES,colony.species().ordinal()); core.entityData.set(STAGE,Math.max(1,colony.stage()));
        core.getAttribute(Attributes.MAX_HEALTH).setBaseValue(settlement.maxIntegrity()); core.setHealth(settlement.integrity());
        core.committedIntegrity=settlement.integrity();
        core.setPersistenceRequired();
        core.setCustomName(Component.literal(switch(colony.species()) {
            case INSECTOID -> "Hive queen"; case GOBLIN -> "Tribal chieftain"; case ORC -> "Warhold chieftain";
            case UNDEAD -> "Crypt sovereign"; case DRAGON -> "Lair matriarch"; case FUNGAL -> "Mycelial heart";
            case DEMON -> "Abyssal sovereign"; case BEAST -> "Den matriarch";
        }));
        return core;
    }
    public MonsterSocietyState.Region home() { return home; }
    public UUID coreId() { return coreId; }
    public void nativeProfile(MonsterDisasters.CombatProfile original) {
        float ratio=getHealth()/getMaxHealth();
        // Established development gives the actual source creature a larger defensive core, not a new Hunter rank.
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(original.health()*(1+.25*stage()));
        setHealth(getMaxHealth()*ratio);
    }
    double committedIntegrity() { return committedIntegrity; }
    void committedIntegrity(double value) { committedIntegrity=value; }
    public void savedIntegrity(double value,int maximum) {
        if(!Double.isFinite(value)||value<=0||value>maximum)throw new IllegalArgumentException("Invalid core integrity");
        committedIntegrity=value;setHealth((float)(value/maximum*getMaxHealth()));
    }
    public MonsterSocietyState.Species species() { return MonsterSocietyState.Species.values()[Math.floorMod(entityData.get(SPECIES),MonsterSocietyState.Species.values().length)]; }
    public int stage() { return entityData.get(STAGE); }
    public boolean confirmedDead() { return dead || getRemovalReason()==Entity.RemovalReason.KILLED; }
    @Override public void tick() {
        if (!level().isClientSide && (home==null || coreId==null)) { discard(); return; }
        setDeltaMovement(0,0,0); super.tick();
    }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean shouldDropExperience() { return false; }
}
