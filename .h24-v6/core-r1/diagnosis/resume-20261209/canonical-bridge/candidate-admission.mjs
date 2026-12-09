// Candidate only. Inputs are authenticated measurements from the canonical ledger,
// private release admission and provider quota check, never from a webhook body.
// This module neither authorizes a decision nor dispatches an inference.
const hex = s => typeof s === 'string' && /^[a-f0-9]{64}$/.test(s);
const int = n => Number.isSafeInteger(n) && n > 0;
const bounded = (n, min, max) => Number.isSafeInteger(n) && min <= n && n <= max;
const key = s => typeof s === 'string' && /^[A-Za-z0-9_.:/#-]{1,220}$/.test(s);
const eq = (a,b,fields) => fields.every(k => a[k] === b[k]);
const reject = reason => ({ok:false,reason});
const srcFields=['project','requestKey','sourceRef','commentId','authorId','bodySha','revision'];
const factsKeys=['stableFiles','kitItems','commonFiles','identicalFiles'];
export function admit(input, now) {
  const {source:s,approved:a,policy:p,claim:c,quota:q,provider:v,work:w} = input ?? {};
  if (!s || !a || !p || !int(s.commentId) || !int(s.authorId) || !int(s.revision) ||
      !hex(s.bodySha) || !key(s.project) || !key(s.requestKey) || !key(s.sourceRef) ||
      !eq(s,a,srcFields) || !eq(s,p,srcFields)) return reject('source');
  if (p.mode!=='active' || p.enabled!==true || p.conflict!==false ||
      p.execMode!=='isolated_cloud' || a.mode!==p.execMode || a.outcome!=='PROSEGUI' ||
      p.currentRevision!==s.revision || !int(p.policyRevision) || !int(p.onboardingRevision) ||
      !int(a.decisionId) || !eq(p,a,['decisionId','policyRevision','onboardingRevision'])) return reject('policy');
  if (!c || !eq(c,a,['project','requestKey','decisionId','policyRevision']) || !key(c.claimRef) ||
      c.state!=='reserved' || c.exclusive!==true) return reject('claim');
  if (!v || a.provider!=='cf_ai_bounded' || v.id!==a.provider || v.status!=='ready' ||
      v.nativeReturnVerified!==true || !key(v.immutableReleaseRef)) return reject('provider');
  if (!q || !Number.isSafeInteger(now) || q.provider!==a.provider || q.plan!=='free' || q.status!=='verified' ||
      !Number.isSafeInteger(q.checkedAt) || !Number.isSafeInteger(q.expiresAt) ||
      q.checkedAt>now || q.expiresAt<=now || now-q.checkedAt>5*60*1000 || q.maxExtraCostCents!==0 ||
      !bounded(a.maxNeurons,1,25) || !bounded(q.remainingNeurons,a.maxNeurons+1,10000)) return reject('quota');
  if (a.recipe!=='asset-inventory') return reject('recipe');
  if (!w || !hex(a.artifactSha) || w.assetSha!==a.artifactSha) return reject('artifact');
  const f=w.facts;
  if (!f || Object.keys(f).length!==factsKeys.length || !factsKeys.every(k=>Object.hasOwn(f,k)&&bounded(f[k],0,512)) ||
      f.identicalFiles>f.commonFiles || f.commonFiles>Math.min(f.stableFiles,f.kitItems)) return reject('facts');
  return {ok:true,envelope:{v:1,recipe:a.recipe,maxNeurons:a.maxNeurons,claimRef:c.claimRef,
    requestKey:a.requestKey,decisionId:a.decisionId,policyRevision:a.policyRevision,sourceSha:a.bodySha,
    artifactSha:a.artifactSha,providerRelease:v.immutableReleaseRef,
    facts:Object.fromEntries(factsKeys.map(k=>[k,f[k]]))}};
}
