package pe.edu.utp.tmspaucars.services.reportes;

import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ExcelReporteService {

    private record Estilos(CellStyle encabezado, CellStyle moneda, CellStyle entero,
                           CellStyle fecha, CellStyle fechaHora) {}

    public byte[] generar(LinkedHashMap<String, List<Map<String, Object>>> hojas) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Estilos estilos = crearEstilos(wb);
            for (Map.Entry<String, List<Map<String, Object>>> hoja : hojas.entrySet()) {
                escribirHoja(wb, hoja.getKey(), hoja.getValue(), estilos);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo generar el archivo Excel", e);
        }
    }

    private Estilos crearEstilos(Workbook wb) {
        DataFormat df = wb.createDataFormat();

        Font negrita = wb.createFont();
        negrita.setBold(true);
        negrita.setColor(IndexedColors.WHITE.getIndex());

        CellStyle encabezado = wb.createCellStyle();
        encabezado.setFont(negrita);
        encabezado.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
        encabezado.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        encabezado.setAlignment(HorizontalAlignment.CENTER);

        CellStyle moneda = wb.createCellStyle();
        moneda.setDataFormat(df.getFormat("#,##0.00"));

        CellStyle entero = wb.createCellStyle();
        entero.setDataFormat(df.getFormat("#,##0"));

        CellStyle fecha = wb.createCellStyle();
        fecha.setDataFormat(df.getFormat("dd/mm/yyyy"));

        CellStyle fechaHora = wb.createCellStyle();
        fechaHora.setDataFormat(df.getFormat("dd/mm/yyyy hh:mm"));

        return new Estilos(encabezado, moneda, entero, fecha, fechaHora);
    }

    private void escribirHoja(Workbook wb, String nombre, List<Map<String, Object>> filas, Estilos estilos) {
        Sheet sh = wb.createSheet(nombre);

        if (filas == null || filas.isEmpty()) {
            sh.createRow(0).createCell(0).setCellValue("Sin datos para los filtros indicados");
            sh.setColumnWidth(0, 45 * 256);
            return;
        }

        List<String> columnas = new ArrayList<>(filas.get(0).keySet());
        int[] anchos = new int[columnas.size()];

        Row cabecera = sh.createRow(0);
        for (int i = 0; i < columnas.size(); i++) {
            String titulo = titulo(columnas.get(i));
            Cell c = cabecera.createCell(i);
            c.setCellValue(titulo);
            c.setCellStyle(estilos.encabezado());
            anchos[i] = titulo.length();
        }

        int r = 1;
        for (Map<String, Object> fila : filas) {
            Row row = sh.createRow(r++);
            for (int i = 0; i < columnas.size(); i++) {
                Object valor = fila.get(columnas.get(i));
                escribirCelda(row.createCell(i), valor, estilos);
                anchos[i] = Math.max(anchos[i], largoVisible(valor));
            }
        }

        sh.createFreezePane(0, 1);
        sh.setAutoFilter(new CellRangeAddress(0, filas.size(), 0, columnas.size() - 1));
        for (int i = 0; i < anchos.length; i++) {
            sh.setColumnWidth(i, Math.min(anchos[i] + 3, 60) * 256);
        }
    }

    private void escribirCelda(Cell c, Object v, Estilos e) {
        if (v == null) {
            c.setBlank();
        } else if (v instanceof Boolean b) {
            c.setCellValue(b);
        } else if (v instanceof BigDecimal b) {
            c.setCellValue(b.doubleValue());
            c.setCellStyle(b.scale() > 0 ? e.moneda() : e.entero());
        } else if (v instanceof Number n) {
            c.setCellValue(n.doubleValue());
            c.setCellStyle(e.entero());
        } else if (v instanceof java.sql.Date d) {
            c.setCellValue(d);
            c.setCellStyle(e.fecha());
        } else if (v instanceof LocalDate d) {
            c.setCellValue(java.sql.Date.valueOf(d));
            c.setCellStyle(e.fecha());
        } else if (v instanceof LocalDateTime d) {
            c.setCellValue(Timestamp.valueOf(d));
            c.setCellStyle(e.fechaHora());
        } else if (v instanceof java.util.Date d) {
            c.setCellValue(d);
            c.setCellStyle(e.fechaHora());
        } else {
            c.setCellValue(v.toString());
        }
    }

    private int largoVisible(Object v) {
        if (v == null) return 0;
        if (v instanceof Number || v instanceof java.util.Date || v instanceof LocalDate || v instanceof LocalDateTime) return 14;
        return v.toString().length();
    }

    // "montoFlete" -> "Monto Flete"
    private String titulo(String clave) {
        String[] partes = clave.split("_|(?<=[a-z0-9])(?=[A-Z])");
        StringBuilder sb = new StringBuilder();
        for (String p : partes) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(p.charAt(0))).append(p.substring(1));
        }
        return sb.toString();
    }
}
