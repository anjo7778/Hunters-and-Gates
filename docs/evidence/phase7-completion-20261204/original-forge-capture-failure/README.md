# Original rendered forge impact-capture failure

The [rendered-client job 145331344630](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47415885324/job/145331344630) failed on published head `bc1e157a9327c97eef1dd521f00c843641f3f33e`, testing merge `57bed37be591f5225d4d9ea7cec99818d047a400`. Both have tree `8e9f47892725e94642ad793888520031993d95a1`.

The canonical full client result records `status=failed` at the **wait-step label** `phase7_forge_impact screenshot saved`. That label does not mean an impact image was saved. The actual error is:

> java.lang.IllegalStateException: Timed out: phase7_forge_impact screenshot saved; screen=none

The native client raised this timeout at `21:21:30.699 UTC`, approximately 120 seconds after the impact-capture wait began. The strict current-source verifier subsequently rejected the failed result. This is an actual capture-step failure, not merely a stale source identifier.

## Exact recorded observations

The original `phase7_forge_raised.png` exists and matches its recorded SHA-256. Its visual receipt reports native humanoid/right-arm attachment, anvil `(0, 81, 4)`, `mesh_submitted=true`, `original_held_item_retained=true`, age 0, partial tick `0.5150913`, and angle `-31.361874`. The actor and hammer identities are retained in the original result and compact receipt.

The raised capture succeeded after seven considered frames, with three `WORLD_SETTLING` and three `SOURCE_NOT_DRAWN` first rejections. The impact capture considered 3,588 frames, rejected all of them as `SOURCE_NOT_DRAWN`, and remained `captured=false`. Its 20,000-frame observation cap was not saturated. `phase7_forge_visual` remained empty, and no impact PNG exists in either the original result's screenshot map or the original artifact.

`SOURCE_NOT_DRAWN` is a generic capture rejection. The successful raised capture also reports zero generic `source_draw_frames` and `source_visible_frames`, so those counters alone do not prove that the forge mesh was never submitted. These observations identify the missing accepted impact frame; they do not establish which later native pose, actor lifecycle, or capture predicate caused its absence.

## Preserved originals

`original-result.json.gz` and `original-diagnostic-latest.log.txt.gz` losslessly preserve the exact original artifact members. `phase7_forge_raised.png` is the untouched original image, with its result hash verified. `receipt.json` preserves the exact failure, raised visual receipt, capture-rejection counts, original-file hashes, and the absence of an impact frame. `artifact-metadata.json` identifies artifact `15892635188` and its verified ZIP SHA-256. The complete original 101.7 MB artifact remains preserved separately; this compact bundle does not duplicate its other 611 PNGs.

This is preserved failed-capture evidence, not rendered impact acceptance, a passing full-client result, or a corrected-fixture replay.
