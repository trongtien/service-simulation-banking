import { check, group } from 'k6';

let currentCase;
let bulkErrorLogged = false;

/** 1 ca kiểm thử. Lỗi giữa chừng chỉ làm hỏng ca này, các ca sau vẫn chạy. */
export function testCase(name, run) {
  currentCase = name;
  group(name, () => {
    try {
      run();
    } catch (error) {
      record('chạy hết ca kiểm thử', false, error.message);
    }
  });
}

function record(name, ok, detail) {
  check(null, { [name]: () => ok });
  if (!ok) {
    console.error(`[${currentCase}] ${name}: ${detail}`);
  }
}

const describe = (res) => `${res.status} ${res.error || res.body || ''}`;

/** So sánh theo giá trị, dùng được cho cả mảng. */
export function expectEqual(name, actual, expected) {
  const [got, want] = [JSON.stringify(actual), JSON.stringify(expected)];
  record(name, got === want, `mong đợi ${want}, thực tế ${got}`);
}

export function expectTrue(name, condition, detail) {
  record(name, condition, `thực tế ${detail}`);
}

export function expectStatus(name, res, status) {
  record(`${name}: ${status}`, res.status === status, `thực tế ${describe(res)}`);
}

/** Đúng status và đúng message lỗi theo tài liệu API. */
export function expectError(name, res, status, message) {
  const ok = res.status === status && res.json('message') === message;
  record(`${name}: ${status} ${message}`, ok, `thực tế ${describe(res)}`);
}

/** 400 và message nhắc tới mọi field sai. Thứ tự field không cố định nên không so nguyên message. */
export function expectInvalid(name, res, ...fields) {
  const ok = res.status === 400 && fields.every((field) => res.json('message').includes(`${field}: `));
  record(`${name}: 400 ${fields.join(', ')}`, ok, `thực tế ${describe(res)}`);
}

/** Lấy body của bước phải thành công. Sai status thì dừng ca, không kiểm tra tiếp trên dữ liệu hỏng. */
export function must(res, status) {
  if (res.status !== status) {
    throw new Error(`${res.request.method} ${res.request.url} mong đợi ${status}, thực tế ${describe(res)}`);
  }
  return res.body ? res.json() : null;
}

/**
 * Dùng khi chạy số lượng lớn: đúng status và body thoả matches.
 * Mỗi VU chỉ in lỗi đầu tiên để không ngập log, số lượng lỗi xem ở phần tổng kết.
 */
export function checkBulk(name, res, status, matches = () => true) {
  const ok = res.status === status && matches(res.json());
  check(null, { [name]: () => ok });
  if (!ok && !bulkErrorLogged) {
    bulkErrorLogged = true;
    console.error(`${name}: thực tế ${describe(res)}`);
  }
}
