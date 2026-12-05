package com.suguna.weighment_api_service.offline.entity;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class OfflineDeviceId implements Serializable {

    private Long deviceId;

    private String empCode;

    private String application;
}
