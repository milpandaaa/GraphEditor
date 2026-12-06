package com.grapheditor.risk;

import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class CsvUpdateParser {

    static final List<String> COLUMNS = List.of(
            "prod_type_code",
            "risk_type_code",
            "rabotosposobn",
            "lon",
            "lat",
            "radius",
            "start_inc",
            "end_inc",
            "proc_type_code",
            "start_proc",
            "end_proc",
            "failure",
            "temperature",
            "humidity",
            "precipitation",
            "wind_speed",
            "wind_direction",
            "visibility"
    );

    private CsvUpdateParser() {
    }

    static ParsedCsv parse(String text) {
        String source = text.startsWith("\uFEFF") ? text.substring(1) : text;
        List<List<String>> table = split(source);
        if (table.isEmpty() || table.get(0).stream().allMatch(String::isBlank)) {
            throw new MigrationException("CSV-файл пуст. Первая строка должна содержать наименования полей.");
        }
        List<String> header = table.get(0).stream().map(value -> value.trim().toLowerCase(Locale.ROOT)).toList();
        Map<String, Integer> index = new LinkedHashMap<>();
        for (int i = 0; i < header.size(); i++) {
            if (!header.get(i).isEmpty()) {
                index.putIfAbsent(header.get(i), i);
            }
        }
        List<String> missing = COLUMNS.stream().filter(column -> !index.containsKey(column)).toList();
        if (!missing.isEmpty()) {
            throw new MigrationException("В заголовке CSV нет полей: " + String.join(", ", missing) + ".");
        }

        List<CsvUpdateRow> rows = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        for (int rowIndex = 1; rowIndex < table.size(); rowIndex++) {
            List<String> cells = table.get(rowIndex);
            if (cells.stream().allMatch(String::isBlank)) {
                continue;
            }
            int lineNumber = rowIndex + 1;
            try {
                rows.add(readRow(lineNumber, cells, index));
            } catch (MigrationException exception) {
                errors.add("Строка " + lineNumber + ": " + exception.getMessage());
            }
        }
        if (rows.isEmpty() && errors.isEmpty()) {
            throw new MigrationException("В CSV нет строк с данными.");
        }
        return new ParsedCsv(rows, errors);
    }

    private static CsvUpdateRow readRow(int lineNumber, List<String> cells, Map<String, Integer> index) {
        return new CsvUpdateRow(
                lineNumber,
                integer(cells, index, "prod_type_code"),
                integer(cells, index, "risk_type_code"),
                decimal(cells, index, "rabotosposobn"),
                decimal(cells, index, "lon"),
                decimal(cells, index, "lat"),
                decimal(cells, index, "radius"),
                timestamp(cells, index, "start_inc"),
                timestamp(cells, index, "end_inc"),
                integer(cells, index, "proc_type_code"),
                timestamp(cells, index, "start_proc"),
                timestamp(cells, index, "end_proc"),
                bool(cells, index, "failure"),
                decimal(cells, index, "temperature"),
                decimal(cells, index, "humidity"),
                decimal(cells, index, "precipitation"),
                decimal(cells, index, "wind_speed"),
                decimal(cells, index, "wind_direction"),
                decimal(cells, index, "visibility")
        );
    }

    private static String cell(List<String> cells, Map<String, Integer> index, String name) {
        Integer position = index.get(name);
        if (position == null || position >= cells.size()) {
            return "";
        }
        return cells.get(position).trim();
    }

    private static Integer integer(List<String> cells, Map<String, Integer> index, String name) {
        String value = cell(cells, index, name);
        if (value.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(value);
        } catch (NumberFormatException exception) {
            throw new MigrationException("поле " + name + " должно быть целым числом.");
        }
    }

    private static Double decimal(List<String> cells, Map<String, Integer> index, String name) {
        String value = cell(cells, index, name);
        if (value.isEmpty()) {
            return null;
        }
        if (value.contains(",")) {
            throw new MigrationException("в поле " + name + " дробная часть отделяется точкой.");
        }
        try {
            return Double.valueOf(value);
        } catch (NumberFormatException exception) {
            throw new MigrationException("поле " + name + " должно быть числом.");
        }
    }

    private static OffsetDateTime timestamp(List<String> cells, Map<String, Integer> index, String name) {
        String value = cell(cells, index, name);
        if (value.isEmpty()) {
            return null;
        }
        try {
            return OffsetDateTime.parse(value);
        } catch (DateTimeParseException exception) {
            throw new MigrationException("поле " + name + " должно быть в формате ISO 8601 со смещением часового пояса.");
        }
    }

    private static Boolean bool(List<String> cells, Map<String, Integer> index, String name) {
        String value = cell(cells, index, name);
        if (value.isEmpty()) {
            return null;
        }
        if ("true".equalsIgnoreCase(value)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(value)) {
            return Boolean.FALSE;
        }
        throw new MigrationException("поле " + name + " должно быть true или false.");
    }

    private static List<List<String>> split(String text) {
        List<List<String>> rows = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char current = text.charAt(i);
            if (quoted) {
                if (current == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"');
                        i++;
                    } else {
                        quoted = false;
                    }
                } else {
                    field.append(current);
                }
                continue;
            }
            if (current == '"') {
                quoted = true;
            } else if (current == ';') {
                row.add(field.toString());
                field.setLength(0);
            } else if (current == '\n') {
                row.add(field.toString());
                rows.add(row);
                row = new ArrayList<>();
                field.setLength(0);
            } else if (current != '\r') {
                field.append(current);
            }
        }
        if (quoted) {
            throw new MigrationException("В CSV не закрыты двойные кавычки.");
        }
        if (!field.isEmpty() || !row.isEmpty()) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }

    record ParsedCsv(List<CsvUpdateRow> rows, List<String> errors) {
    }
}
