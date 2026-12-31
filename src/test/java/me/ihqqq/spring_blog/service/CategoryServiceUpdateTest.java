package me.ihqqq.spring_blog.service;

import me.ihqqq.spring_blog.dto.request.CategoryRequest;
import me.ihqqq.spring_blog.dto.response.CategoryResponse;
import me.ihqqq.spring_blog.entity.Category;
import me.ihqqq.spring_blog.mapper.CategoryMapper;
import me.ihqqq.spring_blog.repository.CategoryRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryServiceUpdateTest {

    @Mock CategoryRepository categoryRepository;
    @Mock CategoryMapper categoryMapper;

    @InjectMocks CategoryService categoryService;

    @Test
    void changingOnlyLetterCaseKeepsTheSlug() {
        Category category = new Category();
        category.setId("c1");
        category.setName("java");
        category.setSlug("java");
        when(categoryRepository.findById("c1")).thenReturn(Optional.of(category));
        when(categoryRepository.existsByNameAndIdNot("Java", "c1")).thenReturn(false);
        when(categoryRepository.save(category)).thenReturn(category);
        when(categoryMapper.toCategoryResponse(category)).thenReturn(new CategoryResponse());

        categoryService.updateCategory("c1", CategoryRequest.builder().name("Java").build());

        assertThat(category.getSlug()).isEqualTo("java");
    }
}