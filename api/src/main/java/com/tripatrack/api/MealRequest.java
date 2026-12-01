package com.tripatrack.api;

public record MealRequest(Long dishId, String eatenAt, String notes) {}