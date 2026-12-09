import urllib.request, zipfile, io, struct, hashlib, json
u='https://repo.maven.apache.org/maven2/io/github/rallista/valhalla-mobile/0.6.4/valhalla-mobile-0.6.4.aar'
with urllib.request.urlopen(u,timeout=18) as r:
 b=r.read(12_000_001)
 assert r.status==200 and r.geturl()==u and len(b)==10061612
assert hashlib.sha256(b).hexdigest()=='5c3118b51ff4b17655d6239a5e3f2ebdb0c36c0da3ba34a771bd7078f247dd00'
def parse(s):
 f=io.BytesIO(s)
 def skip(n):
  assert len(f.read(n))==n
 def unpack(fmt):return struct.unpack('>'+fmt,f.read(struct.calcsize('>'+fmt)))[0]
 assert unpack('I')==0xcafebabe
 skip(2);major=unpack('H'); count=unpack('H');cp=[None]*count;i=1
 while i<count:
  t=unpack('B')
  if t==1:cp[i]=f.read(unpack('H')).decode('utf-8','replace')
  elif t==3:cp[i]=unpack('i')
  elif t in (4,9,10,11,12,17,18):skip(4)
  elif t in (5,6):skip(8);i+=1
  elif t in (7,8,16,19,20):skip(2)
  elif t==15:skip(3)
  else:raise ValueError(t)
  i+=1
 skip(6);skip(2*unpack('H'))
 def attrs(look=False):
  out={}
  for _ in range(unpack('H')):
   name=cp[unpack('H')]; size=unpack('I')
   if look and name in ('RuntimeVisibleAnnotations','RuntimeInvisibleAnnotations'):out[name]=f.read(size)
   else:skip(size)
  return out
 for j in range(2):
  for _ in range(unpack('H')):skip(6);attrs()
 saved=attrs(True); info={}
 def u(stream,typ='H'):return struct.unpack('>'+typ,stream.read(struct.calcsize('>'+typ)))[0]
 def val(st):
  t=chr(u(st,'B'))
  if t in 'BCDFIJSZsc':return cp[u(st)]
  if t=='e':return [cp[u(st)],cp[u(st)]]
  if t=='@':return ann(st)
  if t=='[':return [val(st) for _ in range(u(st))]
  raise ValueError(t)
 def ann(st):
  tp=cp[u(st)]; d={}
  for _ in range(u(st)):
   k=cp[u(st)]; d[k]=val(st)
  return tp,d
 for v in saved.values():
  st=io.BytesIO(v)
  for _ in range(u(st)):
   t,d=ann(st)
   if t=='Lkotlin/Metadata;':info={'mv':d.get('mv'),'kind':d.get('k'),'flags':d.get('xi')}
 return {'class_major':major,**info}
with zipfile.ZipFile(io.BytesIO(b)) as z, zipfile.ZipFile(io.BytesIO(z.read('classes.jar'))) as classes:
 out={n:parse(classes.read(n)) for n in ('com/valhalla/valhalla/Valhalla.class','com/valhalla/valhalla/Valhalla$Companion.class') if n in classes.namelist()}
assert out and all(o.get('mv') for o in out.values())
proof={'request':'MG3_DASHBOARD/MG9-QA-COMPANION-09/24','archive_sha256':hashlib.sha256(b).hexdigest(),'observed':out,'mode':'read_class_metadata_only_no_compile'}
open('mg24-classmeta-proof.json','w').write(json.dumps(proof,indent=2)+'\n')
print(json.dumps(proof))
