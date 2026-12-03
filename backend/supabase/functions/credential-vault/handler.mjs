const UUID=/^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
export function createHandler(config,fetcher=fetch) {
  const json=(data,status=200)=>new Response(JSON.stringify(data),{status,headers:{'Content-Type':'application/json','Cache-Control':'no-store','X-Content-Type-Options':'nosniff'}});
  return async request=>{
    try {
      if(request.method!=='POST') return json({error:'Méthode non autorisée'},405);
      if(request.headers.get('apikey')!==config.publishableKey) return json({error:'Accès refusé'},401);
      if(Number(request.headers.get('content-length')||0)>262144) return json({error:'Requête trop grande'},413);
      const reader=request.body?.getReader(); let length=0; const chunks=[];
      if(!reader) return json({error:'Requête invalide'},400);
      while(true){const {done,value}=await reader.read();if(done)break;length+=value.length;if(length>262144){await reader.cancel();return json({error:'Requête trop grande'},413)}chunks.push(value)}
      const bytes=new Uint8Array(length);let at=0;for(const c of chunks){bytes.set(c,at);at+=c.length}
      let payload;try{payload=JSON.parse(new TextDecoder().decode(bytes))}catch{return json({error:'Requête invalide'},400)}
      const route=new URL(request.url).pathname.split('/').filter(Boolean).slice(-2).join('/');
      let rpc,args;
      if(['device/register','device/sync','device/revoke'].includes(route)) {
        const token=request.headers.get('x-device-token')||'';
        if(!UUID.test(payload.id||'') || !/^[A-Za-z0-9_-]{43}$/.test(token))return json({error:'Accès refusé'},401);
        const ip=request.headers.get('x-forwarded-for')?.split(',')[0]||'unknown';
        const hash=await crypto.subtle.digest('SHA-256',new TextEncoder().encode(config.secretKey+Math.floor(Date.now()/3600000)+ip));
        const bucket=Array.from(new Uint8Array(hash),b=>b.toString(16).padStart(2,'0')).join('');
        rpc='iptv_vault_device';args={p_action:route.split('/')[1],p_id:payload.id,p_token:token,p_payload:payload,p_bucket:bucket};
      } else if(['admin/list','admin/reveal'].includes(route)) {
        const token=request.headers.get('x-admin-token')||'';
        if(!/^[a-f0-9]{64}$/.test(token))return json({error:'Accès refusé'},401);
        if(route==='admin/reveal'&&!UUID.test(payload.id||''))return json({error:'Requête invalide'},400);
        rpc='iptv_vault_admin';args={p_action:route.split('/')[1],p_token:token,p_actor:request.headers.get('x-admin-actor')||'private-portal',p_id:payload.id||null,p_offset:Number.isSafeInteger(payload.offset)?payload.offset:0};
      } else return json({error:'Introuvable'},404);
      const response=await fetcher(`${config.url}/rest/v1/rpc/${rpc}`,{method:'POST',headers:{apikey:config.secretKey,'Content-Type':'application/json'},body:JSON.stringify(args)});
      if(!response.ok)return json({error:'Service temporairement indisponible'},503);
      const data=await response.json();
      const status={ok:200,unauthorized:401,revoked:410,consent_required:403,invalid:400,rate_limited:429,not_found:404}[data.status]||503;
      return status===200?json(data):json({error:status===401?'Accès refusé':'Opération indisponible'},status);
    }catch{return json({error:'Service temporairement indisponible'},503)} // Never log tokens or credential bodies.
  };
}
