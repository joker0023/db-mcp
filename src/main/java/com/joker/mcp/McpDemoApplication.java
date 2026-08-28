package com.joker.mcp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import lombok.extern.slf4j.Slf4j;

@SpringBootApplication
@Slf4j
public class McpDemoApplication {
	
	public static void main(String[] args) {
		SpringApplication.run(McpDemoApplication.class, args);
		log.info("McpDemoApplication start ok !!!!!!");
	}
}
