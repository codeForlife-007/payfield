import { useEffect, useState } from "react";
import { request, type Employee, type UserAccount } from "../../api";
import { Select } from "../../shared/Select";
import { Table } from "../../shared/Table";
import {
  validateEmail,
  validateNewPassword,
} from "../../shared/validation";

type FieldErrors = { email?: string; password?: string; employee?: string };

const ROLE_OPTIONS = [
  { value: "EMPLOYEE", label: "Employee", hint: "Personal attendance, leave & pay" },
  { value: "HR", label: "HR", hint: "Manage staff, leave & payroll" },
  { value: "ADMIN", label: "Admin", hint: "Full access including accounts" },
];

export function Accounts({ employees }: { employees: Employee[] }) {
  const [role, setRole] = useState("EMPLOYEE");
  const [employeeId, setEmployeeId] = useState("");
  const [password, setPassword] = useState("");
  const [showPassword, setShowPassword] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [accounts, setAccounts] = useState<UserAccount[]>([]);
  const [loadingAccounts, setLoadingAccounts] = useState(true);
  const [accountsError, setAccountsError] = useState("");
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let active = true;
    setLoadingAccounts(true);
    request<UserAccount[]>("users")
      .then((rows) => {
        if (!active) return;
        setAccounts(rows);
        setAccountsError("");
      })
      .catch((err) => {
        if (active) setAccountsError((err as Error).message);
      })
      .finally(() => {
        if (active) setLoadingAccounts(false);
      });
    return () => {
      active = false;
    };
  }, [reload]);

  return (
    <>
      <div className="section-header">
        <div>
          <h2 className="section-title">Create user account</h2>
          <p className="section-desc">
            Provision logins for employees, HR managers, or administrators.
          </p>
        </div>
      </div>

      {error && (
        <div className="banner banner-error" role="alert" style={{ marginTop: 16 }}>
          <span>{error}</span>
        </div>
      )}
      {notice && !error && (
        <div className="banner banner-success" role="status" style={{ marginTop: 16 }}>
          <span>{notice}</span>
        </div>
      )}

      <form
        className="form-grid form-grid-account"
        style={{ marginTop: 18 }}
        noValidate
        onSubmit={async (event) => {
          event.preventDefault();
          const form = event.currentTarget;
          const data = new FormData(form);
          const email = String(data.get("email") ?? "").trim();
          const employeeRaw = employeeId;
          const nextErrors: FieldErrors = {};

          const emailError = validateEmail(email);
          const passwordError = validateNewPassword(password);
          if (emailError) nextErrors.email = emailError;
          if (passwordError) nextErrors.password = passwordError;
          if (role === "EMPLOYEE" && !employeeRaw) {
            nextErrors.employee = "Select an employee to link this account.";
          }

          setFieldErrors(nextErrors);
          setError("");
          setNotice("");
          if (Object.keys(nextErrors).length > 0) return;

          setBusy(true);
          try {
            await request("users", "POST", {
              role,
              email,
              password,
              employeeId: role === "EMPLOYEE" ? Number(employeeRaw) : null,
            });
            form.reset();
            setPassword("");
            setEmployeeId("");
            setShowPassword(false);
            setRole("EMPLOYEE");
            setNotice(`Account created for ${email}.`);
            setReload((n) => n + 1);
          } catch (err) {
            setError((err as Error).message);
          } finally {
            setBusy(false);
          }
        }}
      >
        <div className="field">
          <label htmlFor="account-email">Work email</label>
          <input
            id="account-email"
            name="email"
            type="email"
            autoComplete="off"
            maxLength={254}
            placeholder="name@company.com"
            aria-invalid={Boolean(fieldErrors.email)}
            aria-describedby={fieldErrors.email ? "account-email-error" : undefined}
            onChange={() =>
              fieldErrors.email &&
              setFieldErrors((prev) => ({ ...prev, email: undefined }))
            }
          />
          {fieldErrors.email && (
            <p id="account-email-error" className="field-error" role="alert">
              {fieldErrors.email}
            </p>
          )}
        </div>

        <div className="field">
          <label htmlFor="account-password">Password</label>
          <div className="password-wrap">
            <input
              id="account-password"
              name="password"
              type={showPassword ? "text" : "password"}
              autoComplete="new-password"
              value={password}
              placeholder="At least 12 characters"
              aria-invalid={Boolean(fieldErrors.password)}
              aria-describedby={
                fieldErrors.password
                  ? "account-password-error account-password-hint"
                  : "account-password-hint"
              }
              onChange={(e) => {
                setPassword(e.target.value);
                if (fieldErrors.password) {
                  setFieldErrors((prev) => ({ ...prev, password: undefined }));
                }
              }}
            />
            <button
              type="button"
              className="password-toggle"
              aria-label={showPassword ? "Hide password" : "Show password"}
              onClick={() => setShowPassword((prev) => !prev)}
            >
              {showPassword ? "Hide" : "Show"}
            </button>
          </div>
          <p id="account-password-hint" className="field-hint">
            12+ chars · letters, numbers &amp; symbols
          </p>
          {fieldErrors.password && (
            <p id="account-password-error" className="field-error" role="alert">
              {fieldErrors.password}
            </p>
          )}
        </div>

        <div className="field">
          <label htmlFor="account-role">Role</label>
          <Select
            id="account-role"
            value={role}
            options={ROLE_OPTIONS}
            onChange={(next) => {
              setRole(next);
              setFieldErrors((prev) => ({ ...prev, employee: undefined }));
            }}
          />
        </div>

        {role === "EMPLOYEE" && (
          <div className="field">
            <label htmlFor="account-employee">Linked employee</label>
            <Select
              id="account-employee"
              name="employee"
              value={employeeId}
              placeholder="Select employee"
              disabled={employees.length === 0}
              invalid={Boolean(fieldErrors.employee)}
              describedBy={
                fieldErrors.employee ? "account-employee-error" : undefined
              }
              options={employees.map((e) => ({
                value: String(e.id),
                label: e.name,
                hint: `Employee #${e.id}`,
              }))}
              onChange={(next) => {
                setEmployeeId(next);
                if (fieldErrors.employee) {
                  setFieldErrors((prev) => ({ ...prev, employee: undefined }));
                }
              }}
            />
            {employees.length === 0 && (
              <p className="field-hint">Add an employee first before linking an account.</p>
            )}
            {fieldErrors.employee && (
              <p id="account-employee-error" className="field-error" role="alert">
                {fieldErrors.employee}
              </p>
            )}
          </div>
        )}

        <div className="form-actions">
          <button disabled={busy || (role === "EMPLOYEE" && employees.length === 0)}>
            {busy ? "Creating…" : "Create account"}
          </button>
        </div>
      </form>

      <div className="section-divider" />

      <div className="section-header">
        <div>
          <h2 className="section-title">Existing accounts ({accounts.length})</h2>
          <p className="section-desc">
            All login accounts registered in this workspace.
          </p>
        </div>
      </div>

      {accountsError && (
        <div className="banner banner-error" role="alert" style={{ marginTop: 12 }}>
          <span>{accountsError}</span>
          <button
            type="button"
            className="btn-secondary btn-compact"
            onClick={() => setReload((n) => n + 1)}
          >
            Retry
          </button>
        </div>
      )}

      <Table
        columns={["Email", "Role", "Linked employee", "Status"]}
        empty={loadingAccounts ? "Loading accounts…" : "No accounts found."}
      >
        {accounts.map((account) => (
          <tr key={account.id}>
            <td className="cell-primary">{account.email}</td>
            <td>
              <span className={"role-badge role-" + account.role.toLowerCase()}>
                {account.role}
              </span>
            </td>
            <td>
              {account.employeeName ? (
                <span>{account.employeeName}</span>
              ) : (
                <span className="cell-muted">—</span>
              )}
            </td>
            <td>
              {account.enabled ? (
                <span className="status-badge status-success">Active</span>
              ) : (
                <span className="status-badge status-danger">Disabled</span>
              )}
            </td>
          </tr>
        ))}
      </Table>
    </>
  );
}
