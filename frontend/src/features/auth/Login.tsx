import { useState } from "react";
import { login } from "../../session";
import { validateEmail, validateLoginPassword } from "../../shared/validation";

type FieldErrors = { email?: string; password?: string };

export function Login() {
  const [busy, setBusy] = useState(false);
  const [showPassword, setShowPassword] = useState(false);
  const [error, setError] = useState("");
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});

  return (
    <main className="login-shell">
      <div className="login-card">
        <div className="brand">
          <span className="brand-mark" aria-hidden="true">
            P
          </span>
          <span>Payfield</span>
        </div>
        <form
          className="login-form"
          noValidate
          onSubmit={async (e) => {
            e.preventDefault();
            const data = new FormData(e.currentTarget);
            const email = String(data.get("email") ?? "").trim();
            const password = String(data.get("password") ?? "");
            const nextErrors: FieldErrors = {};
            const emailError = validateEmail(email);
            const passwordError = validateLoginPassword(password);
            if (emailError) nextErrors.email = emailError;
            if (passwordError) nextErrors.password = passwordError;
            setFieldErrors(nextErrors);
            setError("");
            if (emailError || passwordError) return;

            setBusy(true);
            try {
              await login(email, password);
            } catch (err) {
              setError((err as Error).message);
            } finally {
              setBusy(false);
            }
          }}
        >
          <div className="login-head">
            <h1>Sign in</h1>
            <p>Access attendance, leave, and payroll for your workspace.</p>
          </div>

          <div className="field">
            <label htmlFor="login-email">Work email</label>
            <input
              id="login-email"
              name="email"
              type="email"
              autoComplete="username"
              maxLength={254}
              placeholder="name@company.com"
              aria-invalid={Boolean(fieldErrors.email)}
              aria-describedby={fieldErrors.email ? "login-email-error" : undefined}
              onChange={() =>
                fieldErrors.email &&
                setFieldErrors((prev) => ({ ...prev, email: undefined }))
              }
            />
            {fieldErrors.email && (
              <p id="login-email-error" className="field-error" role="alert">
                {fieldErrors.email}
              </p>
            )}
          </div>

          <div className="field">
            <label htmlFor="login-password">Password</label>
            <div className="password-wrap">
              <input
                id="login-password"
                name="password"
                type={showPassword ? "text" : "password"}
                autoComplete="current-password"
                placeholder="Enter your password"
                aria-invalid={Boolean(fieldErrors.password)}
                aria-describedby={
                  fieldErrors.password ? "login-password-error" : undefined
                }
                onChange={() =>
                  fieldErrors.password &&
                  setFieldErrors((prev) => ({ ...prev, password: undefined }))
                }
              />
              <button
                type="button"
                className="password-toggle"
                aria-label={showPassword ? "Hide password" : "Show password"}
                onClick={() => setShowPassword((prev) => !prev)}
              >
                {showPassword ? "Hide" : "Show"}
              </button>
            </div>
            {fieldErrors.password && (
              <p id="login-password-error" className="field-error" role="alert">
                {fieldErrors.password}
              </p>
            )}
          </div>

          {error && (
            <div className="banner banner-error" role="alert">
              <span>{error}</span>
            </div>
          )}

          <button className="login-submit" disabled={busy}>
            {busy ? "Signing in…" : "Sign in"}
          </button>
        </form>
      </div>
    </main>
  );
}
