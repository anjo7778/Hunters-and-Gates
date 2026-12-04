package com.huntersandgates.immersion;

import com.huntersandgates.society.life.LifeState.Career;
import com.huntersandgates.society.life.LifeState.Specialty;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

final class ImmersionCareersTest {
    @Test void choicesUseTraitsAndDoNotForceAllEligibleAdultsIntoNewJobs() {
        Career fallback = Career.ASSOCIATION;
        assertEquals(Career.POLICE_OFFICER, choose(fallback,0,80,80,80,80,Specialty.FRONTLINE));
        assertEquals(Career.SOLDIER, choose(fallback,5,80,80,80,80,Specialty.FRONTLINE));
        assertEquals(fallback, choose(fallback,5,80,80,80,20,Specialty.FRONTLINE));
        assertEquals(Career.MEDICAL_WORKER, choose(fallback,10,80,80,80,80,Specialty.MEDIC));
        assertEquals(fallback, choose(fallback,10,80,80,80,80,Specialty.FRONTLINE));
        assertEquals(Career.GATE_MINER, choose(fallback,15,80,80,80,80,Specialty.FRONTLINE));
        assertEquals(Career.MATERIAL_COLLECTOR, choose(fallback,20,80,80,80,80,Specialty.FRONTLINE));
        assertEquals(Career.PORTER, choose(fallback,25,80,80,80,80,Specialty.FRONTLINE));
        assertEquals(Career.REPORTER, choose(fallback,30,80,80,80,80,Specialty.FRONTLINE));
        assertEquals(fallback, choose(fallback,35,80,80,80,80,Specialty.FRONTLINE));
    }
    @Test void labelsAreDefinedForEveryNewRoleAndNotForOrdinaryHunters() {
        for (Career career : Career.values())
            assertEquals(career.immersionProfession(), !ImmersionCareers.publicLabel(career).isEmpty());
    }
    private Career choose(Career fallback,int seed,int morality,int discipline,int reliability,int bravery,Specialty specialty) {
        return ImmersionCareers.initialChoice(fallback,seed,morality,discipline,reliability,bravery,specialty);
    }
}
