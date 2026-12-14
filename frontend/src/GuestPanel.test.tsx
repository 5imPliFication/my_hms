import { render, screen, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Guest, GuestInput, Room } from './api';
import App from './App';

const ID_FIELDS: (keyof GuestInput)[] = [
  'idType', 'idNumber', 'fullName', 'dateOfBirth', 'placeOfBirth', 'gender', 'nationality',
];
const complete = (g: GuestInput) => ID_FIELDS.every((k) => !!g[k]);

const FULL_GUEST: Guest = {
  id: 1,
  idType: 'CCCD',
  idNumber: '001090000123',
  fullName: 'Nguyễn Văn An',
  dateOfBirth: '1990-05-17',
  placeOfBirth: 'Hà Nội',
  gender: 'MALE',
  nationality: 'Việt Nam',
  homeAddress: null,
  idComplete: true,
};

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

/** A tiny in-memory server: room 301 overnight (stay 7), room 302 hourly (stay 8), the rest ready. */
let guests: Record<number, Guest[]>;
let nextId: number;
let fetchMock: ReturnType<typeof vi.fn>;

function rooms(): Room[] {
  return [2, 3, 4].flatMap((floor) =>
    [1, 2, 3].map((i): Room => {
      const number = floor * 100 + i;
      if (number === 301 || number === 302) {
        const id = number === 301 ? 7 : 8;
        const type = number === 301 ? 'OVERNIGHT' : 'HOURLY';
        const list = guests[id];
        return {
          number,
          floor,
          status: 'OCCUPIED',
          stay: {
            id,
            type,
            checkedInAt: '2026-12-13T21:30:00+07:00',
            guestCount: list.length,
            guestInfoMissing: type === 'OVERNIGHT' && (list.length === 0 || !list.every(complete)),
          },
        };
      }
      return { number, floor, status: 'READY', stay: null };
    }),
  );
}

beforeEach(() => {
  guests = { 7: [], 8: [] };
  nextId = 10;
  fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    const method = init?.method ?? 'GET';
    if (url === '/api/session') return new Response(null, { status: 204 });
    if (url === '/api/rooms') return json(rooms());
    const m = url.match(/^\/api\/stays\/(\d+)\/guests(?:\/(\d+))?$/);
    if (m) {
      const list = guests[Number(m[1])];
      const guestId = m[2] ? Number(m[2]) : null;
      if (method === 'GET') return json(list);
      if (method === 'POST') {
        const input = JSON.parse(String(init!.body)) as GuestInput;
        const guest = { ...input, id: nextId++, idComplete: complete(input) };
        list.push(guest);
        return json(guest, 201);
      }
      const index = list.findIndex((g) => g.id === guestId);
      if (index < 0) return json({ message: 'Không tìm thấy khách.' }, 404);
      if (method === 'PUT') {
        const input = JSON.parse(String(init!.body)) as GuestInput;
        list[index] = { ...input, id: guestId!, idComplete: complete(input) };
        return json(list[index]);
      }
      if (method === 'DELETE') {
        list.splice(index, 1);
        return new Response(null, { status: 204 });
      }
    }
    return json({ message: 'Không tìm thấy' }, 404);
  });
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
});

function callsTo(method: string, url: string) {
  return fetchMock.mock.calls.filter(([u, init]) => u === url && (init?.method ?? 'GET') === method);
}

async function openPanel(user: ReturnType<typeof userEvent.setup>, room: number) {
  const card = await screen.findByRole('region', { name: `Phòng ${room}: Có khách` });
  await user.click(within(card).getByRole('button', { name: /^Thông tin khách/ }));
  return screen.findByRole('dialog', { name: `Thông tin khách phòng ${room}` });
}

describe('guest ID panel', () => {
  it('warns on an overnight card without guests, not on an hourly one', async () => {
    render(<App />);

    const overnight = await screen.findByRole('region', { name: 'Phòng 301: Có khách' });
    expect(within(overnight).getByText('Thiếu thông tin khách')).toBeInTheDocument();
    const hourly = screen.getByRole('region', { name: 'Phòng 302: Có khách' });
    expect(within(hourly).queryByText('Thiếu thông tin khách')).not.toBeInTheDocument();
    expect(within(hourly).getByRole('button', { name: 'Thông tin khách' })).toBeInTheDocument();
  });

  it('hides the warning once every guest of the overnight stay has all 7 fields', async () => {
    guests[7] = [FULL_GUEST];
    render(<App />);

    const card = await screen.findByRole('region', { name: 'Phòng 301: Có khách' });
    expect(within(card).queryByText('Thiếu thông tin khách')).not.toBeInTheDocument();
    expect(within(card).getByRole('button', { name: 'Thông tin khách (1)' })).toBeInTheDocument();
  });

  it('adds a guest with one form, keeps a partial entry and lists what is missing', async () => {
    const user = userEvent.setup();
    render(<App />);
    const panel = await openPanel(user, 301);
    expect(within(panel).getByText('Chưa có khách nào.')).toBeInTheDocument();

    await user.click(within(panel).getByRole('button', { name: 'Thêm khách' }));
    const labels = within(panel)
      .getAllByText(/^(Loại giấy tờ|Số giấy tờ|Họ tên|Ngày sinh|Nơi sinh|Giới tính|Quốc tịch|Địa chỉ)/)
      .map((el) => el.textContent);
    expect(labels).toEqual([
      'Loại giấy tờ', 'Số giấy tờ', 'Họ tên', 'Ngày sinh (ngày/tháng/năm)', 'Nơi sinh', 'Giới tính', 'Quốc tịch',
      'Địa chỉ thường trú (không bắt buộc)',
    ]);
    expect(within(panel).getByLabelText('Quốc tịch')).toHaveValue('Việt Nam');

    await user.click(within(panel).getByRole('button', { name: 'CCCD' }));
    await user.type(within(panel).getByLabelText('Họ tên'), '  Trần Thị Bình ');
    await user.type(within(panel).getByLabelText('Ngày sinh (ngày/tháng/năm)'), '01/12/1985');
    await user.click(within(panel).getByRole('button', { name: 'Nữ' }));
    await user.click(within(panel).getByRole('button', { name: 'Lưu' }));

    const [, init] = callsTo('POST', '/api/stays/7/guests')[0];
    expect(JSON.parse(String(init.body))).toEqual({
      idType: 'CCCD',
      idNumber: null,
      fullName: 'Trần Thị Bình',
      dateOfBirth: '1985-12-01',
      placeOfBirth: null,
      gender: 'FEMALE',
      nationality: 'Việt Nam',
      homeAddress: null,
    });
    expect(await within(panel).findByText('Trần Thị Bình')).toBeInTheDocument();
    expect(within(panel).getByText('Thiếu: Số giấy tờ, Nơi sinh')).toBeInTheDocument();
  });

  it('refuses a blank name or an impossible date in Vietnamese without losing what was typed', async () => {
    const user = userEvent.setup();
    render(<App />);
    const panel = await openPanel(user, 301);
    await user.click(within(panel).getByRole('button', { name: 'Thêm khách' }));

    await user.type(within(panel).getByLabelText('Số giấy tờ'), '001090000123');
    await user.click(within(panel).getByRole('button', { name: 'Lưu' }));
    expect(within(panel).getByRole('alert')).toHaveTextContent('Vui lòng nhập họ tên khách.');

    await user.type(within(panel).getByLabelText('Họ tên'), 'Nguyễn Văn An');
    await user.type(within(panel).getByLabelText('Ngày sinh (ngày/tháng/năm)'), '31/02/1990');
    await user.click(within(panel).getByRole('button', { name: 'Lưu' }));

    expect(within(panel).getByRole('alert')).toHaveTextContent('Ngày sinh không hợp lệ.');
    expect(within(panel).getByLabelText('Ngày sinh (ngày/tháng/năm)')).toHaveFocus();
    expect(within(panel).getByLabelText('Số giấy tờ')).toHaveValue('001090000123');
    expect(within(panel).getByLabelText('Họ tên')).toHaveValue('Nguyễn Văn An');
    expect(callsTo('POST', '/api/stays/7/guests')).toHaveLength(0);
  });

  it('edits a guest by tapping it, and the board warning goes away after closing', async () => {
    guests[7] = [{ ...FULL_GUEST, placeOfBirth: null, idComplete: false }];
    const user = userEvent.setup();
    render(<App />);
    const card = await screen.findByRole('region', { name: 'Phòng 301: Có khách' });
    expect(within(card).getByText('Thiếu thông tin khách')).toBeInTheDocument();

    const panel = await openPanel(user, 301);
    await user.click(await within(panel).findByRole('button', { name: /^Nguyễn Văn An/ }));
    expect(within(panel).getByLabelText('Ngày sinh (ngày/tháng/năm)')).toHaveValue('17/05/1990');
    expect(within(panel).getByRole('button', { name: 'Nam' })).toHaveAttribute('aria-pressed', 'true');

    await user.type(within(panel).getByLabelText('Nơi sinh'), 'Hà Nội');
    await user.click(within(panel).getByRole('button', { name: 'Lưu' }));

    const [, init] = callsTo('PUT', '/api/stays/7/guests/1')[0];
    expect(JSON.parse(String(init.body))).toMatchObject({ placeOfBirth: 'Hà Nội', dateOfBirth: '1990-05-17' });
    expect(await within(panel).findByText('Đủ thông tin')).toBeInTheDocument();

    await user.click(within(panel).getByRole('button', { name: 'Đóng' }));
    const refreshed = await screen.findByRole('region', { name: 'Phòng 301: Có khách' });
    await vi.waitFor(() => expect(within(refreshed).queryByText('Thiếu thông tin khách')).not.toBeInTheDocument());
  });

  it('removes a guest after a confirm', async () => {
    guests[7] = [FULL_GUEST, { ...FULL_GUEST, id: 2, fullName: 'Trần Thị Bình' }];
    const user = userEvent.setup();
    render(<App />);
    const panel = await openPanel(user, 301);

    await user.click(await within(panel).findByRole('button', { name: 'Xóa Nguyễn Văn An' }));
    const confirm = screen.getByRole('dialog', { name: 'Xóa khách Nguyễn Văn An?' });
    await user.click(within(confirm).getByRole('button', { name: 'Xóa' }));

    expect(callsTo('DELETE', '/api/stays/7/guests/1')).toHaveLength(1);
    await vi.waitFor(() => expect(within(panel).queryByText('Nguyễn Văn An')).not.toBeInTheDocument());
    expect(within(panel).getByText('Trần Thị Bình')).toBeInTheDocument();
  });
});
