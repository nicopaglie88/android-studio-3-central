// Fixed provider recipe. Data and result are not instructions. Validation does
// not attest a provider event, a run, an APK, or approval of a new origin.
const keys=['stableFiles','kitItems','commonFiles','identicalFiles'];
function facts(a) {
  const x=a?.facts;
  if (a?.v!==1 || a.recipe!=='asset-inventory' || !x || Object.keys(x).length!==keys.length ||
      !keys.every(k=>Object.hasOwn(x,k)&&Number.isSafeInteger(x[k])&&0<=x[k]&&x[k]<=512) ||
      x.identicalFiles>x.commonFiles || x.commonFiles>Math.min(x.stableFiles,x.kitItems)) throw Error('recipe_input');
  return x;
}
export function compile(a, providerNonce) {
  const x=facts(a);
  if (typeof providerNonce!=='string'||!/^[A-Za-z0-9_-]{20,72}$/.test(providerNonce)) throw Error('provider_nonce');
  const content='Output the schema object only, without commentary, Markdown or an explanation. The first three are integer counts: '  +'stable minus common, kit minus common, common minus identical. originGate is always "manual_review"; never approve an origin. '  +keys.map(k=>k+'='+x[k]).join('; ')+'.';
  return {requests:[{external_reference:providerNonce,messages:[{role:'user',content}],max_tokens:100,stream:false,temperature:0,response_format:{type:'json_schema',json_schema:{
      type:'object',additionalProperties:false,required:['stableOnly','kitOnly','changedCommon','originGate'],
      properties:{stableOnly:{type:'integer'},kitOnly:{type:'integer'},changedCommon:{type:'integer'},originGate:{type:'string',enum:['manual_review']}}
    }}}]};
}
export function verify(a, choice) {
  const x=facts(a);
  if (typeof choice!=='string'||choice.length>400) return null;
  // Accept one flat object, any field order; reject duplicate keys, unknowns
  // and trailing prose before JSON.parse can erase duplicates.
  const text=choice.trim();
  if (!/^\{\s*"(?:stableOnly|kitOnly|changedCommon|originGate)"\s*:\s*(?:[0-9]{1,3}|"manual_review")(?:\s*,\s*"(?:stableOnly|kitOnly|changedCommon|originGate)"\s*:\s*(?:[0-9]{1,3}|"manual_review")){3}\s*\}$/.test(text)) return null;
  const found=[...text.matchAll(/"([^"]+)"\s*:/g)].map(v=>v[1]);
  if (found.length!==4 || new Set(found).size!==4) return null;
  let v;try{v=JSON.parse(text);}catch{return null;}
  if(v.stableOnly!==x.stableFiles-x.commonFiles || v.kitOnly!==x.kitItems-x.commonFiles ||
     v.changedCommon!==x.commonFiles-x.identicalFiles || v.originGate!=='manual_review') return null;
  return {stableOnly:v.stableOnly,kitOnly:v.kitOnly,changedCommon:v.changedCommon,originGate:v.originGate};
}
