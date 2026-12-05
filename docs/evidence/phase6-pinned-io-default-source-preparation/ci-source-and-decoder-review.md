# Independent default-output I/O correction and narrow decoder peer

CLEAR within static adaptation scope; actual source materialization remains unproved.

Frozen producer b1e482ec5c6bded9c36d428b1fb5d021356fe64b, workflow d7f0aa955cff83111ecb2ef7a138545c7de0cfe2, ready-false spec bb587102b39908d6a51b48300af45eddf918a360 and paired decoder f8f34e73b462ae0c22df5e5101201f2d377f444a were independently fetched and rehashed. Their baselines are 6d3e201b6c59dd141047a47525228288115194ec / 05bd75a4caecca844960f3425ce82340753d9953 / 1afce68ab6bba9e4eaf4c75d4052ea4ffb97c83f / d715c89627b60b4e6d380bc906836080c3f60518.

I independently read the complete saved 3,772-byte process log c61b2cdd815f782d2cc43c6a05a0ba1b2a6b1f98 and inspection eef6fd902d66d3bd3f9423e8bdcb11343f9b236e. The actual failure is a duplicate gameSourcesWithNeoForge key, with both the explicit build/pinned-sources/sourcesWithNeoForge.zip path and the existing build/moddev/artifacts/neoforge-21.1.259-sources.jar path printed in the exception. The process failed with return code 1 and recovered no source files. This supports removing the duplicate declaration; it does not establish that the future default output has the required historical bytes.

All four complete indexed forward/reverse reconstructions in 4206142946e914b51021ace88367fa73c87f0fd4 pass, as do both directions of every unified hunk in 95feebc961724c68118acbe15c4fed3ca2847969. Producer/workflow/spec/decoder contain respectively 2/6/3/4 indexed spans and 1/3/3/2 unified hunks.

The mini-project build changes only by deleting the exact 126-byte additionalMinecraftArtifacts declaration. Its new 240-byte body independently hashes to d8fa2f2689fd059706fe79143d664990a981097a. Gradle, ModDev, NeoForge, JDK, repository setup and the isolated createMinecraftArtifacts command remain identical. The spec and producer now demand the exact default path printed by the failure. The producer adds the corresponding one-level ancestor to its existing no-symlink tuple. Its containment check and subsequent bounded copy remain exact.

All thirteen other complete top-level Python blocks, including NoRedirect, are byte-identical. In particular the whole safe-ZIP/member hashing function, portable writer, source checks, mini-project creation and main flow are unchanged. The full embedded Python matches the standalone producer, the workflow spec matches the standalone spec, and the decoder's complete pending spec matches both.

The mandatory 9,400,903-byte / SHA256 cc2300ea4d01485f6cbb0de30a71274a7804477c4cd6470543450ea2a7dd83f3 archive check is unchanged. All eight source pins, twenty selected members, ten historical member pins, ZIP/CRC/hash/readback limits, four-MiB portable limit, full retained process-log transport, ninety-day custody, process timeout and bounded abnormal cleanup remain unchanged. The retained archive still uses inputs/sourcesWithNeoForge.zip; changing the generated source path does not relax content identity.

Decoder review is deliberately narrow: only producer/workflow provenance text, the factory label, exact pending spec literal and its final identity change. Reversal restores every other decoder logic byte to the previously reviewed d715 decoder, including raw binary log handling, frame ordering, omissions, bounds and source validation. No decoder factory or accepted log was executed here.

Ready remains false. Intended helper sole parent is d285f20293a1d60d08a8604749ab5467f4c59d6c, branch diagnostic/phase6-pinned-io-default-source-20261205, workflow .github/workflows/phase6-pinned-io-default-source.yml. Actual filled-spec/full-tree/ref review remains separate. No source/API materialization, native gameplay, original endpoint request, or ref action occurred.
