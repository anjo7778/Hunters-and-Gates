# Equipment production archive contract

The Alpha.3 visual port uses new first-party armor classes and a dedicated
client mixin configuration. Main's existing release validator enumerates
permitted archive entries, so the new config would otherwise fail packaging.

Only the exact reviewed equipment config is added to the allowlist. If any
equipment bridge class, configuration or metadata registration is present,
require all seven production bridge classes, exactly one registration,
and the exact two client-only mixins with the original configuration.
Existing pre-equipment releases remain valid. Unknown config, vendor classes,
test classes, embedded dependencies and changed versions remain rejected.
Tests exercise missing classes, missing/duplicate registration, altered
client mixins and unexpected fields.

This branch is based on 1bc8c904, the Alpha.3 visual port. It adds a
read-only archive contract workflow that compiles the actual current addon,
runs unit tests and verifies the production archive and asset library.
Only a hash/size/contract receipt is uploaded. There is no JAR publication,
version bump, managed pin, profile installation or release permission.
A future release must use a fresh approved version and exact current main
tree after all native equipment, shader and gameplay gates pass.
