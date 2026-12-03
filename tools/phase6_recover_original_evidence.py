#!/usr/bin/env python3
"""Read and hash-check exact existing Actions originals; never changes runtime or repository refs."""
import argparse, base64, hashlib, io, json, os, pathlib, stat, urllib.error, urllib.parse, urllib.request, zipfile

class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None

def download(record):
    url = f"https://api.github.com/repos/anjo7778/Hunters-and-Gates/actions/artifacts/{record['id']}/zip"
    request = urllib.request.Request(url, headers={
        'Authorization': 'Bearer ' + os.environ['GH_TOKEN'],
        'Accept': 'application/vnd.github+json',
        'X-GitHub-Api-Version': '2022-11-28'})
    try:
        response = urllib.request.build_opener(NoRedirect()).open(request, timeout=60)
    except urllib.error.HTTPError as error:
        if error.code not in (301, 302, 303, 307, 308):
            raise RuntimeError(f"Artifact API returned HTTP {error.code} for {record['id']}") from None
        location = error.headers.get('Location', '')
        assert urllib.parse.urlparse(location).scheme == 'https', 'Non-HTTPS artifact redirect'
        # Only this first-party API request receives the repository read token.
        response = urllib.request.urlopen(location, timeout=60)
    with response:
        raw = response.read(record['bytes'] + 1)
    assert len(raw) == record['bytes'], (record['id'], 'archive byte count')
    assert hashlib.sha256(raw).hexdigest() == record['sha256'], (record['id'], 'archive SHA256')
    print('HG_RECOVERY_ARCHIVE ' + json.dumps(record, sort_keys=True), flush=True)
    return raw

def emit(data, metadata):
    blob = hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()
    encoded = base64.b64encode(data).decode('ascii')
    chunks = [encoded[i:i+8000] for i in range(0, len(encoded), 8000)]
    row = {**metadata, 'blob': blob, 'bytes': len(data),
           'sha256': hashlib.sha256(data).hexdigest(), 'chunks': len(chunks)}
    print('HG_RECOVERY_BLOB_BEGIN ' + json.dumps(row, sort_keys=True), flush=True)
    for number, chunk in enumerate(chunks):
        print('HG_RECOVERY_BLOB_CHUNK ' + json.dumps({'blob': blob, 'index': number, 'base64': chunk},
                                                  separators=(',', ':')), flush=True)
    print('HG_RECOVERY_BLOB_END ' + blob, flush=True)
    return blob

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--group', required=True, choices=('client', 'archives', 'transit'))
    args = parser.parse_args()
    manifest = json.loads(pathlib.Path('tools/phase6_evidence_recovery_manifest.json').read_text())
    expected = {}
    for row in manifest['expected']:
        expected.setdefault(row['blob'], []).append(row)
    already = set(manifest['already_uploaded'])
    emitted, found = set(), set()
    for record in manifest['artifacts']:
        if record['group'] != args.group:
            continue
        raw = download(record)
        with zipfile.ZipFile(io.BytesIO(raw)) as archive:
            members = archive.infolist()
            assert len(members) <= 20000, 'Unexpected archive member count'
            if record['id'] == 15749940469:
                print('HG_RECOVERY_RAIL_MEMBERS ' + json.dumps(
                    [{'name': i.filename, 'bytes': i.file_size} for i in members], sort_keys=True), flush=True)
            for entry in members:
                name = pathlib.PurePosixPath(entry.filename)
                if entry.is_dir() or entry.file_size > 8 * 1024 * 1024:
                    continue
                assert not name.is_absolute() and '..' not in name.parts, 'Unsafe member name'
                assert not stat.S_ISLNK(entry.external_attr >> 16), 'Linked archive member'
                data = archive.read(entry)
                assert len(data) == entry.file_size
                blob = hashlib.sha1(b'blob ' + str(len(data)).encode() + b'\0' + data).hexdigest()
                rows = expected.get(blob, [])
                basename = name.name.lower()
                rail_extra = record['id'] == 15749940469 and (
                    basename == 'result.json' or
                    (any(word in basename for word in ('watchdog', 'thread', 'failure')) and
                     name.suffix.lower() in ('.json', '.txt', '.log', '.png')) or
                    ('international_train' in basename and name.suffix.lower() == '.png'))
                if not rows and not rail_extra:
                    continue
                for row in rows:
                    assert len(data) == row['bytes']
                    assert hashlib.sha256(data).hexdigest() == row['sha256']
                    found.add(row['path'])
                if blob in emitted or (blob in already and not rail_extra):
                    continue
                emit(data, {'artifact_id': record['id'], 'archive_member': entry.filename,
                            'target_paths': [row['path'] for row in rows],
                            'rail_diagnostic_original': rail_extra})
                emitted.add(blob)
    print('HG_RECOVERY_GROUP_COMPLETE ' + json.dumps({
        'group': args.group, 'matched_paths': sorted(found), 'emitted_blobs': len(emitted),
        'scope': 'Original byte recovery only; no native run or acceptance change.'
    }, sort_keys=True), flush=True)

if __name__ == '__main__':
    main()
