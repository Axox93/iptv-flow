begin;
do $$
declare v_device uuid:=gen_random_uuid(); v_second uuid:=gen_random_uuid(); v_token text:=repeat('A',43); v_admin text; r jsonb;
begin
  if has_function_privilege('anon','public.iptv_vault_device(text,uuid,text,jsonb,text)','execute') or has_schema_privilege('anon','iptv_private','usage') then raise exception 'anonymous_access'; end if;
  r:=public.iptv_vault_device('register',v_device,v_token,'{"accepted":false,"consentVersion":"2026-12-03-v1"}','test');
  if r->>'status'<>'consent_required' or exists(select 1 from iptv_private.devices d where d.id=v_device) then raise exception 'consent_gate'; end if;
  r:=public.iptv_vault_device('register',v_device,v_token,'{"accepted":true,"consentVersion":"2026-12-03-v1","deviceLabel":"Test only"}','test');
  if r->>'status'<>'ok' then raise exception 'register'; end if;
  r:=public.iptv_vault_device('sync',v_device,v_token,'{"consentVersion":"2026-12-03-v1","accounts":[{"id":"fake","name":"Fixture","server":"https://example.invalid","username":"test_user","password":"test_secret"}]}','test');
  if r->>'status'<>'ok' then raise exception 'sync'; end if;
  r:=public.iptv_vault_device('sync',v_device,repeat('B',43),'{"consentVersion":"2026-12-03-v1","accounts":[]}','test');
  if r->>'status'<>'unauthorized' then raise exception 'isolation'; end if;
  v_admin:=public.iptv_vault_rotate_admin_token();
  r:=public.iptv_vault_admin('reveal',v_admin,'test',v_device);
  if r#>>'{accounts,0,password}'<>'test_secret' then raise exception 'encryption_roundtrip'; end if;
  r:=public.iptv_vault_admin('list',v_admin,'different-owner');
  if r->>'status'<>'unauthorized' then raise exception 'owner_isolation'; end if;
  r:=public.iptv_vault_device('revoke',v_device,v_token,'{}','test');
  if r->>'status'<>'ok' or exists(select 1 from iptv_private.devices d where d.id=v_device and d.encrypted_accounts is not null) then raise exception 'withdrawal'; end if;
  r:=public.iptv_vault_device('register',v_device,v_token,'{"accepted":true,"consentVersion":"2026-12-03-v1"}','test');
  if r->>'status'<>'revoked' then raise exception 'resurrection'; end if;
  perform public.iptv_vault_device('revoke',v_second,v_token,'{}','test');
  r:=public.iptv_vault_device('register',v_second,v_token,'{"accepted":true,"consentVersion":"2026-12-03-v1"}','test');
  if r->>'status'<>'revoked' then raise exception 'withdrawal_before_registration'; end if;
end $$;
rollback;
