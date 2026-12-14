import type { Gender, GuestInput, IdType, RoomStatus, StayType } from './api';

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

export const ID_TYPE_LABEL: Record<IdType, string> = {
  CCCD: 'CCCD',
  PASSPORT: 'Hộ chiếu',
  OTHER: 'Khác',
};

export const GENDER_LABEL: Record<Gender, string> = {
  MALE: 'Nam',
  FEMALE: 'Nữ',
};

/** The 7 ID fields the law asks for, in form order (home address is optional and not listed). */
export const ID_FIELDS: { key: keyof GuestInput; label: string }[] = [
  { key: 'idType', label: 'Loại giấy tờ' },
  { key: 'idNumber', label: 'Số giấy tờ' },
  { key: 'fullName', label: 'Họ tên' },
  { key: 'dateOfBirth', label: 'Ngày sinh' },
  { key: 'placeOfBirth', label: 'Nơi sinh' },
  { key: 'gender', label: 'Giới tính' },
  { key: 'nationality', label: 'Quốc tịch' },
];

/** Labels of the ID fields this guest still lacks. */
export function missingFields(guest: GuestInput): string[] {
  return ID_FIELDS.filter(({ key }) => !guest[key]).map(({ label }) => label);
}

/** ISO yyyy-MM-dd → dd/mm/yyyy. */
export function isoToDob(iso: string | null): string {
  if (!iso) return '';
  const [y, m, d] = iso.split('-');
  return `${d}/${m}/${y}`;
}

/**
 * dd/mm/yyyy (also d/m/yyyy, "-" or "." as separator) → ISO yyyy-MM-dd.
 * '' for an empty field, null for an impossible or future date.
 */
export function dobToIso(text: string, today: Date = new Date()): string | null {
  const t = text.trim();
  if (t === '') return '';
  const m = t.match(/^(\d{1,2})[/.-](\d{1,2})[/.-](\d{4})$/);
  if (!m) return null;
  const [day, month, year] = [Number(m[1]), Number(m[2]), Number(m[3])];
  const date = new Date(Date.UTC(year, month - 1, day));
  if (date.getUTCFullYear() !== year || date.getUTCMonth() !== month - 1 || date.getUTCDate() !== day) return null;
  if (year < 1900) return null;
  const iso = `${year}-${String(month).padStart(2, '0')}-${String(day).padStart(2, '0')}`;
  const todayIso = `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, '0')}-${String(today.getDate()).padStart(2, '0')}`;
  return iso > todayIso ? null : iso;
}
