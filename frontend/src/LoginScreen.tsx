import { useEffect, useRef, useState, type FormEvent } from 'react';
import { api, ApiError } from './api';

interface Props {
  onLoggedIn: () => void;
}

export function LoginScreen({ onLoggedIn }: Props) {
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const inputRef = useRef<HTMLInputElement>(null);

  // Back to the field after a wrong password (it is re-enabled by then).
  useEffect(() => {
    if (error) inputRef.current?.focus();
  }, [error]);

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);
    try {
      await api.login(password);
      onLoggedIn();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Có lỗi xảy ra. Vui lòng thử lại.');
      setPassword('');
      setBusy(false);
    }
  };

  return (
    <main className="login">
      <h1 className="title">Đăng nhập</h1>
      <form className="login-form" onSubmit={submit}>
        {error && (
          <div className="banner" role="alert">
            <span>{error}</span>
          </div>
        )}
        <label className="login-label" htmlFor="desk-password">
          Mật khẩu
        </label>
        <input
          id="desk-password"
          ref={inputRef}
          className="login-input"
          type="password"
          autoComplete="current-password"
          autoFocus
          value={password}
          onChange={(e) => setPassword(e.target.value)}
          disabled={busy}
        />
        <button type="submit" className="btn btn-primary btn-wide login-button" disabled={busy}>
          Đăng nhập
        </button>
      </form>
    </main>
  );
}
