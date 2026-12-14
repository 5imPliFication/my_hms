import type { Room, StayType } from './api';
import { STATUS_LABEL, STAY_TYPE_LABEL, formatElapsed, formatTime } from './labels';

export type RoomAction =
  | { kind: 'check-in'; type: StayType }
  | { kind: 'check-out' }
  | { kind: 'cancel-check-in' }
  | { kind: 'clean' };

interface Props {
  room: Room;
  now: number;
  busy: boolean;
  onAction: (room: Room, action: RoomAction) => void;
  onGuests: (room: Room) => void;
}

const STATUS_CLASS = {
  READY: 'room-ready',
  OCCUPIED: 'room-occupied',
  NEEDS_CLEANING: 'room-cleaning',
} as const;

export function RoomCard({ room, now, busy, onAction, onGuests }: Props) {
  const act = (action: RoomAction) => () => onAction(room, action);

  return (
    <section
      className={`room ${STATUS_CLASS[room.status]}`}
      aria-label={`Phòng ${room.number}: ${STATUS_LABEL[room.status]}`}
    >
      <header className="room-head">
        <span className="room-number">{room.number}</span>
        <span className="room-status">{STATUS_LABEL[room.status]}</span>
      </header>

      {room.status === 'OCCUPIED' && room.stay && (
        <dl className="room-stay">
          <div>
            <dt>Loại</dt>
            <dd>{STAY_TYPE_LABEL[room.stay.type]}</dd>
          </div>
          <div>
            <dt>Vào lúc</dt>
            <dd>{formatTime(room.stay.checkedInAt)}</dd>
          </div>
          <div>
            <dt>Đã ở</dt>
            <dd>{formatElapsed(room.stay.checkedInAt, now)}</dd>
          </div>
        </dl>
      )}

      {room.status === 'OCCUPIED' && room.stay?.guestInfoMissing && (
        <p className="room-warning" role="status">
          Thiếu thông tin khách
        </p>
      )}

      <div className="room-actions">
        {room.status === 'READY' && (
          <>
            <button type="button" className="btn btn-primary" disabled={busy} onClick={act({ kind: 'check-in', type: 'HOURLY' })}>
              Theo giờ
            </button>
            <button type="button" className="btn btn-primary" disabled={busy} onClick={act({ kind: 'check-in', type: 'OVERNIGHT' })}>
              Qua đêm
            </button>
          </>
        )}
        {room.status === 'OCCUPIED' && (
          <>
            {room.stay && (
              <button type="button" className="btn btn-secondary btn-wide" disabled={busy} onClick={() => onGuests(room)}>
                Thông tin khách{room.stay.guestCount > 0 ? ` (${room.stay.guestCount})` : ''}
              </button>
            )}
            <button type="button" className="btn btn-primary btn-wide" disabled={busy} onClick={act({ kind: 'check-out' })}>
              Trả phòng
            </button>
            <button type="button" className="btn btn-link" disabled={busy} onClick={act({ kind: 'cancel-check-in' })}>
              Hủy nhận phòng
            </button>
          </>
        )}
        {room.status === 'NEEDS_CLEANING' && (
          <button type="button" className="btn btn-primary btn-wide" disabled={busy} onClick={act({ kind: 'clean' })}>
            Đã dọn xong
          </button>
        )}
      </div>
    </section>
  );
}
