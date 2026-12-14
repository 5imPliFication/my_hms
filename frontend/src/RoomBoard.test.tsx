import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Room } from './api';
import App from './App';

function makeRooms(): Room[] {
  return [2, 3, 4].flatMap((floor) =>
    [1, 2, 3].map((i) => ({ number: floor * 100 + i, floor, status: 'READY' as const, stay: null })),
  );
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

let rooms: Room[];
let fetchMock: ReturnType<typeof vi.fn>;

beforeEach(() => {
  rooms = makeRooms();
  fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    if (url === '/api/session') return new Response(null, { status: 204 });
    if (url === '/api/rooms' && !init?.method) return json(rooms);
    const m = url.match(/^\/api\/rooms\/(\d+)\/check-in$/);
    if (m && init?.method === 'POST') {
      const number = Number(m[1]);
      const { type } = JSON.parse(String(init.body));
      rooms = rooms.map((r) =>
        r.number === number
          ? { ...r, status: 'OCCUPIED', stay: { id: 1, type, checkedInAt: '2026-12-13T14:05:00+07:00', guestCount: 0, guestInfoMissing: type === 'OVERNIGHT' } }
          : r,
      );
      return json(rooms.find((r) => r.number === number));
    }
    return json({ message: 'Không tìm thấy' }, 404);
  });
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

describe('room board', () => {
  it('shows all 9 rooms grouped by floor, top floor first, with Vietnamese status', async () => {
    render(<App />);

    const floors = await screen.findAllByRole('region', { name: /^Tầng \d$/ });
    expect(floors.map((f) => f.getAttribute('aria-label'))).toEqual(['Tầng 4', 'Tầng 3', 'Tầng 2']);

    const cards = screen.getAllByRole('region', { name: /^Phòng \d+/ });
    expect(cards).toHaveLength(9);
    expect(within(floors[0]).getByText('401')).toBeInTheDocument();
    expect(within(floors[2]).getByText('203')).toBeInTheDocument();
    expect(screen.getAllByText('Sẵn sàng')).toHaveLength(9);
  });

  it('shows stay type, check-in time and elapsed time for an occupied room', async () => {
    rooms[0] = {
      ...rooms[0],
      status: 'OCCUPIED',
      stay: { id: 5, type: 'OVERNIGHT', checkedInAt: '2026-12-13T21:30:00+07:00', guestCount: 0, guestInfoMissing: true },
    };
    render(<App />);

    const card = await screen.findByRole('region', { name: 'Phòng 201: Có khách' });
    expect(within(card).getByText('Qua đêm')).toBeInTheDocument();
    expect(within(card).getByText('21:30')).toBeInTheDocument();
    expect(within(card).getByText('Trả phòng')).toBeInTheDocument();
    expect(within(card).getByText('Hủy nhận phòng')).toBeInTheDocument();
    expect(within(card).getByText(/phút$/)).toBeInTheDocument();
  });

  it('checks in a ready room after one tap and one confirm', async () => {
    const user = userEvent.setup();
    render(<App />);

    const card = await screen.findByRole('region', { name: 'Phòng 201: Sẵn sàng' });
    await user.click(within(card).getByRole('button', { name: 'Theo giờ' }));

    const dialog = screen.getByRole('dialog');
    expect(dialog).toHaveTextContent('Nhận phòng 201');
    await user.click(within(dialog).getByRole('button', { name: 'Nhận phòng' }));

    expect(fetchMock).toHaveBeenCalledWith(
      '/api/rooms/201/check-in',
      expect.objectContaining({ method: 'POST', body: JSON.stringify({ type: 'HOURLY' }) }),
    );
    const occupied = await screen.findByRole('region', { name: 'Phòng 201: Có khách' });
    expect(within(occupied).getByText('Theo giờ')).toBeInTheDocument();
    expect(within(occupied).getByText('14:05')).toBeInTheDocument();
  });

  it('does nothing when the confirm is cancelled', async () => {
    const user = userEvent.setup();
    render(<App />);

    const card = await screen.findByRole('region', { name: 'Phòng 302: Sẵn sàng' });
    await user.click(within(card).getByRole('button', { name: 'Qua đêm' }));
    await user.click(screen.getByRole('button', { name: 'Quay lại' }));

    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();
    expect(fetchMock.mock.calls.some(([, init]) => init?.method === 'POST')).toBe(false);
  });

  it('shows the server message and refreshes the board when an action fails', async () => {
    const user = userEvent.setup();
    render(<App />);
    const card = await screen.findByRole('region', { name: 'Phòng 202: Sẵn sàng' });

    fetchMock.mockImplementationOnce(async () => json({ message: 'Phòng 202 đang có khách.' }, 409));
    const callsBefore = fetchMock.mock.calls.length;

    await user.click(within(card).getByRole('button', { name: 'Theo giờ' }));
    await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Nhận phòng' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Phòng 202 đang có khách.');
    const after = fetchMock.mock.calls.slice(callsBefore).map(([url]) => url);
    expect(after).toContain('/api/rooms');
  });
});
