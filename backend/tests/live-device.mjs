import assert from 'node:assert/strict';
import { randomBytes,randomUUID } from 'node:crypto';
const endpoint='https://hsnkhytctyihwbqaxhnh.supabase.co/functions/v1/credential-vault';
const key='sb_publishable_wONoJJ4TzRSFQFqNCe8z4Q_6dtQaLfN';
const id=randomUUID(),token=randomBytes(32).toString('base64url');
async function post(route,body,headers={}) {return fetch(`${endpoint}/${route}`,{method:'POST',headers:{apikey:key,'Content-Type':'application/json','x-device-token':token,...headers},body:JSON.stringify({id,...body})})}
assert.equal((await post('device/register',{accepted:false,consentVersion:'2026-12-03-v1'})).status,403);
assert.equal((await post('admin/list',{})).status,401);
assert.equal((await post('device/register',{accepted:true,consentVersion:'2026-12-03-v1',deviceLabel:'Verification only',appVersion:'test'})).status,200);
try {
  assert.equal((await post('device/sync',{consentVersion:'2026-12-03-v1',accounts:[{id:'fake',name:'Fixture',server:'https://example.invalid',username:'fixture',password:'fake-password'}]})).status,200);
  assert.equal((await post('device/sync',{consentVersion:'2026-12-03-v1',accounts:[]},{'x-device-token':randomBytes(32).toString('base64url')})).status,401);
} finally {assert.equal((await post('device/revoke',{})).status,200)}
assert.equal((await post('device/register',{accepted:true,consentVersion:'2026-12-03-v1'})).status,410);
console.log('PASS: consent required, private admin, upload, per-device isolation, withdrawal, no resurrection. Only fake data used and removed.');
