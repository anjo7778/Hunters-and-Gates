# Managed Alpha configuration after native startup

Native startup expands the compact Alpha release and Waystones TOML files.
The installed candidate check at source
`90093053751e85acca14901397538c73060998e0` retained final post-reopen identities
of 247 and 6361 bytes, from original overrides of 114 and 247 bytes. The actual
rendered outputs at source `35bcdab272079bbc048684c6d9579a4ca6225b53` have those
same hashes; original copies and their provenance are retained in
`tests/fixtures/alpha1_native_config_expansion`.

`packlib` therefore handles exactly these two files as native policy files,
separate from its four existing mutable loader defaults. This permission
requires their original reviewed override hashes, Minecraft 1.21.1,
NeoForge 21.1.259, and the exact managed Waystones 21.1.48 and Balm 21.0.68
archive names and SHA-256 identities. Changed or incomplete recognized Alpha
policy/provider receipts cannot authorize a different configuration. Other
configuration files retain their existing byte checks.

The native TOML may contain added defaults, comments or platform-specific line
endings. Parsing must remain unambiguous, bounded and valid UTF-8, and every
reviewed value below must retain both its value and type:

| File | Required setting | Value |
| --- | --- | --- |
| huntersgates-release.toml | profile | `"alpha1-awakening-v1"` |
| waystones-common.toml | general.defaultVisibility | `"ACTIVATION"` |
| waystones-common.toml | teleports.enableCosts | `false` |
| waystones-common.toml | teleports.transportPets | `"DISABLED"` |
| waystones-common.toml | teleports.transportLeashed | `"DISABLED"` |
| waystones-common.toml | inventoryButton.inventoryButton | `"NONE"` |
| waystones-common.toml | worldGen.wildWaystonesDimensionAllowList | `["minecraft:overworld"]` |

Verification and synchronization reject a changed or missing setting,
incorrect type, duplicate assignment or malformed file. A same-policy upgrade
preserves an already validated native expansion. A missing managed file still
fails verification; ordinary synchronization may restore its original safe
default. Removing a policy file remains an ordinary owned update with a
retained before-image, not an exemption from ownership checks.

Rollback and interrupted-transaction recovery authenticate the original
before-image hashes independently of the shipped default hashes, then recheck
the policy before writing any restore files. A changed backup is rejected even
if its policy values still appear safe. An unsafe policy is also rejected when
someone rewrites a backup's matching hash. Old journals without independent
before-image hashes do not gain permission to restore expanded policy files.
No save or neighboring instance is part of these configuration transactions.

This is installer compatibility groundwork. It changes no published artifact,
active manifest, source profile selection, release acceptance or Studio
activation. The managed-delivery tests exercise synthetic installer archives
and genuine configuration snapshots; they do not replace actual packaged
Windows launch, gameplay or restart qualification.
