package com.gullygram.backend.config;

import com.gullygram.backend.entity.Interest;
import com.gullygram.backend.repository.InterestRepository;
import com.gullygram.backend.service.SeedContentService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final InterestRepository interestRepository;
    private final SeedContentService seedContentService;

    @Override
    public void run(String... args) throws Exception {
        if (interestRepository.count() == 0) {
            log.info("Seeding initial interests...");
            List<String> interests = Arrays.asList(
                "Technology", "Sports", "Music", "Food", "Travel", 
                "Movies", "Books", "Gaming", "Fitness", "Art",
                "Startups", "Nightlife", "Photography", "Fashion", "Pets"
            );

            interests.forEach(name -> {
                interestRepository.save(Interest.builder().name(name).build());
            });
            log.info("Seeded {} interests.", interests.size());

            // Also seed some content since we are in a fresh DB
            log.info("Seeding sample content...");
            seedContentService.seedKoramangala();
            seedContentService.seedIndiranagar();
        }
    }
}
