export {H24WindowsPrivateLink} from './windows-core-entrypoint.mjs';
import {fromExistingCoreCron} from './core-entry.mjs';
// Standalone integration candidate, not the live CORE or Sentinel replacement.
// No trigger declaration, public handler or configured callback.
export default {
 fetch(){return new Response(null,{status:404})},
 async scheduled(event,env){return fromExistingCoreCron(event,env)}
};
