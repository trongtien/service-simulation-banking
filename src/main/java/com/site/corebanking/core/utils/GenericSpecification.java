package com.site.corebanking.core.utils;

import java.util.Collection;
import java.util.Locale;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;

import org.springframework.data.jpa.domain.Specification;

/**
 * Chuyển một {@link SearchCriteria} thành Predicate, dùng được cho mọi entity.
 */
public record GenericSpecification<T>(SearchCriteria criteria) implements Specification<T> {

    private static final char LIKE_ESCAPE = '\\';

    @Override
    @SuppressWarnings({ "unchecked", "rawtypes" })
    public Predicate toPredicate(Root<T> root, CriteriaQuery<?> query, CriteriaBuilder cb) {
        Path path = resolvePath(root, criteria.key());
        Object value = criteria.value();

        return switch (criteria.operation()) {
            case EQUAL -> cb.equal(path, value);
            case NOT_EQUAL -> cb.notEqual(path, value);
            case GREATER_THAN -> cb.greaterThan(path, (Comparable) value);
            case GREATER_THAN_OR_EQUAL -> cb.greaterThanOrEqualTo(path, (Comparable) value);
            case LESS_THAN -> cb.lessThan(path, (Comparable) value);
            case LESS_THAN_OR_EQUAL -> cb.lessThanOrEqualTo(path, (Comparable) value);
            case LIKE -> cb.like(cb.lower(path), containsPattern(value), LIKE_ESCAPE);
            case NOT_LIKE -> cb.notLike(cb.lower(path), containsPattern(value), LIKE_ESCAPE);
            case IN -> path.in((Collection<?>) value);
            case NOT_IN -> cb.not(path.in((Collection<?>) value));
            case IS_NULL -> cb.isNull(path);
            case IS_NOT_NULL -> cb.isNotNull(path);
        };
    }

    // "province.region" -> root.get("province").get("region"); Hibernate tự JOIN,
    // còn "province.code"
    // (khóa của bảng liên kết) thì đọc thẳng cột khóa ngoại, không JOIN
    private static Path<?> resolvePath(Root<?> root, String key) {
        Path<?> path = root;
        for (String attribute : key.split("\\.")) {
            path = path.get(attribute);
        }
        return path;
    }

    // Không phân biệt hoa thường; người dùng gõ "%" hoặc "_" thì hiểu là ký tự
    // thường, không phải wildcard
    private static String containsPattern(Object value) {
        String escaped = value.toString().toLowerCase(Locale.ROOT)
                .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
