package com.tripatrack.api;

public record SymptomRequest(Long symptomTypeId, Integer severity, String startedAt, String notes) {}