package com.huntersandgates.society.raid;

import com.huntersandgates.monster.NativeMonsterIncident;
import java.util.*;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;
import static com.huntersandgates.society.raid.EmergencyResponderPolicy.Reservation.*;
import static org.junit.jupiter.api.Assertions.*;

final class RescueClaimsTest {
    private final UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
    private final UUID event = UUID.randomUUID();
    private final RescueClaims claims = new RescueClaims();

    private record Incident(UUID hg$monsterId, boolean hg$monsterResolved,
                            List<UUID> hg$monsterResponders) implements NativeMonsterIncident {
        public List<UUID> hg$monsterHistoricalResponders() { throw new AssertionError(); }
        public BlockPos hg$monsterOrigin() { throw new AssertionError(); }
        public int hg$monsterRank() { throw new AssertionError(); }
        public UUID hg$monsterGuild() { throw new AssertionError(); }
        public void hg$monsterSetResolved(boolean value) { throw new AssertionError(); }
        public void hg$monsterSetResolvedAt(long tick) { throw new AssertionError(); }
    }

    @Test void currentRosterSurvivesMissingPresenceLinks() {
        claims.live(Map.of(event,new Incident(event,false,List.of(a))));
        claims.previous(event,false,List.of(a,b));
        assertEquals(HELD,claims.apply(a));
        assertEquals(FREE,claims.apply(b));
        assertFalse(claims.uncertain());
    }

    @Test void restartHistoryIsNeitherAReleaseNorACurrentClaim() {
        claims.live(Map.of());
        claims.previous(event,false,List.of(a,b));
        assertEquals(UNKNOWN,claims.apply(a));
        assertEquals(UNKNOWN,claims.apply(b));
        assertEquals(FREE,claims.apply(c));
        assertTrue(claims.uncertain());
        assertTrue(claims.complete());
    }

    @Test void resolvedHistoryAndLiveRelease() {
        claims.live(Map.of(event,new Incident(event,true,List.of(a))));
        claims.previous(event,false,List.of(a));
        claims.previous(UUID.randomUUID(),true,List.of(b));
        assertEquals(FREE,claims.apply(a));
        assertEquals(FREE,claims.apply(b));
    }

    @Test void multipleOwnersCannotReleaseOneAnother() {
        claims.deployment(event,List.of(a,b));
        claims.live(Map.of(event,new Incident(event,true,List.of(a))));
        claims.previous(UUID.randomUUID(),false,List.of(b,c));
        assertEquals(HELD,claims.apply(a));
        assertEquals(HELD,claims.apply(b));
        assertEquals(UNKNOWN,claims.apply(c));
    }

    @Test void missingOrAliasedIncidentDefers() {
        claims.live(Map.of(event,new Incident(a,false,List.of(b))));
        assertFalse(claims.complete());
        assertEquals(UNKNOWN,claims.apply(c));
        var corrupt=new RescueClaims();
        corrupt.live(Map.of(event,"not an incident"));
        assertFalse(corrupt.complete());
    }

    @Test void malformedDeploymentDoesNotMakeMembersAvailable() {
        claims.deployment(event,List.of(a,a));
        assertEquals(UNKNOWN,claims.apply(a));
        assertFalse(claims.complete());
        var other=new RescueClaims();
        other.deployment(event,List.of(a,b));
        other.deployment(event,List.of(c));
        assertFalse(other.complete());
        assertEquals(UNKNOWN,other.apply(c));
    }

    private record Team(UUID id, List<UUID> memberIds) {}
    private record Hunter(UUID id) {}
    private record Job(UUID id, UUID team) {}
    private static final class Roster {
        void collect(RescueClaims claims) {
            for (var t:teams) claims.team(t.id,t.memberIds);
            for (var j:deployments) claims.job(j.id,j.team);
            claims.finishGuild();
        }
        final List<Team> teams=new ArrayList<>();
        final List<Hunter> hunters=new ArrayList<>();
        final List<Job> deployments=new ArrayList<>();
    }
    private record Candidate(Roster guild, Team team, List<Hunter> members) {
        List<UUID> snapshot() {
            return RescueClaims.snapshot(guild.teams,guild.hunters,team,members,Team::id,Hunter::id);
        }
    }
    private Candidate team(Roster guild, UUID... members) {
        var team=new Team(UUID.randomUUID(),new ArrayList<>());
        guild.teams.add(team);
        var rows=new ArrayList<Hunter>();
        for(var id:members) {
            var hunter=new Hunter(id);
            guild.hunters.add(hunter);
            team.memberIds.add(id);
            rows.add(hunter);
        }
        return new Candidate(guild,team,rows);
    }

    @Test void detachedNativeRowWithTheRightIdIsRejected() {
        var candidate=team(new Roster(),a,b,c);
        assertEquals(List.of(a,b,c),candidate.snapshot());
        candidate.members().set(1,new Hunter(b));
        assertTrue(candidate.snapshot().isEmpty());
    }

    @Test void detachedTeamCannotUseTheSameIds() {
        var candidate=team(new Roster(),a,b,c);
        var copy=new Team(candidate.team().id,new ArrayList<>());
        copy.memberIds.addAll(List.of(a,b,c));
        assertTrue(new Candidate(candidate.guild(),copy,
                candidate.members()).snapshot().isEmpty());
    }

    @Test void lateDeploymentBlocksOnlyItsOwnSquad() {
        var guild=new Roster();
        var one=team(guild,a,b,c);
        var two=team(guild,UUID.randomUUID(),UUID.randomUUID(),UUID.randomUUID());
        var first=one.snapshot();
        var second=two.snapshot();
        guild.collect(claims);
        assertTrue(EmergencyResponderPolicy.exactRoster(one.team().memberIds,first,claims));
        guild.deployments.add(new Job(event,one.team().id));
        var late=new RescueClaims();
        guild.collect(late);
        assertFalse(EmergencyResponderPolicy.exactRoster(one.team().memberIds,first,late));
        assertTrue(EmergencyResponderPolicy.exactRoster(two.team().memberIds,second,late));
        guild.deployments.clear();
        var released=new RescueClaims();
        guild.collect(released);
        assertTrue(EmergencyResponderPolicy.exactRoster(one.team().memberIds,first,released));
        assertEquals(HELD,late.apply(a));
    }

    @Test void differentGuildCannotResolveMissingTeamByAlias() {
        claims.team(a,List.of(b));
        claims.finishGuild();
        claims.job(event,a);
        assertFalse(claims.complete());
        assertEquals(UNKNOWN,claims.apply(b));
    }

    @Test void missingTeamDoesNotEraseDeployment() {
        var guild=new Roster();
        guild.deployments.add(new Job(event,a));
        guild.collect(claims);
        assertFalse(claims.complete());
        assertEquals(UNKNOWN,claims.apply(c));
    }
}
