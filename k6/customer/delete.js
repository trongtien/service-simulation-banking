import { accounts, customers } from '../lib/api.js';
import { expectEqual, expectError, expectStatus, must, testCase } from '../lib/assert.js';
import { UNKNOWN_ID, createCustomer, newCustomerBody } from '../data/customer.js';

const NOT_FOUND = 'Customer ID not found';

export default function () {
  testCase('Xoá khách hàng', () => {
    const customer = createCustomer();
    const { id, cusNo, cccd } = customer;
    const account = must(accounts.open({ cusNo, transactionLimit: 1000000 }), 201);

    expectError('còn tài khoản chưa đóng', customers.remove(id), 422,
      'Customer still has accounts that are not closed');
    must(accounts.close(account.id, 'k6'), 204);
    expectStatus('đã đóng hết tài khoản', customers.remove(id), 204);

    expectError('không xem được nữa', customers.get(id), 404, NOT_FOUND);
    expectError('không sửa được nữa', customers.update(id, customer), 404, NOT_FOUND);
    expectError('không xoá lại được', customers.remove(id), 404, NOT_FOUND);
    expectEqual('không còn trong kết quả tìm kiếm', must(customers.search({ cccd }), 200).totalElements, 0);
    expectError('không mở được tài khoản mới', accounts.open({ cusNo, transactionLimit: 1000000 }), 404,
      'Customer number not found');
    expectError('CCCD vẫn bị giữ', customers.create(newCustomerBody({ cccd })), 400, 'CCCD already exists');
  });

  testCase('Xoá khách hàng không tồn tại', () => {
    expectError('xoá', customers.remove(UNKNOWN_ID), 404, NOT_FOUND);
  });
}
