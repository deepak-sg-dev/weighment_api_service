package com.suguna.weighment_api_service.offline.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import com.suguna.weighment_api_service.offline.entity.TestEntity;

public interface TestRepository
        extends JpaRepository<TestEntity, Long> {
}