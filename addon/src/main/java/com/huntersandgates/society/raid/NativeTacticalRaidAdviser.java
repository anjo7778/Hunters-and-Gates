package com.huntersandgates.society.raid;

import com.huntersandgates.society.SocietyServices;
import com.nexshey.huntersociety.data.HunterLifeStatus;
import com.nexshey.huntersociety.hunter.HunterProgressionRules;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.solocraft.guild.GuildSavedData;

/** Read-only native guild-master planning view; never exports individual private power or starts a raid. */
public final class NativeTacticalRaidAdviser {
    private NativeTacticalRaidAdviser() {}

    public static List<String> describe(ServerPlayer viewer, int threat) {
        if (viewer == null || viewer.getServer() == null || !viewer.getServer().isSameThread()
                || threat < 1 || threat > 9) throw new IllegalArgumentException("Invalid native threat or viewer");
        var server = viewer.getServer();
        var guild = GuildSavedData.get(server.overworld()).getGuildForPlayer(viewer.getUUID());
        if (guild == null || !guild.canOperate(viewer.getUUID()))
            throw new IllegalArgumentException("Only the native guild master may inspect their registered NPC roster's raid plan.");
        var data = SocietyServices.nativeData(server);
        var members = new ArrayList<TacticalRaidAssessment.Member>();
        var seen = new HashSet<UUID>();
        for (var entry : guild.hunters) {
            if (members.size() >= 50) break;
            if (entry == null || entry.id == null || !seen.add(entry.id)) continue;
            var profile = data.getHunterProfile(entry.id);
            if (profile == null || !guild.id.equals(profile.slrGuildId)) continue;
            boolean ready = profile.status == HunterLifeStatus.ACTIVE && !profile.retirementRequested
                    && profile.injuryDaysRemaining <= 0 && profile.isAvailable() && profile.combatFatigue < 95;
            members.add(new TacticalRaidAssessment.Member(profile.hunterId, role(profile.hunterClass),
                    Math.max(0L, profile.power), Math.clamp(profile.combatFatigue, 0, 100), ready));
        }
        var report = TacticalRaidAssessment.assess(members, HunterProgressionRules.gateTeamPower(threat),
                TacticalRaidAssessment.Context.UNKNOWN);
        var lines = new ArrayList<String>();
        lines.add("NPC roster planning estimate for native threat " + threat + ": " + report.risk().name());
        lines.add(report.ready() + " ready of " + report.rosterSize() + " registered NPCs considered; not a formed or reserved party.");
        lines.addAll(report.cautions());
        lines.add("No scouting, entry permit, resource reservation, clear chance or raid outcome is certified by this estimate.");
        return List.copyOf(lines);
    }

    private static TacticalRaidAssessment.Role role(String raw) {
        if (raw == null || raw.isBlank()) return TacticalRaidAssessment.Role.UNKNOWN;
        return switch (raw.toUpperCase(Locale.ROOT)) {
            case "FIGHTER" -> TacticalRaidAssessment.Role.FIGHTER;
            case "TANK", "TANKER" -> TacticalRaidAssessment.Role.TANKER;
            case "ASSASSIN" -> TacticalRaidAssessment.Role.ASSASSIN;
            case "MAGE" -> TacticalRaidAssessment.Role.MAGE;
            case "RANGER", "ARCHER" -> TacticalRaidAssessment.Role.RANGER;
            case "HEALER" -> TacticalRaidAssessment.Role.HEALER;
            default -> TacticalRaidAssessment.Role.UNKNOWN;
        };
    }
}
