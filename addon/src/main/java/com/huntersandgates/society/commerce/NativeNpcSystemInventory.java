package com.huntersandgates.society.commerce;

import com.huntersandgates.country.CountryServer;
import com.huntersandgates.evolution.EvolutionPolicyServer;
import com.huntersandgates.society.NativeNpcSystemActor;
import com.huntersandgates.society.NativeNpcSystemStorage;
import com.huntersandgates.society.SocietyServicesCarrier;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.solocraft.entity.HunterEntity;
import static com.huntersandgates.society.commerce.CommerceState.*;

/** Actual NPC self-access to private custody of its existing original commerce items. */
public final class NativeNpcSystemInventory {
    /** Internal actor view only. No public directory, player menu, stack copy or packet is created. */
    public record Entry(UUID lot, String title, int count) {}
    private NativeNpcSystemInventory() {}

    public static Optional<List<Entry>> inspect(NativeNpcSystemActor actor) {
        if (actor == null || !actor.current()) return Optional.empty();
        var owned = actor.services().commerce().lots.values().stream()
                .filter(lot -> lot.owner.equals(Owner.hunter(actor.profile().hunterId))
                        && lot.status == LotStatus.SYSTEM_STORED).toList();
        if (owned.size() > NpcSystemInventoryRules.CAPACITY) return Optional.empty();
        var entries = new java.util.ArrayList<Entry>();
        for (var lot : owned) {
            if (!privateOriginal(actor, lot)) return Optional.empty();
            var stack = exact(actor.server(), lot); if (stack.isEmpty()) return Optional.empty();
            entries.add(new Entry(lot.id, lot.title, stack.getCount()));
        }
        return Optional.of(List.copyOf(entries));
    }
    public static boolean store(NativeNpcSystemActor actor, UUID lotId) {
        if (actor == null || lotId == null || !actor.mayDeposit()) return false;
        var state = actor.services().commerce(); var lot = state.lots.get(lotId);
        if (state.activatingArtifacts.contains(actor.profile().hunterId) || lot == null
                || lot.status != LotStatus.STORED || lot.systemInventory != null
                || !lot.owner.equals(Owner.hunter(actor.profile().hunterId)) || !NpcSystemInventoryRules.unencumbered(lot)
                || state.lots.values().stream().filter(l -> l.owner.equals(lot.owner) && l.status == LotStatus.SYSTEM_STORED).count()
                    >= NpcSystemInventoryRules.CAPACITY) return false;
        int country = country(actor); if (country < 0 || country != lot.stockCountry) return false;
        var stack = exact(actor.server(), lot);
        if (!NpcArtifactUse.systemInventoryCompatible(stack) || CommerceService.marketValue(stack, actor.owner()) <= 0) return false;
        long now = actor.server().overworld().getGameTime(); if (now < 0) return false;
        var custody = new NpcSystemInventoryRules.Custody(actor.system().acquisition().event(), now);
        if (!actor.mayDeposit() || state.lots.get(lot.id) != lot) return false;
        lot.systemInventory = custody; lot.status = LotStatus.SYSTEM_STORED;
        state.systemInventoryConfigured = true; state.changed(); actor.owner().setDirty(); return true;
    }
    /** Property withdrawal remains available after disabling new System opportunities. */
    public static boolean withdraw(NativeNpcSystemActor actor, UUID lotId) {
        if (actor == null || lotId == null || !actor.current()
                || actor.services().commerce().activatingArtifacts.contains(actor.profile().hunterId)) return false;
        return withdrawExact(actor, actor.services().commerce().lots.get(lotId), null);
    }
    private static boolean withdrawExact(NativeNpcSystemActor actor, Lot lot, ItemStack expected) {
        if (!privateOriginal(actor, lot)) return false;
        var actual = exact(actor.server(), lot); int country = country(actor);
        if (actual.isEmpty() || country < 0 || expected != null && !ItemStack.matches(expected, actual)) return false;
        lot.systemInventory = null; lot.status = LotStatus.STORED;
        // The original travels in this actor's private custody; only its authenticated local withdrawal relocates it.
        lot.stockCountry = country;
        actor.services().commerce().changed(); actor.owner().setDirty(); return true;
    }
    private static boolean privateOriginal(NativeNpcSystemActor actor, Lot lot) {
        return actor != null && actor.current() && lot != null && actor.services().commerce().lots.get(lot.id) == lot
                && lot.owner.equals(Owner.hunter(actor.profile().hunterId)) && lot.status == LotStatus.SYSTEM_STORED
                && lot.systemInventory != null && lot.systemInventory.acquisition().equals(actor.system().acquisition().event())
                && lot.systemInventory.storedAt() <= actor.server().overworld().getGameTime()
                && NpcSystemInventoryRules.unencumbered(lot);
    }
    static boolean availableToArtifact(HunterEntity body, CommerceState state, Lot lot) {
        if (lot.status != LotStatus.SYSTEM_STORED) return false;
        var actor = NativeNpcSystemActor.resolve(body).orElse(null);
        return actor != null && actor.services().commerce() == state && privateOriginal(actor, lot);
    }
    /** Called only after the original artifact decision selected its actual urgent target, effect and slot. */
    static boolean withdrawForArtifact(HunterEntity body, CommerceState state, Lot lot, ItemStack expected) {
        var actor = NativeNpcSystemActor.resolve(body).orElse(null);
        return actor != null && actor.services().commerce() == state && state.activatingArtifacts.contains(actor.profile().hunterId)
                && withdrawExact(actor, lot, expected);
    }
    /** A private reserve still counts as already owned, so storage cannot induce duplicate automatic purchases. */
    static boolean reservedForPurchase(CommerceState state, Lot lot, Owner owner) {
        return state.lots.get(lot.id) == lot && lot.owner.equals(owner) && lot.status == LotStatus.SYSTEM_STORED
                && lot.systemInventory != null && NpcSystemInventoryRules.unencumbered(lot);
    }
    static void beforeArtifactDecision(HunterEntity body) {
        var actor = NativeNpcSystemActor.resolve(body).orElse(null);
        if (actor == null || EvolutionPolicyServer.npcSystemsEnabled(actor.server())) return;
        for (var lot : actor.services().commerce().lots.values())
            if (privateOriginal(actor, lot)) withdraw(actor, lot.id);
    }
    static void stowIdleReserves(HunterEntity body) {
        var actor = NativeNpcSystemActor.resolve(body).orElse(null);
        if (actor == null || !actor.mayDeposit()) return;
        int stored = 0;
        for (var lot : actor.services().commerce().lots.values()) {
            if (!lot.owner.equals(Owner.hunter(actor.profile().hunterId)) || lot.status != LotStatus.STORED) continue;
            // The existing commerce owner bounds this scan at MAX_LOTS. Unrelated
            // clothing or workshop supplies must not starve a later usable reserve.
            if (store(actor, lot.id) && ++stored >= NpcSystemInventoryRules.CAPACITY) break;
        }
    }
    /** Existing terminal native identity, then the ordinary estate path; no live body is fabricated. */
    static boolean releaseTerminalOwner(MinecraftServer server, HunterSocietySavedData data, CommerceState state, Lot lot) {
        if (server == null || !server.isSameThread() || data != HunterSocietySavedData.get(server.overworld())
                || ((SocietyServicesCarrier) (Object) data).hg$getQuarantinedServices() != null
                || ((SocietyServicesCarrier) (Object) data).hg$getServices() == null
                || ((SocietyServicesCarrier) (Object) data).hg$getServices().commerce() != state
                || state.lots.get(lot.id) != lot || lot.status != LotStatus.SYSTEM_STORED || lot.systemInventory == null
                || !NpcSystemInventoryRules.unencumbered(lot) || state.activatingArtifacts.contains(lot.owner.id())) return false;
        var profile = data.getHunterProfile(lot.owner.id()); var system = NativeNpcSystemStorage.state(profile);
        if (profile == null || system == null || !profile.hunterId.equals(system.hunter())
                || system.worldSeed() != server.overworld().getSeed()
                || !system.acquisition().event().equals(lot.systemInventory.acquisition())
                || profile.status != HunterLifeStatus.DEAD && profile.status != HunterLifeStatus.RETIRED) return false;
        lot.systemInventory = null; lot.status = LotStatus.STORED; state.changed(); data.setDirty(); return true;
    }
    private static int country(NativeNpcSystemActor actor) {
        var saved = CountryServer.data(actor.server());
        return saved.healthy() ? saved.state().countryAt(actor.body().getX(), actor.body().getZ()) : -1;
    }
    private static ItemStack exact(MinecraftServer server, Lot lot) {
        if (lot == null || lot.stack.isEmpty() || lot.stack.toString().length() > 65_536) return ItemStack.EMPTY;
        try {
            var stack = ItemStack.parseOptional(server.registryAccess(), lot.stack);
            return !stack.isEmpty() && stack.getCount() <= stack.getMaxStackSize() && !OwnedArmor.hasViewToken(stack)
                    && stack.save(server.registryAccess()).equals(lot.stack) ? stack : ItemStack.EMPTY;
        } catch (RuntimeException unsupported) { return ItemStack.EMPTY; }
    }
}
