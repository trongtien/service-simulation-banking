import http from 'k6/http';

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const RELOGIN_AFTER_MS = 10 * 60 * 1000; // access token sống 15 phút

// 4xx là kết quả mong đợi của các ca lỗi, nên http_req_failed chỉ đếm 5xx và lỗi kết nối
http.setResponseCallback(http.expectedStatuses({ min: 200, max: 499 }));

let admin;

/** Đăng nhập ở lần gọi đầu tiên, rồi dùng lại phiên cho tới khi gần hết hạn. */
export function adminSession() {
  if (!admin || Date.now() - admin.loginAt > RELOGIN_AFTER_MS) {
    const { ADMIN_USERNAME: username, ADMIN_PASSWORD: password } = __ENV;
    const res = send('POST', '/auth/admin/login',
      { token: null, tags: { op: 'login' }, body: { username, password, osType: 'WEB' } });
    if (res.status !== 200) {
      throw new Error(`Đăng nhập admin thất bại (${res.status}), kiểm tra app và ADMIN_USERNAME, ADMIN_PASSWORD`);
    }
    admin = { token: res.json('accessToken'), loginAt: Date.now() };
  }
  return admin;
}

/** Dùng chung phiên đã đăng nhập ở setup, để hàng trăm VU không cùng đăng nhập một lúc. */
export function shareAdminSession(session) {
  admin = admin || session;
}

/** Mặc định gửi bằng quyền admin. Truyền token để gửi bằng người khác, token null là không đăng nhập. */
export function send(method, path, { body, query, tags, token = adminSession().token } = {}) {
  const queryString = Object.entries(query || {})
    .map(([key, value]) => `${key}=${encodeURIComponent(value)}`)
    .join('&');
  const headers = { 'Content-Type': 'application/json' };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  return http.request(method, `${BASE_URL}${path}${queryString && `?${queryString}`}`, body && JSON.stringify(body), {
    headers,
    // Gom số liệu theo endpoint, không tách riêng từng id
    tags: { name: `${method} ${path.replace(/\/\d+/, '/{id}')}`, ...tags },
  });
}
