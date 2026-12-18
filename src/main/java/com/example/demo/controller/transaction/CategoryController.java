package com.example.demo.controller.transaction;

import com.example.demo.dto.transaction.CategoryCreateRequest;
import com.example.demo.dto.transaction.CategoryListResponse;
import com.example.demo.dto.transaction.CategoryResponse;
import com.example.demo.dto.transaction.CategoryUpdateRequest;
import com.example.demo.global.response.ApiResponse;
import com.example.demo.global.security.LoginMember;
import com.example.demo.service.transaction.CategoryService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController implements CategoryApi {

    private final CategoryService categoryService;

    @GetMapping
    @Override
    public ApiResponse<CategoryListResponse> getCategories(@LoginMember Long memberId) {
        return ApiResponse.success(categoryService.getCategories(memberId));
    }

    @PostMapping
    @Override
    public ApiResponse<CategoryResponse> createCategory(@LoginMember Long memberId,
                                                        @Valid @RequestBody CategoryCreateRequest request) {
        return ApiResponse.success(categoryService.create(memberId, request));
    }

    @PatchMapping("/{categoryId}")
    @Override
    public ApiResponse<CategoryResponse> updateCategory(@LoginMember Long memberId, @PathVariable Long categoryId,
                                                        @Valid @RequestBody CategoryUpdateRequest request) {
        return ApiResponse.success(categoryService.update(memberId, categoryId, request));
    }

    @DeleteMapping("/{categoryId}")
    @Override
    public ApiResponse<Void> deleteCategory(@LoginMember Long memberId, @PathVariable Long categoryId) {
        categoryService.delete(memberId, categoryId);
        return ApiResponse.success();
    }
}
