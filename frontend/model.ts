export type Staff = {
  name: string;
  job: string;
  login: string;
  enabled: boolean;
};
export const today = () =>
  new Date().toLocaleDateString("sv-SE", { timeZone: "Asia/Kolkata" });
export const day = (d: string) =>
  d
    ? new Date(d.slice(0, 10) + "T12:00").toLocaleDateString("en-GB", {
        day: "numeric",
        month: "short",
        year: d.slice(0, 4) !== today().slice(0, 4) ? "numeric" : undefined,
      })
    : "—";
export const initial = (name: string) =>
  name
    .split(" ")
    .map((n) => n[0])
    .slice(0, 2)
    .join("");
export const owner = (w: Workspace, key: string) =>
  w.team.find((t) => t.login === key)?.name || key;
export const fields = (form: HTMLFormElement) =>
  Object.fromEntries(new FormData(form)) as Record<string, string>;
export const session = { user: "", token: "", demo: false };
export async function api(path: string, body?: unknown) {
  const form = body instanceof FormData || body instanceof URLSearchParams;
  const r = await fetch(
    path,
    body
      ? {
          method: "POST",
          headers: {
            "X-CSRF-TOKEN": session.token,
            ...(form ? {} : { "Content-Type": "application/json" }),
          },
          body: form ? body : JSON.stringify(body),
        }
      : {},
  );
  const data = await r.json().catch(() => null);
  if (!r.ok) {
    if (r.status === 401 && path != "/login") location.reload();
    throw Error(
      data?.error ||
        (r.status === 401
          ? "Check your username and password."
          : r.status === 403
            ? "Permission denied or session expired. Sign in again."
            : "Unable to save. Check the fields or refresh."),
    );
  }
  return data;
}

export const jobs = ["Admin", "Head", "Manager", "Executive"];
export const stages = [
  "New enquiry",
  "Contacted",
  "Interested",
  "Meeting",
  "Application",
  "Signed",
  "Not interested",
  "Do not contact",
];
export type Lead = {
  id: string;
  rev: number;
  phone: string;
  name: string;
  city: string;
  state: string;
  source: string;
  business: string;
  investment: string;
  consent: boolean;
  owner: string;
  stage: string;
  next: string;
  due: string;
  created: string;
  corrections?: Record<number, { by: string; at: string; text: string }[]>;
  history: { by: string; at: string; text: string }[];
};
export type Asset = { id: string; title: string; kind: string };
export type Workspace = {
  me: Staff;
  team: Staff[];
  leads: Lead[];
  assets: Asset[];
  links: boolean;
  audit: { actor: string; event: string; happened: string }[];
};
export const stamp = (offset = 0) =>
  new Date(Date.now() + (330 + offset) * 60000).toISOString().slice(0, 16);
export const when = (s: string) =>
  s
    ? (s.startsWith(today()) ? "Today" : day(s)) + " · " + s.slice(11)
    : "Closed";
export const manager = (w: Workspace) => w.me.job !== "Executive";
