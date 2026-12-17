// Makes an admin login for a staff member who signs in with a mobile number or username.
// The owner adds them under Staff first; that gives a 6-digit join code. This function checks the
// code and makes a confirmed login, which a database trigger turns into an admin at once.
// Deploy with JWT checks off: the person has no login yet. The function does its own checks.
import { createClient } from "jsr:@supabase/supabase-js@2";

const DOMAIN = "login.satisebika.invalid";
const MAX_TRIES = 5;

/** Same mapping as private.login_email in the database and AdminSignInRules in the app. */
export function loginEmail(raw: string): string | null {
  const s = raw.trim().toLowerCase();
  if (s.includes("@")) return null; // emails confirm by email instead
  let d = s.replace(/[\s().-]/g, "");
  if (/^\+?[0-9]+$/.test(d)) {
    d = d.replace(/^\+/, "");
    if (d.length === 12 && d.startsWith("91")) d = d.slice(2);
    else if (d.length === 11 && d.startsWith("0")) d = d.slice(1);
    return /^[6-9][0-9]{9}$/.test(d) ? `m${d}@${DOMAIN}` : null;
  }
  return /^[a-z][a-z0-9._]{2,19}$/.test(s) ? `u.${s}@${DOMAIN}` : null;
}

function answer(result: string, status = 200, extra: Record<string, unknown> = {}): Response {
  return new Response(JSON.stringify({ result, ...extra }), {
    status,
    headers: { "Content-Type": "application/json" },
  });
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return answer("bad_request", 405);
  let body: { login?: unknown; code?: unknown; password?: unknown };
  try {
    body = await req.json();
  } catch {
    return answer("bad_request", 400);
  }
  const email = loginEmail(String(body.login ?? ""));
  const code = String(body.code ?? "").replace(/\s/g, "");
  const password = String(body.password ?? "");
  if (!email) return answer("bad_login", 400);
  if (!/^[0-9]{6}$/.test(code)) return answer("wrong_code", 400, { tries_left: null });
  if (password.length < 8 || password.length > 72) return answer("weak_password", 400);

  const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
    auth: { persistSession: false, autoRefreshToken: false },
  });

  const { data: row, error } = await admin
    .from("staff_join_codes")
    .select("code, tries")
    .eq("email", email)
    .maybeSingle();
  if (error) return answer("server", 500);
  if (!row) return answer("not_invited", 404);
  if (row.tries >= MAX_TRIES) return answer("locked", 423);
  if (row.code !== code) {
    const tries = row.tries + 1;
    await admin.from("staff_join_codes").update({ tries }).eq("email", email);
    return tries >= MAX_TRIES ? answer("locked", 423) : answer("wrong_code", 403, { tries_left: MAX_TRIES - tries });
  }

  const { error: createError } = await admin.auth.admin.createUser({ email, password, email_confirm: true });
  if (createError) {
    const codeName = (createError as { code?: string }).code ?? "";
    if (codeName === "email_exists" || codeName === "user_already_exists") return answer("already_exists", 409);
    if (codeName === "weak_password") return answer("weak_password", 400);
    return answer("server", 500);
  }
  return answer("ready");
});
