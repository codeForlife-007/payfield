import { useEffect, useState } from "react";
import { request, type Pay } from "../../api";
import { money } from "../../shared/format";

type Job = {
  id: string;
  month: string;
  status: string;
  attempts: number;
  failureReason: string | null;
  results: Pay[];
};

export function PayrollRun({ month }: { month: string }) {
  const [id, setId] = useState("");
  const [job, setJob] = useState<Job | null>(null);
  const [error, setError] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [pollRevision, setPollRevision] = useState(0);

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
    return () => {
      active = false;
      clearTimeout(timer);
    };
  }, [id, pollRevision]);

  async function submit() {
    setSubmitting(true);
    setError("");
    try {
      const response = await request<{ id: string }>(
        "payroll/jobs?month=" + month,
        "POST",
      );
      setJob(null);
      setId(response.id);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  async function retry() {
    setSubmitting(true);
    setError("");
    try {
      await request("payroll/jobs/" + id + "/retry", "POST");
      setJob(null);
      setPollRevision((n) => n + 1);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setSubmitting(false);
    }
  }

  const activeRun =
    !!id && (!job || !["COMPLETED", "FAILED"].includes(job.status));
  const statusLabel =
    job?.status === "COMPLETED"
      ? "Payroll completed"
      : job?.status === "FAILED"
        ? "Payroll failed"
        : job?.status === "PENDING"
          ? "Waiting to process"
          : job?.status === "PROCESSING"
            ? "Processing payroll"
            : "Loading payroll status";

  return (
    <div className="payroll-run">
      <div className="payroll-run-bar">
        <button
          type="button"
          disabled={submitting || activeRun}
          onClick={() => void submit()}
        >
          {submitting ? "Submitting…" : "Process payroll"}
        </button>
      </div>

      {error && (
        <div className="banner banner-error" role="alert" style={{ marginTop: 12 }}>
          <span>{error}</span>
        </div>
      )}

      {id && (
        <div className="payroll-run-result">
          <div
            role="status"
            className={
              "payroll-run-status" +
              (job?.status === "FAILED" ? " is-failed" : "")
            }
          >
            {statusLabel}
          </div>

          {job?.status === "COMPLETED" && (
            <dl className="payroll-run-summary">
              <div>
                <dt>Employees processed</dt>
                <dd>{job.results.length}</dd>
              </div>
              <div>
                <dt>Gross total</dt>
                <dd>
                  {money.format(
                    job.results.reduce((sum, row) => sum + row.gross, 0),
                  )}
                </dd>
              </div>
            </dl>
          )}

          {job?.status === "FAILED" && (
            <div>
              <p className="payroll-run-error">
                {job.failureReason ?? "Processing failed"}
              </p>
              <button
                type="button"
                className="btn-secondary btn-compact"
                disabled={submitting}
                onClick={() => void retry()}
              >
                Retry job
              </button>
            </div>
          )}

          <details className="payroll-run-details">
            <summary>Job details</summary>
            <dl>
              <dt>Job ID</dt>
              <dd>{id}</dd>
              {job && (
                <>
                  <dt>Month</dt>
                  <dd>{job.month}</dd>
                  <dt>Attempts</dt>
                  <dd>{job.attempts}</dd>
                </>
              )}
            </dl>
          </details>
        </div>
      )}
    </div>
  );
}
