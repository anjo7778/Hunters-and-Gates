"""Closed identities for two distinct native parking proofs; no normalization."""
LOOSE = "pack-cities-transport-society-city-provider-preview-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
PACKAGED = "pack-cities-transport-society-city-provider-packaged-no-food-mods-no-currency-mod-preserve-baseline-no-tacz"
PHASES = ("prepared", "economics", "fresh", "reopen")
TASKS = {
    LOOSE: (":runCityParkingPreparedCut", ":runCityParkingEconomicsCut",
            ":runCityParkingNative", ":runCityParkingNativeReopen"),
    PACKAGED: (":runCityParkingPackagedPreparedCut", ":runCityParkingPackagedEconomicsCut",
               ":runCityParkingPackagedNative", ":runCityParkingPackagedNativeReopen"),
}
DIRECTORIES = {LOOSE: "city-parking-native", PACKAGED: "city-parking-packaged-native"}
PRESETS = {LOOSE: "huntersgates_city_parking_test:native_parking",
           PACKAGED: "huntersgates_city_provider:parking_pilot"}
FLAGS = {LOOSE: "-PcityProviderPreview=true", PACKAGED: "-PcityProviderPackaged=true"}


def selected(profile):
    if not isinstance(profile, str) or profile not in TASKS:
        raise ValueError("Wrong exact native parking runtime profile; select the loose or packaged proof explicitly")
    return profile
