package com.huntersandgates.society;

import com.huntersandgates.society.civic.CivicState;
import com.huntersandgates.society.commerce.CommerceState;
import com.huntersandgates.society.life.LifeState;
import com.huntersandgates.citylife.CityLifeState;
import com.huntersandgates.transport.service.TransportState;

/** Extensions to the native society, serialized inside its authoritative save. */
public final class SocietyServicesState {
    private final LifeState life;
    private final CommerceState commerce;
    private final CivicState civic;
    private final CityLifeState cityLife;
    private final TransportState transport;
    private long policyRevision;

    public SocietyServicesState() {
        this(new LifeState(), new CommerceState(), new CivicState(), 0);
    }

    public SocietyServicesState(LifeState life, CommerceState commerce, CivicState civic, long policyRevision) {
        this(life,commerce,civic,policyRevision,new CityLifeState(),new TransportState());
    }

    public SocietyServicesState(LifeState life, CommerceState commerce, CivicState civic, long policyRevision, CityLifeState cityLife, TransportState transport) {
        if (life == null || commerce == null || civic == null || policyRevision < 0 || policyRevision > Long.MAX_VALUE - civic.revision())
            throw new IllegalArgumentException("Invalid society service state");
        this.life = life;
        this.commerce = commerce;
        this.civic = civic;
        if(cityLife==null||transport==null)throw new IllegalArgumentException("Invalid city services state");
        this.cityLife=cityLife;this.transport=transport;
        this.policyRevision = policyRevision;
    }

    public LifeState life() { return life; }
    public CommerceState commerce() { return commerce; }
    public CivicState civic() { return civic; }
    public CityLifeState cityLife() { return cityLife; }
    public TransportState transport() { return transport; }
    public long policyRevision() { return policyRevision; }
    public void advancePolicyRevision() {
        if (policyRevision >= Long.MAX_VALUE - civic.revision()) throw new IllegalStateException("Society policy revision exhausted");
        policyRevision++;
    }
}
