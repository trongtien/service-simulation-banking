import { customers } from '../lib/api.js';
import { must } from '../lib/assert.js';

/** Đuôi email chung của mọi khách hàng mẫu, dùng để tìm lại và để dọn (cleanup.sql). */
export const EMAIL_DOMAIN = '@k6.test';
export const UNKNOWN_ID = 999999999999;
/** Loại của mọi khách hàng mẫu, mã có trong GET /customer-types. */
export const CUSTOMER_TYPE = 'INDIVIDUAL';

const FAMILY_NAMES = ['Nguyen', 'Tran', 'Le', 'Pham', 'Hoang', 'Phan', 'Vu', 'Dang', 'Bui', 'Do'];
const MIDDLE_NAMES = ['Van', 'Thi', 'Minh', 'Ngoc', 'Duc', 'Thanh', 'Quang', 'Thu'];
const GIVEN_NAMES = ['An', 'Binh', 'Chi', 'Dung', 'Giang', 'Hanh', 'Khanh', 'Linh', 'Nam', 'Phuong', 'Son', 'Trang'];

const PHONE_PREFIXES = ['03', '05', '07', '08', '09'];
const PHONES_PER_PREFIX = 100000000;
const CAPACITY = PHONE_PREFIXES.length * PHONES_PER_PREFIX;

export const randomInt = (max) => Math.floor(Math.random() * max);
export const pick = (list) => list[randomInt(list.length)];
export const randomName = () => `${pick(FAMILY_NAMES)} ${pick(MIDDLE_NAMES)} ${pick(GIVEN_NAMES)}`;

/** Điểm bắt đầu ngẫu nhiên, để các lần chạy không tạo trùng nhau. */
export const randomStart = () => randomInt(CAPACITY);

/**
 * Body của khách hàng mẫu số index. CCCD, SĐT, email suy ra từ index nên các index liên tiếp
 * không bao giờ trùng nhau, dù tạo hàng trăm nghìn khách hàng.
 */
export function customerBody(index, overrides) {
  const n = index % CAPACITY;
  return {
    fullName: randomName(),
    cccd: String(n).padStart(12, '0'),
    phone: PHONE_PREFIXES[Math.floor(n / PHONES_PER_PREFIX)] + String(n % PHONES_PER_PREFIX).padStart(8, '0'),
    email: `k6.${n}${EMAIL_DOMAIN}`,
    address: `${1 + randomInt(999)} Nguyen Hue`,
    provinceCode: '79',
    customerTypeCode: CUSTOMER_TYPE,
    ...overrides,
  };
}

let nextIndex = randomStart();

/** Body hợp lệ, chưa dùng lần nào. Mỗi ca chỉ ghi đè field nó cần. */
export const newCustomerBody = (overrides) => customerBody(nextIndex++, overrides);

export const createCustomer = (overrides) => must(customers.create(newCustomerBody(overrides)), 200);
