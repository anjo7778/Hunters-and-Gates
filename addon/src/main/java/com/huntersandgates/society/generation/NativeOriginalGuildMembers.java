package com.huntersandgates.society.generation;

import com.nexshey.huntersociety.data.HunterSocietySavedData;
import java.util.*;
import net.neoforged.neoforge.server.ServerLifecycleHooks;
import net.solocraft.guild.GuildData;
import net.solocraft.guild.GuildHunter;

/** Experimental pre-registration adapter. The native guild roster and profiles remain the owners. */
public final class NativeOriginalGuildMembers {
    private NativeOriginalGuildMembers() {}

    public static FoundingGuildMemberRoster prepare(SocietyGenerationPlan plan, FoundingGuildManifest guilds,
            FoundingIndependentRoster independents, Map<String, Integer> confirmedNonLeaderSlots,
            Collection<String> otherReservedNames) {
        var reserved = new HashSet<>(NativeCanonicalExclusions.read().people());
        reserved.addAll(otherReservedNames);
        return FoundingGuildMemberRoster.plan(plan, guilds, independents, confirmedNonLeaderSlots, reserved);
    }

    /**
     * Only for the audited native first-seeding window before profile creation.
     * Native enumeration order must correspond to founding vacancy order.
     * All validation precedes name mutation; never rename an existing person.
     * The caller owns used-name bookkeeping and the subsequent native registration.
     */
    public static boolean projectUnregistered(HunterSocietySavedData owner, GuildData guild, String definitionId) {
        var server = ServerLifecycleHooks.getCurrentServer();
        if (server == null || !server.isSameThread()) throw new IllegalStateException("Founding roster requires server thread");
        var snapshot = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        if (snapshot.guildMembers() == null || owner.isWorldAgeInitialized() || owner.getSimulationCycle() != 0) return false;
        var identity = snapshot.guilds().require(definitionId);
        if (guild == null || !identity.guild().equals(guild.name)) return false;
        var names = snapshot.guildMembers().require(definitionId);
        var members = new ArrayList<GuildHunter>();
        var ids = new HashSet<UUID>();
        int leaders = 0;
        for (var recruit : guild.hunters) {
            if (recruit == null || recruit.id == null || !ids.add(recruit.id)
                    || owner.getHunterProfile(recruit.id) != null) return false;
            if (identity.leader().equals(recruit.name)) leaders++;
            else members.add(recruit);
        }
        if (leaders != 1 || members.size() != names.size()) return false;
        var occupied = new HashSet<String>();
        for (var profile : owner.allHunterProfiles()) {
            if (profile != null && profile.name != null) occupied.add(normalize(profile.name));
        }
        if (occupied.contains(normalize(identity.leader()))
                || names.stream().anyMatch(name -> occupied.contains(normalize(name)))) return false;
        for (int i = 0; i < members.size(); i++) members.get(i).name = names.get(i);
        return true;
    }

    /**
     * Native seedNewGuild return boundary. Only experimental full-manifest
     * founding saves opt in. Reject an unsuitable roster before subsequent
     * registration rather than silently registering the native template names.
     * Keep prior native reservations (including temporary names); the native
     * used-name set must also know the projected names before the next guild.
     */
    public static void afterNativeSeed(HunterSocietySavedData owner, GuildData guild,
                                       String definitionId, Set<String> usedNames) {
        var snapshot = ((SocietyGenerationCarrier) (Object) owner).hg$getGenerationSnapshot();
        if (snapshot.guildMembers() == null || owner.isWorldAgeInitialized()
                || owner.getSimulationCycle() != 0) return;
        Objects.requireNonNull(usedNames);
        if (!projectUnregistered(owner, guild, definitionId))
            throw new IllegalStateException("Original guild seed did not match its reserved unregistered roster: " + definitionId);
        // The native registry may use normalized strings. Retain both forms,
        // and never remove another native reservation on this experimental path.
        for (var member : guild.hunters) {
            usedNames.add(member.name);
            usedNames.add(normalize(member.name));
        }
    }

    private static String normalize(String name) { return name.strip().toLowerCase(Locale.ROOT); }
}
