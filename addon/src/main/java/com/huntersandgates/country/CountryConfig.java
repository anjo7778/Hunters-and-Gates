package com.huntersandgates.country;

/** Generation options are persisted once per world; editing a policy never rerolls geography. */
public record CountryConfig(int countryCount, int countrySize, int regionalCities) {
    public CountryConfig {
        if (countryCount < 1 || countryCount > 32 || countrySize < 1024 || countrySize > 65536
                || regionalCities < 0 || regionalCities > 8) throw new IllegalArgumentException("Invalid country generation options");
    }
    public static CountryConfig defaults() { return new CountryConfig(8, 4096, 3); }
}
