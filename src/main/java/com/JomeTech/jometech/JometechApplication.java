package com.JomeTech.jometech;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication
@EnableJpaRepositories(basePackages = {"com.JomeTech.jometech.repository"})
@EntityScan(basePackages = {"com.JomeTech.jometech.model"})
public class JometechApplication {

	public static void main(String[] args) {
		SpringApplication.run(JometechApplication.class, args);
	}

}
