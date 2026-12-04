# Canonical rendered client and original forge sequence pass

[Rendered-client job 145391371806](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47433144412/job/145391371806) passed its canonical full fixture and unchanged strict current-source verifier. The published head is `333af9fc5f147b9323441d98324437d46d007d69`; the actual PR merge/test source is `18ef0c2ec97684a781ada79dbd55576b0a28218c`. Both have tree `118f56778dcdcac7e4f563658ba87e66811acabf`.

The original result reports 5,785 completed checks and 675 recorded screenshots. The hosted strict verifier reports current evidence for 322 abilities and every required firing beam, native NPC cast, settings and reconnect. Root independently ran the unchanged full verifier against all 675 recorded frames with the exact merge source, exit 0, and viewed the three untouched forge frames. The original hosted verifier excerpt and `root-client-verifier.log` are retained. This pass precedes the later acquisition-region-ticket and fuel-phase corrections and does not attest those edits, coastal completion or overall source acceptance.

## One original native strike

The raised, impact and recovery frames share strike UUID `633eb786-88b7-46a8-a49e-687abc59ca73`, actor UUID `205b09cf-9a8e-460b-85d8-66942b304cc2`, the native humanoid right-arm attachment and anvil `(0, 81, 4)`. The original iron sword was retained and the fixture cleaned up normally. Only one strike attempt was needed.

| Phase | Native age | World frame | Render frame | Angle | Readback duration |
| --- | ---: | ---: | ---: | ---: | ---: |
| Raised | 0 | 22841 | 23065 | -34.712433 | 3.575855 ms |
| Impact | 4 | 22847 | 23071 | 44.545017 | 3.402679 ms |
| Recovery | 7 | 22852 | 23076 | 2.5956192 | 3.352565 ms |

The sequence completed in 646.046751 ms, with three staged images, zero rejected or retired strikes and the original 120-second step limit. Readbacks started at 192.716992, 393.661308 and 563.429128 ms. Generic frame-gate diagnostics considered 7/6/5 frames respectively; their transient readiness rejections are preserved in the receipt. Those generic counters are distinct from the sequence's zero rejected strikes.

The actual PNGs show the hammer raised beside the same humanoid, lowered onto the anvil with impact particles, then lifted in recovery. They establish the controlled native visual sequence. Autonomous production and paid-custody behavior require their separate native gates.

## Preservation

Artifact `15893802793` is 114,780,086 bytes; its SHA-256 is `0af15044d577e1a95e2d5cfba6fbd643d2a4515ff2d4ae264c0f8e674f70e114`, verified against GitHub. All 675 result-recorded PNG hashes were checked against the original ZIP before the derived extraction was reclaimed. The complete ZIP preserves all 719 PNG members. This bundle keeps only the three original forge PNGs, exact original result and diagnostic log losslessly gzipped, verifier outputs, source/pose/timing receipts and artifact metadata. No image was edited or synthesized.
