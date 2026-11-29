package io.cloudcart.service;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record OrderRequest(
        @NotNull Long customerId,
        @NotEmpty @Size(max = 20) List<@Valid Line> lines) {

    public record Line(@NotNull Long productId, @Min(1) @Max(100) int quantity) {}
}
