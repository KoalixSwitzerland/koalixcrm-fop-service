package net.koalix.pdf.xml.builders;

import net.koalix.api.dto.CommercialDocumentPositionDto;
import net.koalix.api.dto.ProductDto;
import org.junit.jupiter.api.Test;

import javax.xml.stream.XMLOutputFactory;
import javax.xml.stream.XMLStreamWriter;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the product of a position is written as element {@code product}
 * with its id attribute and the children the XSL templates read.
 */
class PositionXmlBuilderTest {

    private static String write(CommercialDocumentPositionDto position) throws Exception {
        StringWriter out = new StringWriter();
        XMLStreamWriter writer = XMLOutputFactory.newInstance().createXMLStreamWriter(out);
        new PositionXmlBuilder().write(writer, position);
        writer.flush();
        writer.close();
        return out.toString();
    }

    private static CommercialDocumentPositionDto position(ProductDto product) {
        return new CommercialDocumentPositionDto(
                201L, 10, "Consulting hour", new BigDecimal("10.00"),
                null, product,
                BigDecimal.ZERO, new BigDecimal("120.00"), new BigDecimal("8.10"),
                LocalDate.of(2027, 1, 2),
                new BigDecimal("1200.00"), new BigDecimal("97.20"), new BigDecimal("1297.20"), Boolean.FALSE);
    }

    @Test
    void writesProductElementWithChildren() throws Exception {
        ProductDto product = new ProductDto(
                301L, "CONS-H", "Consulting hour", "Senior consulting",
                "CONS-H-SENIOR", "Level: senior", "8.10");

        String xml = write(position(product));

        assertThat(xml).contains("<product id=\"301\">");
        assertThat(xml).contains("<title>Consulting hour</title>");
        assertThat(xml).contains("<product_type_identifier>CONS-H</product_type_identifier>");
        assertThat(xml).contains("<description>Senior consulting</description>");
        assertThat(xml).contains("<sku>CONS-H-SENIOR</sku>");
        assertThat(xml).contains("<characteristics>Level: senior</characteristics>");
        assertThat(xml).contains("<tax_rate>8.10</tax_rate>");
        assertThat(xml).doesNotContain("<product_type>").doesNotContain("<product_type ");
    }

    @Test
    void omitsChildWithoutValue() throws Exception {
        ProductDto product = new ProductDto(301L, "CONS-H", "Consulting hour", null, null, null, "8.10");

        String xml = write(position(product));

        String productElement = xml.substring(xml.indexOf("<product "), xml.indexOf("</product>"));
        assertThat(productElement).doesNotContain("<description>").doesNotContain("<sku>")
                .doesNotContain("<characteristics>");
    }

    @Test
    void writesTheAmountsOfThePosition() throws Exception {
        assertThat(write(position(null))).contains(
                "<last_pricing_date>2027-01-02</last_pricing_date><net_price>1200.00</net_price>"
                        + "<tax_amount>97.20</tax_amount><gross_price>1297.20</gross_price>");
    }

    @Test
    void writesNoProductElementForPositionWithoutProduct() throws Exception {
        String xml = write(position(null));

        assertThat(xml).contains("<position id=\"201\">");
        assertThat(xml).doesNotContain("<product");
    }
}
