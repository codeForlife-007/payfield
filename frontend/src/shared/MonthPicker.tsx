import { useEffect, useId, useRef, useState } from "react";
import { today } from "./format";

type Props = {
  id?: string;
  value: string;
  disabled?: boolean;
  invalid?: boolean;
  describedBy?: string;
  onChange: (value: string) => void;
};

const SHORT_MONTHS = [
  "Jan",
  "Feb",
  "Mar",
  "Apr",
  "May",
  "Jun",
  "Jul",
  "Aug",
  "Sep",
  "Oct",
  "Nov",
  "Dec",
];

function parseYearMonth(ym: string): { year: number; month: number } {
  const match = /^(\d{4})-(\d{2})$/.exec(ym);
  if (match) {
    return { year: Number(match[1]), month: Number(match[2]) - 1 };
  }
  const now = new Date();
  return { year: now.getFullYear(), month: now.getMonth() };
}

function toYearMonth(year: number, month: number): string {
  return String(year).padStart(4, "0") + "-" + String(month + 1).padStart(2, "0");
}

function formatMonth(ym: string): string {
  const match = /^(\d{4})-(\d{2})$/.exec(ym);
  if (!match) return "";
  const year = Number(match[1]);
  const month = Number(match[2]) - 1;
  if (month < 0 || month > 11) return ym;
  return `${SHORT_MONTHS[month]} ${year}`;
}

export function MonthPicker({
  id,
  value,
  disabled = false,
  invalid = false,
  describedBy,
  onChange,
}: Props) {
  const parsed = parseYearMonth(value);
  const currentMonth = today.slice(0, 7);

  const [open, setOpen] = useState(false);
  const [viewYear, setViewYear] = useState(parsed.year);
  const rootRef = useRef<HTMLDivElement>(null);
  const triggerRef = useRef<HTMLButtonElement>(null);
  const panelId = useId();

  useEffect(() => {
    if (!open) return;
    setViewYear(parseYearMonth(value).year);

    const handleOutside = (event: MouseEvent) => {
      if (!rootRef.current?.contains(event.target as Node)) {
        setOpen(false);
      }
    };
    const handleEscape = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
        triggerRef.current?.focus();
      }
    };
    document.addEventListener("mousedown", handleOutside);
    document.addEventListener("keydown", handleEscape);
    return () => {
      document.removeEventListener("mousedown", handleOutside);
      document.removeEventListener("keydown", handleEscape);
    };
  }, [open, value]);

  function selectMonth(ym: string) {
    onChange(ym);
    setOpen(false);
    triggerRef.current?.focus();
  }

  return (
    <div ref={rootRef} className={"picker-root" + (open ? " is-open" : "")}>
      <button
        ref={triggerRef}
        id={id}
        type="button"
        className="select-trigger picker-trigger"
        disabled={disabled}
        aria-haspopup="dialog"
        aria-expanded={open}
        aria-controls={open ? panelId : undefined}
        aria-invalid={invalid || undefined}
        aria-describedby={describedBy}
        onClick={() => !disabled && setOpen((prev) => !prev)}
      >
        <span className="select-value">{formatMonth(value) || "Select month"}</span>
        <svg
          className="picker-icon"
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
          <rect x="3" y="4" width="18" height="18" rx="2" ry="2" />
          <line x1="16" y1="2" x2="16" y2="6" />
          <line x1="8" y1="2" x2="8" y2="6" />
          <line x1="3" y1="10" x2="21" y2="10" />
        </svg>
      </button>

      {open && (
        <div
          id={panelId}
          className="picker-popover picker-popover-month"
          role="dialog"
          aria-label="Choose month"
        >
          <div className="picker-header">
            <button
              type="button"
              className="picker-nav"
              aria-label="Previous year"
              onClick={() => setViewYear((y) => y - 1)}
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <polyline points="15 18 9 12 15 6" />
              </svg>
            </button>
            <span className="picker-title">{viewYear}</span>
            <button
              type="button"
              className="picker-nav"
              aria-label="Next year"
              onClick={() => setViewYear((y) => y + 1)}
            >
              <svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
                <polyline points="9 18 15 12 9 6" />
              </svg>
            </button>
          </div>

          <div className="picker-months">
            {SHORT_MONTHS.map((label, monthIdx) => {
              const ym = toYearMonth(viewYear, monthIdx);
              const isSelected = ym === value;
              const isCurrent = ym === currentMonth;
              return (
                <button
                  key={ym}
                  type="button"
                  className={
                    "picker-month" +
                    (isSelected ? " is-selected" : "") +
                    (isCurrent ? " is-today" : "")
                  }
                  aria-pressed={isSelected}
                  onClick={() => selectMonth(ym)}
                >
                  {label}
                </button>
              );
            })}
          </div>

          <div className="picker-footer">
            <button
              type="button"
              className="picker-today"
              onClick={() => selectMonth(currentMonth)}
            >
              This month
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
