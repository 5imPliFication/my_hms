import type { RoomStatus, StayType } from './api';

export const STATUS_LABEL: Record<RoomStatus, string> = {
  READY: 'Sẵn sàng',
  OCCUPIED: 'Có khách',
  NEEDS_CLEANING: 'Cần dọn',
};

export const STAY_TYPE_LABEL: Record<StayType, string> = {
  HOURLY: 'Theo giờ',
  OVERNIGHT: 'Qua đêm',
};

const timeFormat = new Intl.DateTimeFormat('vi-VN', {
  hour: '2-digit',
  minute: '2-digit',
  hour12: false,
  timeZone: 'Asia/Ho_Chi_Minh',
});

/** HH:mm in the hotel's time zone. */
export function formatTime(iso: string): string {
  return timeFormat.format(new Date(iso));
}

/** "1 giờ 05 phút" / "12 phút". */
export function formatElapsed(fromIso: string, now: number): string {
  const minutes = Math.max(0, Math.floor((now - new Date(fromIso).getTime()) / 60000));
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  if (h === 0) return `${m} phút`;
  return `${h} giờ ${String(m).padStart(2, '0')} phút`;
}
