import { createHandler } from './handler.mjs';
const publishable=JSON.parse(Deno.env.get('SUPABASE_PUBLISHABLE_KEYS')||'{}');
const secret=JSON.parse(Deno.env.get('SUPABASE_SECRET_KEYS')||'{}');
Deno.serve(createHandler({url:Deno.env.get('SUPABASE_URL')!,publishableKey:publishable.default,secretKey:secret.default}));
