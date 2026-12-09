# Exact executed source history

`execution-sources.bundle` retains the local executed commits through
`873b462c92112775f69389ed7e5d1cd66af5e5b1`, including the ordinary build at
`fc4e9d9`, refused attempts, and the corrected native source. Its prerequisite
is the already published `911e029f5ec877eacf4a6e351077e6baa38b5f96` commit.
This bundle does not include the later documentation/evidence-only commit.

Authenticated GitHub API publication assigns its own commit identity. Exact
file-tree equality establishes the published checkpoint, while this bundle
keeps the original execution identities available for independent reproduction.
The prepared bundle passed native `git bundle verify`; its digest and execution
tree are recorded in `source.json`.

From a repository clone containing the prerequisite commit, inspect/import it:

```bash
git bundle verify docs/verification/regional-execution-source-873b462/execution-sources.bundle
git fetch docs/verification/regional-execution-source-873b462/execution-sources.bundle HEAD
```

Fetching imports objects and updates FETCH_HEAD; it does not change checked-out
files. Use the original recorded source IDs when examining execution manifests.
