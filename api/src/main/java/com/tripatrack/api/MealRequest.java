package com.tripatrack.api;

import java.util.List;

public record MealRequest(Long dishId, String eatenAt, String notes, List<Long> ingredientIds) {
}