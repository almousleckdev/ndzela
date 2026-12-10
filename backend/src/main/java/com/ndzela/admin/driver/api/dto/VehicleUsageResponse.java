package com.ndzela.admin.driver.api.dto;

// How many billable days a vehicle has already been in service for, across every past driver.
public record VehicleUsageResponse(int usedDays) {}
