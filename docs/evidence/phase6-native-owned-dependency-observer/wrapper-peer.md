{
  "schema": 1,
  "kind": "independent_modern_owned_dependency_wrapper_review",
  "verdict": "CLEAR for exact header-only wrapper adaptation",
  "reviewer": "merge_client_acceptance",
  "baseline": {
    "size_bytes": 7546,
    "sha256": "c866951bcffb10d319ddf3964e6f053f44678186f04d54922358d224548aa836",
    "git_blob": "b4ebbb4fcbd658996ecc7475de16a2426f205538"
  },
  "candidate": {
    "size_bytes": 7549,
    "sha256": "086c755ff5767eefc2d5b310c15e8b9a9055b34ef4cd6fbf64a2f6311eabb0d4",
    "git_blob": "d606262bfb9b1c91e249c0d800a72b11dd1ae3f7"
  },
  "complete_jobs": {
    "size_bytes": 7257,
    "sha256": "2f504c6ea2c2ded35781c0afce311f9cb61d96d2c58bce45d5181402a68043ee",
    "git_blob": "6b800ac282df75c0c1107a619b84a821da42ec89"
  },
  "checker": {
    "size_bytes": 2964,
    "sha256": "1541342d37d96152d80d77c642e49a983b18e7d40ef56576ad75a277f931d6d7",
    "git_blob": "8bb1dad23b7f0bc1e48327fa9d359c3bc329ce56"
  },
  "proof": {
    "size_bytes": 3830,
    "sha256": "573a6e563d19e788527dedc44d9a891fff06c253c28a3eb86a05c03c66322f5c",
    "git_blob": "41fe558839db9e6a3a07bca40f787b9bede81c60"
  },
  "derivation": {
    "size_bytes": 22855,
    "sha256": "9daf4661a7c50f8b55c7a8c7bb8b9bfc39631657b524258b827063651bb0d88b",
    "git_blob": "daca81c693b2ba67f9b8a533459b7fe67b11dc75"
  },
  "workflow_patch": {
    "size_bytes": 675,
    "sha256": "977dfa73585008dcadfb0da9136b3fc44d68858983da62644c5116678577240d",
    "git_blob": "683992ea39063ad04fae2ce31f29ba6a2b0f83cc"
  },
  "findings": [
    "Three name/branch/concurrency substitutions only; complete whole-file indexed and one-hunk unified reconstructions pass both directions.",
    "Entire7,257-byte jobs: suffix including all ten steps and both runtime nativeAsyncReadinessObservation options is byte-identical. All original commands, compile/profile switching, negative source/holder checks, bounds, collector, pins and retention are inherited unchanged by full suffix equality.",
    "The additive workflow path is .github/workflows/phase6-native-owned-dependency-observation.yml on proposed branch diagnostic/phase6-native-owned-dependency-observation-20261205. The reviewed parent intention is exact D216; this review does not authenticate a future candidate tree.",
    "No source/observer semantics, pending contract fill, installed ABI, runtime acceptance or launch is cleared by this wrapper-only review. No original endpoint, artifact, runtime or ref action was performed."
  ]
}
