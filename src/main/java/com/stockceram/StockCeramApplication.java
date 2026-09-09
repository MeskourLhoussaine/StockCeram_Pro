package com.stockceram;

import javafx.application.Application;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class StockCeramApplication {

    private static ConfigurableApplicationContext springContext;

    public static void main(String[] args) {
        // Initialize Spring context before JavaFX
        springContext = new SpringApplicationBuilder(StockCeramApplication.class)
                .headless(false)
                .run(args);

        // Launch JavaFX
        Application.launch(StockCeramFxApp.class, args);
    }

    public static ConfigurableApplicationContext getSpringContext() {
        return springContext;
    }
}
