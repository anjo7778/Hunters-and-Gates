package com.huntersandgates.society;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.society.raid.RaidDebriefLedger;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.transport.service.TransportState;

/** Extensions to the native society, serialized inside its authoritative save. */
public final class SocietyServicesState {
    private final LifeState life;
    private final CommerceState commerce;
    private final CivicState civic;
    private final RaidDebriefLedger raidDebriefs;
    private final CityLifeState cityLife;
    private final TransportState transport;
    private long policyRevision;
    private boolean autonomousSummits;
    private boolean autonomousTactics;
    private long miningPolicyRevision;
    private boolean autonomousMining;

    public SocietyServicesState() {
        this(new LifeState(), new CommerceState(), new CivicState(), 0);
    }

    public SocietyServicesState(LifeState life, CommerceState commerce, CivicState civic, long policyRevision) {
        this(life, commerce, civic, policyRevision, false);
    }

    public SocietyServicesState(LifeState life, CommerceState commerce, CivicState civic, long policyRevision,
                                boolean autonomousSummits) {
        this(life,commerce,civic,policyRevision,autonomousSummits,false);
    }

    public SocietyServicesState(LifeState life,CommerceState commerce,CivicState civic,long policyRevision,
                                boolean autonomousSummits,boolean autonomousTactics) {
        this(life,commerce,civic,policyRevision,autonomousSummits,autonomousTactics,new RaidDebriefLedger());
    }

    public SocietyServicesState(LifeState life,CommerceState commerce,CivicState civic,long policyRevision,
                                boolean autonomousSummits,boolean autonomousTactics,RaidDebriefLedger raidDebriefs) {
        this(life,commerce,civic,policyRevision,autonomousSummits,autonomousTactics,raidDebriefs,new CityLifeState(),new TransportState());
    }

    public SocietyServicesState(LifeState life, CommerceState commerce, CivicState civic, long policyRevision,
                                CityLifeState cityLife, TransportState transport) {
        this(life,commerce,civic,policyRevision,false,false,new RaidDebriefLedger(),cityLife,transport);
    }

    public SocietyServicesState(LifeState life,CommerceState commerce,CivicState civic,long policyRevision,
                                boolean autonomousSummits,boolean autonomousTactics,RaidDebriefLedger raidDebriefs,
                                CityLifeState cityLife,TransportState transport) {
        this(life,commerce,civic,policyRevision,autonomousSummits,autonomousTactics,raidDebriefs,
                cityLife,transport,-1,false);
    }

    public SocietyServicesState(LifeState life,CommerceState commerce,CivicState civic,long policyRevision,
                                boolean autonomousSummits,boolean autonomousTactics,RaidDebriefLedger raidDebriefs,
                                CityLifeState cityLife,TransportState transport,long miningPolicyRevision,
                                boolean autonomousMining) {
        if (cityLife==null||transport==null||raidDebriefs==null || life == null || commerce == null || civic == null || policyRevision < 0 || policyRevision > Long.MAX_VALUE - civic.revision())
            throw new IllegalArgumentException("Invalid society service state");
        if (miningPolicyRevision < -1 || miningPolicyRevision == 0 || miningPolicyRevision > policyRevision
                || miningPolicyRevision == -1 && autonomousMining)
            throw new IllegalArgumentException("Invalid prospective NPC mining policy");
        this.life = life;
        this.commerce = commerce;
        this.civic = civic;
        this.raidDebriefs = raidDebriefs;
        this.cityLife=cityLife;
        this.transport=transport;
        this.policyRevision = policyRevision;
        this.autonomousSummits = autonomousSummits;
        this.autonomousTactics = autonomousTactics;
        this.miningPolicyRevision = miningPolicyRevision;
        this.autonomousMining = autonomousMining;
    }

    public LifeState life() { return life; }
    public CommerceState commerce() { return commerce; }
    public CivicState civic() { return civic; }
    public RaidDebriefLedger raidDebriefs() { return raidDebriefs; }
    public CityLifeState cityLife() { return cityLife; }
    public TransportState transport() { return transport; }
    public long policyRevision() { return policyRevision; }
    public boolean autonomousSummits() { return autonomousSummits; }
    public void autonomousSummits(boolean enabled) {
        if (enabled == autonomousSummits) return;
        advancePolicyRevision();
        autonomousSummits = enabled;
    }
    public boolean autonomousTactics() { return autonomousTactics; }
    public void autonomousTactics(boolean enabled) {
        if (enabled == autonomousTactics) return;
        advancePolicyRevision();
        autonomousTactics = enabled;
    }
    public boolean miningPolicyAdopted() { return miningPolicyRevision >= 1; }
    public long miningPolicyRevision() { return miningPolicyRevision; }
    public boolean autonomousMining() { return autonomousMining; }
    public void autonomousMining(boolean enabled) {
        if (enabled == autonomousMining) return;
        advancePolicyRevision();
        miningPolicyRevision = policyRevision;
        autonomousMining = enabled;
    }
    public void advancePolicyRevision() {
        if (policyRevision >= Long.MAX_VALUE - civic.revision()) throw new IllegalStateException("Society policy revision exhausted");
        policyRevision++;
    }
}
