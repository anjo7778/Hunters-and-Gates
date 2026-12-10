# Native Alpha configuration expansion fixtures

These two text files are original native outputs from the rendered client at
source `35bcdab272079bbc048684c6d9579a4ca6225b53`, run
`54942f68-f370-41ce-802d-6dd7efb20f78`. Their exact sizes and SHA-256 hashes
also match `retained_world.runtime_config_identity` in the independently
retained installed candidate check at source
`90093053751e85acca14901397538c73060998e0`, after its second native dedicated
JVM saved and stopped.

| Native file | Original override bytes | Expanded bytes | Expanded SHA-256 |
| --- | ---: | ---: | --- |
| huntersgates-release.toml | 114 | 247 | `440e242f41be760663074ed9dae94bc73ec552ad533813dc6e58586bf4af63a3` |
| waystones-common.toml | 247 | 6361 | `c32c2a93a25ef81d5b9f5d1b5fe0c88f2fab821e909ee74b93a24307a0b98181` |

Only these public configuration bytes are retained here, with no world,
account, player, launcher or runtime cache. The unit test uses explicitly
synthetic dependency archives to exercise managed file transactions. It does
not qualify gameplay, Windows operation, publication or Studio activation.

The production definition remains pinned to its original compact defaults.
Matching these Linux snapshot hashes is not required of a running instance:
native comments, added defaults and line endings may vary. Every reviewed
typed policy value and the independent transaction backup hashes still must
match their contracts.
