package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "tbl_users")
public class OfflineUser {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "id")
    private Long id;

    @Column(name = "user_id")
    private Long userId;

    @Column(name = "user_name")
    private String userName;

    @Column(name = "pass_word")
    private String password;

    @Column(name = "name")
    private String name;

    @Column(name = "mobile")
    private Long mobile;

    @Column(name = "email")
    private String email;

    @Column(name = "org_id")
    private Long orgId;

    @Column(name = "user_type")
    private String userType;

    @Column(name = "application")
    private String application;

    @Column(name = "status")
    private String status;

    @Column(name = "last_login_at")
    private LocalDateTime lastLoginAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "password_changed_at")
    private LocalDateTime passwordChangedAt;

    @Column(name = "password_expiry_days")
    private Long passwordExpiryDays;

    @Column(name = "role_id")
    private Long roleId;

    @Column(name = "branch_id")
    private String branchId;

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
