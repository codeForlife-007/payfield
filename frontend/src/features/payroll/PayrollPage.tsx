import { PayrollRun } from "./PayrollRun";
import { Table } from "../../shared/Table";
import type { Pay } from "../../api";
import { money } from "../../shared/format";
type Props = {
  month: string;
  setMonth: (month: string) => void;
  pay: Pay[];
  empty: string;
};
export function PayrollPage({ month, setMonth, pay, empty }: Props) {
  return (
    <>
      <label>
        Preview month
        <input
          type="month"
          value={month}
          onChange={(e) => {
            if (e.target.value) setMonth(e.target.value);
          }}
        />
      </label>
      <PayrollRun month={month} />
      <Table
        columns={["Employee", "Pay basis", "Rate", "Present days", "Gross pay"]}
        empty={empty}
      >
        {pay.map((p) => (
          <tr key={p.id}>
            <td>{p.name}</td>
            <td>{p.salaryType}</td>
            <td>{money.format(p.amount)}</td>
            <td>{p.days}</td>
            <td>{money.format(p.gross)}</td>
          </tr>
        ))}
      </Table>
      <p>
        Monthly pay uses a 30-day divisor. Only days marked present count toward
        this preview.
      </p>
    </>
  );
}
