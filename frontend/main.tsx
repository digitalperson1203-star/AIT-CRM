import React, { useState, useEffect, useRef } from "react";
import { createRoot } from "react-dom/client";
import {
  X,
  LayoutDashboard,
  CalendarClock,
  Users,
  Images,
  Settings2,
  LogOut,
  PanelLeft,
  Search,
  Pencil,
  Plus,
  RefreshCw,
  ArrowRight,
  ChevronRight,
  MapPin,
  Phone,
  MessageCircle,
  Bell,
  Clock,
  FileText,
  Download,
  Check,
  ArrowUpRight,
  Share2,
  Trash2,
} from "lucide-react";
import "@fontsource-variable/inter";
import "./style.css";
import {
  Workspace,
  Lead,
  Asset,
  api,
  fields,
  session,
  owner,
  today,
  stamp,
  when,
  initial,
  jobs,
  stages,
  manager,
  day,
} from "./model";
export type Save = (path: string, body: unknown) => Promise<void>;
export function Sheet({
  title,
  close,
  children,
}: {
  title: string;
  close: () => void;
  children: React.ReactNode;
}) {
  return (
    <dialog
      aria-label={title}
      onCancel={close}
      ref={(el) => {
        if (el && !el.open) el.showModal();
      }}
    >
      <div className="between cap">
        <h2>{title}</h2>
        <button aria-label="Close" onClick={close}>
          <X />
        </button>
      </div>
      {children}
    </dialog>
  );
}
function Brand() {
  return (
    <div className="brand">
      <img src="/logo.png" alt="AIT" />
      <b>AIT</b>
      <span>
        World
        <br />
        Automation
      </span>
    </div>
  );
}
function Login({ refresh }: { refresh: () => Promise<void> }) {
  const [err, set] = useState(""),
    [busy, wait] = useState(false);
  async function login(username: string, password: string) {
    wait(true);
    try {
      await api("/login", new URLSearchParams({ username, password }));
      await refresh();
    } catch (e) {
      set((e as Error).message);
    } finally {
      wait(false);
    }
  }
  return (
    <div className="login">
      <div className="cover">
        <Brand />
        <div className="panelArt">
          <i />
          <i />
          <i />
          <i />
          <i />
          <i />
        </div>
        <div>
          <small>AIT WORLD AUTOMATION</small>
          <h1>Franchise partnerships</h1>
        </div>
      </div>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const f = fields(e.currentTarget);
          login(f.username, f.password);
        }}
      >
        <Brand />
        <h1>Welcome back</h1>
        <p>Sign in to your AIT workspace.</p>
        <label>
          Username
          <input name="username" autoComplete="username" required />
        </label>
        <label>
          Password
          <input
            name="password"
            type="password"
            autoComplete="current-password"
            required
          />
        </label>
        {err && <p role="alert">{err}</p>}
        <button className="primary" disabled={busy}>
          Sign in <ArrowRight />
        </button>
        {session.demo && (
          <>
            <button
              type="button"
              className="secondary"
              disabled={busy}
              onClick={() => login("admin", "AIT-demo-only")}
            >
              Explore demo
            </button>
            <small>Local demo · Fictional records only</small>
          </>
        )}
      </form>
    </div>
  );
}
function Team({ w, save }: { w: Workspace; save: Save }) {
  const [key, choose] = useState("");
  const user = w.team.find((u) => u.login === key);
  return (
    <>
      <article>
        <h2>Team directory</h2>
        {w.team.map((t) => (
          <div className="task" key={t.login}>
            <i className="avatar">{initial(t.name)}</i>
            {t.name}
            <time>
              {t.job} {!t.enabled && "· Disabled"}
            </time>
            {w.me.job === "Admin" && (
              <button
                className="link"
                aria-label={"Edit account " + t.name}
                onClick={() => {
                  choose(t.login);
                  requestAnimationFrame(() =>
                    document
                      .querySelector<HTMLInputElement>(
                        "#account input[name=name]",
                      )
                      ?.focus(),
                  );
                }}
              >
                <Pencil /> Edit
              </button>
            )}
          </div>
        ))}
      </article>
      {w.me.job === "Admin" && (
        <>
          <article>
            <div className="between">
              <h2>User access</h2>
              <select
                aria-label="Edit account"
                value={key}
                onChange={(e) => choose(e.target.value)}
              >
                <option value="">New account</option>
                {w.team.map((t) => (
                  <option key={t.login} value={t.login}>
                    {t.name}
                  </option>
                ))}
              </select>
            </div>
            <form
              id="account"
              key={key}
              onSubmit={(e) => {
                e.preventDefault();
                const f = fields(e.currentTarget);
                save("/api/team", { ...f, enabled: f.enabled === "on" });
                e.currentTarget.reset();
              }}
            >
              <div className="fields">
                <label>
                  Username
                  <input
                    name="login"
                    required
                    readOnly={!!user}
                    defaultValue={key}
                  />
                </label>
                <label>
                  Name
                  <input name="name" required defaultValue={user?.name} />
                </label>
                <label>
                  Role
                  <select name="job" defaultValue={user?.job || "Executive"}>
                    {jobs.map((j) => (
                      <option key={j}>{j}</option>
                    ))}
                  </select>
                </label>
                <label>
                  New password
                  <input
                    name="password"
                    autoComplete="new-password"
                    minLength={14}
                    required={!user}
                    type="password"
                  />
                </label>
                <label>
                  <input
                    type="checkbox"
                    name="enabled"
                    defaultChecked={user?.enabled ?? true}
                  />{" "}
                  Active
                </label>
              </div>
              <button className="primary">Save account</button>
            </form>
          </article>
          <article>
            <h2>Recent audit events</h2>
            {w.audit.map((a, i) => (
              <div className="event" key={i}>
                <small>
                  {a.actor} · {new Date(a.happened).toLocaleString()}
                </small>
                {a.event}
              </div>
            ))}
          </article>
        </>
      )}
    </>
  );
}
const nav = {
  Today: LayoutDashboard,
  Prospects: Users,
  "Follow-ups": CalendarClock,
  "Media library": Images,
  Team: Settings2,
};
const endpoint = "/api/franchise";
const nextActions = [
  "Introduction call",
  "Phone call",
  "WhatsApp follow-up",
  "Send pamphlet",
  "Share company profile",
  "Discuss territory",
  "Discuss investment",
  "Schedule meeting",
  "Video meeting",
  "Office visit",
  "Review application",
];
function Reminder({
  l,
  preserve = false,
  futureOnly = false,
}: {
  l?: Lead;
  preserve?: boolean;
  futureOnly?: boolean;
}) {
  const [action, setAction] = useState(
    l?.next || (futureOnly ? "Phone call" : nextActions[0]),
  );
  const [custom, setCustom] = useState("");
  const options =
    l?.next && !nextActions.includes(l.next)
      ? [l.next, ...nextActions]
      : nextActions;
  return (
    <>
      <label>
        Next action
        <select
          name={action ? "next" : undefined}
          value={action}
          onChange={(e) => setAction(e.target.value)}
        >
          {options.map((t) => (
            <option key={t}>{t}</option>
          ))}
          <option value="">Custom action…</option>
        </select>
      </label>
      <label>
        Reminder · India time
        <input
          name="due"
          type="datetime-local"
          required
          min={futureOnly ? stamp(1) : undefined}
          defaultValue={
            l?.due && (preserve || l.due > stamp()) ? l.due : stamp(60)
          }
        />
      </label>
      {!action && (
        <label style={{ gridColumn: "1 / -1" }}>
          Custom action
          <input
            required
            name="next"
            maxLength={120}
            pattern=".*\S.*"
            value={custom}
            onChange={(e) => setCustom(e.target.value)}
          />
        </label>
      )}
    </>
  );
}
function Profile({ w, l, save }: { w: Workspace; l?: Lead; save: Save }) {
  const admin = !!l && w.me.job === "Admin";
  const [stage, setStage] = useState(l?.stage || stages[0]);
  const [scheduled, setScheduled] = useState(!!l?.due);
  const [phone, setPhone] = useState(l?.phone || "");
  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        const f = fields(e.currentTarget);
        save(endpoint, {
          ...f,
          consent: f.consent === "on",
          command: admin ? "adminEdit" : "edit",
          id: l?.id,
          rev: l?.rev,
        });
      }}
    >
      <div className="fields">
        {(
          [
            ["name", "Full name"],
            ["phone", "Mobile / WhatsApp"],
            ["city", "Preferred city or district"],
            ["state", "State"],
            ["business", "Business background"],
            ["investment", "Investment range"],
          ] as const
        ).map(([k, t]) => (
          <label key={k}>
            {t}
            <input
              required={["name", "phone", "city"].includes(k)}
              name={k}
              type={k === "phone" ? "tel" : "text"}
              defaultValue={l?.[k]}
              onChange={
                k === "phone" ? (e) => setPhone(e.target.value) : undefined
              }
            />
          </label>
        ))}
        <label>
          Enquiry source
          <select name="source" defaultValue={l?.source}>
            {[
              "WhatsApp",
              "Phone call",
              "Website",
              "Instagram",
              "Facebook",
              "Referral",
              "Trade fair",
              "Walk-in",
              "Other",
            ].map((v) => (
              <option key={v}>{v}</option>
            ))}
          </select>
        </label>
        {manager(w) && (
          <label>
            Assigned to
            <select name="owner" defaultValue={l?.owner || w.me.login}>
              {w.team
                .filter((t) => t.enabled)
                .map((t) => (
                  <option key={t.login} value={t.login}>
                    {t.name}
                  </option>
                ))}
            </select>
          </label>
        )}
        {admin && (
          <>
            <label>
              Enquiry date
              <input
                name="created"
                type="date"
                required
                max={today()}
                defaultValue={l.created}
              />
            </label>
            <label>
              Interest stage
              <select
                name="stage"
                value={stage}
                onChange={(e) => setStage(e.target.value)}
              >
                {stages.map((v) => (
                  <option key={v}>{v}</option>
                ))}
              </select>
            </label>
            {stages.indexOf(stage) < 5 ? (
              <>
                <label style={{ gridColumn: "1 / -1" }}>
                  <input
                    type="checkbox"
                    checked={scheduled}
                    onChange={(e) => setScheduled(e.target.checked)}
                  />{" "}
                  Schedule reminder
                </label>
                {scheduled && <Reminder l={l} preserve />}
              </>
            ) : (
              <small>Saving this stage clears the reminder.</small>
            )}
          </>
        )}
        {!l && <Reminder />}
      </div>
      <label>
        <input
          type="checkbox"
          name="consent"
          key={phone + String(stage === "Do not contact")}
          defaultChecked={
            phone === l?.phone && l?.consent && stage !== "Do not contact"
          }
          disabled={stage === "Do not contact"}
        />{" "}
        This person agreed to receive franchise details on WhatsApp.
      </label>
      <label>
        Notes
        <textarea name="note" placeholder="What are they looking for?" />
      </label>
      <button className="primary">{l ? "Save profile" : "Add prospect"}</button>
    </form>
  );
}
const fileUrl = (id: string) => "/api/library/" + id;
function Media({
  w,
  save,
  pick,
}: {
  w: Workspace;
  save: Save;
  pick?: (a: Asset) => void;
}) {
  return (
    <>
      {manager(w) && (
        <article>
          <h2>Upload company material</h2>
          <p>
            Use approved franchise pamphlets, company photos and presentations.
            Up to 5 MB each.
          </p>
          <form
            className="upload"
            onSubmit={(e) => {
              e.preventDefault();
              const f = e.currentTarget;
              save("/api/library", new FormData(f));
            }}
          >
            <label>
              Title
              <input
                required
                name="title"
                placeholder="e.g. Franchise brochure · Hindi"
                maxLength={100}
              />
            </label>
            <label>
              Image or PDF
              <input
                required
                type="file"
                name="file"
                accept="image/jpeg,image/png,application/pdf"
              />
            </label>
            <button className="primary">
              <Plus />
              Upload
            </button>
          </form>
        </article>
      )}
      <div className="library">
        {w.assets.map((a) => (
          <article key={a.id}>
            <Preview a={a} />
            <h3>{a.title}</h3>
            {w.me.job === "Admin" && (
              <details>
                <summary>Edit material</summary>
                <form
                  onSubmit={(e) => {
                    e.preventDefault();
                    save("/api/library", new FormData(e.currentTarget));
                  }}
                >
                  <input type="hidden" name="assetId" value={a.id} />
                  <label>
                    Material title
                    <input
                      name="title"
                      required
                      maxLength={100}
                      defaultValue={a.title}
                    />
                  </label>
                  <label>
                    Replace file (optional)
                    <input
                      name="file"
                      type="file"
                      accept="image/jpeg,image/png,application/pdf"
                    />
                  </label>
                  <small>
                    Replacing a file revokes its existing share links.
                  </small>
                  <button className="primary">Save material</button>
                </form>
              </details>
            )}
            <small>{a.kind.split("/")[1].toUpperCase()}</small>
            <div className="actions">
              {pick && (
                <button className="wa" onClick={() => pick(a)}>
                  <Share2 />
                  Share
                </button>
              )}
              <a
                href={fileUrl(a.id)}
                download={a.title + "." + a.kind.split("/")[1]}
                aria-label={"Download " + a.title}
              >
                <Download />
              </a>
              {manager(w) && (
                <button
                  aria-label={"Remove " + a.title}
                  onClick={() => {
                    if (
                      confirm(
                        "Permanently remove " +
                          a.title +
                          " and disable its shared links?",
                      )
                    )
                      save(fileUrl(a.id) + "/remove", {});
                  }}
                >
                  <Trash2 />
                </button>
              )}
            </div>
          </article>
        ))}
      </div>
      {!w.assets.length && (
        <article className="empty">
          <Images />
          <h2>No company files yet</h2>
          <p>
            Images and pamphlets uploaded by a manager will appear here for
            everyone on the team.
          </p>
        </article>
      )}
    </>
  );
}
function Preview({ a }: { a: Asset }) {
  return a.kind === "application/pdf" ? (
    <div className="pdf">
      <FileText />
      PDF
    </div>
  ) : (
    <img className="photo" alt={a.title} src={fileUrl(a.id)} />
  );
}
const mobileWhatsApp =
  /Android|iPhone|iPad|iPod/i.test(navigator.userAgent) ||
  (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
function chatUrl(l: Lead, body = "") {
  const number = "91" + l.phone;
  const query = body ? "text=" + encodeURIComponent(body) : "";
  if (mobileWhatsApp)
    return "https://wa.me/" + number + (query ? "?" + query : "");
  const base =
    localStorage.getItem("ait-chat") === "app"
      ? "whatsapp://send?phone="
      : "https://web.whatsapp.com/send?phone=";
  return base + number + (query ? "&" + query : "");
}
function Chat({ l, label = false }: { l: Lead; label?: boolean }) {
  const reason = l.phone.startsWith("0000")
    ? "Demo number"
    : !l.consent || l.stage === "Do not contact"
      ? "WhatsApp permission required"
      : "";
  const content = (
    <>
      <MessageCircle />
      {label && " WhatsApp"}
    </>
  );
  if (reason)
    return (
      <button
        disabled
        className="chat"
        aria-label={"WhatsApp " + l.name + " · " + reason}
        title={reason}
      >
        {content}
      </button>
    );
  const href = chatUrl(l);
  return (
    <a
      className="chat"
      aria-label={"WhatsApp " + l.name}
      title={"Open WhatsApp chat with " + l.name}
      href={href}
      target={href.startsWith("https://web.") ? "_blank" : "_self"}
      rel="noopener noreferrer"
      onClick={(e) => e.stopPropagation()}
    >
      {content}
    </a>
  );
}
function Complete({ l, save }: { l: Lead; save: Save }) {
  const [again, schedule] = useState(true);
  return (
    <form
      onSubmit={(e) => {
        e.preventDefault();
        save(endpoint, {
          id: l.id,
          rev: l.rev,
          command: "complete",
          ...fields(e.currentTarget),
        });
      }}
    >
      <div className="next">
        <b>{l.next}</b>
        <p>
          {when(l.due)} IST · {l.city}
        </p>
      </div>
      <label>
        Outcome or notes
        <textarea
          name="note"
          maxLength={2000}
          placeholder="What did you discuss?"
        />
      </label>
      <label>
        <input
          type="checkbox"
          checked={again}
          onChange={(e) => schedule(e.target.checked)}
        />{" "}
        Schedule the next action
      </label>
      {again ? (
        <div className="fields">
          <Reminder futureOnly />
        </div>
      ) : (
        <p>The prospect stays open without a reminder.</p>
      )}
      <button className="primary">
        <Check />
        {again ? "Complete & schedule" : "Mark completed"}
      </button>
    </form>
  );
}
function WhatsApp({
  w,
  l,
  save,
  selected,
  refresh,
}: {
  w: Workspace;
  l: Lead;
  save: Save;
  selected: string;
  refresh: () => Promise<void>;
}) {
  const [id, choose] = useState(selected),
    [text, write] = useState(
      "Hello " +
        l.name.split(" ")[0] +
        ", thank you for your interest in an AIT World Automation franchise in " +
        l.city +
        ". When would be a good time for a short call?",
    );
  const [status, tell] = useState(""),
    [file, fileSet] = useState<File>(),
    [link, linkSet] = useState(""),
    [running, wait] = useState(false);
  const a = w.assets.find((m) => m.id === id);
  useEffect(() => {
    let stop = false;
    fileSet(undefined);
    linkSet("");
    tell("");
    if (a)
      fetch(fileUrl(a.id))
        .then(async (r) => {
          if (!r.ok) throw Error();
          const b = await r.blob();
          if (!stop)
            fileSet(
              new File([b], a.title + "." + a.kind.split("/")[1], {
                type: a.kind,
              }),
            );
        })
        .catch(() => tell("File unavailable. Please refresh."));
    return () => {
      stop = true;
    };
  }, [id]);
  if (!l.consent || l.stage === "Do not contact")
    return (
      <p>WhatsApp is off. Record permission under Profile before sharing.</p>
    );
  const demo = l.phone.startsWith("0000");
  const body = text + (link ? "\n" + link : "");
  const href = chatUrl(l, body);
  async function prepare() {
    wait(true);
    try {
      const result = await api(endpoint, {
        command: "share",
        id: l.id,
        rev: l.rev,
        asset: id,
        note: text,
      });
      linkSet(result.url);
      await refresh();
      tell("Draft recorded. Confirm after sending it in WhatsApp.");
    } catch (e) {
      tell((e as Error).message);
    } finally {
      wait(false);
    }
  }
  async function copy() {
    try {
      const bmp = await createImageBitmap(file!);
      const c = document.createElement("canvas");
      c.width = bmp.width;
      c.height = bmp.height;
      c.getContext("2d")!.drawImage(bmp, 0, 0);
      bmp.close();
      const png = await new Promise<Blob>((ok, err) =>
        c.toBlob((b) => (b ? ok(b) : err())),
      );
      await navigator.clipboard.write([
        new ClipboardItem({ "image/png": png }),
      ]);
      tell("Image copied. Paste it into the WhatsApp chat.");
    } catch {
      tell("Clipboard unavailable. Download and attach the image instead.");
    }
  }
  return (
    <div className="composer">
      <label>
        WhatsApp message
        <textarea
          value={text}
          maxLength={2000}
          onChange={(e) => write(e.target.value)}
        />
      </label>
      <div className="actions">
        {["Introduction", "Follow-up", "Pamphlet"].map((n, i) => (
          <button
            key={n}
            className="secondary"
            onClick={() =>
              write(
                "Hello " +
                  l.name.split(" ")[0] +
                  ", " +
                  [
                    "thank you for your interest in an AIT World Automation franchise in " +
                      l.city +
                      ". When can we speak?",
                    "I’m following up on our conversation about opening an AIT franchise in " +
                      l.city +
                      ". What questions can I help with?",
                    "here are the AIT World Automation franchise details we discussed. Please let me know when you’d like to go through them together.",
                  ][i],
              )
            }
          >
            {n}
          </button>
        ))}
      </div>
      <label>
        Company material
        <select value={id} onChange={(e) => choose(e.target.value)}>
          <option value="">Message only</option>
          {w.assets.map((m) => (
            <option key={m.id} value={m.id}>
              {m.title}
            </option>
          ))}
        </select>
      </label>
      {a && (
        <>
          <Preview a={a} />
          <div className="actions">
            {file && navigator.canShare?.({ files: [file] }) && (
              <button
                className="wa"
                onClick={async () => {
                  try {
                    await navigator.share({ files: [file], text });
                    tell(
                      "Confirm the recipient and send in WhatsApp Business.",
                    );
                  } catch {
                    tell("Sharing cancelled.");
                  }
                }}
              >
                <Share2 />
                Share file via app
              </button>
            )}
            {file && a.kind.startsWith("image") && (
              <button className="secondary" onClick={copy}>
                Copy image
              </button>
            )}
            <a
              href={fileUrl(id)}
              download={a.title + "." + a.kind.split("/")[1]}
            >
              <Download />
              Download
            </a>
          </div>
          <p>
            {w.links
              ? "Prepare a 72-hour link anyone with the link can open."
              : "On desktop, copy the image or download the file, then paste or attach it in WhatsApp. Opening the chat includes text only."}
          </p>
        </>
      )}
      {demo && (
        <p>
          Fictional number. Calls and WhatsApp chats are disabled for this
          sample.
        </p>
      )}
      <div className="actions">
        <button
          className="secondary"
          disabled={running || !text.trim()}
          onClick={prepare}
        >
          {a && w.links ? "Prepare 72-hour link" : "Record draft"}
        </button>
        {!demo && (
          <a
            className="wa"
            target={href.startsWith("https://web.") ? "_blank" : "_self"}
            rel="noreferrer"
            href={href}
          >
            <MessageCircle />
            Open WhatsApp
          </a>
        )}
      </div>
      {link && <p>Link added to WhatsApp text · valid 72 hours.</p>}
      {status && <p aria-live="polite">{status}</p>}
      <button
        className="link"
        disabled={demo || running}
        onClick={() => {
          if (
            confirm(
              "Have you sent this message" +
                (a ? " and " + a.title : "") +
                " to " +
                l.name +
                "?",
            )
          )
            save(endpoint, {
              command: "sent",
              id: l.id,
              rev: l.rev,
              asset: id,
              note: text,
            });
        }}
      >
        <Check />
        Log as sent
      </button>
    </div>
  );
}
function Detail({
  w,
  l,
  save,
  tab,
  setTab,
  asset,
  refresh,
}: {
  w: Workspace;
  l: Lead;
  save: Save;
  tab: string;
  setTab: (s: string) => void;
  asset: string;
  refresh: () => Promise<void>;
}) {
  const [stage, setStage] = useState(l.stage);
  return (
    <>
      <div className="profile">
        <div>
          <strong>{l.city}</strong>
          <p>
            {l.phone} · {owner(w, l.owner)}
          </p>
        </div>
        <span className="pill">{l.stage}</span>
      </div>
      <div className="tabs">
        {["Follow-up", "WhatsApp", "History", "Profile"].map((name) => (
          <button
            key={name}
            aria-pressed={tab === name}
            onClick={() => setTab(name)}
          >
            {name === "Profile" && w.me.job === "Admin" ? "Edit profile" : name}
          </button>
        ))}
      </div>
      {tab === "Profile" && <Profile w={w} l={l} save={save} />}
      {tab === "WhatsApp" && (
        <WhatsApp w={w} l={l} save={save} selected={asset} refresh={refresh} />
      )}
      {tab === "History" &&
        l.history
          .slice()
          .reverse()
          .map((h, i) => {
            const index = l.history.length - i - 1;
            const versions = l.corrections?.[index] || [];
            const notes =
              versions.at(-1)?.text ?? h.text.split("\n").slice(1).join("\n");
            return (
              <div className="event" key={i}>
                <small>
                  {owner(w, h.by)} ·{" "}
                  {new Date(h.at).toLocaleString("en-IN", {
                    timeZone: "Asia/Kolkata",
                  })}{" "}
                  IST
                </small>
                {"#" + (index + 1) + " " + h.text.split("\n")[0]}
                {notes && <p>{notes}</p>}
                {!!versions.length && (
                  <details>
                    <summary>Edited notes</summary>
                    {[h, ...versions].map((v, j) => (
                      <p key={j}>
                        {owner(w, v.by)} /{" "}
                        {new Date(v.at).toLocaleString("en-IN", {
                          timeZone: "Asia/Kolkata",
                        })}{" "}
                        IST
                        <br />
                        {j
                          ? v.text
                          : v.text.split("\n").slice(1).join("\n") ||
                            "No original notes"}
                      </p>
                    ))}
                  </details>
                )}
                {w.me.job === "Admin" && (
                  <details>
                    <summary>Edit notes</summary>
                    <form
                      onSubmit={(e) => {
                        e.preventDefault();
                        save(endpoint, {
                          command: "correct",
                          id: l.id,
                          rev: l.rev,
                          entryIndex: index,
                          correction: fields(e.currentTarget).correction,
                        });
                      }}
                    >
                      <textarea
                        aria-label="Corrected notes"
                        name="correction"
                        required
                        maxLength={2000}
                        defaultValue={notes}
                      />
                      <button className="primary">Save correction</button>
                    </form>
                  </details>
                )}
              </div>
            );
          })}
      {tab === "Follow-up" && (
        <>
          <div className="facts">
            <span>
              <small>Background</small>
              {l.business || "—"}
            </span>
            <span>
              <small>Investment</small>
              {l.investment || "—"}
            </span>
            <span>
              <small>Source</small>
              {l.source} · {day(l.created)}
            </span>
            <span>
              <small>WhatsApp permission</small>
              {l.consent ? "Yes" : "No"}
            </span>
          </div>
          {l.due && (
            <div className="next">
              <b>{l.next}</b>
              <p>{when(l.due)} IST</p>
              <div className="actions">
                {!l.phone.startsWith("0000") && (
                  <a href={"tel:+91" + l.phone}>
                    <Phone />
                    Call
                  </a>
                )}
                <button onClick={() => setTab("complete")}>
                  <Check />
                  Complete
                </button>
                <button
                  onClick={() =>
                    save(endpoint, {
                      id: l.id,
                      rev: l.rev,
                      command: "snooze",
                      next: l.next,
                      due: stamp(30),
                    })
                  }
                >
                  <Clock />
                  Snooze 30 min
                </button>
              </div>
            </div>
          )}
          <div className="event">
            <small>Last update</small>
            {l.history.at(-1)?.text}
          </div>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              save(endpoint, {
                command: "log",
                id: l.id,
                rev: l.rev,
                ...fields(e.currentTarget),
              });
            }}
          >
            <div className="fields">
              <label>
                Interaction
                <select name="source">
                  {[
                    "Phone call",
                    "No answer",
                    "WhatsApp",
                    "Meeting",
                    "Office visit",
                    "Note",
                  ].map((n) => (
                    <option key={n}>{n}</option>
                  ))}
                </select>
              </label>
              <label>
                Interest stage
                <select
                  name="stage"
                  value={stage}
                  onChange={(e) => setStage(e.target.value)}
                >
                  {stages.map((n) => (
                    <option key={n}>{n}</option>
                  ))}
                </select>
              </label>
            </div>
            <label>
              Conversation notes
              <textarea
                name="note"
                required
                placeholder="What did you discuss? What did you promise to send?"
              />
            </label>
            {stages.indexOf(stage) < 5 ? (
              <div className="fields">
                <Reminder l={l} />
              </div>
            ) : (
              <p>
                Closing this enquiry clears the reminder.
                {stage === "Do not contact" &&
                  " This also turns off WhatsApp and revokes active links."}
              </p>
            )}
            <button className="primary">Save follow-up</button>
          </form>
        </>
      )}
    </>
  );
}
function App() {
  const [libraryVersion, setLibraryVersion] = useState(0);
  const [chatMode, setChatMode] = useState(
    localStorage.getItem("ait-chat") || "web",
  );
  const [w, set] = useState<Workspace>(),
    [ready, init] = useState(false),
    [page, change] = useState("Today"),
    [id, select] = useState(""),
    [tab, setTab] = useState("Follow-up"),
    [asset, pick] = useState(""),
    [mobile, menu] = useState(false),
    [compact, fold] = useState(false),
    [q, search] = useState(""),
    [ownerId, filter] = useState(""),
    [stage, choose] = useState(""),
    [err, fail] = useState(""),
    [busy, wait] = useState(false),
    [now, tick] = useState(stamp()),
    [toast, notify] = useState(""),
    [alerts, enable] = useState(localStorage.getItem("ait-alerts") === "yes");
  const shown = useRef(new Set<string>());
  async function reload() {
    Object.assign(session, await api("/api/session"));
    if (session.user) {
      const data: Workspace = await api(endpoint);
      let batch = data.leads;
      while (batch.length === 150) {
        batch = (await api(endpoint + "?after=" + batch[149].id)).leads;
        data.leads.push(...batch);
      }
      data.leads.sort((a, b) => (a.due || "z").localeCompare(b.due || "z"));
      set(data);
    } else set(undefined);
    init(true);
    tick(stamp());
  }
  useEffect(() => {
    reload().catch((e) => fail(e.message));
    const t = setInterval(() => tick(stamp()), 15000);
    return () => clearInterval(t);
  }, []);
  useEffect(() => {
    if (
      !w ||
      !alerts ||
      !("Notification" in window) ||
      Notification.permission !== "granted"
    )
      return;
    const due = w.leads.filter(
      (l) => l.due && l.due <= now && !shown.current.has(l.id + l.due),
    );
    if (due.length) {
      due.forEach((l) => shown.current.add(l.id + l.due));
      try {
        const n = new Notification("AIT franchise follow-up", {
          body: due.length + " follow-up(s) due. Open your queue.",
          tag: "ait-due",
        });
        n.onclick = () => {
          window.focus();
          go("Follow-ups");
        };
      } catch {
        enable(false);
      }
    }
  }, [now, w, alerts]);
  function close() {
    select("");
    pick("");
    fail("");
  }
  function go(name: string) {
    change(name);
    search("");
    choose("");
    filter("");
    menu(false);
    close();
    window.scrollTo(0, 0);
  }
  function open(l: Lead, t = "Follow-up", a = "") {
    fail("");
    select(l.id);
    setTab(t);
    pick(a);
  }
  const save: Save = async (path, body) => {
    if (busy) return;
    wait(true);
    fail("");
    try {
      await api(path, body);
      if (path === "/api/library") setLibraryVersion((v) => v + 1);
      close();
      await reload();
      notify(tab === "complete" && id ? "Follow-up completed" : "Saved");
      setTimeout(() => notify(""), 2200);
    } catch (e) {
      fail((e as Error).message);
    } finally {
      wait(false);
    }
  };
  async function toggle() {
    if (alerts) {
      enable(false);
      localStorage.removeItem("ait-alerts");
      return;
    }
    if (
      "Notification" in window &&
      (await Notification.requestPermission()) === "granted"
    ) {
      enable(true);
      localStorage.setItem("ait-alerts", "yes");
    } else
      fail("Browser notifications unavailable. Reminders still appear here.");
  }
  if (!ready) return <p>{err || "Opening franchise workspace…"}</p>;
  if (!w) return <Login refresh={reload} />;
  const lead = w.leads.find((l) => l.id === id);
  const rows = w.leads.filter(
    (l) =>
      (!ownerId || l.owner === ownerId) &&
      (!stage || l.stage === stage) &&
      [l.name, l.phone, l.city, l.state, l.business, l.source]
        .join(" ")
        .toLowerCase()
        .includes(q.trim().toLowerCase()),
  );
  const openLeads = rows.filter((l) => stages.indexOf(l.stage) < 5),
    completed = rows
      .flatMap((l) =>
        l.history
          .filter(
            (h) =>
              h.text.startsWith("Completed: ") &&
              new Date(h.at).toLocaleDateString("sv-SE", {
                timeZone: "Asia/Kolkata",
              }) === now.slice(0, 10),
          )
          .map((h) => ({ l, h })),
      )
      .sort((a, b) => b.h.at.localeCompare(a.h.at)),
    active = rows.filter((l) => l.due),
    scheduled = active.filter((l) => l.due.startsWith(now.slice(0, 10))),
    earlier = active.filter((l) => l.due.slice(0, 10) < now.slice(0, 10)),
    late = active.filter((l) => l.due < now),
    todayList = active.filter((l) => l.due.startsWith(today()) && l.due >= now),
    future = active.filter((l) => l.due.slice(0, 10) > today());
  const home = page === "Today",
    library = page === "Media library",
    team = page === "Team";
  function editButton(l: Lead) {
    return (
      w?.me.job === "Admin" && (
        <button
          className="link"
          title="Edit prospect"
          aria-label={"Edit " + l.name}
          onClick={(e) => {
            e.stopPropagation();
            open(l, "Profile");
          }}
        >
          <Pencil />
        </button>
      )
    );
  }
  function list(arr: Lead[], timed = false) {
    return (
      <>
        {arr.map((l) => (
          <div
            className={timed ? "contactRow scheduled" : "contactRow"}
            key={l.id}
          >
            {timed && (
              <time
                dateTime={l.due + ":00+05:30"}
                className={l.due < now ? "late" : ""}
              >
                {l.due.slice(11)}
                <small>
                  {l.due < now
                    ? "Overdue"
                    : l.due === now
                      ? "Due now"
                      : "Upcoming"}
                </small>
              </time>
            )}
            <button className="identity" onClick={() => open(l)}>
              <i className={"avatar t" + (l.name.charCodeAt(0) % 5)}>
                {initial(l.name)}
              </i>
              <span>
                <strong>{l.name}</strong>
                <small>
                  {l.city} · {l.phone}
                </small>
              </span>
            </button>
            <button className="pending" onClick={() => open(l)}>
              <span>
                {l.next || l.stage}
                {!timed && (
                  <small className={l.due && l.due < now ? "late" : ""}>
                    {when(l.due)}
                  </small>
                )}
              </span>
            </button>
            <div className="quick">
              {editButton(l)}
              {l.stage !== "Do not contact" && !l.phone.startsWith("0000") && (
                <a
                  aria-label={"Call " + l.name}
                  title="Phone call"
                  href={"tel:+91" + l.phone}
                >
                  <Phone />
                </a>
              )}
              <Chat l={l} />
              <button
                className="finish"
                title="Complete follow-up"
                aria-label={"Complete follow-up for " + l.name}
                onClick={() => open(l, "complete")}
              >
                <Check />
                <span>Done</span>
              </button>
            </div>
          </div>
        ))}
        {!arr.length && <p className="empty">No matching follow-ups.</p>}
      </>
    );
  }
  return (
    <div
      className={
        "shell " + (compact ? "compact " : "") + (mobile ? "mobile" : "")
      }
    >
      {mobile && (
        <button
          className="shade"
          aria-label="Close menu"
          onClick={() => menu(false)}
        />
      )}
      <nav>
        <Brand />
        <div className="navgroup">Franchise desk</div>
        {Object.entries(nav).map(([name, Icon]) =>
          name === "Team" && !manager(w) ? null : (
            <button
              key={name}
              title={name}
              aria-label={name}
              aria-current={page === name ? "page" : undefined}
              onClick={() => go(name)}
            >
              <Icon />
              <span>{name}</span>
              {name === "Follow-ups" && (
                <em>{w.leads.filter((l) => l.due && l.due <= now).length}</em>
              )}
            </button>
          ),
        )}
        <div className="foot">
          <button
            aria-label="Sign out"
            onClick={async () => {
              await api("/logout", new URLSearchParams());
              location.reload();
            }}
          >
            <LogOut />
            <span>Sign out</span>
          </button>
        </div>
      </nav>
      <main>
        <header>
          <button
            aria-label="Toggle sidebar"
            onClick={() => (innerWidth <= 850 ? menu(!mobile) : fold(!compact))}
          >
            <PanelLeft />
          </button>
          <span>
            Franchise <ChevronRight />
            <b>{page}</b>
          </span>
          <div className="actions">
            {session.demo && <small className="demo">Demo</small>}
            <button
              aria-label="Refresh"
              onClick={() => reload().catch((e) => fail(e.message))}
            >
              <RefreshCw />
            </button>
            <button
              title="Reminders"
              aria-label="Reminders"
              onClick={() => go("Follow-ups")}
            >
              <Bell />
            </button>
            <i className="avatar">{initial(w.me.name)}</i>
            <div>
              {w.me.name}
              <small>{w.me.job}</small>
            </div>
          </div>
        </header>
        <div className="content">
          <div className="between heading">
            <div>
              <p>
                {new Date().toLocaleDateString("en-GB", {
                  timeZone: "Asia/Kolkata",
                  weekday: "long",
                  day: "numeric",
                  month: "long",
                  year: "numeric",
                })}{" "}
                · IST
              </p>
              <h1>{home ? "Franchise enquiries" : page}</h1>
            </div>
            {!library && !team && (
              <button
                className="primary"
                onClick={() => {
                  close();
                  select("new");
                }}
              >
                <Plus />
                Add prospect
              </button>
            )}
          </div>
          {err && !id && <p role="alert">{err}</p>}
          {!team && !library && (
            <div className="tools">
              <label className="search">
                <Search />
                <input
                  aria-label="Search"
                  placeholder="Name, mobile, city or source"
                  type="search"
                  value={q}
                  onChange={(e) => search(e.target.value)}
                />
              </label>
              {manager(w) && (
                <select
                  aria-label="Owner"
                  value={ownerId}
                  onChange={(e) => filter(e.target.value)}
                >
                  <option value="">All owners</option>
                  {w.team.map((t) => (
                    <option key={t.login} value={t.login}>
                      {t.name}
                    </option>
                  ))}
                </select>
              )}
              <select
                aria-label="Stage"
                value={stage}
                onChange={(e) => choose(e.target.value)}
              >
                <option value="">All stages</option>
                {stages.map((s) => (
                  <option key={s}>{s}</option>
                ))}
              </select>
              {!mobileWhatsApp && (
                <select
                  className="chatMode"
                  aria-label="Open WhatsApp in"
                  value={chatMode}
                  onChange={(e) => {
                    localStorage.setItem("ait-chat", e.target.value);
                    setChatMode(e.target.value);
                  }}
                >
                  <option value="web">WhatsApp Web</option>
                  <option value="app">WhatsApp Desktop app</option>
                </select>
              )}
            </div>
          )}
          {home ? (
            <>
              <div className="metrics">
                {[
                  ["Open enquiries", openLeads.length, "Prospects"],
                  ["Overdue", late.length, "Follow-ups"],
                  ["Today remaining", todayList.length, "Follow-ups"],
                  [
                    "Signed partners",
                    rows.filter((l) => l.stage === "Signed").length,
                    "Prospects",
                  ],
                ].map(([name, count, dest]) => (
                  <button
                    key={name}
                    onClick={() => {
                      change(String(dest));
                      if (name === "Signed partners") choose("Signed");
                    }}
                  >
                    <span>
                      {name}
                      <ArrowUpRight />
                    </span>
                    <strong
                      className={name === "Overdue" && count ? "late" : ""}
                    >
                      {count}
                    </strong>
                  </button>
                ))}
              </div>
              <div className="split franchise">
                <article>
                  <div className="between">
                    <h2>Today’s reminders · {scheduled.length}</h2>
                    <button
                      className="link"
                      onClick={() => change("Follow-ups")}
                    >
                      View all <ArrowRight />
                    </button>
                  </div>
                  <p>India time (IST) · {todayList.length} remaining</p>
                  {scheduled.length ? (
                    list(scheduled, true)
                  ) : (
                    <p className="empty">No follow-ups scheduled for today.</p>
                  )}
                  {completed.length > 0 && (
                    <details className="finished">
                      <summary>Completed today · {completed.length}</summary>
                      {completed.map(({ l, h }) => (
                        <button
                          key={l.id + h.at}
                          className="task"
                          onClick={() => open(l, "History")}
                        >
                          <Check />
                          <span>
                            {l.name}
                            <small>{h.text.split(" · scheduled")[0]}</small>
                          </span>
                          <time>
                            {new Date(h.at).toLocaleTimeString("en-GB", {
                              timeZone: "Asia/Kolkata",
                              hour: "2-digit",
                              minute: "2-digit",
                            })}
                          </time>
                        </button>
                      ))}
                    </details>
                  )}
                  {earlier.length > 0 && (
                    <details className="earlier">
                      <summary>
                        Overdue from earlier days · {earlier.length}
                      </summary>
                      {list(earlier)}
                    </details>
                  )}
                </article>
                <div>
                  <article>
                    <h2>Interest by stage</h2>
                    {stages.slice(0, 5).map((s, i) => {
                      const n = rows.filter((l) => l.stage === s).length;
                      return (
                        <button
                          className="level"
                          key={s}
                          onClick={() => {
                            change("Prospects");
                            choose(s);
                          }}
                        >
                          <span>{s}</span>
                          <span className="track">
                            <i
                              className={"t" + i}
                              style={{
                                width:
                                  (n / Math.max(1, active.length)) * 100 + "%",
                              }}
                            />
                          </span>
                          <b>{n}</b>
                        </button>
                      );
                    })}
                  </article>
                  <article>
                    <div className="between">
                      <h2>Company material</h2>
                      <Images />
                    </div>
                    <p>{w.assets.length} files · Images and PDF pamphlets</p>
                    <button
                      className="secondary"
                      onClick={() => go("Media library")}
                    >
                      Open library <ArrowRight />
                    </button>
                  </article>
                </div>
              </div>
            </>
          ) : team ? (
            <Team w={w} save={save} />
          ) : library ? (
            <Media
              key={libraryVersion}
              w={w}
              save={save}
              pick={(a) => {
                pick(a.id);
                select("recipient");
              }}
            />
          ) : page === "Follow-ups" ? (
            <>
              <article className="between">
                <div>
                  <h2>Browser reminders</h2>
                  <p>Keep this tab open for alerts. Reminder times use IST.</p>
                </div>
                <button className="secondary" onClick={toggle}>
                  <Bell />
                  {alerts ? "Turn off" : "Enable"}
                </button>
              </article>
              {[late, todayList, future].map((a, i) => (
                <article key={i}>
                  <h2>
                    {["Overdue", "Today remaining", "Upcoming"][i]} · {a.length}
                  </h2>
                  {list(a)}
                </article>
              ))}
            </>
          ) : (
            <article>
              <h2>{rows.length} prospects</h2>
              <div className="scroll">
                <table>
                  <thead>
                    <tr>
                      {[
                        "Name / Mobile",
                        "Territory",
                        "Interest stage",
                        "Next follow-up",
                        "Owner",
                        "Source",
                        "Contact",
                      ].map((s) => (
                        <th key={s}>{s}</th>
                      ))}
                    </tr>
                  </thead>
                  <tbody>
                    {rows.map((l) => (
                      <tr key={l.id} onClick={() => open(l)}>
                        <td>
                          <button>{l.name}</button>
                          <small>{l.phone}</small>
                        </td>
                        <td>
                          {l.city}
                          <small>{l.state}</small>
                        </td>
                        <td>
                          <span className={"pill t" + stages.indexOf(l.stage)}>
                            {l.stage}
                          </span>
                        </td>
                        <td>
                          {l.next}
                          <small>
                            {!l.due && stages.indexOf(l.stage) < 5
                              ? "Not scheduled"
                              : when(l.due)}
                          </small>
                        </td>
                        <td>{owner(w, l.owner)}</td>
                        <td>{l.source}</td>
                        <td>
                          {editButton(l)}
                          <Chat l={l} label />
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </article>
          )}
        </div>
      </main>
      {id && (
        <Sheet
          key={id}
          title={
            id === "new"
              ? "New franchise prospect"
              : id === "recipient"
                ? "Choose a WhatsApp recipient"
                : lead?.name || "Prospect unavailable"
          }
          close={close}
        >
          {err && <p role="alert">{err}</p>}
          <fieldset disabled={busy}>
            {id === "new" ? (
              <Profile w={w} save={save} />
            ) : id === "recipient" ? (
              <>
                <p>Only prospects with WhatsApp permission are listed.</p>
                {w.leads
                  .filter((l) => l.consent)
                  .map((l) => (
                    <button
                      className="task"
                      key={l.id}
                      onClick={() => open(l, "WhatsApp", asset)}
                    >
                      {l.name} · {l.city}
                      <time>{l.phone}</time>
                    </button>
                  ))}
              </>
            ) : (
              lead &&
              (tab === "complete" ? (
                <Complete l={lead} save={save} />
              ) : (
                <Detail
                  w={w}
                  l={lead}
                  save={save}
                  tab={tab}
                  setTab={setTab}
                  asset={asset}
                  refresh={reload}
                />
              ))
            )}
          </fieldset>
        </Sheet>
      )}
      {toast && <div role="status">{toast}</div>}
    </div>
  );
}
createRoot(document.getElementById("root")!).render(<App />);
