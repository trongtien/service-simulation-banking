package com.site.corebanking.core.services;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

@Service
public class ExportExcelService {

    public record ExcelSheet(String name, List<String> headers, List<List<Object>> rows) {
    }

    public byte[] export(List<ExcelSheet> sheets) {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle moneyStyle = workbook.createCellStyle();
            moneyStyle.setDataFormat(workbook.createDataFormat().getFormat("#,##0.00"));

            for (ExcelSheet data : sheets) {
                Sheet sheet = workbook.createSheet(data.name());
                sheet.setDefaultColumnWidth(22);
                addRow(sheet, 0, data.headers(), moneyStyle);
                for (int i = 0; i < data.rows().size(); i++) {
                    addRow(sheet, i + 1, data.rows().get(i), moneyStyle);
                }
            }

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot write Excel file", e);
        }
    }

    private static void addRow(Sheet sheet, int index, List<?> values, CellStyle moneyStyle) {
        Row row = sheet.createRow(index);
        for (int i = 0; i < values.size(); i++) {
            Cell cell = row.createCell(i);
            Object value = values.get(i);
            if (value instanceof BigDecimal money) {
                cell.setCellValue(money.doubleValue());
                cell.setCellStyle(moneyStyle);
            } else if (value instanceof Number number) {
                cell.setCellValue(number.doubleValue());
            } else if (value != null) {
                cell.setCellValue(value.toString());
            }
        }
    }
}
