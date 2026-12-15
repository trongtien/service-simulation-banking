import { auth } from '../lib/api.js';
import { must } from '../lib/assert.js';

/** Đăng ký và đăng nhập cho khách hàng, trả access token role USER. */
export function loginAsCustomer({ cusNo, cccd, phone }) {
  const credentials = { username: `k6_${cusNo}`, password: 'Matkhau123' };
  must(auth.register({ cusNo, cccd, phone, ...credentials }), 201);
  return must(auth.login({ ...credentials, osType: 'WEB' }), 200).accessToken;
}
