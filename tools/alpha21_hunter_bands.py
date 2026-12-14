"""Aggregate native Hunter observations from a digest-pinned development artifact.

Offline calibration only. No individual profiles, equipment, IDs or names are emitted.
The current Java classifier supplies the bands. Use the saved power field without adding any other value.
"""
import argparse
import collections
import gzip
import hashlib
import io
import json
import os
from pathlib import Path
import subprocess
import tempfile
import zipfile

from verify_native_parking_commission import decode_nbt, tag

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "addon/src/main/java/com/huntersandgates/assessment/ComparativePower.java"
DRIVER = """
import com.huntersandgates.assessment.ComparativePower;
import java.io.*;
public final class Sample {
    public static void main(String[] args) throws IOException {
        var in = new BufferedReader(new InputStreamReader(System.in));
        for (String line; (line = in.readLine()) != null;) {
            long power = Long.parseLong(line);
            var measured = ComparativePower.of(power);
            if (power == 0 && measured.state() == ComparativePower.State.ZERO) {
                System.out.println("ZERO");
                continue;
            }
            if (measured.state() != ComparativePower.State.POINT || measured.possibleBands().size() != 1
                    || measured.minimum().orElseThrow() != power || measured.maximum().orElseThrow() != power)
                throw new IllegalStateException("Expected an exact positive native observation");
            System.out.println(measured.possibleBands().iterator().next().name());
        }
    }
}
"""


def classify(values):
    keys = sorted(set(values))
    with tempfile.TemporaryDirectory() as tmp:
        java = Path(tmp) / "Sample.java"
        java.write_text(DRIVER, encoding="utf8")
        home = Path(os.environ["JAVA_HOME"]) / "bin"
        subprocess.run([home/"javac", "-proc:none", "--release", "21", "-d", tmp, SOURCE, java],
                       check=True, timeout=45)
        result = subprocess.run([home/"java", "-Xmx96m", "-cp", tmp, "Sample"],
                                input="".join(str(n)+"\n" for n in keys), text=True,
                                stdout=subprocess.PIPE, check=True, timeout=45)
        return dict(zip(keys, result.stdout.splitlines(), strict=True))


def summarize(records, classifier=classify):
    seen = set()
    groups = collections.defaultdict(list)
    skipped = 0
    if not 0 < len(records) <= 100_000:
        raise ValueError("Unsupported profile count")
    for item in records:
        if item.kind != 10:
            raise ValueError("Non-compound profile")
        row = item.value
        uid = tuple(tag(row, "hunterId", 11))
        if len(uid) != 4 or not any(uid) or uid in seen:
            raise ValueError("Duplicate or invalid profile")
        seen.add(uid)
        if tag(row, "status", 8) != "ACTIVE":
            skipped += 1
            continue
        rank = tag(row, "rank", 8)
        if rank not in ("E","D","C","B","A","S","SS","SSS","EX","X"):
            raise ValueError("Unrecognized licence")
        point = tag(row, "power", 4)
        level = tag(row, "level", 3)
        raids = tag(row, "raids", 4)
        if min(point, level, raids) < 0:
            raise ValueError("Invalid power, level or raids")
        groups[rank].append((point, level, raids))
    if not groups:
        raise ValueError("No active Hunters")
    bands = classifier([row[0] for group in groups.values() for row in group])
    ranks = {}
    for rank, group in groups.items():
        powers, levels, raids = zip(*group)
        histogram = collections.Counter(bands[x] for x in powers)
        ranks[rank] = dict(count=len(group), min_power=min(powers), max_power=max(powers),
                           level_range=[min(levels),max(levels)], recorded_raiders=sum(v > 0 for v in raids),
                           other_band=len(group)-histogram[rank], bands=dict(sorted(histogram.items())))
    return dict(active=len(seen)-skipped, excluded=skipped, ranks=ranks,
                combat_outcomes_verified=False, admission_authorized=False)


def measure(path, digest):
    with path.open("rb") as stream:
        if hashlib.file_digest(stream, "sha256").hexdigest() != digest:
            raise ValueError("Wrong original archive")
        with zipfile.ZipFile(stream) as archive:
            member, = [e for e in archive.infolist() if e.filename.endswith("/world/data/hunter_society.dat")]
            if member.file_size > 64*1024*1024:
                raise ValueError("Oversized checkpoint")
            with gzip.GzipFile(fileobj=io.BytesIO(archive.read(member))) as data:
                root = decode_nbt(data.read(64*1024*1024+1), 64*1024*1024, False)
    if tag(root, "DataVersion", 3) != 3955:
        raise ValueError("Unexpected Minecraft version")
    rows = tag(tag(root, "data", 10), "hunters", 9)
    return dict(archive_sha256=digest, classifier_sha256=hashlib.sha256(SOURCE.read_bytes()).hexdigest(),
                **summarize(rows))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("archive", type=Path)
    parser.add_argument("sha256")
    args = parser.parse_args()
    print(json.dumps(measure(args.archive, args.sha256), sort_keys=True))
