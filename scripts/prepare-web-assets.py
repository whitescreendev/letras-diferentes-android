"""Rebuild only Android-specific copies from the exact frozen web reference."""
from pathlib import Path
import re,sys
project=Path(__file__).resolve().parents[1]
src=Path(sys.argv[1]).resolve() if len(sys.argv)>1 else project.parent/'ld-handoff-work'/'source'
dest=project/'app/src/main/assets'
for rel in ('index.html','us/index.html','mx/index.html','sobre/index.html','privacidade/index.html'):
    original=(src/rel).read_text(encoding='utf-8')
    # Only the Android copy receives the native bridge and Android-specific privacy route.
    patched=re.sub(r'(<head[^>]*>)',r'\1<script src="/android-bridge.js"></script>',original,count=1,flags=re.I)
    if patched==original: raise RuntimeError(f'No head: {rel}')
    patched=patched.replace('href="/privacidade/"','href="/privacy-app/"')
    (dest/rel).parent.mkdir(parents=True,exist_ok=True)
    (dest/rel).write_text(patched,encoding='utf-8')
