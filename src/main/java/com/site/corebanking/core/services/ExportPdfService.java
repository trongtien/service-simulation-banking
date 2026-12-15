package com.site.corebanking.core.services;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;

import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.pdf.BaseFont;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import com.site.corebanking.core.utils.ExportTable;

@Service
public class ExportPdfService {
    private static final Font NORMAL = font("liberation/LiberationSans-Regular.ttf", 10);
    private static final Font BOLD = font("liberation/LiberationSans-Bold.ttf", 10);
    private static final Font TITLE = font("liberation/LiberationSans-Bold.ttf", 16);

    public byte[] export(String title, List<ExportTable> tables) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (Document document = new Document()) {
            PdfWriter.getInstance(document, out);
            document.open();
            document.add(new Paragraph(title, TITLE));

            for (ExportTable data : tables) {
                Paragraph name = new Paragraph(data.name(), BOLD);
                name.setSpacingBefore(14);
                document.add(name);

                PdfPTable table = new PdfPTable(data.headers().size());
                table.setWidthPercentage(100);
                table.setSpacingBefore(6);
                table.setHeaderRows(data.rows().isEmpty() ? 0 : 1);
                addRow(table, data.headers(), BOLD);
                data.rows().forEach(row -> addRow(table, row, NORMAL));
                document.add(table);
            }
        }
        return out.toByteArray();
    }

    private static void addRow(PdfPTable table, List<?> values, Font font) {
        for (Object value : values) {
            PdfPCell cell = new PdfPCell(new Phrase(text(value), font));
            cell.setPadding(4);
            cell.setHorizontalAlignment(value instanceof Number ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
            table.addCell(cell);
        }
    }

    private static String text(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof BigDecimal) {
            return String.format(Locale.US, "%,.2f", value);
        }
        if (value instanceof Number) {
            return String.format(Locale.US, "%,d", value);
        }
        return value.toString();
    }

    private static Font font(String path, float size) {
        return FontFactory.getFont(path, BaseFont.IDENTITY_H, BaseFont.EMBEDDED, size);
    }
}
