package com.mountblue.redditclone.configuration;

import com.mountblue.redditclone.entity.Category;
import com.mountblue.redditclone.repository.CategoryRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class CategoryConfig {

    @Bean
    public CommandLineRunner seedCategories(CategoryRepository categoryRepository) {
        return args -> {
            List<String> defaults = List.of(
                    "Technology", "Gaming", "Science", "Sports",
                    "Music", "Art", "Finance", "Health",
                    "Education", "Food", "Travel", "News"
            );

            for (String name : defaults) {
                try {
                    if (categoryRepository.findByName(name).isEmpty()) {
                        categoryRepository.save(new Category(null, name));
                    }
                } catch (Exception e) {
                    System.err.println("Skipping category seed for '" + name + "': " + e.getMessage());
                }

            }
        };
    }
}