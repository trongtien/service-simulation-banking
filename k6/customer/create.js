import { customers, provinces } from '../lib/api.js';
import {
  expectEqual, expectError, expectInvalid, expectStatus, expectTrue, must, testCase,
} from '../lib/assert.js';
import { createCustomer, newCustomerBody } from '../data/customer.js';

export default function () {
  testCase('Danh mục tỉnh/thành', () => {
    expectEqual('đủ 34 tỉnh/thành', must(provinces.list(), 200).length, 34);
  });

  testCase('Thêm khách hàng', () => {
    const body = newCustomerBody();
    const created = must(customers.create(body), 200);
    const saved = must(customers.get(created.id), 200);

    Object.keys(body).forEach((field) => expectEqual(`lưu đúng ${field}`, saved[field], body[field]));
    expectTrue('cusNo gồm mã tỉnh và 10 chữ số', /^79\d{10}$/.test(saved.cusNo), saved.cusNo);
    expectStatus('không bắt buộc địa chỉ', customers.create(newCustomerBody({ address: undefined })), 200);
  });

  testCase('Thêm khách hàng với dữ liệu sai', () => {
    const create = (overrides) => customers.create(newCustomerBody(overrides));

    expectInvalid('body rỗng', customers.create({}),
      'fullName', 'cccd', 'phone', 'email', 'provinceCode', 'customerTypeCode');
    expectInvalid('họ tên chỉ có khoảng trắng', create({ fullName: '   ' }), 'fullName');
    expectInvalid('họ tên 101 ký tự', create({ fullName: 'a'.repeat(101) }), 'fullName');
    expectInvalid('CCCD 11 số', create({ cccd: '07920300123' }), 'cccd');
    expectInvalid('số điện thoại bàn', create({ phone: '0212345678' }), 'phone');
    expectInvalid('email sai định dạng', create({ email: 'khong-phai-email' }), 'email');
    expectError('tỉnh không có trong danh mục', create({ provinceCode: '99' }), 400, 'Province code not found');
  });

  testCase('Email, SĐT, CCCD không được trùng', () => {
    const { email, phone, cccd } = createCustomer();

    expectError('trùng email', customers.create(newCustomerBody({ email })), 400, 'Email already exists');
    expectError('trùng SĐT', customers.create(newCustomerBody({ phone })), 400, 'Phone already exists');
    expectError('trùng CCCD', customers.create(newCustomerBody({ cccd })), 400, 'CCCD already exists');
  });
}
