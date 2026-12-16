package com.suguna.weighment_api_service.offline.controller;

import com.suguna.weighment_api_service.offline.ConditionalOnOfflineEnabled;
import com.suguna.weighment_api_service.offline.entity.TestEntity;
import com.suguna.weighment_api_service.offline.repository.TestRepository;
import java.util.List;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnOfflineEnabled
@RequestMapping("/api/offline/test")
public class OfflineTestController {

    private final TestRepository testRepository;

    public OfflineTestController(TestRepository testRepository) {
        this.testRepository = testRepository;
    }

    @PostMapping
    @Transactional("offlineTransactionManager")
    public TestEntity create(@RequestBody TestEntity entity) {
        return testRepository.save(entity);
    }

    @GetMapping
    @Transactional(value = "offlineTransactionManager", readOnly = true)
    public List<TestEntity> getAll() {
        return testRepository.findAll();
    }
}
