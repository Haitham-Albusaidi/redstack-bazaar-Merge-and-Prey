package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.util.Map;


 // The shared JSON error response. Field errors map field names to validation messages.

public record ApiErrorResponse(int status, String message, String path, Map<String, String> fieldErrors) {
}
