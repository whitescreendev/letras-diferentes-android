#!/usr/bin/env python3
"""Materialize the *existing* nine handwritten font families from a pinned Google Fonts commit.
Only build-time downloads; font bytes and license texts are verified as exact upstream Git blobs."""
import hashlib, json, pathlib, urllib.parse, urllib.request
ROOT=pathlib.Path(__file__).resolve().parents[1]
catalog=json.loads((ROOT/'scripts/handwriting-fonts.json').read_text())
target=ROOT/'app/src/main/assets/assets/fonts'
def get(meta, dest):
    def verify(b):
        return len(b)==meta['size'] and hashlib.sha1(b'blob '+str(len(b)).encode()+b'\0'+b).hexdigest()==meta['sha']
    if dest.is_file() and verify(dest.read_bytes()):
        return
    url='https://raw.githubusercontent.com/google/fonts/'+catalog['commit']+'/'+urllib.parse.quote(meta['path'],safe='/')
    with urllib.request.urlopen(url,timeout=45) as resp: b=resp.read()
    if not verify(b): raise RuntimeError('Font/license integrity mismatch: '+meta['path'])
    dest.parent.mkdir(parents=True,exist_ok=True)
    tmp=dest.with_suffix(dest.suffix+'.tmp')
    tmp.write_bytes(b);tmp.replace(dest)
for f in catalog['families']:
    for kind, name in [('font','font.ttf'),('licenseFile','LICENSE.txt')]:
        get(f[kind],target/f['folder']/name)
    print('Verified',f['family'],f['license'])
