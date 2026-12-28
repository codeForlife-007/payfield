import { authorized } from "./session";
export type Employee = {
  id: number;
  name: string;
  workMode: string;
  salaryType: string;
  amount: number;
};
export type Attendance = {
  employeeId: number;
  name: string;
  status: string | null;
};
export type Leave = {
  id: number;
  name: string;
  leaveDate: string;
  status: string;
};
export type Pay = Pick<Employee, "id" | "name" | "salaryType" | "amount"> & {
  days: number;
  gross: number;
};
export type UserAccount = {
  id: number;
  email: string;
  role: "ADMIN" | "HR" | "EMPLOYEE";
  employeeId: number | null;
  employeeName: string | null;
  enabled: boolean;
};
export async function request<T = void>(
  path: string,
  method = "GET",
  body?: unknown,
): Promise<T> {
  const hasBody = body !== undefined;
  const response = await authorized(path, {
    method,
    headers: hasBody ? { "Content-Type": "application/json" } : {},
    body: hasBody ? JSON.stringify(body) : undefined,
  });
  if (!response.ok) {
    const error = await response.json().catch(() => null);
    throw new Error(
      error?.detail ||
        error?.title ||
        "Could not complete request. Check the API and try again.",
    );
  }
  return method === "GET" || response.status === 202
    ? response.json()
    : (undefined as T);
}
export type Save = (
  path: string,
  method: string,
  body?: unknown,
  form?: HTMLFormElement,
  successMessage?: string,
) => Promise<boolean>;
