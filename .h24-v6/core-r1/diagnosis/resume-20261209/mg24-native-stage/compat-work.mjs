const keys=['classMajor','kotlinMajor','kotlinMinor','compileSdk'];
const outFields=['javaLevel','kotlinMajor','kotlinMinor','compileSdk','gate'];
const constraints={type:'object',additionalProperties:false,required:outFields,properties:{javaLevel:{type:'integer'},kotlinMajor:{type:'integer'},kotlinMinor:{type:'integer'},compileSdk:{type:'integer'},gate:{type:'string',enum:['isolated_adapter_only']}}};
function facts(a){if(a?.v!==1||a?.recipe!=='compat-metadata'||!a.facts||Object.keys(a.facts).length!==4||!keys.every(k=>Object.hasOwn(a.facts,k)&&Number.isSafeInteger(a.facts[k])&&a.facts[k]>=0&&a.facts[k]<=128))throw Error('invalid_facts');return a.facts;}
export function compile(a,n){
 const x=facts(a);if(!/^[A-Za-z0-9_-]{20,72}$/.test(n??''))throw Error('invalid_nonce');
 const content='JSON only. Classfile major is '+x.classMajor+'; derive javaLevel by subtracting 44. Metadata major '+x.kotlinMajor+', minor '+x.kotlinMinor+'. compileSdk '+x.compileSdk+'. gate must be isolated_adapter_only. No explanation, no markdown.';
 return {requests:[{external_reference:n,messages:[{role:'user',content}],max_tokens:100,stream:false,temperature:0,response_format:{type:'json_schema',json_schema:constraints}}]};
}
export function verify(a,s){
 const x=facts(a);
 if(typeof s!=='string'||s.length>400)return null;
 const plain=s.trim();
 if(!/^\{\s*"(?:javaLevel|kotlinMajor|kotlinMinor|compileSdk|gate)"\s*:\s*(?:[0-9]{1,3}|"isolated_adapter_only")(?:\s*,\s*"(?:javaLevel|kotlinMajor|kotlinMinor|compileSdk|gate)"\s*:\s*(?:[0-9]{1,3}|"isolated_adapter_only")){4}\s*\}$/.test(plain))return null;
 const keysFound=[...plain.matchAll(/"([^"]+)"\s*:/g)].map(v=>v[1]);if(new Set(keysFound).size!==5)return null;
 let v;try{v=JSON.parse(plain);}catch{return null;}
 return v.javaLevel===x.classMajor-44&&v.kotlinMajor===x.kotlinMajor&&v.kotlinMinor===x.kotlinMinor&&v.compileSdk===x.compileSdk&&v.gate==='isolated_adapter_only'?v:null;
}
