"""Publish only an explicitly approved, exact native-verified visual prerelease.

This is intentionally separate from the managed pack pin and addon release.
Never overwrite a published version or modify a player profile.
"""
from __future__ import annotations
import argparse
import json
import os
from pathlib import Path
import re
import urllib.parse

import packlib
from prepare_visual_release import prepare, index_packs
from publish_power_release import GitHub, ReleaseError, REPOSITORY, digest

RECEIPT="resource-pack-pins.json"
CHECKSUMS="SHA256SUMS"


def require_context(env,source):
    if (env.get("GITHUB_ACTIONS")!="true"
            or env.get("GITHUB_EVENT_NAME")!="workflow_dispatch"
            or env.get("GITHUB_REPOSITORY")!=REPOSITORY
            or env.get("GITHUB_REF")!="refs/heads/development/visual-delivery"
            or env.get("HG_VISUAL_PUBLISH_APPROVED")!="true"
            or env.get("GITHUB_SHA")!=source
            or not re.fullmatch(r"[a-f0-9]{40}",source)):
        raise ReleaseError("Visual publication requires explicit approval on the fixed delivery branch.")


def verify_candidate(bundle,evidence,version,source):
    bundle=Path(bundle)
    # Recompute the native receipt and every pack digest in the publishing
    # job, independently of the unprivileged preparation job.
    original=json.loads((bundle/RECEIPT).read_text(encoding="utf-8"))
    scratch=bundle/".reverified-visual-pins.json"
    if scratch.exists() or scratch.is_symlink():
        raise ReleaseError("Unexpected existing verification scratch file.")
    try:
        current=prepare(bundle,evidence,version,source,scratch)
        if current!=original:
            raise ReleaseError("Prepared release pins differ from verified source and exact assets.")
    finally:
        scratch.unlink(missing_ok=True)
    assets={p["filename"]:(bundle/p["filename"]).read_bytes() for p in current["resource_packs"]}
    for pin in current["resource_packs"]:
        packlib.inspect_visual_zip(assets[pin["filename"]],pin)
    assets[RECEIPT]=(bundle/RECEIPT).read_bytes()
    assets[index_packs.INDEX_NAME]=(bundle/index_packs.INDEX_NAME).read_bytes()
    assets[CHECKSUMS]="".join(f"{digest(data)}  {name}\n"
                            for name,data in sorted(assets.items())).encode("ascii")
    return current,assets


def release_body(record):
    return (f"Hunters & Gates optional visual resource packs for Minecraft 1.21.1.\n\n"
            f"Native-verified source: `{record['source_sha']}`.\n\n"
            "Includes original artwork and optional compatibility overrides; no third-party JARs, "
            "donor textures, shader packs, or executable installer. All nine packs are disabled by "
            "default. The verified native baseline checks actual resource reload and restoration. "
            "Shader-active compatibility, equipment/provider integration and physical performance "
            "are separate milestones. This release does not change the managed pack or Studio.\n\n"
            "Exact ZIP hashes and versioned URLs are in resource-pack-pins.json and SHA256SUMS.")


def publish_verified(client,record,assets):
    # Called only after require_context and verify_candidate; repeat the
    # identity/asset validation before the first privileged mutation.
    pins=packlib.visual_pins({"schema":3,"resource_packs":record["resource_packs"]})
    if set(p["filename"] for p in pins)!=set(packlib.VISUAL_PACKS):
        raise ReleaseError("Publication requires the complete nine-pack inventory.")
    tag=record["release_tag"]
    if (record.get("schema")!=1 or record.get("minimum_studio")!="0.5.2"
            or not re.fullmatch(r"[a-f0-9]{40}",record["source_sha"])
            or any(p["tag"]!=tag for p in pins)):
        raise ReleaseError("Inconsistent visual release identity.")
    expected={p["filename"] for p in pins}|{RECEIPT,index_packs.INDEX_NAME,CHECKSUMS}
    if set(assets)!=expected:
        raise ReleaseError("Unexpected visual release asset inventory.")
    for p in pins:
        packlib.inspect_visual_zip(assets[p["filename"]],p)
    if json.loads(assets[RECEIPT])!=record:
        raise ReleaseError("Visual pin receipt does not match the release.")
    sums="".join(f"{digest(data)}  {name}\n"
                 for name,data in sorted(assets.items()) if name!=CHECKSUMS).encode("ascii")
    if assets[CHECKSUMS]!=sums:
        raise ReleaseError("Visual release checksum manifest differs.")
    base="/repos/"+REPOSITORY
    release=client.request("GET",base+"/releases/tags/"+tag,missing=True)
    if release is None:
        for page in range(1,101):
            rows=client.request("GET",base+f"/releases?per_page=100&page={page}")
            release=next((r for r in rows if r.get("tag_name")==tag),None)
            if release is not None or len(rows)<100:break
        else:raise ReleaseError("Bounded release history exceeded.")
    body=release_body(record)
    if release is not None and (release.get("draft") is not True
            or release.get("prerelease") is not True
            or release.get("target_commitish")!=record["source_sha"]
            or release.get("body")!=body):
        raise ReleaseError("Existing visual release/draft differs; published versions are immutable.")
    ref=client.request("GET",base+"/git/ref/tags/"+tag,missing=True)
    if ref is not None and (ref.get("object",{}).get("type")!="commit"
            or ref.get("object",{}).get("sha")!=record["source_sha"]):
        raise ReleaseError("Existing tag points to different source.")
    if ref is None:
        client.request("POST",base+"/git/refs",payload={"ref":"refs/tags/"+tag,"sha":record["source_sha"]})
    if release is None:
        release=client.request("POST",base+"/releases",payload={"tag_name":tag,
            "target_commitish":record["source_sha"],"name":"Hunters & Gates visuals "+pins[0]["version"],
            "body":body,"draft":True,"prerelease":True,"make_latest":"false"})
    release_id=release.get("id")
    if type(release_id) is not int or release_id<=0:raise ReleaseError("Invalid visual draft ID.")
    endpoint=base+f"/releases/{release_id}/assets"
    existing=client.request("GET",endpoint+"?per_page=100")
    names=[a.get("name") for a in existing]
    if len(names)!=len(set(names)) or set(names)-expected:
        raise ReleaseError("Unexpected assets in existing draft; nothing will be overwritten.")
    by_name={a["name"]:a for a in existing}
    for name,data in sorted(assets.items()):
        asset=by_name.get(name)
        if asset is None:
            asset=client.request("POST",endpoint+"?name="+urllib.parse.quote(name,safe=""),
                                 data=data,upload=True)
        if (asset.get("name")!=name or asset.get("state")!="uploaded" or asset.get("size")!=len(data)
                or asset.get("digest")!="sha256:"+digest(data)):
            raise ReleaseError("Visual draft asset digest/size verification failed; left unpublished.")
    # Re-read the complete server asset inventory before promoting the draft.
    confirmed=client.request("GET",endpoint+"?per_page=100")
    if len(confirmed)!=len(assets) or {a.get("name") for a in confirmed}!=expected:
        raise ReleaseError("Visual draft is missing assets; left unpublished.")
    for a in confirmed:
        data=assets[a["name"]]
        if (a.get("state")!="uploaded" or a.get("size")!=len(data)
                or a.get("digest")!="sha256:"+digest(data)):
            raise ReleaseError("Uploaded visual asset failed final verification.")
    published=client.request("PATCH",base+f"/releases/{release_id}",
        payload={"draft":False,"prerelease":True,"make_latest":"false"})
    if published.get("draft") is not False or published.get("prerelease") is not True or published.get("tag_name")!=tag:
        raise ReleaseError("Unexpected visual publication result.")
    return {"resource_packs":pins,"release_tag":tag,"source_sha":record["source_sha"],
            "managed_pack_modified":False,"default_enabled":False}


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--bundle",type=Path,required=True)
    parser.add_argument("--evidence",type=Path,required=True)
    parser.add_argument("--version",required=True)
    parser.add_argument("--source",required=True)
    args=parser.parse_args()
    require_context(dict(os.environ),args.source)
    record,assets=verify_candidate(args.bundle,args.evidence,args.version,args.source)
    result=publish_verified(GitHub(os.environ.get("GH_TOKEN","")),record,assets)
    print(json.dumps(result,indent=2))
    if summary:=os.environ.get("GITHUB_STEP_SUMMARY"):
        with open(summary,"a",encoding="utf-8") as stream:
            stream.write("### Published optional visual packs (no managed activation)\n\n")
            stream.write("```json\n"+json.dumps(result,indent=2)+"\n```\n")
