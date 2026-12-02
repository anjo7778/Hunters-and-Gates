package com.huntersandgates.monster;

import org.junit.jupiter.api.Test;

final class MonsterCampaignStateTest {
    @Test void exactNativeCensus() { MonsterCampaignAssertions.exactNativeCensus(); }
    @Test void occupationAndWithdrawal() { MonsterCampaignAssertions.occupationAndWithdrawal(); }
    @Test void finiteRecruitment() { MonsterCampaignAssertions.finiteRecruitment(); }
    @Test void coreSurvivorsAndExceptionalIdentity() { MonsterCampaignAssertions.coreSurvivorsAndExceptionalIdentity(); }
    @Test void fractionalCoreDamage() { MonsterCampaignAssertions.fractionalCoreDamage(); }
    @Test void projectedExceptionalIdentity() { MonsterCampaignAssertions.projectedExceptionalIdentity(); }
    @Test void sameSpeciesDiplomacy() { MonsterCampaignAssertions.sameSpeciesDiplomacy(); }
    @Test void terrainAndCodecBounds() { MonsterCampaignAssertions.terrainAndCodecBounds(); }
}
