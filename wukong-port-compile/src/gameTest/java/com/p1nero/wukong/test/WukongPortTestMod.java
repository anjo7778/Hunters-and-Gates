package com.p1nero.wukong.test;

@net.neoforged.fml.common.Mod("wukong_test")
public final class WukongPortTestMod {
    public WukongPortTestMod() {
        try {
            net.minecraft.gametest.framework.GlobalTestReporter.replaceWith(
                    new net.minecraft.gametest.framework.JUnitLikeTestReporter(
                            new java.io.File("gametest-results.xml")));
        } catch (javax.xml.parsers.ParserConfigurationException failure) {
            throw new IllegalStateException("Cannot record actual native staff GameTests", failure);
        }
    }
}
