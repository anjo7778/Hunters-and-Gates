package com.huntersandgates.test;

import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;

/** Read-only startup evidence from the actual optional MCA config, never a gameplay grant. */
public final class HunterLifeMcaPolicyProof {
    private static final String POLICY = "preserve-hg-owners";
    private static final String OWNED_POPULATION_POLICY = "preserve-owned-population";
    private static final String VERSION = "7.7.36-beta.3+1.21.1";
    private static final String SHA256 = "de4763d34a41cb84ffa392b87cdb23191beddda2323b56552a1a2fcd7c436fc3";
    private static final String FILENAME = "mca-neoforge-7.7.36-beta.3+1.21.1.jar";
    private static final List<String> observedStages = new ArrayList<>();

    private HunterLifeMcaPolicyProof() {}

    public static synchronized void verify(String stage, Map<String, Map<String, String>> loaded) {
        String policy = System.getProperty("huntersgates.hunterLifeMcaPolicy", "off");
        if (policy.equals("off")) return;
        boolean ownedPopulation = policy.equals(OWNED_POPULATION_POLICY);
        List<String> permittedStages = ownedPopulation && stage.startsWith("client-")
                ? List.of("client-title", "client-reconnected", "client-completed") : List.of("native-server");
        if (!(policy.equals(POLICY) || ownedPopulation) || !permittedStages.contains(stage))
            throw new IllegalStateException("MCA ownership policy is supported only by its explicit native startup trial");
        if (observedStages.size() >= permittedStages.size()
                || !stage.equals(permittedStages.get(observedStages.size())))
            throw new IllegalStateException("Duplicate or out-of-order native MCA policy observation");
        String source = System.getenv("GITHUB_SHA");
        if (source == null || !source.matches("[a-f0-9]{40}"))
            throw new IllegalStateException("MCA policy observation requires the exact GITHUB_SHA");
        var mca = loaded.get("mca");
        if (mca == null || !SHA256.equals(mca.get("sha256")) || !VERSION.equals(mca.get("version"))
                || !FILENAME.equals(mca.get("filename")) || !"12141510".equals(mca.get("size")))
            throw new IllegalStateException("MCA policy requires the exact already-verified native archive");
        try {
            // MCA has initialized its ordinary config during mod startup. Read
            // the public instance and fields; never call load/save or change it.
            Class<?> configClass = Class.forName("net.conczin.mca.Config");
            var getter = configClass.getMethod("getInstance");
            if (!Modifier.isStatic(getter.getModifiers()) || getter.getReturnType() != configClass)
                throw new IllegalStateException("Unexpected native MCA config accessor");
            Object config = getter.invoke(null);
            if (config == null || config.getClass() != configClass)
                throw new IllegalStateException("Missing actual native MCA config instance");
            var versionField = configClass.getField("version");
            var destinyField = configClass.getField("launchIntoDestiny");
            var villagersField = configClass.getField("overwriteOriginalVillagers");
            if (versionField.getType() != int.class || destinyField.getType() != boolean.class
                    || villagersField.getType() != boolean.class)
                throw new IllegalStateException("Unexpected native MCA policy field types");
            int version = versionField.getInt(config);
            boolean destiny = destinyField.getBoolean(config);
            boolean villagers = villagersField.getBoolean(config);
            if (version != 2 || destiny || villagers != ownedPopulation)
                throw new IllegalStateException("Native MCA config did not resolve the prepared ownership policy");
            if (ownedPopulation && !com.huntersandgates.integration.mca.McaPopulationBridge.isReady())
                throw new IllegalStateException("Targeted MCA population exemption is not installed for the reviewed archive");
            observedStages.add(stage);
            com.mojang.logging.LogUtils.getLogger().info(
                    "HG_HUNTERLIFE_MCA_POLICY source={} stage={} policy={} mca_version={} mca_sha256={} config_version={} launchIntoDestiny={} overwriteOriginalVillagers={}{}",
                    source, stage, policy, VERSION, SHA256, version, destiny, villagers,
                    ownedPopulation ? " owned_population_exemption=true" : "");
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Cannot read the actual native MCA ownership policy", error);
        }
    }
}
