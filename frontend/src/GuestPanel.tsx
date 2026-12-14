import { useCallback, useEffect, useState } from 'react';
import { api, ApiError, type Guest, type GuestInput } from './api';
import { ConfirmDialog } from './ConfirmDialog';
import { GuestForm } from './GuestForm';
import { missingFields } from './labels';

interface Props {
  stayId: number;
  roomNumber: number;
  /** Called when the panel closes; the board refreshes its warning. */
  onClose: () => void;
}

const FALLBACK = 'Có lỗi xảy ra. Vui lòng thử lại.';
const message = (e: unknown) => (e instanceof ApiError ? e.message : FALLBACK);

/** "new" = the add form, a Guest = the edit form, null = the list. */
type Editing = 'new' | Guest | null;

/** The guests of one open stay: list, add, edit and remove, all on one overlay. */
export function GuestPanel({ stayId, roomNumber, onClose }: Props) {
  const [guests, setGuests] = useState<Guest[] | null>(null);
  const [editing, setEditing] = useState<Editing>(null);
  const [removing, setRemoving] = useState<Guest | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    try {
      setGuests(await api.guests(stayId));
    } catch (e) {
      setError(message(e));
    }
  }, [stayId]);

  useEffect(() => {
    load();
  }, [load]);

  const save = async (input: GuestInput) => {
    setBusy(true);
    setError(null);
    try {
      if (editing === 'new') await api.addGuest(stayId, input);
      else if (editing) await api.updateGuest(stayId, editing.id, input);
      setEditing(null);
      await load();
    } catch (e) {
      setError(message(e)); // the form stays open with everything typed
    } finally {
      setBusy(false);
    }
  };

  const confirmRemove = async () => {
    if (!removing || busy) return;
    const guest = removing;
    setRemoving(null);
    setBusy(true);
    setError(null);
    try {
      await api.removeGuest(stayId, guest.id);
    } catch (e) {
      setError(message(e));
    } finally {
      await load();
      setBusy(false);
    }
  };

  const cancelRemove = useCallback(() => setRemoving(null), []);

  return (
    <div className="overlay">
      <div className="dialog panel" role="dialog" aria-modal="true" aria-label={`Thông tin khách phòng ${roomNumber}`}>
        {error && (
          <div className="banner" role="alert">
            <span>{error}</span>
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => {
                setError(null);
                if (guests === null) load(); // the list never loaded: try again
              }}
            >
              {guests === null ? 'Thử lại' : 'Đóng'}
            </button>
          </div>
        )}

        {editing ? (
          <GuestForm
            key={editing === 'new' ? 'new' : editing.id}
            guest={editing === 'new' ? null : editing}
            busy={busy}
            onSave={save}
            onCancel={() => {
              setError(null);
              setEditing(null);
            }}
          />
        ) : (
          <>
            <h2 className="panel-title">Thông tin khách — phòng {roomNumber}</h2>

            {guests === null && !error && <p className="loading">Đang tải…</p>}
            {guests && guests.length === 0 && <p className="guest-empty">Chưa có khách nào.</p>}

            {guests && guests.length > 0 && (
              <ul className="guest-list">
                {guests.map((g) => {
                  const missing = missingFields(g);
                  return (
                    <li key={g.id} className="guest-row">
                      <button
                        type="button"
                        className="guest-open"
                        disabled={busy}
                        onClick={() => {
                          setError(null);
                          setEditing(g);
                        }}
                      >
                        <span className="guest-name">{g.fullName}</span>
                        {missing.length > 0 ? (
                          <span className="guest-missing">Thiếu: {missing.join(', ')}</span>
                        ) : (
                          <span className="guest-complete">Đủ thông tin</span>
                        )}
                      </button>
                      <button
                        type="button"
                        className="btn btn-secondary"
                        disabled={busy}
                        aria-label={`Xóa ${g.fullName}`}
                        onClick={() => setRemoving(g)}
                      >
                        Xóa
                      </button>
                    </li>
                  );
                })}
              </ul>
            )}

            <div className="dialog-actions">
              <button type="button" className="btn btn-secondary" onClick={onClose} disabled={busy}>
                Đóng
              </button>
              <button
                type="button"
                className="btn btn-primary"
                disabled={busy || guests === null}
                onClick={() => {
                  setError(null);
                  setEditing('new');
                }}
              >
                Thêm khách
              </button>
            </div>
          </>
        )}
      </div>

      {removing && (
        <ConfirmDialog
          message={`Xóa khách ${removing.fullName}?`}
          confirmLabel="Xóa"
          danger
          onConfirm={confirmRemove}
          onCancel={cancelRemove}
        />
      )}
    </div>
  );
}
