package com.huntersandgates.families.sans;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.AuthorityTransactions;
import com.huntersandgates.policy.PowerHolder;
import java.util.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import static com.huntersandgates.families.sans.JudgmentTrialProgress.Trial;

/** Earned native-compatible progression extension. The native job, rank and resource owners are unchanged. */
public final class SansAuthorityProgression {
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, HuntersGates.ID);
    public static final DeferredHolder<Item, Item> FRAGMENT = ITEMS.register("judgment_fragment", FragmentItem::new);
    private static final String INSTANCE = "huntersgates_judgment_fragment";
    private SansAuthorityProgression() {}
    static void register(IEventBus bus) { ITEMS.register(bus); }

    private static boolean lineage(ServerPlayer player) {
        return player != null && NativeHunterAccess.isSystemPlayer(player)
                && JudgmentNativeAccess.view(player).filter(v -> v.ownsSans() && v.soulWarden() && v.nativeFinished()).isPresent()
                && SansQualification.newTranscendent(player);
    }
    public static boolean hasAttunement(ServerPlayer player) {
        return lineage(player) && AuthorityTransactions.attuned(player).isPresent();
    }
    public static boolean hasClaimedAuthority(ServerPlayer player) {
        return lineage(player) && JudgmentTrialStore.read(player).filter(s -> s.certified(Trial.AUTHORITY)).isPresent()
                && AuthorityTransactions.attuned(player).filter(f -> f.authority() != null).isPresent();
    }
    public static boolean hasClaimedAscension(ServerPlayer player) {
        return hasClaimedAuthority(player) && JudgmentTrialStore.read(player).filter(s -> s.certified(Trial.ASCENSION)).isPresent()
                && AuthorityTransactions.attuned(player).filter(f -> f.ascension() != null).isPresent();
    }
    public static Optional<String> godQuest(ServerPlayer player) { return AuthorityTransactions.quest(player); }
    public static boolean compareAndSetGodQuest(ServerPlayer player, String expected, String next) {
        return hasClaimedAuthority(player) && SansGodQualificationQuest.validTransition(player.getUUID(), expected, next)
                && AuthorityTransactions.compareQuest(player, expected, next);
    }
    public static boolean mayEarnFragment(ServerPlayer player) {
        return SansQualification.newTranscendent(player) && AuthorityTransactions.available(player)
                && AuthorityTransactions.reward(player).isEmpty();
    }
    public static boolean mayRecoverClaim(ServerPlayer player, Trial trial) {
        if (trial != Trial.AUTHORITY && trial != Trial.ASCENSION || !lineage(player)
                || !JudgmentTrialStore.read(player).filter(s -> s.certified(trial) && s.activeTrial() == null).isPresent()) return false;
        return trial == Trial.AUTHORITY ? hasAttunement(player) && !hasClaimedAuthority(player)
                : hasClaimedAuthority(player) && SansGodQualification.qualified(player) && !hasClaimedAscension(player);
    }
    static String completeClaimRecovery(ServerPlayer player, JudgmentTrialRules.Attempt proof) {
        if (proof == null || !proof.complete() || !player.getUUID().equals(proof.owner())
                || !mayRecoverClaim(player, proof.trial())
                || !AuthorityTransactions.claim(player, proof.id(), proof.trial() == Trial.ASCENSION))
            return "The missing claim could not be recovered. Your existing certificates remain preserved.";
        return proof.trial() == Trial.AUTHORITY ? "Authority claim recovered from the completed continuous trial."
                : "Ascension claim recovered from the completed continuous trial.";
    }

    /** Called at the existing live checkpoint boundary, before its certificate is committed. */
    static boolean commitCompletedTrial(ServerPlayer player, JudgmentTrialRules.Attempt proof) {
        if (proof == null || !proof.complete() || !player.getUUID().equals(proof.owner())) return false;
        var saved = JudgmentTrialStore.read(player);
        if (saved.isEmpty() || !proof.id().equals(saved.get().attempt()) || saved.get().activeTrial() != proof.trial()
                || !proof.advancedFrom(saved.get().chambers())) return false;
        return switch (proof.trial()) {
            case JOB_CHANGE -> true;
            case TRANSCENDENCE -> AuthorityTransactions.reward(player).isPresent() || AuthorityTransactions.issue(player, proof.id());
            case AUTHORITY -> hasAttunement(player) && (AuthorityTransactions.attuned(player).filter(f -> f.authority() != null).isPresent()
                    || AuthorityTransactions.claim(player, proof.id(), false));
            case ASCENSION -> hasClaimedAuthority(player) && SansGodQualification.qualified(player)
                    && (AuthorityTransactions.attuned(player).filter(f -> f.ascension() != null).isPresent()
                    || AuthorityTransactions.claim(player, proof.id(), true));
        };
    }
    static String completeFragmentChallenge(ServerPlayer player, JudgmentTrialRules.Attempt proof) {
        if (proof == null || proof.trial() != Trial.TRANSCENDENCE || !proof.complete()
                || !player.getUUID().equals(proof.owner()) || !mayEarnFragment(player)
                || !AuthorityTransactions.issue(player, proof.id())) return "Judgment fragment could not be committed; no duplicate reward was issued.";
        return deliver(player);
    }
    public static String deliver(ServerPlayer player) {
        if (!AuthorityTransactions.available(player)) return "The saved Authority journal is unavailable; original data is preserved.";
        var pending = AuthorityTransactions.held(player).stream().filter(f -> !f.delivered()).findFirst();
        if (pending.isEmpty()) {
            var missing = AuthorityTransactions.held(player).stream().filter(f -> find(player, f.instance()) < 0).findFirst();
            if (missing.isEmpty()) return "No pending Judgment fragment delivery. Each owner can earn this achievement reward once.";
            if (player.getInventory().getFreeSlot() < 0) return "Free one inventory slot to recover the recorded fragment.";
            if (!AuthorityTransactions.recoverItem(player, missing.get().instance())) return "Fragment recovery could not be recorded.";
            pending = AuthorityTransactions.held(player).stream().filter(f -> !f.delivered()).findFirst();
        }
        if (pending.isEmpty()) return "Fragment recovery is unavailable; saved custody was preserved.";
        var f = pending.get();
        // A replay after inventory save recognizes its existing immutable item rather than minting another instance.
        int slot = find(player, f.instance());
        if (slot < 0) {
            slot = player.getInventory().getFreeSlot();
            if (slot < 0) return "Free one inventory slot, then use /hunterjudgment fragment collect. Your reward remains recorded.";
            player.getInventory().setItem(slot, item(f.instance()));
        }
        if (!AuthorityTransactions.delivered(player, f.instance())) return "Fragment delivery is pending journal confirmation; do not discard it.";
        player.getInventory().setChanged(); player.inventoryMenu.broadcastChanges();
        return "Judgment Fragment earned. Hold it and use /hunterjudgment attune after completing the Soul Warden and Transcendent requirements.";
    }
    public static String attune(ServerPlayer player, ItemStack stack) {
        if (!lineage(player)) return "Attunement requires your native System, finished Soul Warden job and separately earned Transcendent qualification.";
        if (hasAttunement(player)) return "Your Judgment attunement is already recorded. Complete the separate Authority trial.";
        UUID id = instance(stack).orElse(null);
        var f = id == null ? Optional.<AuthorityLedger.Fragment>empty() : AuthorityTransactions.fragment(player, id);
        if (f.isEmpty() || !f.get().available() || !f.get().delivered()
                || !f.get().holder().equals(PowerHolder.player(player.getUUID()))
                || stack != player.getMainHandItem() && stack != player.getOffhandItem())
            return "Hold your genuine, delivered Judgment Fragment. Unrecorded, copied or transferred-away instances cannot attune.";
        // Commit consumption first. Any stale duplicate stack is inert after this one-way journal transition.
        if (!AuthorityTransactions.attune(player, id)) return "Attunement could not be committed. The fragment was not consumed.";
        stack.shrink(1); player.getInventory().setChanged(); player.inventoryMenu.broadcastChanges();
        return "Judgment attuned. Your fragment is consumed; True Authority still requires /hunterjudgment enter authority.";
    }
    public static String transfer(ServerPlayer source, ServerPlayer destination) {
        if (source == destination || destination == null || source.getServer() != destination.getServer()
                || source.level() != destination.level() || source.distanceToSqr(destination) > 64
                || !AuthorityTransactions.available(destination)) return "The recipient must be an eligible nearby Sans owner in this world.";
        var stack = source.getMainHandItem(); UUID id = instance(stack).orElse(null);
        var f = id == null ? Optional.<AuthorityLedger.Fragment>empty() : AuthorityTransactions.fragment(source, id);
        int slot = destination.getInventory().getFreeSlot();
        if (f.isEmpty() || !f.get().available() || !f.get().delivered()
                || !f.get().holder().equals(PowerHolder.player(source.getUUID())) || slot < 0)
            return "Hold your unconsumed fragment; the recipient needs one empty inventory slot.";
        if (!AuthorityTransactions.transfer(source, destination, id)) return "Fragment custody could not be transferred.";
        destination.getInventory().setItem(slot, stack.copy()); stack.shrink(1);
        source.getInventory().setChanged(); destination.getInventory().setChanged();
        source.inventoryMenu.broadcastChanges(); destination.inventoryMenu.broadcastChanges();
        return "Judgment Fragment custody transferred to " + destination.getScoreboardName() + ". Their own attunement and trial requirements still apply.";
    }
    public static String status(ServerPlayer player) {
        if (!AuthorityTransactions.available(player)) return "Authority journal unavailable; progression is paused and saved data preserved.";
        var f = AuthorityTransactions.attuned(player);
        return f.isPresent() ? "Judgment attunement committed; Authority claim=" + (f.get().authority() != null)
                + "; Ascension claim=" + (f.get().ascension() != null) + "."
                : "Judgment fragment achievement=" + (AuthorityTransactions.reward(player).isPresent() ? "earned" : "not earned")
                + "; unconsumed fragments in your custody=" + AuthorityTransactions.held(player).size() + ".";
    }
    private static int find(ServerPlayer player, UUID id) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++)
            if (instance(player.getInventory().getItem(i)).filter(id::equals).isPresent()) return i;
        return -1;
    }
    private static ItemStack item(UUID id) {
        var stack = new ItemStack(FRAGMENT.get()); var tag = new CompoundTag(); tag.putUUID(INSTANCE, id);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag)); return stack;
    }
    public static Optional<UUID> instance(ItemStack stack) {
        if (stack == null || stack.getCount() != 1 || !stack.is(FRAGMENT.get())) return Optional.empty();
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        return data.hasUUID(INSTANCE) ? Optional.of(data.getUUID(INSTANCE)) : Optional.empty();
    }
    private static final class FragmentItem extends Item {
        FragmentItem() { super(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)); }
        @Override public Component getName(ItemStack stack) { return Component.literal("Judgment Fragment"); }
        @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
            var stack = player.getItemInHand(hand);
            if (player instanceof ServerPlayer server) server.sendSystemMessage(Component.literal(attune(server, stack)));
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
    }
}
