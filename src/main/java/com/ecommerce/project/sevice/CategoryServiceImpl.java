package com.ecommerce.project.sevice;

import com.ecommerce.project.model.Category;
import com.ecommerce.project.repositories.CategoryRepositories;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class CategoryServiceImpl implements CategoryService{

    //List<Category> categories = new ArrayList<>();
    Long next = 1L;
    @Autowired
    private CategoryRepositories categoryRepositories;

    @Override
    public String deleteCategory(Long categoryId) {
        Category deleteCategories = categoryRepositories.findById(categoryId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Resource not found"));

        categoryRepositories.delete(deleteCategories);
        return "CategoryId " + categoryId + " deleted Successfully !!";
    }

    @Override
    public List<Category> getAllCategory() {
        return categoryRepositories.findAll();
    }

    @Override
    public void createCategory(Category category) {
        //category.setCategoryId(next++);
        categoryRepositories.save(category);
    }

    @Override
    public Category updateCategory(Category category, Long categoryId) {

        Category savedCategory = categoryRepositories.findById(categoryId)
                                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Category not found"));

        savedCategory.setCategoryName(category.getCategoryName());
        savedCategory = categoryRepositories.save(savedCategory);
        return savedCategory;
    }
}
