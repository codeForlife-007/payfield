import { Table } from "../../shared/Table";
import type { Employee, Save } from "../../api";
import { money } from "../../shared/format";
type Props = { employees: Employee[]; save: Save };
export function EmployeesPage({ employees, save }: Props) {
  return (
    <>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const data = Object.fromEntries(new FormData(e.currentTarget));
          save(
            "employees",
            "POST",
            { ...data, amount: Number(data.amount) },
            e.currentTarget,
          );
        }}
      >
        <label>
          Employee name
          <input name="name" required maxLength={100} placeholder="Full name" />
        </label>
        <label>
          Work mode
          <select name="workMode">
            <option value="OFFICE">Office</option>
            <option>WFH</option>
            <option value="ON_SITE">On-site</option>
          </select>
        </label>
        <label>
          Pay basis
          <select name="salaryType">
            <option value="MONTHLY">Monthly</option>
            <option value="DAILY">Daily</option>
          </select>
        </label>
        <label>
          Rate (₹)
          <input
            name="amount"
            type="number"
            required
            min=".01"
            step=".01"
            placeholder="0.00"
          />
        </label>
        <button>+ Add employee</button>
      </form>
      <Table
        columns={["Employee", "Work mode", "Pay basis", "Rate"]}
        empty="Add your first employee using the form above."
      >
        {employees.map((e) => (
          <tr key={e.id}>
            <td>{e.name}</td>
            <td>{e.workMode}</td>
            <td>{e.salaryType}</td>
            <td>{money.format(e.amount)}</td>
          </tr>
        ))}
      </Table>
    </>
  );
}
