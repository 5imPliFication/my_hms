import { useCallback, useEffect, useState } from 'react';
import { api, ApiError, type Room } from './api';
import { ConfirmDialog } from './ConfirmDialog';
import { GuestPanel } from './GuestPanel';
import { RoomCard, type RoomAction } from './RoomCard';
import { STAY_TYPE_LABEL } from './labels';

const REFRESH_MS = 30_000;
const FLOORS = [4, 3, 2];

interface Pending {
  room: Room;
  action: RoomAction;
}

function confirmText({ room, action }: Pending): { message: string; label: string; danger?: boolean } {
  switch (action.kind) {
    case 'check-in':
      return {
        message: `Nhận phòng ${room.number} — ${STAY_TYPE_LABEL[action.type].toLowerCase()}?`,
        label: 'Nhận phòng',
      };
    case 'check-out':
      return { message: `Trả phòng ${room.number}?`, label: 'Trả phòng' };
    case 'cancel-check-in':
      return {
        message: `Hủy nhận phòng ${room.number}? Lượt thuê này sẽ bị xóa.`,
        label: 'Hủy nhận phòng',
        danger: true,
      };
    case 'clean':
      return { message: `Phòng ${room.number} đã dọn xong?`, label: 'Đã dọn xong' };
  }
}

function run({ room, action }: Pending): Promise<Room> {
  switch (action.kind) {
    case 'check-in':
      return api.checkIn(room.number, action.type);
    case 'check-out':
      return api.checkOut(room.number);
    case 'cancel-check-in':
      return api.cancelCheckIn(room.number);
    case 'clean':
      return api.markCleaned(room.number);
  }
}

interface Props {
  onLoggedOut: () => void;
}

export function RoomBoard({ onLoggedOut }: Props) {
  const [rooms, setRooms] = useState<Room[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [pending, setPending] = useState<Pending | null>(null);
  const [busy, setBusy] = useState(false);
  const [now, setNow] = useState(() => Date.now());
  const [guestsOf, setGuestsOf] = useState<{ stayId: number; roomNumber: number } | null>(null);

  /** clearError: drop a stale banner on success; false keeps an action's message visible. */
  const load = useCallback(async (clearError = true) => {
    try {
      setRooms(await api.rooms());
      setNow(Date.now());
      if (clearError) setError(null);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Có lỗi xảy ra. Vui lòng thử lại.');
    }
  }, []);

  useEffect(() => {
    load();
    const id = window.setInterval(() => load(), REFRESH_MS);
    return () => window.clearInterval(id);
  }, [load]);

  const onAction = (room: Room, action: RoomAction) => {
    setError(null);
    setPending({ room, action });
  };

  const confirm = async () => {
    if (!pending || busy) return;
    const current = pending;
    setPending(null);
    setBusy(true);
    try {
      await run(current);
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Có lỗi xảy ra. Vui lòng thử lại.');
    } finally {
      await load(false);
      setBusy(false);
    }
  };

  const logout = async () => {
    try {
      await api.logout();
      onLoggedOut();
    } catch (e) {
      setError(e instanceof ApiError ? e.message : 'Có lỗi xảy ra. Vui lòng thử lại.');
    }
  };

  const onGuests = (room: Room) => {
    if (!room.stay) return;
    setError(null);
    setGuestsOf({ stayId: room.stay.id, roomNumber: room.number });
  };

  const closeGuests = () => {
    setGuestsOf(null);
    load(); // refresh the "Thiếu thông tin khách" warning
  };

  const cancel = useCallback(() => setPending(null), []);
  const dialog = pending ? confirmText(pending) : null;

  return (
    <main className="board">
      <header className="board-head">
        <h1 className="title">Sơ đồ phòng</h1>
        <button type="button" className="btn btn-secondary btn-logout" onClick={logout}>
          Đăng xuất
        </button>
      </header>

      {error && (
        <div className="banner" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-secondary" onClick={() => setError(null)}>
            Đóng
          </button>
        </div>
      )}

      {rooms === null && !error && <p className="loading">Đang tải…</p>}

      {rooms &&
        FLOORS.map((floor) => (
          <section key={floor} className="floor" aria-label={`Tầng ${floor}`}>
            <h2 className="floor-title">Tầng {floor}</h2>
            <div className="floor-rooms">
              {rooms
                .filter((r) => r.floor === floor)
                .map((room) => (
                  <RoomCard
                    key={room.number}
                    room={room}
                    now={now}
                    busy={busy}
                    onAction={onAction}
                    onGuests={onGuests}
                  />
                ))}
            </div>
          </section>
        ))}

      {guestsOf && (
        <GuestPanel stayId={guestsOf.stayId} roomNumber={guestsOf.roomNumber} onClose={closeGuests} />
      )}

      {pending && dialog && (
        <ConfirmDialog
          message={dialog.message}
          confirmLabel={dialog.label}
          danger={dialog.danger}
          onConfirm={confirm}
          onCancel={cancel}
        />
      )}
    </main>
  );
}
