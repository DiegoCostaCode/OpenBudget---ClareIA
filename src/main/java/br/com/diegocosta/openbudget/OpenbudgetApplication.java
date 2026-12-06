package br.com.diegocosta.openbudget;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class OpenbudgetApplication {

	public static void main(String[] args) {
		SpringApplication.run(OpenbudgetApplication.class, args);
	}

}
