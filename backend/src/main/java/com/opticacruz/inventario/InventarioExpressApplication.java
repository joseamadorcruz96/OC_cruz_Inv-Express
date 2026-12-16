package com.opticacruz.inventario;

import com.opticacruz.inventario.config.AppProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@EnableConfigurationProperties(AppProperties.class)
public class InventarioExpressApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventarioExpressApplication.class, args);
    }
}
