import { useCallback, useEffect, useState } from 'react';
import { api, ApiError, setUnauthorizedHandler } from './api';
import { LoginScreen } from './LoginScreen';
import { RoomBoard } from './RoomBoard';

/** Session gate: null while checking, then the login screen or the board. */
export default function App() {
  const [authed, setAuthed] = useState<boolean | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    setUnauthorizedHandler(() => setAuthed(false));
    return () => setUnauthorizedHandler(null);
  }, []);

  const check = useCallback(async () => {
    setError(null);
    try {
      await api.session();
      setAuthed(true);
    } catch (e) {
      if (e instanceof ApiError && e.status === 401) setAuthed(false);
      else setError(e instanceof ApiError ? e.message : 'Có lỗi xảy ra. Vui lòng thử lại.');
    }
  }, []);

  useEffect(() => {
    check();
  }, [check]);

  if (authed === true) return <RoomBoard onLoggedOut={() => setAuthed(false)} />;
  if (authed === false) return <LoginScreen onLoggedIn={() => setAuthed(true)} />;
  return (
    <main className="board">
      {error ? (
        <div className="banner" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary" onClick={check}>
            Thử lại
          </button>
        </div>
      ) : (
        <p className="loading">Đang tải…</p>
      )}
    </main>
  );
}
