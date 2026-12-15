package com.example.demo.global.response;

import lombok.Getter;

@Getter
public class ApiResponse<T> {

    private final T data;

    private ApiResponse(T data) {
        this.data = data;
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(data);
    }

    public static ApiResponse<Void> success() {
        return new ApiResponse<>(null);
    }
}
