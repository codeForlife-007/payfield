export type Session = {
  email: string;
  role: "ADMIN" | "HR" | "EMPLOYEE";
  employeeId: number | null;
  accessToken: string;
};
let current: Session | null = null;
let pending: Promise<Session> | undefined;
export function snapshot() {
  return current;
}
const events = new EventTarget();
export function subscribe(listener: () => void) {
  events.addEventListener("session", listener);
  return () => events.removeEventListener("session", listener);
}
function publish(value: Session | null) {
  current = value;
  events.dispatchEvent(new Event("session"));
}
async function send(action: string, body?: unknown) {
  const hasBody = body !== undefined;
  const response = await fetch("/api/v1/auth/" + action, {
    method: "POST",
    headers: hasBody
      ? { "X-Payfield": "1", "Content-Type": "application/json" }
      : { "X-Payfield": "1" },
    body: hasBody ? JSON.stringify(body) : undefined,
  });
  if (!response.ok) {
    if (response.status === 401)
      throw new Error("Check your email and password or sign in again.");
    if (response.status === 429)
      throw new Error("Too many attempts. Try again in a minute.");
    throw new Error("Could not contact the sign-in service. Please retry.");
  }
  return response;
}
export async function login(email: string, password: string) {
  const response = await send("login", { email, password });
  publish(await response.json());
}
export function refresh() {
  if (!pending) {
    pending = send("refresh")
      .then(async (response) => {
        const next: Session = await response.json();
        publish(next);
        return next;
      })
      .catch((error) => {
        publish(null);
        throw error;
      })
      .finally(() => {
        pending = undefined;
      });
  }
  return pending;
}
export async function logout() {
  await pending?.catch(() => null);
  await send("logout");
  publish(null);
}
export async function authorized(path: string, options: RequestInit) {
  const before = current;
  if (!before) throw new Error("Sign in to continue.");
  const run = (session: Session) =>
    fetch("/api/v1/" + path, {
      ...options,
      headers: {
        ...options.headers,
        Authorization: "Bearer " + session.accessToken,
      },
    });
  const response = await run(before);
  if (response.status !== 401) return response;
  const next = current === before ? await refresh() : current;
  if (!next || next.email !== before.email || next.role !== before.role)
    throw new Error("Session changed. Please retry.");
  return run(next);
}
