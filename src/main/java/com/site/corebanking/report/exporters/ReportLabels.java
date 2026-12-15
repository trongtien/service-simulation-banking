package com.site.corebanking.report.exporters;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import com.site.corebanking.core.enums.AccountTierEnum;
import com.site.corebanking.core.enums.TransactionTypeEnum;
import com.site.corebanking.report.dto.responses.FinancialReportResponse;
import com.site.corebanking.report.dto.responses.FinancialReportResponse.TierBalance;
import com.site.corebanking.report.enums.ReportIntervalEnum;

/**
 * Nhãn tiếng Việt và cách hiển thị số / ngày, dùng chung cho mọi định dạng file
 * để các file có cùng nội dung.
 */
final class ReportLabels {

    static final String TITLE = "BÁO CÁO TÀI CHÍNH";
    static final String PERIOD = "Kỳ báo cáo";
    static final String GROUP_BY = "Xu hướng theo";
    static final String GENERATED_AT = "Thời điểm lập";
    static final String CURRENCY = "Đơn vị tiền";
    static final String CURRENCY_VALUE = "VND";

    static final String SUMMARY_SHEET = "Tổng quan";
    static final String TREND_SHEET = "Xu hướng giao dịch";

    static final String BALANCE_SECTION = "1. Thống kê số dư";
    static final String OPENING_BALANCE = "Số dư đầu kỳ";
    static final String CLOSING_BALANCE = "Số dư cuối kỳ";
    static final String NET_CHANGE = "Biến động trong kỳ";
    static final String ACCOUNT_COUNT = "Số tài khoản cuối kỳ";
    static final String[] TIER_HEADERS = { "Hạng", "Khoảng số dư cuối kỳ", "Số tài khoản", "Tổng số dư" };

    static final String TRANSACTION_SECTION = "2. Giao dịch và phí đã thu trong kỳ";
    static final String[] TYPE_HEADERS = { "Loại giao dịch", "Số giao dịch", "Tổng số tiền", "Phí đã thu" };
    static final String TOTAL_INFLOW = "Tổng tiền vào (nạp, nhận chuyển khoản)";
    static final String TOTAL_OUTFLOW = "Tổng tiền ra (rút, chuyển khoản đi, phí duy trì)";
    static final String TOTAL_FEE = "Tổng phí giao dịch đã thu";

    static final String TREND_SECTION = "3. Xu hướng giao dịch";
    static final String[] TREND_HEADERS = { "Từ ngày", "Đến ngày", "Số giao dịch", "Tiền vào", "Tiền ra",
            "Phí đã thu", "Dòng tiền ròng" };

    static final String TOTAL = "Tổng cộng";

    private static final Locale VIETNAMESE = Locale.forLanguageTag("vi-VN");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");

    private ReportLabels() {
    }

    static String type(TransactionTypeEnum type) {
        return switch (type) {
            case DEPOSIT -> "Nạp tiền";
            case WITHDRAW -> "Rút tiền";
            case TRANSFER_IN -> "Nhận chuyển khoản";
            case TRANSFER_OUT -> "Chuyển khoản đi";
            case MAINTENANCE_FEE -> "Phí duy trì tài khoản";
        };
    }

    static String tier(AccountTierEnum tier) {
        return switch (tier) {
            case LOW -> "Thấp";
            case MEDIUM -> "Trung bình";
            case HIGH -> "Cao";
        };
    }

    static String interval(ReportIntervalEnum interval) {
        return switch (interval) {
            case DAY -> "Ngày";
            case WEEK -> "Tuần (thứ Hai - Chủ nhật)";
            case MONTH -> "Tháng";
        };
    }

    /** vd: "10.000.000 - dưới 100.000.000"; hạng cao nhất: "từ 100.000.000". */
    static String tierRange(TierBalance tier) {
        String min = amount(tier.minBalance(), 0);
        return tier.maxBalance() == null
                ? "từ " + min
                : min + " - dưới " + amount(tier.maxBalance(), 0);
    }

    static String period(FinancialReportResponse report) {
        return date(report.fromDate()) + " - " + date(report.toDate());
    }

    /** Số tiền kiểu Việt Nam, 2 chữ số thập phân: 1.234.567,89 */
    static String money(BigDecimal value) {
        return amount(value, 2);
    }

    static String count(long value) {
        return String.format(VIETNAMESE, "%,d", value);
    }

    static String date(LocalDate value) {
        return DATE.format(value);
    }

    static String dateTime(LocalDateTime value) {
        return DATE_TIME.format(value);
    }

    private static String amount(BigDecimal value, int decimals) {
        return String.format(VIETNAMESE, "%,." + decimals + "f", value);
    }
}
