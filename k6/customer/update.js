import { auth, customers } from '../lib/api.js';
import { expectEqual, expectError, expectInvalid, expectStatus, must, testCase } from '../lib/assert.js';
import { UNKNOWN_ID, createCustomer, newCustomerBody } from '../data/customer.js';
import { loginAsCustomer } from '../data/user.js';

const FIELDS = ['cusNo', 'cccd', 'fullName', 'phone', 'email', 'address', 'provinceCode'];

/** Thông tin đang lưu trong hệ thống, theo thứ tự FIELDS. */
const infoOf = (id) => {
  const saved = must(customers.get(id), 200);
  return FIELDS.map((field) => saved[field]);
};

export default function () {
  testCase('Admin sửa từng thông tin của khách hàng', () => {
    const { phone, email } = newCustomerBody();
    const changes = { fullName: 'Tran Thi Da Sua', phone, email, address: '1 Trang Tien, Hoan Kiem', provinceCode: '01' };
    let current = createCustomer();

    Object.entries(changes).forEach(([field, value]) => {
      current = { ...current, [field]: value };
      expectStatus(`sửa ${field}`, customers.update(current.id, current), 200);
      expectEqual(`chỉ ${field} thay đổi`, infoOf(current.id), FIELDS.map((name) => current[name]));
    });
  });

  testCase('Admin sửa tất cả thông tin cùng lúc', () => {
    const before = createCustomer();
    const body = newCustomerBody({ fullName: 'Le Van Moi', provinceCode: '48' });
    must(customers.update(before.id, body), 200);

    expectEqual('lưu đúng thông tin mới, cusNo và CCCD không đổi được', infoOf(before.id),
      FIELDS.map((field) => (['cusNo', 'cccd'].includes(field) ? before[field] : body[field])));
    expectStatus('gửi lại đúng thông tin đó', customers.update(before.id, body), 200);
    expectEqual('tìm được bằng SĐT mới',
      must(customers.search({ keyword: body.phone }), 200).items.map((item) => item.id), [before.id]);
    expectStatus('khách hàng khác dùng lại được email, SĐT cũ',
      customers.create(newCustomerBody({ email: before.email, phone: before.phone })), 200);
  });

  testCase('Admin xoá địa chỉ', () => {
    const customer = createCustomer();
    must(customers.update(customer.id, { ...customer, address: '' }), 200);
    expectEqual('địa chỉ trống', must(customers.get(customer.id), 200).address, null);
  });

  testCase('Thông tin sửa không hợp lệ', () => {
    const customer = createCustomer();
    const other = createCustomer();
    const before = infoOf(customer.id);
    const update = (overrides) => customers.update(customer.id, { ...customer, ...overrides });

    expectInvalid('body rỗng', customers.update(customer.id, {}),
      'fullName', 'phone', 'email', 'provinceCode', 'customerTypeCode');
    expectInvalid('họ tên chỉ có khoảng trắng', update({ fullName: '   ' }), 'fullName');
    expectInvalid('số điện thoại bàn', update({ phone: '0212345678' }), 'phone');
    expectInvalid('email sai định dạng', update({ email: 'khong-phai-email' }), 'email');
    expectError('email của người khác', update({ email: other.email }), 400, 'Email already exists');
    expectError('SĐT của người khác', update({ phone: other.phone }), 400, 'Phone already exists');
    expectError('tỉnh không có trong danh mục', update({ provinceCode: '99' }), 400, 'Province code not found');
    expectError('khách hàng không tồn tại', customers.update(UNKNOWN_ID, customer), 404, 'Customer ID not found');
    expectEqual('bị từ chối thì dữ liệu giữ nguyên', infoOf(customer.id), before);
  });

  testCase('Chỉ admin được sửa', () => {
    const customer = createCustomer();
    const token = loginAsCustomer(customer);
    const changed = { ...customer, fullName: 'Pham Thi Doi Ten' };

    expectError('chưa đăng nhập', customers.update(customer.id, changed, null), 401,
      'Access token is missing, invalid or expired');
    expectError('khách hàng tự sửa', customers.update(customer.id, changed, token), 403,
      'You do not have permission to access this resource');
    expectEqual('họ tên giữ nguyên', must(auth.me(token), 200).fullName, customer.fullName);

    must(customers.update(customer.id, changed), 200);
    expectEqual('admin sửa xong, khách hàng thấy ngay tên mới', must(auth.me(token), 200).fullName, changed.fullName);
  });
}
