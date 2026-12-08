// Canonical product is the bounded UTF-8 byte stream in one native job log marker.
const hex=(s,n)=>typeof s==='string'&&s.length===n&&/^[0-9a-f]+$/.test(s);
export const sha=async data=>[...new Uint8Array(await crypto.subtle.digest('SHA-256',data))].map(x=>x.toString(16).padStart(2,'0')).join('');
const exact=(x,keys)=>x&&typeof x==='object'&&!Array.isArray(x)&&Object.keys(x).sort().join(',')===keys.split(' ').sort().join(',');
const file104='7cc1564e53110b87b4379ccfd61a72c22279471ea4c5c60bf4d67a056b3c12cb';
const slice104='5da8c97ce3d71cd134bfdb2b36681486609d8202683989899c931809cacc69a4';
export async function inspectProduct(log,a,c,run){
 const markers=log.split(/\r?\n/).filter(x=>/^(?:\S+Z +)?H24_PRODUCT_V1(?: |$)/.test(x));
 if(markers.length!==1)return {invalid:true};
 const m=/^(?:\S+Z +)?H24_PRODUCT_V1 ([a-f0-9]{64}) ([A-Za-z0-9+/]+={0,2})$/.exec(markers[0]);
 if(!m||m[2].length>12000)return {invalid:true};
 try{
  const raw=atob(m[2]);if(btoa(raw)!==m[2])return {invalid:true};
  const bytes=Uint8Array.from(raw,x=>x.charCodeAt(0)), productBytes=new TextDecoder('utf-8',{fatal:true}).decode(bytes);
  if(await sha(bytes)!==m[1])return {invalid:true};
  const p=JSON.parse(productBytes);
  if(!exact(p,'schema project step revision operation run correlation commit result')||
     JSON.stringify(p)!==productBytes||p.schema!=='h24-product/v1'||p.project!==a.project_id||p.step!==a.step_id||
     p.revision!==a.plan_revision||p.operation!==a.operation||p.run!==run.id||p.correlation!==c||p.commit!==a.head||
     !hex(p.commit,40)||!hex(p.correlation,64))return {invalid:true};
  const r=p.result;
  if(a.operation==='sync-diagnosis'){
   if(!exact(r,'kind reproduced expected observed hypotheses device acceptance correction controls file slice')||
      r.kind!=='diagnosis'||r.reproduced!=='GENERIC_FALSE_SUCCESS'||r.expected!=='no_update_claim_without_verified_measurement'||
      r.observed!=='zero_new_measurements_and_updated_toast'||r.hypotheses!=='unverified_remote_assets_or_source_provenance'||
      r.device!=='required_to_verify_webview_permissions_and_source_timestamps'||r.acceptance!==false||r.correction!==false||
      JSON.stringify(r.controls)!=='["empty_hc_stale","permissions_denied","empty_zepp_no_new","synthetic_zepp_import"]'||
      r.file!==file104||r.slice!==slice104)return {invalid:true};
  }else if(a.operation==='update-offline'){
   if(!exact(r,'kind fixtures acceptance correction')||r.kind!=='update-component-check'||r.fixtures!==6||
      r.acceptance!==false||r.correction!==false)return {invalid:true};
  }else return {invalid:true};
  return {productHash:m[1],productBytes};
 }catch{return {invalid:true};}
}
