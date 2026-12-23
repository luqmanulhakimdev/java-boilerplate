package com.boilerplate.app.common.constant;

public final class AppConstants {

    private AppConstants() {}

    public static final String API_V1 = "/api/v1";
    public static final int DEFAULT_PAGE_NUMBER = 0;
    public static final int DEFAULT_PAGE_SIZE = 20;
    public static final int MAX_PAGE_SIZE = 100;
    public static final String DEFAULT_SORT_BY = "createdAt";
    public static final String DEFAULT_SORT_DIRECTION = "desc";

    public static final String CACHE_PRODUCTS = "products";
    public static final String CACHE_EXTERNAL_POSTS = "external-posts";
}
