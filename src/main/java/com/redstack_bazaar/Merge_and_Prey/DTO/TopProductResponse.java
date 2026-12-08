package com.redstack_bazaar.Merge_and_Prey.DTO;

import java.util.UUID;

public record TopProductResponse(UUID productId, String name, Long unitsSold) {}
