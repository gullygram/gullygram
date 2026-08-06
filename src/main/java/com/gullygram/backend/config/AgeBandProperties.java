package com.gullygram.backend.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Config-driven age category thresholds (they change frequently). Category is
 * computed live from age, never stored — editing these reflects everywhere.
 *
 *   age <= infantMaxAge             → INFANT
 *   infantMaxAge < age < adultMinAge → CHILD
 *   age >= adultMinAge              → ADULT
 */
@Component
@ConfigurationProperties(prefix = "app.age-bands")
@Data
public class AgeBandProperties {

    private int infantMaxAge = 2;
    private int childMinAge = 3;
    private int adultMinAge = 18;

    public String categoryFor(int age) {
        if (age <= infantMaxAge) return "INFANT";
        if (age < adultMinAge) return "CHILD";
        return "ADULT";
    }
}
