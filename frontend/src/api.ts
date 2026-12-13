export type RoomStatus = 'READY' | 'OCCUPIED' | 'NEEDS_CLEANING';
export type StayType = 'HOURLY' | 'OVERNIGHT';

export interface OpenStay {
  id: number;
  type: StayType;
  checkedInAt: string;
}

export interface Room {
  number: number;
  floor: number;
  status: RoomStatus;
  stay: OpenStay | null;
}

/** An error whose message is ready to show to the desk (Vietnamese). */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
  ) {
    super(message);
  }
}

const OFFLINE = 'Không kết nối được máy chủ. Vui lòng thử lại.';

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  let res: Response;
  try {
    res = await fetch(path, init);
  } catch {
    throw new ApiError(OFFLINE, 0);
  }
  if (!res.ok) {
    let message = 'Có lỗi xảy ra. Vui lòng thử lại.';
    try {
      const body = await res.json();
      if (body && typeof body.message === 'string') message = body.message;
    } catch {
      // keep the default message
    }
    throw new ApiError(message, res.status);
  }
  return res.json() as Promise<T>;
}

function post<T>(path: string, body?: unknown): Promise<T> {
  return request<T>(path, {
    method: 'POST',
    headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
    body: body === undefined ? undefined : JSON.stringify(body),
  });
}

export const api = {
  rooms: () => request<Room[]>('/api/rooms'),
  checkIn: (room: number, type: StayType) => post<Room>(`/api/rooms/${room}/check-in`, { type }),
  checkOut: (room: number) => post<Room>(`/api/rooms/${room}/check-out`),
  markCleaned: (room: number) => post<Room>(`/api/rooms/${room}/clean`),
  cancelCheckIn: (room: number) => post<Room>(`/api/rooms/${room}/cancel-check-in`),
};
