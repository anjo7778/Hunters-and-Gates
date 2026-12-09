# Integration handoff — native city provider admission

Source: frozen feature/modern-city-overhaul head 5618c5aceed9798bcee49f82c951334da2138b83.
Shared guard source: system integration staging head 1e2c1a3203591f8e9ee8bd83be3502e11220b917.

This isolated reconciliation brings the existing shared SaveCheckpointGuard into the
CityWorld lane without merging either full feature tree. The existing CityProviderServer
owns one admission result per Overworld session; the existing provider registration,
binding format, configuration digest, geographic origin, native generation and lot
metadata remain authoritative.

Country initialization now asks the provider owner before any geography write or
origin lookup. An initialized unbound replacement world remains unadopted, but
does not run the legacy city or modern infrastructure activation paths. A healthy
saved binding can coexist with a prior healthy disabled legacy marker, not active
legacy construction, unreadable markers or surviving physical dependent checkpoints.
A missing provider or unresolved primary/recovery marker fails closed; a malformed
binding preserves its exact original NBT. No existing world is migrated between
generators. These checks do not authorize physical facilities or passenger routes.

The dependency-free admission decision compiled under Java 21 and passed all
12 standalone controls. The same cases are included as JUnit regression tests.
Additional NBT type/field preservation controls require Minecraft compilation and
execution. No local native runtime or full merge rehearsal was performed. No
durable pre-spawn cross-file save transaction is claimed. Further work must connect
actual CityWorld street/facility geometry to the existing road, rail, property,
population and transport owners, validate commissioned physical endpoints, preserve
save/reopen behavior and run combined native/rendered travel acceptance.

The existing Lost Cities-specific geometry generator and all its active world
policies remain unchanged. This is not a complete CityWorld replacement.
