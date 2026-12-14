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

let onUnauthorized: (() => void) | null = null;

/** Called on any 401 except from the login itself: the session is gone, show the login screen. */
export function setUnauthorizedHandler(handler: (() => void) | null): void {
  onUnauthorized = handler;
}

/** Spring Security's readable CSRF cookie, echoed back in a header on every state-changing request. */
function xsrfToken(): string | null {
  const match = document.cookie.match(/(?:^|;\s*)XSRF-TOKEN=([^;]*)/);
  return match ? decodeURIComponent(match[1]) : null;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const headers = new Headers(init.headers);
  const method = (init.method ?? 'GET').toUpperCase();
  const token = method === 'GET' ? null : xsrfToken();
  if (token) headers.set('X-XSRF-TOKEN', token);

  let res: Response;
  try {
    res = await fetch(path, { ...init, headers, credentials: 'same-origin' });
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
    if (res.status === 401 && path !== '/api/login') onUnauthorized?.();
    throw new ApiError(message, res.status);
  }
  if (res.status === 204) return undefined as T;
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
  session: () => request<void>('/api/session'),
  login: (password: string) => post<void>('/api/login', { password }),
  logout: () => post<void>('/api/logout'),
  rooms: () => request<Room[]>('/api/rooms'),
  checkIn: (room: number, type: StayType) => post<Room>(`/api/rooms/${room}/check-in`, { type }),
  checkOut: (room: number) => post<Room>(`/api/rooms/${room}/check-out`),
  markCleaned: (room: number) => post<Room>(`/api/rooms/${room}/clean`),
  cancelCheckIn: (room: number) => post<Room>(`/api/rooms/${room}/cancel-check-in`),
};
