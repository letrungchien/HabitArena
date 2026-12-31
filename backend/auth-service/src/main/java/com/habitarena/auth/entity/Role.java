package com.habitarena.auth.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;

/** Bảng roles: dữ liệu chuẩn, được tạo sẵn bởi migration V2. */
@Entity
@Table(name = "roles")
public class Role extends BaseEntity {

    @Enumerated(EnumType.STRING)
    @Column(name = "name", nullable = false, unique = true, length = 50)
    private RoleName name;

    @Column(name = "description")
    private String description;

    protected Role() {
    }

    public RoleName getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }
}
