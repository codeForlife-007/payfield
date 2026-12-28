import { Children, type ReactNode } from "react";

export function Table({
  columns,
  children,
  empty,
}: {
  columns: string[];
  children: ReactNode;
  empty: string;
}) {
  const isEmpty = Children.count(children) === 0;
  return (
    <div className="table-wrap">
      {isEmpty ? (
        <p className="empty-state">{empty}</p>
      ) : (
        <div className="scroll">
          <table>
            <thead>
              <tr>
                {columns.map((c) => (
                  <th key={c} scope="col">
                    {c}
                  </th>
                ))}
              </tr>
            </thead>
            <tbody>{children}</tbody>
          </table>
        </div>
      )}
    </div>
  );
}
