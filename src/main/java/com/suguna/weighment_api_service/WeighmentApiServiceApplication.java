package com.suguna.weighment_api_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;


@SpringBootApplication
@EnableScheduling
public class WeighmentApiServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(WeighmentApiServiceApplication.class, args);
	}

}
