import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class DatasetSeedMigration {

    private record Dataset(String fileName, String table, String key, List<String> headers) {
    }

    private static final List<Dataset> DATASETS = List.of(
            new Dataset("mlvt_ds.csv", "dataset.mlvt_returnees", "returnee_id", List.of(
                    "returnee_id", "person_id", "full_name_en", "full_name_kh", "return_date", "return_from", "employment_status",
                    "province_code", "province_kh", "province_en", "district_code", "district_kh", "district_en",
                    "commune_code", "commune_kh", "commune_en", "village_code", "village_kh", "village_en",
                    "created_at", "updated_at")),
            new Dataset("idpoor_household_status.csv", "dataset.idpoor_household_statuses", "person_id", List.of(
                    "person_id", "full_name_en", "full_name_kh", "identity_match_status", "household_id", "registration_status",
                    "equity_card_status", "assessment_status", "assessment_reference", "last_assessment_date",
                    "province_code", "province_kh", "province_en", "district_code", "district_kh", "district_en",
                    "commune_code", "commune_kh", "commune_en", "updated_at")));

    private DatasetSeedMigration() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: java tools/DatasetSeedMigration.java <camdx-data-dir> <output-sql>");
        }
        Path sourceDir = Path.of(args[0]);
        StringBuilder sql = new StringBuilder();
        for (Dataset dataset : DATASETS) {
            String content = Files.readString(sourceDir.resolve(dataset.fileName()), StandardCharsets.UTF_8);
            appendDataset(sql, dataset, parseCsv(content));
        }
        Files.writeString(Path.of(args[1]), sql.toString(), StandardCharsets.UTF_8);
    }

    private static void appendDataset(StringBuilder sql, Dataset dataset, List<List<String>> records) {
        List<String> header = records.getFirst().stream().map(String::strip).toList();
        if (!header.equals(dataset.headers())) {
            throw new IllegalStateException(dataset.fileName() + " has unexpected header " + header);
        }
        List<List<String>> rows = records.subList(1, records.size());
        List<String> tuples = new ArrayList<>();
        for (int index = 0; index < rows.size(); index++) {
            List<String> row = rows.get(index);
            if (row.size() != header.size()) {
                throw new IllegalStateException(dataset.fileName() + " row " + (index + 1) + " has " + row.size() + " fields");
            }
            tuples.add("(" + row.stream().map(DatasetSeedMigration::literal).collect(Collectors.joining(", ")) + ")");
        }
        String updates = header.stream()
                .filter(column -> !column.equals(dataset.key()))
                .map(column -> column + " = EXCLUDED." + column)
                .collect(Collectors.joining(",\n    "));
        sql.append("INSERT INTO ").append(dataset.table()).append(" (").append(String.join(", ", header)).append(") VALUES\n")
                .append(String.join(",\n", tuples))
                .append("\nON CONFLICT (").append(dataset.key()).append(") DO UPDATE SET\n    ").append(updates).append(";\n\n");
    }

    private static String literal(String raw) {
        String value = raw.strip().replaceAll("\\s+", " ");
        if (value.contains("${")) {
            throw new IllegalStateException("Value collides with Flyway placeholder syntax: " + value);
        }
        return value.isEmpty() ? "NULL" : "'" + value.replace("'", "''") + "'";
    }

    private static List<List<String>> parseCsv(String content) {
        String text = content.startsWith("﻿") ? content.substring(1) : content;
        List<List<String>> records = new ArrayList<>();
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        int index = 0;
        while (index < text.length()) {
            char current = text.charAt(index);
            boolean hasNext = index + 1 < text.length();
            if (quoted && current == '"' && hasNext && text.charAt(index + 1) == '"') {
                field.append('"');
                index++;
            } else if (current == '"') {
                quoted = !quoted;
            } else if (!quoted && current == ',') {
                fields.add(field.toString());
                field.setLength(0);
            } else if (!quoted && (current == '\n' || current == '\r')) {
                if (current == '\r' && hasNext && text.charAt(index + 1) == '\n') {
                    index++;
                }
                fields.add(field.toString());
                field.setLength(0);
                records.add(List.copyOf(fields));
                fields.clear();
            } else {
                field.append(current);
            }
            index++;
        }
        if (quoted) {
            throw new IllegalStateException("Unterminated quoted field");
        }
        if (!field.isEmpty() || !fields.isEmpty()) {
            fields.add(field.toString());
            records.add(List.copyOf(fields));
        }
        return records.stream().filter(record -> !(record.size() == 1 && record.getFirst().isBlank())).toList();
    }
}
