import { EmployeesPage } from "./features/employees/EmployeesPage";
import { AttendancePage } from "./features/attendance/AttendancePage";
import { LeavePage } from "./features/leave/LeavePage";
import { PayrollPage } from "./features/payroll/PayrollPage";
import { money, today } from "./shared/format";
import { initialsFromEmail } from "./shared/validation";
import { createRoot } from "react-dom/client";
import { useState, useEffect, useSyncExternalStore } from "react";
import {
  request,
  type Employee,
  type Pay,
  type Leave,
  type Attendance,
} from "./api";
import "./style.css";
import { Login } from "./features/auth/Login";
import { Accounts } from "./features/auth/Accounts";
import { logout, refresh, snapshot, subscribe, type Session } from "./session";

function App() {
  const session = useSyncExternalStore(subscribe, snapshot);
  const [ready, setReady] = useState(false);
  useEffect(() => {
    refresh()
      .catch(() => null)
      .finally(() => setReady(true));
  }, []);
  if (!ready) {
    return (
      <main className="loading-screen" aria-busy="true">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true">
            P
          </span>
          <span>Payfield</span>
        </div>
        <p>Opening workspace…</p>
      </main>
    );
  }
  return session ? (
    <Workspace key={session.email + session.role} session={session} />
  ) : (
    <Login />
  );
}

function Workspace({ session }: { session: Session }) {
  const personal = session.role === "EMPLOYEE";
  const pages = personal
    ? ["Attendance", "Leave", "Payroll"]
    : ["Employees", "Attendance", "Leave", "Payroll"];
  if (session.role === "ADMIN") pages.push("Accounts");

  const [page, setPage] = useState(() => {
    const requested = window.location.hash.slice(1).toLowerCase();
    return pages.find((p) => p.toLowerCase() === requested) ?? pages[0];
  });
  const [date, setDate] = useState(today);
  const [month, setMonth] = useState(today.slice(0, 7));
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [attendance, setAttendance] = useState<Attendance[]>([]);
  const [leaves, setLeaves] = useState<Leave[]>([]);
  const [pay, setPay] = useState<Pay[]>([]);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [busy, setBusy] = useState(true);
  const [saving, setSaving] = useState(false);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    let current = true;
    setBusy(true);
    Promise.all([
      personal
        ? Promise.resolve([] as Employee[])
        : request<Employee[]>("employees"),
      request<Attendance[]>("attendance?date=" + date),
      request<Leave[]>("leaves"),
      request<Pay[]>("payroll?month=" + month),
    ])
      .then(([people, entries, requests, preview]) => {
        if (!current) return;
        setEmployees(people);
        setAttendance(entries);
        setLeaves(requests);
        setPay(preview);
        setError("");
      })
      .catch((e) => {
        if (current) setError((e as Error).message);
      })
      .finally(() => {
        if (current) setBusy(false);
      });
    return () => {
      current = false;
    };
  }, [date, month, revision, personal]);

  async function save(
    path: string,
    method: string,
    body?: unknown,
    form?: HTMLFormElement,
    successMessage?: string,
  ): Promise<boolean> {
    setSaving(true);
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await request(path, method, body);
      form?.reset();
      if (successMessage) setNotice(successMessage);
      setRevision((v) => v + 1);
      return true;
    } catch (e) {
      setError((e as Error).message);
      setBusy(false);
      return false;
    } finally {
      setSaving(false);
    }
  }

  function navigate(nextPage: string) {
    setPage(nextPage);
    setError("");
    setNotice("");
    const hash = "#" + nextPage.toLowerCase();
    if (window.location.hash !== hash) {
      window.history.pushState(null, "", hash);
    }
  }

  useEffect(() => {
    const expectedHash = "#" + page.toLowerCase();
    if (window.location.hash !== expectedHash) {
      window.history.replaceState(null, "", expectedHash);
    }
  }, [page]);

  useEffect(() => {
    const onHashChange = () => {
      const requested = window.location.hash.slice(1).toLowerCase();
      const matched = pages.find((p) => p.toLowerCase() === requested);
      if (matched) {
        setPage(matched);
        setError("");
        setNotice("");
      }
    };
    window.addEventListener("hashchange", onHashChange);
    return () => window.removeEventListener("hashchange", onHashChange);
  }, [pages.join(",")]);

  const pendingCount = leaves.filter((l) => l.status === "PENDING").length;
  const grossTotal = pay.reduce((n, p) => n + p.gross, 0);
  const empty = personal
    ? "No employee record is linked to this account yet."
    : "Add your first employee in Employees to get started.";
  const roleClass = "role-badge role-" + session.role.toLowerCase();

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="topbar-inner">
          <div className="brand">
            <span className="brand-mark" aria-hidden="true">
              P
            </span>
            <span>Payfield</span>
          </div>

          <nav className="topnav" aria-label="Primary">
            {pages.map((p) => (
              <button
                key={p}
                type="button"
                aria-current={p === page ? "page" : undefined}
                onClick={() => navigate(p)}
              >
                {p}
              </button>
            ))}
          </nav>

          <div className="user-menu">
            <div
              className="user-profile"
              title={`${session.email} · ${session.role}`}
            >
              <span className="user-avatar" aria-hidden="true">
                {initialsFromEmail(session.email)}
              </span>
              <span className="user-info">
                <span className="user-email">{session.email}</span>
                <span className={roleClass}>{session.role}</span>
              </span>
            </div>
            <span className="user-divider" aria-hidden="true" />
            <button
              type="button"
              className="btn-signout"
              onClick={() =>
                logout().catch(() => setError("Sign out failed. Please retry."))
              }
              aria-label="Sign out"
              title="Sign out"
            >
              <svg
                width="16"
                height="16"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                strokeLinejoin="round"
                aria-hidden="true"
              >
                <path d="M9 21H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h4" />
                <polyline points="16 17 21 12 16 7" />
                <line x1="21" y1="12" x2="9" y2="12" />
              </svg>
              <span className="btn-signout-label">Sign out</span>
            </button>
          </div>
        </div>
      </header>

      <main className="workspace">
        <div className="page-head">
          <small className="eyebrow">
            {personal ? "EMPLOYEE SELF-SERVICE" : "PEOPLE OPERATIONS"}
          </small>
          <h1>{page}</h1>
        </div>

        <section className="kpi-grid" aria-label="Summary">
          <article className="kpi-card">
            {personal ? (
              <>
                <span className="kpi-label">Employee ID</span>
                <b className="kpi-value">#{session.employeeId}</b>
              </>
            ) : (
              <>
                <span className="kpi-label">Employees</span>
                <b className="kpi-value">{employees.length}</b>
              </>
            )}
          </article>
          <article className="kpi-card">
            <span className="kpi-label">Pending leave</span>
            <b className="kpi-value">{pendingCount}</b>
          </article>
          <article className="kpi-card kpi-card-accent">
            <span className="kpi-label">Gross pay · {month}</span>
            <b className="kpi-value">{money.format(grossTotal)}</b>
          </article>
        </section>

        {error && (
          <div className="banner banner-error" role="alert">
            <span>{error}</span>
            <button
              type="button"
              className="btn-secondary btn-compact"
              onClick={() => setRevision((v) => v + 1)}
            >
              Refresh
            </button>
          </div>
        )}

        {notice && !error && (
          <div className="banner banner-success" role="status">
            <span>{notice}</span>
            <button
              type="button"
              className="btn-ghost btn-compact"
              aria-label="Dismiss message"
              onClick={() => setNotice("")}
            >
              Dismiss
            </button>
          </div>
        )}

        <fieldset className="panel" disabled={saving} aria-busy={busy}>
          {page === "Employees" && (
            <EmployeesPage employees={employees} save={save} />
          )}
          {page === "Attendance" && (
            <AttendancePage
              personal={personal}
              date={date}
              setDate={setDate}
              attendance={attendance}
              save={save}
              empty={empty}
            />
          )}
          {page === "Leave" && (
            <LeavePage
              personal={personal}
              employees={personal ? pay : employees}
              leaves={leaves}
              save={save}
            />
          )}
          {page === "Accounts" && session.role === "ADMIN" && (
            <Accounts employees={employees} />
          )}
          {page === "Payroll" && (
            <PayrollPage
              personal={personal}
              month={month}
              setMonth={setMonth}
              pay={pay}
              empty={empty}
            />
          )}
        </fieldset>
      </main>

      <footer className="app-footer">
        <div className="app-footer-inner">
          <div className="footer-brand">
            <span className="footer-mark" aria-hidden="true">
              P
            </span>
            <span className="footer-name">Payfield</span>
            <span className="footer-sep" aria-hidden="true">·</span>
            <span className="footer-tagline">People &amp; payroll operations</span>
          </div>
          <div className="footer-meta">
            <span className="footer-pill">Payroll workspace</span>
            <span className="footer-version">v0.1.0</span>
          </div>
        </div>
      </footer>
    </div>
  );
}

createRoot(document.getElementById("root")!).render(<App />);
