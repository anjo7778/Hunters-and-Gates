# Combined-source coastal ferry acceptance

[Powers run 47162755180](https://github.com/anjo7778/Hunters-and-Gates/actions/runs/47162755180), job **144454494211**, passed the actual coastal ferry journey and strict CLI. The executed source was `f9182fa891d68eddec50366dff4e50169483ae5e`, whose tree `8d513c2ae5ea43ff0ee097f210125e3af34fdb73` exactly matches candidate `2978b98cfd25ae67502e6a6187fcdcc910671f3a`.

The original run records **179 checks, nine original 1280×720 frames, and two paid journeys** in the naturally generated seed-70 world with eight countries, country size 4096 and three regional sites per country. Each direction cost two gold, preserving the wallet sequence **1,000,000 → 999,998 → 999,996**. The original native two-level wooden boats carried the passenger between the surveyed island estate and port, with actual open-door boarding and native destination-platform alighting. The recorded route-preload requests remained zero.

## Runtime proof and images

The return-ferry pause lasted **24,002 ms** while **441 world frames** rendered. Server tick 5105 and native time 1796319885285 remained unchanged through the pause, as did the original server vessel/passenger positions. The bounded original observations are retained inside `originals/result.json` at `journeys.return_ferry_journey.legs[0].native_clock_pause_probe`.

The same saved world then closed and reopened normally. Both original arrived tickets, wallet, frozen geography and four native fleet identities remained intact, with zero duplicate tickets or terrain resampling. Reopen recorded 69 game ticks and 3,450 native milliseconds. These checks and the pause are **runtime receipts; there is no dedicated pause or reopen still**.

The native systems reviewer inspected all nine originals: creation, both paid ticket screens, and boarded/moving/arrival frames for each direction. Their SHA256s are bound by the unchanged result and the bundle manifest. The visual review is attributed in `verification/review.json`; the PNGs preserve their original bytes.

## Measured endpoint preparation

Cold endpoint preparation took **186.0999928 seconds** under the unchanged 240-second bound, leaving **53.9000072 seconds** in this run. Warm return preparation took 2.2990081 seconds. The bounded, exact job-log excerpt retains the original timestamps and all 48 native FULL-request observations; each recorded zero native tick advancement within the synchronous call. These measurements apply to this exact source and recorded run, without a universal performance or headroom claim.

## Provenance and strict replay

Original artifact **15754389416** was 3,073,411 bytes, SHA256 `8304bdae03eb2556ac4901141182d3eb4c9dede9c61382015e100b5e9957590f`. All ten required archive members—result plus nine PNGs—were compared byte for byte. Ticket transactions, frozen native timetable inputs, pause samples and reopen receipts remain embedded in that exact result.

The strict verifier was independently rerun with `--require-clock-pause`. From the exact source checkout, use:

```sh
python tools/verify_modern_ferry.py \
  --evidence /path/to/phase6-ferry-f9182fa8/originals \
  --expected-source f9182fa891d68eddec50366dff4e50169483ae5e \
  --expected-seed 70 --countries 8 --country-size 4096 --regionals 3 \
  --require-clock-pause
```

`verification/source-binding.json` binds 36 selected verifier, workflow/config, native ticket and clock source files to the executed Git tree. `verification/strict-cli.json` records the replay result. These are derived reports, separated from original inputs. `manifest.json` records every retained file's bytes, SHA256, Git blob and provenance; the short log excerpt additionally records its source-log hash and exact line numbers.

This bundle qualifies the ferry component on this source only. Complete final-source release gates and full rail journeys remain separate. Earlier ferry history, full ZIPs and full logs are not duplicated.
