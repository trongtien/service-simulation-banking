package com.site.corebanking.core.entities;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;

/** Một phiên đăng nhập của admin: mỗi lần đăng nhập thêm 1 dòng. */
@Entity
@Table(name = "admin_sessions")
@Getter
@Setter
public class AdminSessionEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false, updatable = false)
    private AdminEntity admin;

    /** SHA-256 của refresh token. null = phiên đã đăng xuất. */
    @Column(name = "refresh_token_hash", unique = true, length = 64)
    private String refreshTokenHash;

    /** Thời điểm đăng nhập; hạn của phiên tính từ đây, refresh không gia hạn thêm. */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }
}
