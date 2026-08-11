package com.gullygram.backend.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.time.Clock;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        // Serve uploaded files from the uploads directory
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:uploads/");
    }

    /**
     * Single system Clock for time-dependent services (streaks, schedulers).
     * Injecting a Clock instead of calling {@code LocalDate.now()} directly
     * lets tests pin "today" deterministically.
     */
    @Bean
    public Clock systemClock() {
        return Clock.systemDefaultZone();
    }
}
