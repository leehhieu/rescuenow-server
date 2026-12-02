package com.example.rescueserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class RescueserverApplication {

	public static void main(String[] args) {
		SpringApplication.run(RescueserverApplication.class, args);
	}

}
