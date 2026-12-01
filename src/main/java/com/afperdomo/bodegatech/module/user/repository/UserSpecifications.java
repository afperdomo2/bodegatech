package com.afperdomo.bodegatech.module.user.repository;

import com.afperdomo.bodegatech.module.user.entity.User;
import com.afperdomo.bodegatech.module.user.enums.UserRole;
import org.springframework.data.jpa.domain.Specification;

import java.util.Locale;

public final class UserSpecifications {

    private UserSpecifications() {
    }

    public static Specification<User> notDeleted() {
        return (root, query, cb) -> cb.isNull(root.get("deletedAt"));
    }

    public static Specification<User> deleted() {
        return (root, query, cb) -> cb.isNotNull(root.get("deletedAt"));
    }

    public static Specification<User> hasActiveStatus(Boolean isActive) {
        return (root, query, cb) -> isActive == null
                ? cb.conjunction()
                : cb.equal(root.get("isActive"), isActive);
    }

    public static Specification<User> hasRole(UserRole role) {
        return (root, query, cb) -> role == null
                ? cb.conjunction()
                : cb.equal(root.join("roles"), role);
    }

    public static Specification<User> matchesSearch(String search) {
        return (root, query, cb) -> {
            if (search == null || search.isBlank()) {
                return cb.conjunction();
            }
            String pattern = "%" + search.trim().toLowerCase(Locale.ROOT) + "%";
            return cb.or(
                    cb.like(cb.lower(root.get("name")), pattern),
                    cb.like(cb.lower(root.get("email")), pattern));
        };
    }
}
