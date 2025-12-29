package com.ecommerce.project.sevice;

import com.ecommerce.project.model.Category;

import java.util.List;

public interface CategoryService {

    String deleteCategory(Long categoryId);

    List<Category> getAllCategory();
    void createCategory(Category category);

    Category updateCategory(Category category, Long categoryId);
}
