package io.github.pgatzka.helios;

import io.github.pgatzka.helios.properties.HeliosProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(HeliosProperties.class)
public class Application {

    static void main(String[] args) {
        SpringApplication.run(Application.class, args);
    }

}
