# Preserve complete transferable backup evidence

Source8042d2fa97b8ca0ad751deca1a2d44e5dcc6d8ca's installed-world
activation fix compiled against the pinned full-pack runtime; both targeted
policy tests passed. Broad/heavy acceptance remains CI-first and pending.

The original Windows legacy migration job148917459250 at92b618058 passed
three native processes. Its retained artifact16372540607 (1,875,825bytes,
SHA2562e2113458ea0548ba69685ae1d8c8c571484c4ae3346d409941c47099d080a9e)
was downloaded and checked against GitHub's digest. Its independent gate failed
because GitHub's directory artifact transfer omitted empty directories. Original
and final world file inventories had NO missing/extra/changed files. The original
ZIP, extracted tree, complete logs and failed verification remain unchanged.
This is a transfer limitation, not a newly observed native migration failure.
The unrelated legacy lane's source/gates were not changed.

Our older progression artifact16372286302 likewise fails the new complete-backup
gate. Its previously passed three-process/eight-checkpoint assertions remain
recorded at their exact scope; they are not full transferable-backup acceptance.

The progression lane now snapshots immediately-adopted policy bytes, independently
verifies complete backup files/directories/manifest, exact original player files,
typed metadata-only policy changes, and final native player files/world clock.
A bounded ZIP with explicit directory entries preserves all original evidence
through artifact transfer. Exact uploaded ZIP bytes and source stability are
verified; unsafe/linked/colliding paths and overwrites are refused. Readable
reports are still uploaded. No missing old evidence was reconstructed.

Thirteen focused backup/journey controls pass, followed by48 focused backup,
journey and integration controls. These include real temporary filesystem/NBT
backup tampering and a full archive/extract inventory round trip. They do not
substitute for native gameplay. All37 original/current integration leaves remain
required; the two new archive steps bring critical required steps from151to153.
The corrected exact-source full CI and native artifact round trip remain required.
No main merge, release, production save or copyrighted audio was touched.
