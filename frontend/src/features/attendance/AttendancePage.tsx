import { useEffect, useState } from "react";
import { Table } from "../../shared/Table";
import type { Attendance, Save } from "../../api";
import { validateDate } from "../../shared/validation";

type Props = {
  personal: boolean;
  date: string;
  setDate: (date: string) => void;
  attendance: Attendance[];
  save: Save;
  empty: string;
};

function statusBadge(status: string | null) {
  if (status === "PRESENT")
    return <span className="status-badge status-success">Present</span>;
  if (status === "ABSENT")
    return <span className="status-badge status-danger">Absent</span>;
  if (status === "ON_LEAVE")
    return <span className="status-badge status-warn">On leave</span>;
  return <span className="status-badge status-neutral">Unmarked</span>;
}

export function AttendancePage({
  personal,
  date,
  setDate,
  attendance,
  save,
  empty,
}: Props) {
  const [draftDate, setDraftDate] = useState(date);
  const [dateError, setDateError] = useState("");

  useEffect(() => {
    setDraftDate(date);
  }, [date]);

  return (
    <>
      <div className="toolbar">
        <div>
          <h2 className="section-title">Daily attendance</h2>
          <p className="section-desc">
            {personal
              ? "Review your attendance record by date."
              : "Mark employees present or absent for the selected day."}
          </p>
        </div>

        <div className="field">
          <label htmlFor="attendance-date">Work date</label>
          <input
            id="attendance-date"
            type="date"
            value={draftDate}
            aria-invalid={Boolean(dateError)}
            aria-describedby={dateError ? "attendance-date-error" : undefined}
            onChange={(e) => {
              const next = e.target.value;
              setDraftDate(next);
              const error = validateDate(next, "work date");
              setDateError(error ?? "");
              if (!error) setDate(next);
            }}
          />
          {dateError && (
            <p id="attendance-date-error" className="field-error" role="alert">
              {dateError}
            </p>
          )}
        </div>
      </div>

      <Table
        columns={
          personal
            ? ["Employee", "Status"]
            : ["Employee", "Status", "Mark attendance"]
        }
        empty={empty}
      >
        {attendance.map((a) => (
          <tr key={a.employeeId}>
            <td className="cell-primary">{a.name}</td>
            <td>{statusBadge(a.status)}</td>
            {!personal && (
              <td>
                <div className="action-group">
                  <button
                    type="button"
                    className="btn-compact"
                    disabled={a.status === "PRESENT" || a.status === "ON_LEAVE"}
                    title={
                      a.status === "ON_LEAVE"
                        ? "Employee has approved leave on this date"
                        : undefined
                    }
                    onClick={() =>
                      save(
                        "attendance/" +
                          a.employeeId +
                          "?date=" +
                          date +
                          "&status=PRESENT",
                        "PUT",
                        undefined,
                        undefined,
                        `Marked ${a.name} present for ${date}.`,
                      )
                    }
                  >
                    Present
                  </button>
                  <button
                    type="button"
                    className="btn-compact btn-danger-subtle"
                    disabled={a.status === "ABSENT" || a.status === "ON_LEAVE"}
                    title={
                      a.status === "ON_LEAVE"
                        ? "Employee has approved leave on this date"
                        : undefined
                    }
                    onClick={() =>
                      save(
                        "attendance/" +
                          a.employeeId +
                          "?date=" +
                          date +
                          "&status=ABSENT",
                        "PUT",
                        undefined,
                        undefined,
                        `Marked ${a.name} absent for ${date}.`,
                      )
                    }
                  >
                    Absent
                  </button>
                </div>
              </td>
            )}
          </tr>
        ))}
      </Table>
    </>
  );
}
