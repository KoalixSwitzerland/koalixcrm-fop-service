package net.koalix.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.OffsetDateTime;

/**
 * Mirrors {@code koalixcrm.contracts.models.commercial_document_media.CommercialDocumentS3Media}.
 *
 * <p>The worker POSTs an instance here after uploading the rendered PDF.
 * Only the fields on the right of {@code id} are writable.
 *
 * <p>{@code s3Url} carries the RELATIVE object key, not an absolute URL. The
 * Django side validates this and rejects {@code http://…} / {@code s3://…}
 * with 400: an absolute URL embeds the endpoint host, which is meaningless to
 * a browser or a different environment. The separate {@code s3Key} field it
 * used to duplicate is gone.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CommercialDocumentMediaDto(
        Long id,
        Long commercialDocument,
        Long pdfExportProcess,
        String s3Url,
        String status,
        String mediaType,
        Long createdBy,
        OffsetDateTime createdAt,
        OffsetDateTime lastUpdatedAt
) {
}
