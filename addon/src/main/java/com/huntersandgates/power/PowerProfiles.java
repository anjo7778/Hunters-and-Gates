package com.huntersandgates.power;

import com.huntersandgates.HuntersGates;
import com.huntersandgates.integration.NativeHunterAccess;
import com.huntersandgates.policy.PowerHolder;
import com.huntersandgates.policy.PowerPolicyServer;
import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Selected-family projection and portfolio saved inside the native player attachment lifecycle. */
public final class PowerProfiles {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, HuntersGates.ID);
    public static final Supplier<AttachmentType<String>> FAMILY = ATTACHMENTS.register(
            "awakening_family", () -> AttachmentType.builder(() -> "")
                    .serialize(Codec.STRING).copyOnDeath().build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> PROGRESSION=ATTACHMENTS.register(
            "family_progression",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(net.minecraft.nbt.CompoundTag.CODEC).copyOnDeath().build());
    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> MONARCH_ROUTES=ATTACHMENTS.register(
            "monarch_routes",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(net.minecraft.nbt.CompoundTag.CODEC).copyOnDeath().build());

    public static final Supplier<AttachmentType<net.minecraft.nbt.CompoundTag>> JUDGMENT=ATTACHMENTS.register(
            "judgment_initial",()->AttachmentType.builder(()->new net.minecraft.nbt.CompoundTag())
                .serialize(net.minecraft.nbt.CompoundTag.CODEC).copyOnDeath().build());

    private PowerProfiles() {}

    public static Optional<PowerFamily> family(Player player) {
        if (!player.hasData(FAMILY)) return Optional.empty();
        String saved = player.getData(FAMILY);
        // Unknown versions/ids are preserved, never silently rerolled.
        return saved.startsWith("1:") ? PowerFamily.fromId(saved.substring(2)) : Optional.empty();
    }

    public static boolean ensureAwakening(ServerPlayer player) {
        if (!player.server.isSameThread()) return false;
        var holder = PowerHolder.player(player.getUUID());
        if (player.hasData(FAMILY)) {
            String saved = player.getData(FAMILY);
            if (saved.startsWith("1:")) PowerPolicyServer.observeExisting(player.server, holder, saved.substring(2));
        }
        if (!player.isAlive() || player.isRemoved() || player.isSpectator() || !NativeHunterAccess.isAwakened(player)) {
            return false;
        }
        boolean newlyAssigned = !player.hasData(FAMILY);
        if (newlyAssigned) {
            var acquired = PowerPolicyServer.acquireInitial(player.server, holder);
            if (acquired.isEmpty()) return false;
            player.setData(FAMILY, "1:" + acquired.get());
            family(player).ifPresent(family -> player.displayClientMessage(Component.literal(
                    family==PowerFamily.SANS&&com.huntersandgates.families.sans.ranged.RangedJobTrial.adopted(player)
                    ?"You awakened Judgment. Open Key Binds and find Monarch controls. "
                        +"Use Primary cast for Gaster, Secondary cast for bones and Control for gravity. "
                        +"Check /hunterjudgment status for your next step."
                    :"Awakened power: " + family.displayName() + ". New abilities use your native hunter skill slots."
                    + " Use /hunterpowers status for your abilities and /hunterpowers help for controls."), false));
        }
        com.huntersandgates.progression.PowerProgression.ensurePlayer(player,!newlyAssigned);
        var portfolio=com.huntersandgates.progression.PowerProgression.get(player);
        var owned=portfolio.map(p->p.families().keySet()).orElseGet(()->family(player).map(f->java.util.Set.of(f.id())).orElse(java.util.Set.of()));
        owned.forEach(family->PowerPolicyServer.observeExisting(player.server,holder,family));
        owned.stream().map(PowerFamily::fromId).flatMap(Optional::stream).forEach(family -> PowerAbilities.forFamily(family).forEach(ability -> {
            if(!com.huntersandgates.families.sans.ranged.RangedLearningEligibility.automaticLearningAllowed(player,com.huntersandgates.platform.PowerCatalog.get().abilities().get(ability.id())))return;
            if(!com.huntersandgates.platform.PowerEvolution.canUse(player,com.huntersandgates.platform.PowerCatalog.get().abilities().get(ability.id())))return;
            if (NativeHunterAccess.learn(player, ability.name())) {
                NativeHunterAccess.equipFirstFree(player, ability.name());
            }
        }));
        return newlyAssigned;
    }

    /** The owner command validates its caller; every replacement still obeys world acquisition policy. */
    public static void assignForTest(ServerPlayer player, PowerFamily family) {
        if (!player.server.isSameThread()) throw new IllegalStateException("Power assignment requires the server thread.");
        if (!NativeHunterAccess.isAwakened(player)) {
            throw new IllegalStateException("Complete the native hunter awakening first.");
        }
        var holder = PowerHolder.player(player.getUUID());
        if (player.hasData(FAMILY)) {
            String saved = player.getData(FAMILY);
            if (saved.startsWith("1:")) PowerPolicyServer.observeExisting(player.server, holder, saved.substring(2));
        }
        com.huntersandgates.progression.PowerProgression.acquireAndSelect(player,family.id());
        // A refusal above leaves both the saved family and all native skills/effects intact.
        PowerCombat.clear(player);
        ensureAwakening(player);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.tickCount % 20 == 0) {
            ensureAwakening(player);
        }
    }
}
