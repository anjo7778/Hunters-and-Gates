# Corrected CITY native diagnostic — original 27bbf4d5

Independent local review passed for original artifact **15805081699**, run **47253572949**, job **144775144069**, source `27bbf4d52f3482081e20ab9ba9ec24e554003828`. The complete original ZIP is 51,408 bytes with SHA256 `277a0cca3dabb9876f77c43f5dd0d977d5fa9fd3afbb37867f7a4fb3166ab1f8`; all five members were read, checked against their CRCs and hashed. The extracted files remain byte-identical to the ZIP.

The XML contains **1,052 passing testcase records**, 1,043 unique classname/name pairs, and zero failure/error/skipped records. The two repeated labels and their exact occurrence counts are disclosed in `review.json`; records were not silently deduplicated. The exact fuel testcase appears once.

Its complete retained pre-advance snapshot records `INSERTED`, `WORKSHOP_FUEL`, integer count **2**, native mana **320**, and test tick **25** (game/server tick 115056, receipt start 115031). This run exercised the manual settlement branch. The unchanged later held-count-one, codec reload, release and no-reburn assertions passed. The already-`SETTLED` skip branch was **not observed**, and the earlier failing release recorded no corresponding phase, so no earlier failure cause is claimed.

`originals/` contains the exact files produced by the existing collector, including its originally scrubbed stdout/context. UUIDs were already scrubbed, 19 overlong context lines were omitted during collection, and the context window is not complete raw stdout. The original retention accounting is preserved. This bundle is native CITY component evidence, not rendered or whole-release acceptance.

Recheck the retained original bytes with `python -B verify-original-city.py` from this folder. This independent reader changes no native state and launches no Java process. The exact fixture/source binding is recorded separately from the original runtime receipts.

