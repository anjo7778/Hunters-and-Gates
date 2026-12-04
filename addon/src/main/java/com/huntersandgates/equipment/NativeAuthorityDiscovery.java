package com.huntersandgates.equipment;

import com.huntersandgates.policy.AuthorityLedger;
import com.huntersandgates.policy.PowerPolicyServer;
import com.huntersandgates.society.NativeNpcAuthorityBridge;
import com.huntersandgates.society.SocietyPowerAccess;
import java.util.LinkedHashSet;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.solocraft.entity.HunterEntity;

/** New fragment drops use the existing original native God-encounter witness and actual NPC party admission. */
public final class NativeAuthorityDiscovery {
    public static final String TOKEN = "huntersgates:authority_fragment";

    /** Only NativeAegisDiscovery's authenticated death-to-drops transaction invokes this source. */
    static void nativeNpcDrop(LivingDropsEvent event, HunterEntity hunter, UUID finder, AuthorityLedger.Source source) {
        if (event.isCanceled() || !(hunter.level() instanceof ServerLevel level) || !level.getServer().isSameThread()
                || event.getEntity().level() != level || !event.getEntity().isDeadOrDying()
                || event.getSource().getEntity() != hunter || !PowerPolicyServer.authoritySourceAvailable(level.getServer(), source.instance())) return;
        var party = NativeAegisDiscovery.npcParty(hunter, source.instance());
        if (party == null || !party.finder().equals(finder)) return;
        var portfolio = SocietyPowerAccess.portfolio(hunter).orElse(null); if (portfolio == null) return;
        var families = new LinkedHashSet<String>(); families.add(portfolio.primary());
        portfolio.families().keySet().stream().sorted().forEach(families::add);
        for (String family : families) {
            var owner = NativeNpcAuthorityBridge.key(hunter, family);
            if (owner == null || !owner.holder().id().equals(finder)) continue;
            var grant = PowerPolicyServer.authorityGrant(level.getServer(), owner).orElse(null);
            // A later fragment is useful only after earned Partial qualification;
            // the existing world policy must explicitly permit the next route.
            if (grant != null && (grant.stage() != AuthorityLedger.Stage.PARTIAL || grant.complete() != null
                    || !PowerPolicyServer.mayEarnNpcAuthority(level.getServer(), owner.holder(), family, true))) continue;
            var mob = event.getEntity();
            var drop = new ItemEntity(level, mob.getX(), mob.getY() + .2, mob.getZ(), ItemStack.EMPTY);
            var fragment = PowerPolicyServer.discoverAuthorityFragment(level.getServer(), owner, source, drop.getUUID()).orElse(null);
            if (fragment == null) return;
            drop.setItem(stack(fragment)); drop.setDefaultPickUpDelay(); event.getDrops().add(drop); return;
        }
    }

    static ItemStack stack(AuthorityLedger.Fragment fragment) {
        var stack = new ItemStack(ArtifactContent.AUTHORITY_FRAGMENT.get());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, root -> {
            var tag = new CompoundTag(); tag.putUUID("identity", fragment.identity()); tag.putUUID("token", fragment.token());
            tag.putString("family", fragment.owner().family()); root.put(TOKEN, tag);
        });
        return stack;
    }

    public static AuthorityLedger.Fragment fragment(MinecraftServer server, ItemStack stack) {
        if (server == null || !server.isSameThread() || stack == null || !stack.is(ArtifactContent.AUTHORITY_FRAGMENT.get())
                || stack.getCount() != 1) return null;
        var custom = stack.get(DataComponents.CUSTOM_DATA); if (custom == null) return null;
        var root = custom.copyTag(); if (!root.contains(TOKEN, Tag.TAG_COMPOUND)) return null;
        var token = root.getCompound(TOKEN);
        if (!token.getAllKeys().equals(java.util.Set.of("identity", "token", "family"))
                || !token.hasUUID("identity") || !token.hasUUID("token") || !token.contains("family", Tag.TAG_STRING)) return null;
        var value = PowerPolicyServer.authorityFragment(server, token.getUUID("identity")).orElse(null);
        return value != null && value.token().equals(token.getUUID("token"))
                && value.owner().family().equals(token.getString("family")) ? value : null;
    }

    /** A copied item or replacement ground entity has no original native pickup authority. */
    public static AuthorityLedger.Fragment ground(HunterEntity hunter, ItemEntity drop) {
        if (hunter == null || drop == null || !(hunter.level() instanceof ServerLevel level) || drop.level() != level
                || !level.getServer().isSameThread() || drop.isRemoved() || !drop.isAlive()
                || level.getEntity(drop.getUUID()) != drop) return null;
        var fragment = fragment(level.getServer(), drop.getItem());
        if (fragment == null || fragment.custody() != AuthorityLedger.Custody.GROUND || !fragment.originalDrop().equals(drop.getUUID())) return null;
        var owner = NativeNpcAuthorityBridge.key(hunter, fragment.owner().family());
        var party = NativeAegisDiscovery.npcParty(hunter, fragment.source().instance());
        return fragment.owner().equals(owner) && party != null && party.finder().equals(owner.holder().id()) ? fragment : null;
    }
    private NativeAuthorityDiscovery() {}
}
