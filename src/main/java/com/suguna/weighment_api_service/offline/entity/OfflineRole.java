package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "tbl_roles")
public class OfflineRole {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "temp_id")
    private Long tempId;

    @Column(name = "id")
    private Long id;

    @Column(name = "application")
    private String application;

    @Column(name = "role_name")
    private String roleName;

    @Column(name = "role_desc")
    private String roleDesc;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "updated_by")
    private Long updatedBy;

    @Column(name = "status")
    private String status;

    @Column(name = "role_for")
    private String roleFor;

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;
}
