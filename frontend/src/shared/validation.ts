const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const LETTER_PATTERN = /\p{L}/u;
const MONEY_PATTERN = /^\d{1,12}(\.\d{1,2})?$/;
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const MONTH_PATTERN = /^\d{4}-(0[1-9]|1[0-2])$/;
const PRINTABLE_ASCII_PATTERN = /^[\x20-\x7E]+$/;

const encoder = new TextEncoder();

export function utf8Length(value: string): number {
  return encoder.encode(value).length;
}

export function validateEmail(raw: string): string | null {
  const email = raw.trim();
  if (!email) return "Enter a work email address.";
  if (email.length > 254) return "Email must be 254 characters or fewer.";
  if (!EMAIL_PATTERN.test(email)) {
    return "Enter a valid email address (e.g. name@company.com).";
  }
  const [local, domain] = email.split("@");
  if (
    !local ||
    !domain ||
    local.startsWith(".") ||
    local.endsWith(".") ||
    domain.startsWith(".") ||
    domain.endsWith(".") ||
    email.includes("..")
  ) {
    return "Enter a valid email address (e.g. name@company.com).";
  }
  return null;
}

export function validateLoginPassword(password: string): string | null {
  if (!password) return "Enter your password.";
  if (utf8Length(password) > 72) return "Password must be 72 UTF-8 bytes or fewer.";
  return null;
}

export function validateNewPassword(password: string): string | null {
  if (!password) return "Enter a password.";
  if (!PRINTABLE_ASCII_PATTERN.test(password)) {
    return "Use only standard letters, numbers, and symbols (no emojis).";
  }
  if (password.length < 12) return "Password must be at least 12 characters.";
  if (utf8Length(password) > 72) return "Password must be 72 characters or fewer.";
  return null;
}

export function validateEmployeeName(raw: string): string | null {
  const name = raw.trim();
  if (!name) return "Enter the employee's full name.";
  if (name.length > 100) return "Name must be 100 characters or fewer.";
  if (!LETTER_PATTERN.test(name)) return "Name must include at least one letter.";
  return null;
}

export function validateRate(raw: string): string | null {
  const value = raw.trim();
  if (!value) return "Enter a pay rate.";
  if (!MONEY_PATTERN.test(value)) {
    return "Enter a positive amount with up to 12 digits and 2 decimals.";
  }
  const amount = Number(value);
  if (!Number.isFinite(amount) || amount <= 0) return "Pay rate must be greater than 0.";
  return null;
}

export function validateDate(raw: string, label = "date"): string | null {
  if (!raw || !DATE_PATTERN.test(raw)) return `Choose a valid ${label}.`;
  const [year, month, day] = raw.split("-").map(Number);
  const parsed = new Date(Date.UTC(year, month - 1, day));
  if (
    parsed.getUTCFullYear() !== year ||
    parsed.getUTCMonth() !== month - 1 ||
    parsed.getUTCDate() !== day
  ) {
    return `Choose a valid ${label}.`;
  }
  return null;
}

export function validateMonth(raw: string): string | null {
  if (!raw || !MONTH_PATTERN.test(raw)) return "Choose a valid month.";
  return null;
}

export function initialsFromEmail(email: string): string {
  const local = email.split("@")[0] ?? "";
  const parts = local.split(/[._-]+/).filter(Boolean);
  if (parts.length >= 2) return (parts[0][0] + parts[1][0]).toUpperCase();
  return (local.slice(0, 2) || "PF").toUpperCase();
}
