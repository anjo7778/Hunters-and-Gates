package com.huntersandgates.country;

/** Generation options are persisted once per world; editing a policy never rerolls geography. */
public record CountryConfig(int countryCount, int countrySize, int regionalCities, int originX, int originZ) {
    /** Schema-one worlds and existing callers retain their exact zero-origin geometry. */
    public CountryConfig(int countryCount,int countrySize,int regionalCities){this(countryCount,countrySize,regionalCities,0,0);}
    public CountryConfig {
        if (countryCount < 1 || countryCount > 32 || countrySize < 1024 || countrySize > 65536
                || regionalCities < 0 || regionalCities > 8) throw new IllegalArgumentException("Invalid country generation options");
        int columns=(int)Math.ceil(Math.sqrt(countryCount)),rows=(countryCount+columns-1)/columns;
        long width=(long)columns*countrySize,depth=(long)rows*countrySize;
        long west=(long)originX-width/2,north=(long)originZ-depth/2;
        if(west< -2_000_000||north< -2_000_000||west+width>2_000_000||north+depth>2_000_000)
            throw new IllegalArgumentException("Requested countries exceed supported geographic bounds around this terrain origin");
    }
    public CountryConfig atOrigin(int x,int z){return new CountryConfig(countryCount,countrySize,regionalCities,x,z);}
    public static CountryConfig defaults() { return new CountryConfig(8, 4096, 3); }
}
