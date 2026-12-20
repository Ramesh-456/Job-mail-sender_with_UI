package com.jobmail;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * REST backend for the Job Mail Sender UI. Start it from the backend folder:
 * <pre>
 *   java -jar target/job-mail-sender.jar
 * </pre>
 * Settings (SMTP, resume, template...) live in src/main/resources/application.properties.
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class Application {

    public static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }
}
