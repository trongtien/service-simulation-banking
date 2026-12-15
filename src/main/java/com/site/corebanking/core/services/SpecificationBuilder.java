package com.site.corebanking.core.services;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import org.springframework.data.jpa.domain.Specification;

import com.site.corebanking.core.enums.SearchOperationEnum;
import com.site.corebanking.core.utils.GenericSpecification;
import com.site.corebanking.core.utils.SearchCriteria;

/**
 * Ghép điều kiện lọc động (nối bằng AND) cho mọi entity, dùng chung cho các
 * *Specifications của từng module.
 * Điều kiện có giá trị rỗng (null, chuỗi trắng, collection rỗng) bị bỏ qua, nên
 * truyền thẳng được các tham số
 * tùy chọn của query object. key là tên field của entity, field lồng viết qua
 * dấu chấm ("province.region").
 *
 * SpecificationBuilder.&lt;CustomerEntity&gt;builder()
 * .equal("deleted", false)
 * .likeAny(query.keyword(), "fullName", "email", "phone")
 * .betweenDates("createdAt", query.createdFrom(), query.createdTo())
 * .anyOf(or -&gt; or.equal("province.code", "01").in("province.code",
 * otherCodes))
 * .build();
 */
public final class SpecificationBuilder<T> {

    private final List<Specification<T>> specifications = new ArrayList<>();

    private SpecificationBuilder() {
    }

    public static <T> SpecificationBuilder<T> builder() {
        return new SpecificationBuilder<>();
    }

    /**
     * Điều kiện tổng quát, các hàm tiện ích bên dưới đều đi qua đây. Toán tử cần
     * giá trị mà giá trị rỗng thì bỏ
     * qua điều kiện; chuỗi được trim trước khi so sánh.
     */
    public SpecificationBuilder<T> where(String key, SearchOperationEnum operation, Object value) {
        if (operation.requiresValue() && isEmpty(value)) {
            return this;
        }
        Object normalized = value instanceof String text ? text.trim() : value;
        specifications.add(new GenericSpecification<>(new SearchCriteria(key, operation, normalized)));
        return this;
    }

    public SpecificationBuilder<T> equal(String key, Object value) {
        return where(key, SearchOperationEnum.EQUAL, value);
    }

    public SpecificationBuilder<T> notEqual(String key, Object value) {
        return where(key, SearchOperationEnum.NOT_EQUAL, value);
    }

    public SpecificationBuilder<T> gt(String key, Comparable<?> value) {
        return where(key, SearchOperationEnum.GREATER_THAN, value);
    }

    public SpecificationBuilder<T> gte(String key, Comparable<?> value) {
        return where(key, SearchOperationEnum.GREATER_THAN_OR_EQUAL, value);
    }

    public SpecificationBuilder<T> lt(String key, Comparable<?> value) {
        return where(key, SearchOperationEnum.LESS_THAN, value);
    }

    public SpecificationBuilder<T> lte(String key, Comparable<?> value) {
        return where(key, SearchOperationEnum.LESS_THAN_OR_EQUAL, value);
    }

    /** from <= key <= to, mỗi cận có thể null (bỏ qua cận đó). */
    public SpecificationBuilder<T> between(String key, Comparable<?> from, Comparable<?> to) {
        return gte(key, from).lte(key, to);
    }

    /**
     * Cột thời gian nằm trong các ngày [from, to], tính trọn ngày to: from 00:00 <=
     * key < (to + 1 ngày) 00:00.
     * Mỗi cận có thể null (bỏ qua cận đó).
     */
    public SpecificationBuilder<T> betweenDates(String key, LocalDate from, LocalDate to) {
        return gte(key, startOfDay(from)).lt(key, startOfDay(to == null ? null : to.plusDays(1)));
    }

    /**
     * Chứa chuỗi, không phân biệt hoa thường: lower(key) LIKE '%value%'; "%" và "_"
     * được hiểu là ký tự thường.
     */
    public SpecificationBuilder<T> like(String key, String value) {
        return where(key, SearchOperationEnum.LIKE, value);
    }

    public SpecificationBuilder<T> notLike(String key, String value) {
        return where(key, SearchOperationEnum.NOT_LIKE, value);
    }

    /** value chứa trong ít nhất một field: (a LIKE ? OR b LIKE ? ...). */
    public SpecificationBuilder<T> likeAny(String value, String... keys) {
        return anyOf(group -> {
            for (String key : keys) {
                group.like(key, value);
            }
        });
    }

    public SpecificationBuilder<T> in(String key, Collection<?> values) {
        return where(key, SearchOperationEnum.IN, values);
    }

    public SpecificationBuilder<T> notIn(String key, Collection<?> values) {
        return where(key, SearchOperationEnum.NOT_IN, values);
    }

    public SpecificationBuilder<T> isNull(String key) {
        return where(key, SearchOperationEnum.IS_NULL, null);
    }

    public SpecificationBuilder<T> isNotNull(String key) {
        return where(key, SearchOperationEnum.IS_NOT_NULL, null);
    }

    /**
     * Nhóm OR: ít nhất 1 điều kiện trong nhóm đúng. Nhóm dùng được mọi toán tử ở
     * trên; nhóm không còn điều kiện
     * nào (mọi giá trị rỗng) thì bỏ qua cả nhóm.
     */
    public SpecificationBuilder<T> anyOf(Consumer<SpecificationBuilder<T>> group) {
        SpecificationBuilder<T> nested = new SpecificationBuilder<>();
        group.accept(nested);
        if (!nested.specifications.isEmpty()) {
            specifications.add(Specification.anyOf(nested.specifications));
        }
        return this;
    }

    /**
     * Ghép thêm điều kiện tự viết (subquery, hàm SQL...) mà các toán tử trên không
     * diễn tả được.
     */
    public SpecificationBuilder<T> and(Specification<T> specification) {
        if (specification != null) {
            specifications.add(specification);
        }
        return this;
    }

    /** Không có điều kiện nào thì trả về Specification không lọc (lấy tất cả). */
    public Specification<T> build() {
        return Specification.allOf(specifications);
    }

    private static LocalDateTime startOfDay(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    private static boolean isEmpty(Object value) {
        return value == null
                || value instanceof String text && text.isBlank()
                || value instanceof Collection<?> values && values.isEmpty();
    }
}
