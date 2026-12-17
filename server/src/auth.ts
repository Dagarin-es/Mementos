// Usuarios y sesiones. Contraseñas con scrypt; la sesión es un token aleatorio en una cookie HttpOnly.
import { randomBytes, scryptSync, timingSafeEqual, createHash } from "node:crypto";
import { db } from "./db.js";

const SESSION_DAYS = 90;

export function hashPassword(pw: string): string {
  const salt = randomBytes(16);
  const key = scryptSync(pw, salt, 64, { N: 32768, r: 8, p: 1, maxmem: 64 * 1024 * 1024 });
  return `scrypt$32768$${salt.toString("base64")}$${key.toString("base64")}`;
}

export function verifyPassword(pw: string, stored: string): boolean {
  const [alg, n, salt, key] = stored.split("$");
  if (alg !== "scrypt") return false;
  const want = Buffer.from(key, "base64");
  const got = scryptSync(pw, Buffer.from(salt, "base64"), want.length, {
    N: Number(n), r: 8, p: 1, maxmem: 64 * 1024 * 1024,
  });
  return timingSafeEqual(want, got);
}

const sha = (t: string) => createHash("sha256").update(t).digest("hex");

export function userCount(): number {
  return (db.prepare("SELECT COUNT(*) AS n FROM users").get() as { n: number }).n;
}

export function setUser(name: string, password: string): void {
  const hash = hashPassword(password);
  db.prepare(
    "INSERT INTO users (name, hash, created_at) VALUES (?, ?, ?) ON CONFLICT(name) DO UPDATE SET hash = excluded.hash",
  ).run(name, hash, Date.now());
  // Cambiar la contraseña cierra las sesiones abiertas de ese usuario.
  db.prepare("DELETE FROM sessions WHERE user_id = (SELECT id FROM users WHERE name = ?)").run(name);
}

export function login(name: string, password: string): string | null {
  const u = db.prepare("SELECT id, hash FROM users WHERE name = ?").get(name) as { id: number; hash: string } | undefined;
  // Con usuario inexistente se calcula igualmente un hash para no delatarlo por el tiempo de respuesta.
  const ok = u ? verifyPassword(password, u.hash) : (verifyPassword(password, DUMMY), false);
  if (!u || !ok) return null;
  const token = randomBytes(32).toString("base64url");
  const now = Date.now();
  db.prepare("INSERT INTO sessions (token_hash, user_id, created_at, last_seen) VALUES (?, ?, ?, ?)").run(sha(token), u.id, now, now);
  return token;
}
const DUMMY = hashPassword(randomBytes(12).toString("hex"));

export function sessionUser(token: string | undefined): { id: number; name: string } | null {
  if (!token) return null;
  const row = db
    .prepare("SELECT u.id, u.name, s.last_seen FROM sessions s JOIN users u ON u.id = s.user_id WHERE s.token_hash = ?")
    .get(sha(token)) as { id: number; name: string; last_seen: number } | undefined;
  if (!row) return null;
  const now = Date.now();
  if (now - row.last_seen > SESSION_DAYS * 86400_000) {
    logout(token);
    return null;
  }
  if (now - row.last_seen > 3600_000) db.prepare("UPDATE sessions SET last_seen = ? WHERE token_hash = ?").run(now, sha(token));
  return { id: row.id, name: row.name };
}

export function logout(token: string | undefined): void {
  if (token) db.prepare("DELETE FROM sessions WHERE token_hash = ?").run(sha(token));
}

/** Frena los intentos de contraseña: 8 fallos por IP cada 15 minutos. */
const fails = new Map<string, number[]>();
export function loginBlocked(ip: string): boolean {
  const now = Date.now();
  const list = (fails.get(ip) ?? []).filter((t) => now - t < 15 * 60_000);
  fails.set(ip, list);
  return list.length >= 8;
}
export function loginFailed(ip: string): void {
  const list = fails.get(ip) ?? [];
  list.push(Date.now());
  fails.set(ip, list);
}
