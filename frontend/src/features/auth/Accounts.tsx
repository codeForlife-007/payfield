import { useState } from "react";
import { request, type Employee } from "../../api";
export function Accounts({ employees }: { employees: Employee[] }) {
  const [role, setRole] = useState("EMPLOYEE");
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  return (
    <form
      onSubmit={async (event) => {
        event.preventDefault();
        const form = event.currentTarget;
        const data = new FormData(form);
        setBusy(true);
        setMessage("");
        try {
          await request("users", "POST", {
            role,
            email: data.get("email"),
            password: data.get("password"),
            employeeId:
              role === "EMPLOYEE" ? Number(data.get("employee")) : null,
          });
          form.reset();
          setRole("EMPLOYEE");
          setMessage("Account created.");
        } catch (err) {
          setMessage((err as Error).message);
        } finally {
          setBusy(false);
        }
      }}
    >
      <label>
        Work email
        <input required name="email" type="email" autoComplete="off" />
      </label>
      <label>
        Password (12+ characters)
        <input
          required
          minLength={12}
          name="password"
          type="password"
          autoComplete="new-password"
        />
      </label>
      <label>
        Role
        <select value={role} onChange={(e) => setRole(e.target.value)}>
          <option>EMPLOYEE</option>
          <option>HR</option>
          <option>ADMIN</option>
        </select>
      </label>
      {role === "EMPLOYEE" && (
        <label>
          Employee
          <select name="employee" required>
            <option value="">Select employee</option>
            {employees.map((e) => (
              <option key={e.id} value={e.id}>
                {e.name} · #{e.id}
              </option>
            ))}
          </select>
        </label>
      )}
      <button disabled={busy}>Create account</button>
      <div role="status">{message}</div>
    </form>
  );
}
