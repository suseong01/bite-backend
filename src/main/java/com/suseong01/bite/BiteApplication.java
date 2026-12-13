package com.suseong01.bite;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class BiteApplication {

	public static void main(String[] args) {
		SpringApplication.run(BiteApplication.class, args);
	}

}
