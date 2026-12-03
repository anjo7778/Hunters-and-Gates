package com.huntersandgates.families.sans;

import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static com.huntersandgates.families.sans.SansSlowRules.*;

final class SansSlowRulesTest {
    @Test void strongerLegacySlowIsPreservedAndWeakerSourcesDoNotMultiply(){
        assertEquals(0,additionalMultiplier(.035,.1,.35),1e-9);
        double multiplier=additionalMultiplier(.08,.1,.35);
        assertEquals(.065,.08*(1+multiplier),1e-9);
        assertEquals(0,additionalMultiplier(.065,.1,.35),1e-9);
    }
    @Test void newRefinementsStayWithinSeventyFivePercentAndCannotLiftExistingRoot(){
        assertEquals(-.75,additionalMultiplier(.1,.1,1),1e-9);
        assertEquals(0,additionalMultiplier(0,.1,.35));
        assertEquals(0,additionalMultiplier(.01,.1,.75));
    }
    @Test void positiveNativeAttributesAreTheComparisonBaseline(){
        var modifiers=List.of(new Modifier(.02,Operation.ADD),new Modifier(.5,Operation.BASE),
                new Modifier(.2,Operation.TOTAL),new Modifier(-.65,Operation.TOTAL));
        double baseline=positiveBaseline(.1,modifiers);
        assertEquals(.216,baseline,1e-9);
        assertEquals(0,additionalMultiplier(baseline*.35,baseline,.35));
        assertEquals(baseline*.65,baseline*.8*(1+additionalMultiplier(baseline*.8,baseline,.35)),1e-9);
    }
}
