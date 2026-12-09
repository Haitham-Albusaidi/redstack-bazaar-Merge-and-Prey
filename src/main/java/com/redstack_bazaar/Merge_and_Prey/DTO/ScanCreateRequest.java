package com.redstack_bazaar.Merge_and_Prey.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.UUID;

public record ScanCreateRequest(@NotNull UUID productId, @NotBlank @Pattern(regexp = "[a-z_]+") String sequence) {
}
