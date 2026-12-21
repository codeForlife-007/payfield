import { EmployeesPage } from "./features/employees/EmployeesPage";
import { AttendancePage } from "./features/attendance/AttendancePage";
import { LeavePage } from "./features/leave/LeavePage";
import { PayrollPage } from "./features/payroll/PayrollPage";
import { money, today } from "./shared/format";
import { createRoot } from "react-dom/client";
import { useState, useEffect } from "react";
import {
  request,
  type Employee,
  type Pay,
  type Leave,
  type Attendance,
} from "./api";
import "./style.css";

import { useSyncExternalStore } from "react";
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
  if (!ready) return <main>Opening Payfield…</main>;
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
  const [page, setPage] = useState(pages[0]);
  const [date, setDate] = useState(today);
  const [month, setMonth] = useState(today.slice(0, 7));
  const [employees, setEmployees] = useState<Employee[]>([]);
  const [attendance, setAttendance] = useState<Attendance[]>([]);
  const [leaves, setLeaves] = useState<Leave[]>([]);
  const [pay, setPay] = useState<Pay[]>([]);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(true);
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
        if (current) setError(e.message);
      })
      .finally(() => {
        if (current) setBusy(false);
      });
    return () => {
      current = false;
    };
  }, [date, month, revision]);
  async function save(
    path: string,
    method: string,
    body?: unknown,
    form?: HTMLFormElement,
  ) {
    setBusy(true);
    try {
      await request(path, method, body);
      form?.reset();
      setRevision((v) => v + 1);
    } catch (e) {
      setError((e as Error).message);
      setBusy(false);
    }
  }
  const empty = "Add your first employee in Employees to get started.";
  return (
    <>
      <header>
        <strong>
          <i>Ｐ</i> Payfield
        </strong>
        <nav>
          {pages.map((p) => (
            <button
              key={p}
              aria-current={p === page ? "page" : undefined}
              onClick={() => setPage(p)}
            >
              {p}
            </button>
          ))}
        </nav>
        <div className="identity">
          {session.email} · {session.role}{" "}
          <button
            onClick={() =>
              logout().catch(() => setError("Sign out failed. Please retry."))
            }
          >
            Sign out
          </button>
        </div>
      </header>
      <main>
        <small>PEOPLE OPERATIONS</small>
        <h1>{page}</h1>
        <section>
          <article>
            {personal ? (
              <>
                Employee ID<b>#{session.employeeId}</b>
              </>
            ) : (
              <>
                Employees<b>{employees.length}</b>
              </>
            )}
          </article>
          <article>
            Pending leave
            <b>{leaves.filter((l) => l.status === "PENDING").length}</b>
          </article>
          <article>
            Gross pay · {month}
            <b>{money.format(pay.reduce((n, p) => n + p.gross, 0))}</b>
          </article>
        </section>
        {error && (
          <p role="alert">
            {error}{" "}
            <button onClick={() => setRevision((v) => v + 1)}>Refresh</button>
          </p>
        )}
        <fieldset disabled={busy}>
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
              month={month}
              setMonth={setMonth}
              pay={pay}
              empty={empty}
            />
          )}
        </fieldset>
      </main>
    </>
  );
}
createRoot(document.getElementById("root")!).render(<App />);
