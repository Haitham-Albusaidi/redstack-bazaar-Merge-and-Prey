package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.util.UUID;

public record LowStockProductResponse(UUID productId, String name, int stock) {}
