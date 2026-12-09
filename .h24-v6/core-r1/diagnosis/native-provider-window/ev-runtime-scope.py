import re, json, hashlib, sys, zipfile
from pathlib import PurePosixPath
fn='EVOLUZIONE-PWA-0.11.32-base-Vercel-verificata.zip'
with open(fn,'rb') as f:
 digest=hashlib.sha256(f.read()).hexdigest()
assert digest=='6bf9ffd2ad056e7294776261bb597f61f40524a2edf22ddf88abe04f57f4eee2'
with zipfile.ZipFile(fn) as z:
 manifest=json.loads(z.read('MANIFEST.json')); names={}
 for f in manifest['files']:
  b=z.read('src/'+f['file'])
  assert hashlib.sha256(b).hexdigest()==f['sha256']
  names[f['file']]=b
assert len(names)==19 and manifest['version']=='0.11.32'
sw=names['sw.js'].decode()
app=names['app.js'].decode()
html=names['index.html'].decode()
paths=json.loads(re.search(r'const SHELL=(\[[^\]]+\]);',sw).group(1))
missing=[x for x in paths if x!='/' and x.lstrip('/') not in names]
cache=re.search(r'const CACHE="([^"]+)"',sw).group(1)
flags={
 'all_sw_shell_paths_present': not missing,
 'root_navigation_cache': bool(re.search(r'\.put\("/"',sw)),
 'other_same_origin_caches_deleted': 'filter(x=>x!==CACHE).map(x=>caches.delete(x))' in sw,
 'legacy_version_script_inserted_by_worker': 'pwa-version-info.js' in sw,
 'service_worker_registered': bool(re.search(r'serviceWorker\s*\.\s*register',app)),
 'uses_passkeys': bool(re.search(r'passkey|publicKeyCredential',app,re.I)),
}
assert all(flags.values()),flags
result={'archive_sha256':digest,'manifest_version':manifest['version'],'cache_name':cache,'verified_files':len(names),'shell_paths':len(paths),'flags':flags,
'conclusion':'same-origin path alone is insufficient; separate origin candidate only; review login and passkey before any switch'}
doc=json.dumps(result,sort_keys=True,separators=(',',':'),ensure_ascii=True)
print(doc)
print('RESULT_SHA256',hashlib.sha256(doc.encode()).hexdigest())
