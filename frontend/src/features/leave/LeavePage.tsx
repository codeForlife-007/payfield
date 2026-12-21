import { Table } from "../../shared/Table";
import type { Employee, Leave, Save } from "../../api";
import { today } from "../../shared/format";
type Props = {
  personal: boolean;
  employees: Pick<Employee, "name" | "id">[];
  leaves: Leave[];
  save: Save;
};
export function LeavePage({ personal, employees, leaves, save }: Props) {
  return (
    <>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const data = new FormData(e.currentTarget);
          save(
            "leaves?employeeId=" +
              data.get("employee") +
              "&date=" +
              data.get("date"),
            "POST",
          );
        }}
      >
        <label>
          Employee
          <select name="employee" required>
            {employees.map((e) => (
              <option key={e.id} value={e.id}>
                {e.name}
              </option>
            ))}
          </select>
        </label>
        <label>
          Leave date
          <input type="date" name="date" required defaultValue={today} />
        </label>
        <button disabled={!employees.length}>Request leave</button>
      </form>
      <Table
        columns={
          personal
            ? ["Employee", "Date", "Status"]
            : ["Employee", "Date", "Status", "Review"]
        }
        empty="No leave requests yet."
      >
        {leaves.map((l) => (
          <tr key={l.id}>
            <td>{l.name}</td>
            <td>{l.leaveDate}</td>
            <td>{l.status}</td>
            {!personal && (
              <td>
                {l.status === "PENDING" &&
                  ["Approve", "Reject"].map((s) => (
                    <button
                      key={s}
                      onClick={() =>
                        save(
                          "leaves/" +
                            l.id +
                            "?decision=" +
                            (s === "Approve" ? "APPROVED" : "REJECTED"),
                          "PATCH",
                        )
                      }
                    >
                      {s}
                    </button>
                  ))}
              </td>
            )}
          </tr>
        ))}
      </Table>
    </>
  );
}
