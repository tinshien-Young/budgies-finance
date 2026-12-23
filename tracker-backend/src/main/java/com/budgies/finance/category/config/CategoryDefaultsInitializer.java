package com.budgies.finance.category.config;

import com.budgies.finance.category.service.CategoryService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class CategoryDefaultsInitializer implements ApplicationRunner {

    private final CategoryService categoryService;

    public CategoryDefaultsInitializer(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    @Override
    public void run(ApplicationArguments args) {
        categoryService.ensureDefaultCategories();
    }
}
