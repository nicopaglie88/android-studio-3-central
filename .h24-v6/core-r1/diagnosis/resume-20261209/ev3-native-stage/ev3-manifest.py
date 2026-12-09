from pathlib import Path, PurePosixPath
from zipfile import ZipFile
from hashlib import sha256
from html.parser import HTMLParser
from urllib.parse import urlsplit
import json,re
def entries(path,prefix,expect):
 blob=Path(path).read_bytes()
 assert sha256(blob).hexdigest()==expect
 with ZipFile(path) as z:
  return {x.filename.removeprefix(prefix):z.read(x) for x in z.infolist() if x.filename.startswith(prefix) and not x.is_dir()}
stable=entries('EVOLUZIONE-PWA-0.11.32-base-Vercel-verificata.zip','src/','6bf9ffd2ad056e7294776261bb597f61f40524a2edf22ddf88abe04f57f4eee2')
kit=entries('EVO2-0.1.3-105-kit-rilascio.zip','ev105_release_kit/source/pwa/','6aae1bd5639b08b34d1f35cd315a8c620f1442ff1fed294fede71569425d61e6')
class HTMLRefs(HTMLParser):
 def __init__(self):super().__init__();self.local=set();self.remote=set()
 def handle_starttag(self,tag,attrs):
  if tag not in ('img','link','script','source'): return
  for k,v in attrs:
   if k not in ('src','href') or not v: continue
   u=urlsplit(v); p=u.path.lstrip('/')
   if u.scheme in ('http','https') or u.netloc: self.remote.add(u.hostname); continue
   if not u.scheme and p and '..' not in PurePosixPath(p).parts:self.local.add(p)
h=HTMLRefs(); h.feed(kit['index.html'].decode())
js=kit['app.js'].decode()
modules=set(re.findall(r"from\s+['\"]\./([^'\"]+)['\"]",js))
files=[]
for n in sorted(set(stable)|set(kit)|h.local|modules):
 ck=kit.get(n); st=stable.get(n)
 if n.endswith('.patch') or n.endswith('SHA256.txt'): state='build_note_not_bundle'
 elif ck is not None and st is not None: state='keep_evo_version_review_delta' if ck!=st else 'identical'
 elif ck is not None: state='evo_only_review'
 elif n in h.local|modules: state='required_missing_review_provenance'
 elif st is not None: state='historic_only_not_automatic_import'
 else: state='unresolved'
 files.append({'path':n,'state':state,'html_ref':n in h.local,'module_ref':n in modules,
  'evo_sha256':sha256(ck).hexdigest() if ck is not None else None,
  'historical_sha256':sha256(st).hexdigest() if st is not None else None})
markers={s:bool(re.search(pattern,js,re.I)) for s,pattern in {
 'password':r'signInWithPassword','reset':r'resetPasswordForEmail','passkey':r'passkey|publicKeyCredential',
 'redirect':r'redirectTo','serviceWorker':r'serviceWorker\s*\.\s*register','cdn':r'https://[^\s]*cdn[^\s]+supabase'
}.items()}
product={'source_basis':'verified archive kit105 and historical deployment snapshot 0.11.32, no backend access','request':'EVOLUZIONE/EVO2-104-LIVE-ASSET-ISOLATION/3','files':files,'origin_gate':{'release':'hold','markers':markers,'html_remote_reference_count':len(h.remote),'conditions':['explicit login/session separation','authorized reset callback','passkey RP ID and origin compatibility','no unverified CORS or bridge','no legacy SW or update reuse']}}
p=Path('ev3-provenance.json');p.write_text(json.dumps(product,indent=2,ensure_ascii=False)+'\n')
print(sha256(p.read_bytes()).hexdigest(),len(files))
print('missing required:',[r['path'] for r in files if r['state']=='required_missing_review_provenance'])
print('markers:',markers)
