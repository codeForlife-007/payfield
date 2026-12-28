import { useState } from "react";
import { Select } from "../../shared/Select";
import { Table } from "../../shared/Table";
import type { Employee, Save } from "../../api";
import { money } from "../../shared/format";
import { validateEmployeeName, validateRate } from "../../shared/validation";

type Props = { employees: Employee[]; save: Save };
type FieldErrors = { name?: string; amount?: string };

const WORK_MODE_LABELS: Record<string, string> = {
  OFFICE: "Office",
  WFH: "WFH",
  ON_SITE: "On-site",
};

const SALARY_TYPE_LABELS: Record<string, string> = {
  MONTHLY: "Monthly",
  DAILY: "Daily",
};

const WORK_MODE_OPTIONS = [
  { value: "OFFICE", label: "Office", hint: "Company office or HQ" },
  { value: "WFH", label: "WFH", hint: "Remote from home" },
  { value: "ON_SITE", label: "On-site", hint: "Client or field site" },
];

const SALARY_TYPE_OPTIONS = [
  { value: "MONTHLY", label: "Monthly", hint: "Fixed monthly pay" },
  { value: "DAILY", label: "Daily", hint: "Paid per working day" },
];

export function EmployeesPage({ employees, save }: Props) {
  const [errors, setErrors] = useState<FieldErrors>({});

  return (
    <>
      <div className="section-header">
        <div>
          <h2 className="section-title">Employee directory</h2>
          <p className="section-desc">
            Add staff members with their work mode and base pay rate.
          </p>
        </div>
      </div>

      <form
        className="form-grid form-grid-employee"
        style={{ marginTop: 18 }}
        noValidate
        onSubmit={async (e) => {
          e.preventDefault();
          const form = e.currentTarget;
          const data = new FormData(form);
          const name = String(data.get("name") ?? "").trim();
          const amountRaw = String(data.get("amount") ?? "").trim();
          const nextErrors: FieldErrors = {};

          const nameError = validateEmployeeName(name);
          const amountError = validateRate(amountRaw);
          if (nameError) nextErrors.name = nameError;
          if (amountError) nextErrors.amount = amountError;
          setErrors(nextErrors);
          if (nameError || amountError) return;

          await save(
            "employees",
            "POST",
            {
              name,
              workMode: String(data.get("workMode")),
              salaryType: String(data.get("salaryType")),
              amount: Number(amountRaw),
            },
            form,
            `Added ${name} to the directory.`,
          );
        }}
      >
        <div className="field">
          <label htmlFor="employee-name">Full name</label>
          <input
            id="employee-name"
            name="name"
            maxLength={100}
            placeholder="e.g. Priya Sharma"
            aria-invalid={Boolean(errors.name)}
            aria-describedby={errors.name ? "employee-name-error" : undefined}
            onChange={() =>
              errors.name && setErrors((prev) => ({ ...prev, name: undefined }))
            }
          />
          {errors.name && (
            <p id="employee-name-error" className="field-error" role="alert">
              {errors.name}
            </p>
          )}
        </div>

        <div className="field">
          <label htmlFor="employee-work-mode">Work mode</label>
          <Select
            id="employee-work-mode"
            name="workMode"
            defaultValue="OFFICE"
            options={WORK_MODE_OPTIONS}
          />
        </div>

        <div className="field">
          <label htmlFor="employee-salary-type">Pay basis</label>
          <Select
            id="employee-salary-type"
            name="salaryType"
            defaultValue="MONTHLY"
            options={SALARY_TYPE_OPTIONS}
          />
        </div>

        <div className="field">
          <label htmlFor="employee-amount">Rate (₹)</label>
          <input
            id="employee-amount"
            name="amount"
            type="number"
            min="0.01"
            step="0.01"
            inputMode="decimal"
            placeholder="30000.00"
            aria-invalid={Boolean(errors.amount)}
            aria-describedby={errors.amount ? "employee-amount-error" : undefined}
            onChange={() =>
              errors.amount && setErrors((prev) => ({ ...prev, amount: undefined }))
            }
          />
          {errors.amount && (
            <p id="employee-amount-error" className="field-error" role="alert">
              {errors.amount}
            </p>
          )}
        </div>

        <div className="form-actions">
          <button type="submit">+ Add employee</button>
        </div>
      </form>

      <Table
        columns={["Employee", "Work mode", "Pay basis", "Rate"]}
        empty="Add your first employee using the form above."
      >
        {employees.map((e) => (
          <tr key={e.id}>
            <td className="cell-primary">{e.name}</td>
            <td>{WORK_MODE_LABELS[e.workMode] ?? e.workMode}</td>
            <td>{SALARY_TYPE_LABELS[e.salaryType] ?? e.salaryType}</td>
            <td className="cell-num">{money.format(e.amount)}</td>
          </tr>
        ))}
      </Table>
    </>
  );
}
