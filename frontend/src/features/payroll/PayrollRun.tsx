import { useEffect, useState } from "react";
import { request, type Pay } from "../../api";
import { money } from "../../shared/format";

type Job = { id: string; month: string; status: string; results: Pay[] };

export function PayrollRun({ month }: { month: string }) {
  const [id, setId] = useState("");
  const [job, setJob] = useState<Job | null>(null);
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    setId("");
    setJob(null);
    setError("");
  }, [month]);

  useEffect(() => {
    if (!id) return;
    let active = true;
    let timer: ReturnType<typeof setTimeout>;
    async function poll() {
      try {
        const next = await request<Job>("payroll/jobs/" + id);
        if (!active) return;
        setJob(next);
        setError("");
        if (next.status !== "COMPLETED" && next.status !== "FAILED")
          timer = setTimeout(poll, 2000);
      } catch (e) {
        if (active) {
          setError((e as Error).message);
          timer = setTimeout(poll, 5000);
        }
      }
    }
    void poll();
    return () => { active = false; clearTimeout(timer); };
  }, [id]);

  async function submit() {
    setSubmitting(true);
    setError("");
    try {
      const response = await request<{ id: string }>("payroll/jobs?month=" + month, "POST");
      setJob(null);
      setId(response.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div>
      <button disabled={submitting || (!!id && (!job || !["COMPLETED", "FAILED"].includes(job.status)))}
        onClick={() => void submit()}>
        {submitting ? "Submitting…" : "Process payroll"}
      </button>
      {error && <p role="alert">{error}</p>}
      {id && <p role="status">Job {id} · {job?.status ?? "Loading"}</p>}
      {job?.status === "COMPLETED" && (
        <p>Processed {job.results.length} employees · Gross total {money.format(job.results.reduce((sum, row) => sum + row.gross, 0))}</p>
      )}
    </div>
  );
}