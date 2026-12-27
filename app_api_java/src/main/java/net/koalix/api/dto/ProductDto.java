package net.koalix.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Product of a commercial document position, as delivered by the nested
 * endpoint under the position key {@code product_type}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ProductDto(
        Long id,
        String productTypeIdentifier,
        String title,
        String description,
        UnitDto baseUom,
        TaxDto taxClass,
        String taxRate
) {
}
