import { Table } from "../../shared/Table";
import type { Attendance, Save } from "../../api";

type Props = {
  personal: boolean;
  date: string;
  setDate: (date: string) => void;
  attendance: Attendance[];
  save: Save;
  empty: string;
};
export function AttendancePage({
  personal,
  date,
  setDate,
  attendance,
  save,
  empty,
}: Props) {
  return (
    <>
      <label>
        Work date
        <input
          type="date"
          value={date}
          onChange={(e) => {
            if (e.target.value) setDate(e.target.value);
          }}
        />
      </label>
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
            <td>{a.name}</td>
            <td>{a.status || "Unmarked"}</td>
            {!personal && (
              <td>
                {["Present", "Absent"].map((s) => (
                  <button
                    key={s}
                    onClick={() =>
                      save(
                        "attendance/" +
                          a.employeeId +
                          "?date=" +
                          date +
                          "&status=" +
                          s.toUpperCase(),
                        "PUT",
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
