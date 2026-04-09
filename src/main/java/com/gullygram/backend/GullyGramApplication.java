package com.gullygram.backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class GullyGramApplication {

	public static void main(String[] args) {
		SpringApplication.run(GullyGramApplication.class, args);
	}

}
