alter table iptv_private.config add column actor_id text;
create or replace function public.iptv_vault_device(p_action text,p_id uuid,p_token text,p_payload jsonb,p_bucket text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare d iptv_private.devices; n integer; key text; accounts jsonb; rec jsonb; hash bytea;
begin
  if p_token is null or p_token !~ '^[A-Za-z0-9_-]{43}$' then return '{"status":"unauthorized"}'; end if;
  hash:=extensions.digest(p_token,'sha256');
  -- Serialize all operations for this installation, including first registration and withdrawal.
  perform pg_catalog.pg_advisory_xact_lock(pg_catalog.hashtextextended(p_id::text,0));
  select * into d from iptv_private.devices where id=p_id for update;
  if found and d.token_hash<>hash then return '{"status":"unauthorized"}'; end if;
  if p_action='revoke' and d.revoked_at is not null then return '{"status":"ok"}'; end if;
  if p_action='revoke' then
    insert into iptv_private.devices(id,token_hash,consent_version,revoked_at) values(p_id,hash,'2026-12-03-v1',now())
    on conflict(id) do update set revoked_at=now(),updated_at=now(),encrypted_accounts=null,account_count=0;
    insert into iptv_private.audit(event,device_id) values('withdrawn',p_id);
    return '{"status":"ok"}';
  end if;
  if d.revoked_at is not null then return '{"status":"revoked"}'; end if;
  if p_payload->>'consentVersion' is distinct from '2026-12-03-v1' then return '{"status":"consent_required"}'; end if;
  if p_action='register' then
    if p_payload->'accepted' is distinct from 'true'::jsonb then return '{"status":"consent_required"}'; end if;
    if d.id is null then
      if p_bucket is null or length(p_bucket)>100 then return '{"status":"invalid"}'; end if;
      delete from iptv_private.limits where created_at<now()-interval '2 hours';
      insert into iptv_private.limits(bucket,calls) values(p_bucket,1) on conflict(bucket) do update set calls=iptv_private.limits.calls+1 returning calls into n;
      if n>15 or (select count(*) from iptv_private.devices where consented_at>now()-interval '1 day')>=1000 then return '{"status":"rate_limited"}'; end if;
      insert into iptv_private.devices(id,token_hash,device_label,app_version,consent_version)
      values(p_id,hash,left(coalesce(p_payload->>'deviceLabel','Appareil Android'),100),left(coalesce(p_payload->>'appVersion',''),30),'2026-12-03-v1');
      insert into iptv_private.audit(event,device_id) values('consented',p_id);
    end if;
    return '{"status":"ok"}';
  end if;
  if p_action<>'sync' or d.id is null then return '{"status":"unauthorized"}'; end if;
  insert into iptv_private.limits(bucket,calls) values('sync:'||p_id::text||':'||floor(extract(epoch from now())/60)::text,1) on conflict(bucket) do update set calls=iptv_private.limits.calls+1 returning calls into n;
  if n>30 then return '{"status":"rate_limited"}'; end if;
  accounts:=p_payload->'accounts';
  if jsonb_typeof(accounts) is distinct from 'array' then return '{"status":"invalid"}'; end if;
  if jsonb_array_length(accounts)>100 then return '{"status":"invalid"}'; end if;
  for rec in select value from jsonb_array_elements(accounts) loop
    if jsonb_typeof(rec)<>'object' or jsonb_typeof(rec->'password') is distinct from 'string' or
       jsonb_typeof(rec->'username') is distinct from 'string' or jsonb_typeof(rec->'server') is distinct from 'string' or
       length(rec->>'password')>4096 or length(rec->>'username')>4096 or length(rec->>'server')>4096 or
       length(coalesce(rec->>'name',''))>500 or (rec->>'server') !~ '^https?://' then return '{"status":"invalid"}'; end if;
  end loop;
  select decrypted_secret into key from vault.decrypted_secrets where name='iptv_flow_credential_key';
  if key is null then raise exception 'Vault unavailable'; end if;
  update iptv_private.devices set encrypted_accounts=extensions.pgp_sym_encrypt(
    jsonb_build_object('id',p_id,'accounts',accounts)::text,key,'cipher-algo=aes256,compress-algo=0'),
    account_count=jsonb_array_length(accounts),updated_at=now() where id=p_id;
  return '{"status":"ok"}';
end $$;

create or replace function public.iptv_vault_admin(p_action text,p_token text,p_actor text,p_id uuid default null,p_offset integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
declare owner_actor text; expected bytea; key text; result jsonb; encrypted bytea;
begin
  select admin_hash,actor_id into expected,owner_actor from iptv_private.config where id=1 for update;
  if expected is null or p_token is null or expected<>extensions.digest(p_token,'sha256') then return '{"status":"unauthorized"}'; end if;
  if p_actor is null or length(p_actor)<1 or length(p_actor)>160 then return '{"status":"unauthorized"}'; end if;
  if owner_actor is null then update iptv_private.config set actor_id=p_actor where id=1; elsif owner_actor<>p_actor then return '{"status":"unauthorized"}'; end if;
  if p_action='list' then
    select coalesce(jsonb_agg(to_jsonb(x)),'[]') into result from (
      select id,device_label,app_version,consented_at,updated_at,account_count from iptv_private.devices
      where revoked_at is null order by updated_at desc,id limit 50 offset greatest(0,least(p_offset,10000))) x;
    return jsonb_build_object('status','ok','devices',result);
  end if;
  if p_action<>'reveal' then return '{"status":"invalid"}'; end if;
  select encrypted_accounts into encrypted from iptv_private.devices where id=p_id and revoked_at is null;
  if encrypted is null then return '{"status":"not_found"}'; end if;
  select decrypted_secret into key from vault.decrypted_secrets where name='iptv_flow_credential_key';
  result:=extensions.pgp_sym_decrypt(encrypted,key)::jsonb;
  if result->>'id' is distinct from p_id::text then raise exception 'Invalid encrypted record'; end if;
  insert into iptv_private.audit(event,device_id,actor) values('revealed',p_id,left(p_actor,160));
  return jsonb_build_object('status','ok','accounts',result->'accounts');
end $$;

create or replace function public.iptv_vault_rotate_admin_token() returns text language plpgsql security definer set search_path='' as $$
declare token text;
begin
  token:=encode(extensions.gen_random_bytes(32),'hex');
  update iptv_private.config set admin_hash=extensions.digest(token,'sha256'),actor_id=null where id=1;
  return token;
end $$;
