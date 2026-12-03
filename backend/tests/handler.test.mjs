import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHandler} from '../supabase/functions/credential-vault/handler.mjs';
const config={url:'https://example.invalid',publishableKey:'public',secretKey:'server-secret'};
const id='11111111-1111-4111-8111-111111111111';
function req(route,body={},headers={}){return new Request(`https://example.invalid/credential-vault/${route}`,{method:'POST',headers:{apikey:'public','Content-Type':'application/json',...headers},body:JSON.stringify({id,...body})})}
test('Missing device and admin capabilities never reach the database',async()=>{
  const handler=createHandler(config,()=>{throw Error('Database must not be called')});
  assert.equal((await handler(req('device/sync'))).status,401);
  assert.equal((await handler(req('admin/list'))).status,401);
  assert.equal((await handler(req('device/register',{}, {apikey:'wrong'}))).status,401);
});
test('Device operations cannot select an administrator RPC',async()=>{
  let seen;
  const handler=createHandler(config,async(url,request)=>{seen={url,request};return Response.json({status:'ok'})});
  assert.equal((await handler(req('device/sync',{action:'admin',consentVersion:'2026-12-03-v1',accounts:[]},{'x-device-token':'A'.repeat(43)}))).status,200);
  assert.ok(seen.url.endsWith('/iptv_vault_device'));
  assert.equal(JSON.parse(seen.request.body).p_action,'sync');
  assert.equal(seen.request.headers.apikey,'server-secret');
});
test('Backend errors never echo credentials or tokens',async()=>{
  const handler=createHandler(config,async()=>{throw Error('password=fixture-secret; server-secret')});
  const r=await handler(req('device/sync',{password:'fixture-secret'},{'x-device-token':'A'.repeat(43)}));
  assert.equal(r.status,503);assert.ok(!(await r.text()).includes('secret'));
});
test('Size limits and unsupported routes are rejected',async()=>{
  const handler=createHandler(config,()=>{throw Error('Must not call')});
  assert.equal((await handler(req('device/register',{data:'x'.repeat(262145)}))).status,413);
  assert.equal((await handler(req('admin/delete'))).status,404);
});
