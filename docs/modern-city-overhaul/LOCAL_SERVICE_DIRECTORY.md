# Local service directory increment

This is a candidate on the modern-city development branch, based on the exact coding handoff `be0789d4`. It does not qualify the full city overhaul.

- The existing physical city terminal now filters its local saved facilities by housing, commerce, medical, Hunter services, transport and civic services. Registered and constructed facilities are distinguished from planned sites, and sorted by actual horizontal distance with stable identity tie-breaking.
- Retail counters expose one, four and sixteen-item purchase choices only where current native stock supports the amount. The existing `CityLifeService.buyGoods` still validates item eligibility, property access, distance, available inventory, money, stock, and accounting. No separate wallet or business registry was added.
- Existing navigation remains a request to the original road owner; planned sites are not represented as completed or guaranteed routes. No new chunk generation or commissioning is initiated by the directory.
- The directory reads the existing property and business state. A generated CityWorld room without an admitted and registered facility is not represented as an operating business.

Verification required before acceptance: compile the complete pinned addon; run `CityServiceDirectoryTest`, the existing city terminal and Society city-life native tests with the provider present and absent, and a genuine rendered client visit to a registered local shop and hospital. Verify the directory filters, pagination, stock-conserving paid bulk purchases, denial of unavailable/insufficient-stock purchases, ordinary route admission, and actual save/reopen. Do not modify any mandatory acceptance fixture or bypass existing integration gates. Dev006 and existing saves remain immutable.
