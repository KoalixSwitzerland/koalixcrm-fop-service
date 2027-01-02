package net.koalix.pdf.xml.builders;

import net.koalix.api.dto.CommercialDocumentPositionDto;
import net.koalix.pdf.xml.XmlBuilder;
import org.springframework.stereotype.Component;

import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamWriter;

import static net.koalix.pdf.xml.XmlWriteSupport.writeAttribute;
import static net.koalix.pdf.xml.XmlWriteSupport.writeText;

@Component
public class PositionXmlBuilder implements XmlBuilder<CommercialDocumentPositionDto> {

    @Override
    public void write(XMLStreamWriter writer, CommercialDocumentPositionDto dto) throws XMLStreamException {
        writer.writeStartElement("position");
        writeAttribute(writer, "id", dto.id());
        writeText(writer, "position_number", dto.positionNumber());
        writeText(writer, "description", dto.description());
        writeText(writer, "quantity", dto.quantity());
        writeText(writer, "discount", dto.discount());
        writeText(writer, "position_price_per_unit", dto.positionPricePerUnit());
        writeText(writer, "last_pricing_date", dto.lastPricingDate());
        writeText(writer, "net_price", dto.netPrice());
        writeText(writer, "tax_amount", dto.taxAmount());
        writeText(writer, "gross_price", dto.grossPrice());

        if (dto.unit() != null) {
            writer.writeStartElement("unit");
            writeAttribute(writer, "id", dto.unit().id());
            writeText(writer, "description", dto.unit().description());
            writeText(writer, "short_name", dto.unit().shortName());
            writer.writeEndElement();
        }
        if (dto.product() != null) {
            writer.writeStartElement("product");
            writeAttribute(writer, "id", dto.product().id());
            writeText(writer, "title", dto.product().title());
            writeText(writer, "product_type_identifier", dto.product().productTypeIdentifier());
            writeText(writer, "description", dto.product().description());
            writeText(writer, "sku", dto.product().sku());
            writeText(writer, "characteristics", dto.product().characteristics());
            writeText(writer, "tax_rate", dto.product().taxRate());
            writer.writeEndElement();
        }
        writer.writeEndElement();
    }
}
