// Disabled-by-default runner core; no network, credentials, subprocess or SCM bindings.
const validClaim = c => c && [c.project,c.task,c.operation].every(x=>typeof x==='string' && /^[A-Za-z0-9._:/-]{1,180}$/.test(x)) &&
  [c.revision,c.fence].every(x=>Number.isSafeInteger(x)&&x>0);
export function createRunnerSession({broker,journal,operations}) {
  let busy=false;
  async function step() {
    if(busy) return 'busy';
    busy=true;
    try {
      const previous=await journal.read();
      if(previous) {
        if(!validClaim(previous.claim)) return 'uncertain';
        if(await broker.reconcile(previous.claim)!=='verified') return 'uncertain';
        await journal.clear();
        return 'verified';
      }
      const claim=await broker.claim();
      if(claim===null) return 'idle';
      if(!validClaim(claim)) return 'uncertain';
      await journal.write({phase:'claimed',claim});
      const op=operations.get(claim.operation);
      if(typeof op!=='function') return 'uncertain';
      const proof=await op(claim);
      if(!proof||typeof proof.digest!=='string'||!/^[0-9a-f]{64}$/.test(proof.digest)) return 'uncertain';
      await journal.write({phase:'prepared',claim,digest:proof.digest});
      if(await broker.submit(claim,{digest:proof.digest})!=='verified') return 'uncertain';
      await journal.clear();
      return 'verified';
    } catch {return 'uncertain';} finally {busy=false;}
  }
  async function run({signal,wait}) {
    while(!signal.aborted) {
      const state=await step();
      if(!signal.aborted && state!=='verified') await wait(state,signal);
    }
  }
  return {step,run};
}
