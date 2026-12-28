import { useEffect, useState } from "react";
import { PayrollRun } from "./PayrollRun";
import { Table } from "../../shared/Table";
import type { Pay } from "../../api";
import { money } from "../../shared/format";
import { validateMonth } from "../../shared/validation";

type Props = {
  personal: boolean;
  month: string;
  setMonth: (month: string) => void;
  pay: Pay[];
  empty: string;
};

const SALARY_TYPE_LABELS: Record<string, string> = {
  MONTHLY: "Monthly",
  DAILY: "Daily",
};

export function PayrollPage({ personal, month, setMonth, pay, empty }: Props) {
  const [draftMonth, setDraftMonth] = useState(month);
  const [monthError, setMonthError] = useState("");

  useEffect(() => {
    setDraftMonth(month);
  }, [month]);

  return (
    <>
      <div className="toolbar">
        <div>
          <h2 className="section-title">Payroll preview</h2>
          <p className="section-desc">
            {personal
              ? "Preview your estimated gross pay for the selected month."
              : "Review monthly gross pay and submit asynchronous payroll jobs."}
          </p>
        </div>

        <div className="field">
          <label htmlFor="payroll-month">Preview month</label>
          <input
            id="payroll-month"
            type="month"
            value={draftMonth}
            aria-invalid={Boolean(monthError)}
            aria-describedby={monthError ? "payroll-month-error" : undefined}
            onChange={(e) => {
              const next = e.target.value;
              setDraftMonth(next);
              const error = validateMonth(next);
              setMonthError(error ?? "");
              if (!error) setMonth(next);
            }}
          />
          {monthError && (
            <p id="payroll-month-error" className="field-error" role="alert">
              {monthError}
            </p>
          )}
        </div>
      </div>

      {!personal && <PayrollRun month={month} />}

      <Table
        columns={["Employee", "Pay basis", "Rate", "Present days", "Gross pay"]}
        empty={empty}
      >
        {pay.map((p) => (
          <tr key={p.id}>
            <td className="cell-primary">{p.name}</td>
            <td>{SALARY_TYPE_LABELS[p.salaryType] ?? p.salaryType}</td>
            <td className="cell-num">{money.format(p.amount)}</td>
            <td className="cell-num">{p.days}</td>
            <td className="cell-num cell-primary">{money.format(p.gross)}</td>
          </tr>
        ))}
      </Table>

      <div className="info-callout">
        <svg
          className="info-callout-icon"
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
          <circle cx="12" cy="12" r="10" />
          <line x1="12" y1="16" x2="12" y2="12" />
          <line x1="12" y1="8" x2="12.01" y2="8" />
        </svg>
        <span>
          <strong>Gross pay preview:</strong> Monthly pay is prorated over 30
          days based on marked present days.
        </span>
      </div>
    </>
  );
}
