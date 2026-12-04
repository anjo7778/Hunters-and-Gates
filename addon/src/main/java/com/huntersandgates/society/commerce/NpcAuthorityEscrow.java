package com.huntersandgates.society.commerce;

import com.huntersandgates.equipment.NativeAuthorityDiscovery;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.progression.NpcAuthorityTrials;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.SocietyPowerAccess;
import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import com.nexshey.huntersociety.presence.HunterPresenceManager;
import java.util.Comparator;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Actual discovered fragments remain sole native escrow items until an authentic attunement consumes them. */
public final class NpcAuthorityEscrow {
    public static void tick(HunterEntity hunter) {
        if (hunter == null || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !com.huntersandgates.evolution.EvolutionPolicyServer.npcPartialAuthorityEnabled(level.getServer())
                || !NpcArtifactUse.eligible(hunter) || hunter.isNoAi()
                || hunter.getTarget() != null && hunter.getTarget().isAlive()) return;
        var server = level.getServer(); var services = SocietyServices.state(server); if (services == null) return;
        var data = HunterSocietySavedData.get(server.overworld()); var profile = HunterPresenceManager.profileFor(data, hunter);
        if (profile == null || data.getHunterProfile(profile.hunterId) != profile
                || data.getPlayerProfile(profile.hunterId) != null || server.getPlayerList().getPlayer(profile.hunterId) != null) return;
        var state = services.commerce(); var owner = Owner.hunter(profile.hunterId);
        var drops = level.getEntitiesOfClass(ItemEntity.class, hunter.getBoundingBox().inflate(12),
                drop -> NativeAuthorityDiscovery.ground(hunter, drop) != null).stream()
                .sorted(Comparator.comparingDouble(hunter::distanceToSqr)).limit(2).toList();
        if (!drops.isEmpty()) {
            var drop = drops.getFirst();
            if (hunter.distanceToSqr(drop) > 4) { if (hunter.hasLineOfSight(drop)) hunter.getNavigation().moveTo(drop, .9); }
            else collect(hunter, drop);
            return;
        }
        // Native raid helper bodies cannot substitute for the returning canonical presence.
        if (!hunter.getUUID().equals(profile.presenceEntityId) || level.getEntity(hunter.getUUID()) != hunter
                || !CommerceService.canWork(server, profile)) return;
        for (var lot : state.lots.values()) {
            if (!stored(lot, owner)) continue;
            var fragment = NativeAuthorityDiscovery.fragment(server, read(server, lot));
            if (fragment == null || fragment.custody() != AuthorityLedger.Custody.STORED
                    || !fragment.owner().holder().id().equals(profile.hunterId)
                    || !fragment.originalDrop().equals(lot.id)) continue;
            if (attune(hunter, state, lot, fragment)) return;
        }
    }

    public static boolean collect(HunterEntity hunter, ItemEntity drop) {
        if (hunter == null || drop == null || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || !NpcArtifactUse.eligible(hunter) || hunter.isNoAi() || drop.hasPickUpDelay()
                || hunter.distanceToSqr(drop) > 4 || !hunter.hasLineOfSight(drop)
                || hunter.getTarget() != null && hunter.getTarget().isAlive()) return false;
        var fragment = NativeAuthorityDiscovery.ground(hunter, drop); if (fragment == null) return false;
        var server = level.getServer(); var services = SocietyServices.state(server); if (services == null) return false;
        var state = services.commerce(); var data = HunterSocietySavedData.get(server.overworld());
        if (state.lots.size() >= MAX_LOTS || state.lots.containsKey(drop.getUUID())) return false;
        var original = drop.getItem().copy(); var encoded = (CompoundTag) original.save(server.registryAccess());
        if (encoded.toString().length() > 65_536) return false;
        var owner = Owner.hunter(fragment.owner().holder().id());
        var lot = new Lot(drop.getUUID(), owner, encoded, original.getHoverName().getString(), data.getSimulationCycle());
        lot.stockCountry = RegionalFreightService.residence(server, owner);
        if (!ItemStack.matches(drop.getItem(), original) || !fragment.equals(NativeAuthorityDiscovery.ground(hunter, drop))) return false;
        if (PowerPolicyServer.storeAuthorityFragment(server, fragment).isEmpty()) return false;
        // Prevalidated, synchronous custody mutation. A reserved receipt cannot mint another drop on retry.
        drop.setItem(ItemStack.EMPTY); drop.discard(); state.lots.put(lot.id, lot); state.changed(); data.setDirty();
        return true;
    }

    private static boolean attune(HunterEntity hunter, CommerceState state, Lot lot, AuthorityLedger.Fragment fragment) {
        var server = hunter.getServer(); var owner = NativeNpcAuthorityBridge.key(hunter, fragment.owner().family());
        if (!fragment.owner().equals(owner) || state.lots.get(lot.id) != lot) return false;
        var grant = PowerPolicyServer.authorityGrant(server, owner).orElse(null);
        var stage = grant == null ? AuthorityLedger.Stage.PARTIAL : AuthorityLedger.Stage.COMPLETE;
        if (grant != null && (grant.stage() != AuthorityLedger.Stage.PARTIAL || grant.complete() != null
                || !PowerPolicyServer.mayEarnNpcAuthority(server, owner.holder(), owner.family(), true))) return false;
        var progress = SocietyPowerAccess.portfolio(hunter).map(p -> p.families().get(owner.family())).orElse(null);
        // These newly introduced trials must start after attunement; old/copied receipt strings cannot prequalify it.
        if (progress == null || NpcAuthorityTrials.challenges(owner.family(), stage).stream().anyMatch(c ->
                progress.completed().contains(c.id()) || progress.evidence().containsKey(c.id()))) return false;
        var original = read(server, lot);
        if (!fragment.equals(NativeAuthorityDiscovery.fragment(server, original))) return false;
        var next = PowerPolicyServer.attuneAuthorityFragment(server, fragment, server.overworld().getGameTime());
        if (next.isEmpty()) return false;
        lot.stack = new CompoundTag(); lot.status = LotStatus.CLAIMED; state.changed();
        var data = HunterSocietySavedData.get(server.overworld()); var profile = data.getHunterProfile(owner.holder().id());
        profile.addCareerEvent("Attuned an authentic " + owner.family().replace('_', ' ') + " fragment; later Authority trials remain.");
        data.setDirty(); return true;
    }

    private static boolean stored(Lot lot, Owner owner) {
        return lot.owner.equals(owner) && lot.status == LotStatus.STORED && !lot.stack.isEmpty()
                && !lot.equipped && !lot.uniqueAegis && lot.bidder == null && lot.armorSlot.isEmpty()
                && lot.armorViewEntity == null && lot.accessorySlot.isEmpty() && !lot.dutyArmament
                && lot.dungeonMaterialSource == null && lot.pressShop.isEmpty() && lot.refining == null
                && lot.refiningFor == null && lot.workshopFor == null;
    }
    private static ItemStack read(net.minecraft.server.MinecraftServer server, Lot lot) {
        return lot.stack.isEmpty() ? ItemStack.EMPTY : ItemStack.parseOptional(server.registryAccess(), lot.stack);
    }
    private NpcAuthorityEscrow() {}
}
