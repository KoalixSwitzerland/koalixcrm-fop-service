package net.koalix.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Product of a commercial document position, as delivered by the nested
 * endpoint under the position key {@code product_type}. The values are those
 * the document was calculated with, not those of the catalogue today.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProductDto(
        Long id,
        String productTypeIdentifier,
        String title,
        String description,
        String sku,
        String characteristics,
        String taxRate
) {
}
