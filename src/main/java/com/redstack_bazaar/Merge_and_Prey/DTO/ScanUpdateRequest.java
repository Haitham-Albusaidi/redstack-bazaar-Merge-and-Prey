package com.redstack_bazaar.Merge_and_Prey.DTO;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ScanUpdateRequest(@NotBlank @Pattern(regexp = "[a-z_]+") String sequence) {
}
