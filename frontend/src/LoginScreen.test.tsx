import { render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import type { Room } from './api';
import App from './App';

const PASSWORD = 'mat-khau-dung';

function makeRooms(): Room[] {
  return [2, 3, 4].flatMap((floor) =>
    [1, 2, 3].map((i) => ({ number: floor * 100 + i, floor, status: 'READY' as const, stay: null })),
  );
}

function json(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } });
}

const unauthorized = () => json({ message: 'Vui lòng đăng nhập.' }, 401);

let loggedIn: boolean;
let fetchMock: ReturnType<typeof vi.fn>;

beforeEach(() => {
  loggedIn = false;
  document.cookie = 'XSRF-TOKEN=token-123';
  fetchMock = vi.fn(async (url: string, init?: RequestInit) => {
    if (url === '/api/login') {
      const { password } = JSON.parse(String(init?.body));
      if (password !== PASSWORD) return json({ message: 'Sai mật khẩu.' }, 401);
      loggedIn = true;
      return new Response(null, { status: 204 });
    }
    if (!loggedIn) return unauthorized();
    if (url === '/api/session') return new Response(null, { status: 204 });
    if (url === '/api/logout') {
      loggedIn = false;
      return new Response(null, { status: 204 });
    }
    if (url === '/api/rooms') return json(makeRooms());
    return json({ message: 'Không tìm thấy' }, 404);
  });
  vi.stubGlobal('fetch', fetchMock);
});

afterEach(() => {
  vi.unstubAllGlobals();
  document.cookie = 'XSRF-TOKEN=; expires=Thu, 01 Jan 1970 00:00:00 GMT';
});

function callsTo(path: string) {
  return fetchMock.mock.calls.filter(([url]) => url === path);
}

describe('desk login', () => {
  it('shows only the login screen, password field focused, when there is no session', async () => {
    render(<App />);

    const field = await screen.findByLabelText('Mật khẩu');
    expect(field).toHaveFocus();
    expect(field).toHaveAttribute('type', 'password');
    expect(screen.getByRole('button', { name: 'Đăng nhập' })).toBeInTheDocument();
    expect(screen.queryByText('Sơ đồ phòng')).not.toBeInTheDocument();
    expect(callsTo('/api/rooms')).toHaveLength(0);
  });

  it('shows the message on a wrong password and stays on the login screen', async () => {
    const user = userEvent.setup();
    render(<App />);

    await user.type(await screen.findByLabelText('Mật khẩu'), 'sai');
    await user.click(screen.getByRole('button', { name: 'Đăng nhập' }));

    expect(await screen.findByRole('alert')).toHaveTextContent('Sai mật khẩu.');
    expect(screen.getByLabelText('Mật khẩu')).toHaveValue('');
    await waitFor(() => expect(screen.getByLabelText('Mật khẩu')).toHaveFocus());
    expect(screen.queryByText('Sơ đồ phòng')).not.toBeInTheDocument();
  });

  it('shows the board after the right password, sending the XSRF header', async () => {
    const user = userEvent.setup();
    render(<App />);

    await user.type(await screen.findByLabelText('Mật khẩu'), `${PASSWORD}{Enter}`);

    expect(await screen.findByText('Sơ đồ phòng')).toBeInTheDocument();
    expect(await screen.findAllByRole('region', { name: /^Phòng \d+/ })).toHaveLength(9);
    const [, init] = callsTo('/api/login')[0];
    expect(new Headers(init.headers).get('X-XSRF-TOKEN')).toBe('token-123');
    expect(init.credentials).toBe('same-origin');
  });

  it('goes straight to the board when the session is still valid', async () => {
    loggedIn = true;
    render(<App />);

    expect(await screen.findByText('Sơ đồ phòng')).toBeInTheDocument();
    expect(screen.queryByLabelText('Mật khẩu')).not.toBeInTheDocument();
  });

  it('returns to the login screen when a board request answers 401', async () => {
    loggedIn = true;
    render(<App />);
    await screen.findAllByRole('region', { name: /^Phòng \d+/ });

    loggedIn = false; // session expired on the server
    const user = userEvent.setup();
    const card = screen.getByRole('region', { name: 'Phòng 201: Sẵn sàng' });
    await user.click(card.querySelector('button')!);
    await user.click(screen.getByRole('button', { name: 'Nhận phòng' }));

    expect(await screen.findByLabelText('Mật khẩu')).toBeInTheDocument();
    expect(screen.queryByText('Sơ đồ phòng')).not.toBeInTheDocument();
  });

  it('logs out with "Đăng xuất" and shows the login screen', async () => {
    loggedIn = true;
    const user = userEvent.setup();
    render(<App />);

    await user.click(await screen.findByRole('button', { name: 'Đăng xuất' }));

    expect(await screen.findByLabelText('Mật khẩu')).toBeInTheDocument();
    const [, init] = callsTo('/api/logout')[0];
    expect(init.method).toBe('POST');
    expect(new Headers(init.headers).get('X-XSRF-TOKEN')).toBe('token-123');
    expect(loggedIn).toBe(false);
  });
});
