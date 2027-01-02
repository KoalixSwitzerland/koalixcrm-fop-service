package net.koalix.api;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.tomakehurst.wiremock.WireMockServer;
import net.koalix.api.dto.CommercialDocumentDto;
import net.koalix.api.dto.CommercialDocumentMediaDto;
import net.koalix.api.dto.CommercialDocumentPositionDto;
import net.koalix.api.dto.ProductDto;
import net.koalix.api.dto.PdfExportProcessDto;
import net.koalix.api.dto.PdfExportProcessPatchDto;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClient;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

class CrmApiClientTest {

    private WireMockServer wireMock;
    private CrmApiClient client;

    @BeforeEach
    void setUp() {
        wireMock = new WireMockServer(options().dynamicPort());
        wireMock.start();

        // Discovery doc so the OIDC provider finds a token endpoint
        wireMock.stubFor(get(urlEqualTo("/realms/koalix/.well-known/openid-configuration"))
                .willReturn(okJson("{\"token_endpoint\":\"" + wireMock.baseUrl() + "/token\"}")));
        wireMock.stubFor(post(urlEqualTo("/token"))
                .willReturn(okJson("{\"access_token\":\"T1\",\"expires_in\":300}")));

        var webClient = WebClient.builder().build();
        var tokens = new OidcTokenProvider(
                wireMock.baseUrl() + "/realms/koalix",
                "pdf-worker", "secret",
                webClient, new ObjectMapper());

        client = new CrmApiClient(webClient, tokens, wireMock.baseUrl(), null, null);
    }

    @AfterEach
    void tearDown() {
        wireMock.stop();
    }

    @Test
    void getPdfExportProcess_parsesJson() {
        wireMock.stubFor(get(urlEqualTo("/koalixcrm_core/api/v1/9/pdf-export-processes/42/"))
                .willReturn(okJson("""
                        {
                          "id": 42,
                          "source_model": "Invoice",
                          "source_id": 17,
                          "template_set": 3,
                          "triggered_by": 5,
                          "status": "processing",
                          "result_url": "",
                          "error_message": "",
                          "created_at": "2026-04-16T12:34:56Z",
                          "updated_at": "2026-04-16T12:35:10Z"
                        }
                        """)));
        PdfExportProcessDto dto = client.getPdfExportProcess(9L, 42L);
        assertThat(dto.id()).isEqualTo(42L);
        assertThat(dto.sourceModel()).isEqualTo("Invoice");
        assertThat(dto.status()).isEqualTo("processing");
    }

    @Test
    void patchPdfExportProcess_sendsBodyAndReturnsDto() {
        wireMock.stubFor(patch(urlEqualTo("/koalixcrm_core/api/v1/9/pdf-export-processes/42/"))
                .willReturn(okJson("""
                        {"id":42,"source_model":"Invoice","source_id":17,"status":"completed"}
                        """)));

        PdfExportProcessDto dto = client.patchPdfExportProcess(
                9L, 42L, new PdfExportProcessPatchDto("completed", "http://s3/x.pdf", null));

        assertThat(dto.status()).isEqualTo("completed");
        wireMock.verify(patchRequestedFor(urlEqualTo("/koalixcrm_core/api/v1/9/pdf-export-processes/42/"))
                .withHeader("Authorization", equalTo("Bearer T1"))
                .withRequestBody(matchingJsonPath("$.status", equalTo("completed"))));
    }

    @Test
    void createMedia_postsJson() {
        wireMock.stubFor(post(urlEqualTo("/koalixcrm_contracts/api/v1/9/commercial-document-media/"))
                .willReturn(aResponse().withStatus(201).withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"id":101,"commercial_document":17,"s3_url":"pdf-exports/x.pdf","status":"completed"}
                                """)));

        // s3Url carries the RELATIVE key — Django rejects absolute URIs with 400.
        CommercialDocumentMediaDto body = new CommercialDocumentMediaDto(
                null, 17L, 42L, "pdf-exports/x.pdf",
                "completed", "application/pdf", null, null, null);

        CommercialDocumentMediaDto created = client.createCommercialDocumentMedia(9L, body);

        assertThat(created.id()).isEqualTo(101L);
    }

    @Test
    void getCommercialDocumentNested_bindsProductOfPosition() {
        wireMock.stubFor(get(urlEqualTo("/koalixcrm_contracts/api/v1/9/quotations/44/nested/"))
                .willReturn(okJson("""
                        {
                          "id": 44,
                          "type": "Quotation",
                          "valid_until": "2027-02-01",
                          "items": [
                            {
                              "id": 201,
                              "position_number": 10,
                              "description": "Consulting hour",
                              "quantity": "10.00",
                              "unit": {"id": 3, "description": "Hour", "short_name": "h"},
                              "product_type": {
                                "id": 301,
                                "product_type_identifier": "CONS-H",
                                "title": "Consulting hour",
                                "description": "Senior consulting",
                                "sku": "CONS-H-SENIOR",
                                "characteristics": "Level: senior",
                                "tax_rate": "8.10"
                              },
                              "position_price_per_unit": "120.000000",
                              "net_price": "1200.00",
                              "tax_amount": "97.20",
                              "gross_price": "1297.20",
                              "position_tax_rate": "8.10"
                            },
                            {
                              "id": 202,
                              "position_number": 20,
                              "description": "Free text position",
                              "product_type": null,
                              "position_tax_rate": "2.60"
                            }
                          ]
                        }
                        """)));

        CommercialDocumentDto doc = client.getCommercialDocumentNested(9L, "Quotation", 44L);

        assertThat(doc.extra()).containsExactly(entry("valid_until", "2027-02-01"));
        assertThat(doc.items()).hasSize(2);
        ProductDto product = doc.items().get(0).product();
        assertThat(product).isNotNull();
        assertThat(product.id()).isEqualTo(301L);
        assertThat(product.productTypeIdentifier()).isEqualTo("CONS-H");
        assertThat(product.title()).isEqualTo("Consulting hour");
        assertThat(product.description()).isEqualTo("Senior consulting");
        assertThat(product.sku()).isEqualTo("CONS-H-SENIOR");
        assertThat(product.characteristics()).isEqualTo("Level: senior");
        assertThat(product.taxRate()).isEqualTo("8.10");

        assertThat(doc.items().get(0).netPrice()).isEqualByComparingTo("1200.00");
        assertThat(doc.items().get(0).taxAmount()).isEqualByComparingTo("97.20");
        assertThat(doc.items().get(0).grossPrice()).isEqualByComparingTo("1297.20");

        CommercialDocumentPositionDto freeText = doc.items().get(1);
        assertThat(freeText.product()).isNull();
    }

    @Test
    void retriesOnce_on401() {
        // first call fails, refresh, second call succeeds
        wireMock.stubFor(get(urlEqualTo("/koalixcrm_core/api/v1/9/pdf-export-processes/7/"))
                .inScenario("auth")
                .whenScenarioStateIs(com.github.tomakehurst.wiremock.stubbing.Scenario.STARTED)
                .willReturn(aResponse().withStatus(401))
                .willSetStateTo("retried"));
        wireMock.stubFor(get(urlEqualTo("/koalixcrm_core/api/v1/9/pdf-export-processes/7/"))
                .inScenario("auth")
                .whenScenarioStateIs("retried")
                .willReturn(okJson("{\"id\":7,\"source_model\":\"Invoice\",\"source_id\":1,\"status\":\"pending\"}")));

        PdfExportProcessDto dto = client.getPdfExportProcess(9L, 7L);
        assertThat(dto.id()).isEqualTo(7L);
    }
}
