package com.suguna.weighment_api_service.offline.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import java.time.LocalDateTime;

@Getter
@Setter
@Entity
@Table(name = "tbl_role_menu_mapping")
public class OfflineRoleMenuAccess {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "role_id")
    private Long roleId;

    @Column(name = "menu_id")
    private Long menuId;

    @Column(name = "can_read")
    private String canRead;

    @Column(name = "can_write")
    private String canWrite;

    @Column(name = "can_update")
    private String canUpdate;

    @Column(name = "can_delete")
    private String canDelete;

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

    @Column(name = "ref_source")
    private String refSource;

    @Column(name = "sync_at")
    private LocalDateTime syncAt;

    @Column(name = "temp_role_id")
    private Long tempRoleId;

    @Column(name = "temp_menu_id")
    private Long tempMenuId;
}
