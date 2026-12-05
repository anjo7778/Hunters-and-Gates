# Independent final Ferry candidate tree peer

Status: CLEAR within static source-tree scope.

Candidate: b0c9d0e12c1b2c04067f71e6339641b45fa64a17
Tree: b9c134684f265632614976753b855cc2eadacf4d
Sole ordered parent: d17238bbd54c6a75834b05249d135f6175f77d0e
Parent tree: 70f98a7b50db6543219a99447c195f5e8e400b89
Plan: 546d0dd9520ebcca04336529dfd142775f00b422

I independently fetched both complete recursive Git trees and both commits. All 7,506 parent and 7,507 candidate leaf tuples exactly match the plan. Re-encoding every directory from those actual leaf tuples reproduces all 941 parent and all 941 candidate directory hashes, including both roots. The candidate has exactly one parent, D172; D172 retains its original sole a6b42 parent.

Exactly 7,505 prior leaves are preserved. The only replacement is RenderedModernTransitJourneys.java from b8d399dc173ea37414ffce3f4c9c44796b6d6e2a to independently reviewed 80ffc0f45a90187ec178e5febd05187f184dc074. The only addition is .github/workflows/phase6-ferry-fresh-opening.yml at independently reviewed 45a413b108ce26512711380a5230b3a7716e48f5. No leaves are removed. All 21 existing workflow leaves and all 2,654 addon/src/main/ leaves remain byte-identical to D172. This count is the actual path-prefix inventory, not a redefinition of an older qualification inventory.

Source semantics remain bound to independent source peer a4fea189e92a3bde0f52905cdfc492288a75abcf and complete-workflow peer f102fe82ecf46588f54866f780500bd555211402. The new wrapper is for diagnostic/phase6-ferry-fresh-opening-20261205, and preserves the full original nine-step Ferry job and its existing observation opt-in.

No native/JVM run, original-log or artifact request, ref mutation, or launch occurred in this review. This receipt does not claim runtime efficacy or Ferry acceptance.
