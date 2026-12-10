# Original schema 10/11 fixtures

These payloads were generated and decoded with the unchanged schema-11 model
classes from the monster integration parent `35f83666a45b0ee017cb95e21e2e9edfb0d0e443`
(the same codec bytes incorporated into `05f2889e48a8b319fc77d410a6be73fa1e0d39a7`).
They are not schema-12 output with an old header.

All three fixtures retain the same real generated outbound scout mission,
departed on ecology day 73 and due on day 74. `metadata.json` records their
identities and original observation time. The schema-10 variants contain exactly
one of the two historically divergent terminal ledgers; schema 11 contains both.

| Payload | Bytes | SHA-256 |
| --- | ---: | --- |
| schema10-objectives.bin | 789 | 813821775f0caa7454902f1ba117dab43a4938629a1deb36c33b8386a103cff9 |
| schema10-intelligence.bin | 790 | 924a962d978f80f85d7c0bd5078a2e3c10cb0fdbb58af9756706925f7c1269b0 |
| schema11-both.bin | 941 | 864136625ec28672d786bdf6a0c03d33ddfbca571a05666bd534af0c6cf36cb5 |
