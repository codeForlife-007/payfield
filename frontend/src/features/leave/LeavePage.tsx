import { useEffect, useState } from "react";
import { DatePicker } from "../../shared/DatePicker";
import { Select } from "../../shared/Select";
import { Table } from "../../shared/Table";
import type { Employee, Leave, Save } from "../../api";
import { today } from "../../shared/format";
import { validateDate } from "../../shared/validation";

type Props = {
  personal: boolean;
  employees: Pick<Employee, "name" | "id">[];
  leaves: Leave[];
  save: Save;
};

type FieldErrors = { employee?: string; date?: string };

function leaveBadge(status: string) {
  if (status === "APPROVED") return <span className="status-badge status-success">Approved</span>;
  if (status === "REJECTED") return <span className="status-badge status-danger">Rejected</span>;
  return <span className="status-badge status-warn">Pending</span>;
}

export function LeavePage({ personal, employees, leaves, save }: Props) {
  const [selectedEmployee, setSelectedEmployee] = useState(
    employees[0] ? String(employees[0].id) : "",
  );
  const [errors, setErrors] = useState<FieldErrors>({});

  useEffect(() => {
    if (
      employees.length > 0 &&
      !employees.some((e) => String(e.id) === selectedEmployee)
    ) {
      setSelectedEmployee(String(employees[0].id));
    }
  }, [employees, selectedEmployee]);

  const showReviewColumn =
    !personal && leaves.some((request) => request.status === "PENDING");

  return (
    <>
      <div className="section-header">
        <div>
          <h2 className="section-title">Leave requests</h2>
          <p className="section-desc">
            Submit single-day unpaid leave. Approved leave cannot overlap with present attendance.
          </p>
        </div>
      </div>

      <form
        className="form-grid form-grid-leave"
        style={{ marginTop: 18 }}
        noValidate
        onSubmit={async (e) => {
          e.preventDefault();
          const form = e.currentTarget;
          const data = new FormData(form);
          const employeeId = String(data.get("employee") ?? "");
          const leaveDate = String(data.get("date") ?? "");
          const nextErrors: FieldErrors = {};

          if (!employeeId) nextErrors.employee = "Select an employee.";
          const dateError = validateDate(leaveDate, "leave date");
          if (dateError) nextErrors.date = dateError;
          setErrors(nextErrors);
          if (Object.keys(nextErrors).length > 0) return;

          await save(
            `leaves?employeeId=${employeeId}&date=${leaveDate}`,
            "POST",
            undefined,
            undefined,
            `Leave requested for ${leaveDate}.`,
          );
        }}
      >
        <div className="field">
          <label htmlFor="leave-employee">Employee</label>
          <Select
            id="leave-employee"
            name="employee"
            value={selectedEmployee}
            placeholder="No employees available"
            disabled={employees.length === 0}
            invalid={Boolean(errors.employee)}
            describedBy={errors.employee ? "leave-employee-error" : undefined}
            options={employees.map((e) => ({
              value: String(e.id),
              label: e.name,
            }))}
            onChange={(next) => {
              setSelectedEmployee(next);
              if (errors.employee) {
                setErrors((prev) => ({ ...prev, employee: undefined }));
              }
            }}
          />
          {errors.employee && (
            <p id="leave-employee-error" className="field-error" role="alert">
              {errors.employee}
            </p>
          )}
        </div>

        <div className="field">
          <label htmlFor="leave-date">Leave date</label>
          <DatePicker
            id="leave-date"
            name="date"
            defaultValue={today}
            invalid={Boolean(errors.date)}
            describedBy={errors.date ? "leave-date-error" : undefined}
            onChange={() =>
              errors.date && setErrors((prev) => ({ ...prev, date: undefined }))
            }
          />
          {errors.date && (
            <p id="leave-date-error" className="field-error" role="alert">
              {errors.date}
            </p>
          )}
        </div>

        <div className="form-actions">
          <button type="submit" disabled={!employees.length}>
            Request leave
          </button>
        </div>
      </form>

      <Table
        columns={
          showReviewColumn
            ? ["Employee", "Date", "Status", "Review"]
            : ["Employee", "Date", "Status"]
        }
        empty="No leave requests yet."
      >
        {leaves.map((l) => (
          <tr key={l.id}>
            <td className="cell-primary">{l.name}</td>
            <td className="cell-num">{l.leaveDate}</td>
            <td>{leaveBadge(l.status)}</td>
            {showReviewColumn && (
              <td>
                {l.status === "PENDING" ? (
                  <div className="action-group">
                    <button
                      type="button"
                      className="btn-compact"
                      onClick={() =>
                        save(
                          "leaves/" + l.id + "?decision=APPROVED",
                          "PATCH",
                          undefined,
                          undefined,
                          `Approved leave for ${l.name} on ${l.leaveDate}.`,
                        )
                      }
                    >
                      Approve
                    </button>
                    <button
                      type="button"
                      className="btn-compact btn-danger-subtle"
                      onClick={() =>
                        save(
                          "leaves/" + l.id + "?decision=REJECTED",
                          "PATCH",
                          undefined,
                          undefined,
                          `Rejected leave for ${l.name} on ${l.leaveDate}.`,
                        )
                      }
                    >
                      Reject
                    </button>
                  </div>
                ) : (
                  <span className="cell-muted">Reviewed</span>
                )}
              </td>
            )}
          </tr>
        ))}
      </Table>
    </>
  );
}
