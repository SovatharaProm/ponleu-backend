import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

public final class DataefStagingMigration {

    private static final int BATCH_SIZE = 500;

    private record Dataset(String fileName, String table, List<String> headers) {

        List<String> columns() {
            return headers.stream().map(header -> Character.isDigit(header.charAt(0)) ? "age_" + header : header).toList();
        }
    }

    private static final List<Dataset> DATASETS = List.of(
            new Dataset("geographical_list_2025.csv", "staging.geography_rows", List.of(
                    "province_code", "province_kh", "province_en",
                    "district_code", "district_kh", "district_en",
                    "commune_code", "commune_kh", "commune_en",
                    "village_code", "village_kh", "village_en")),
            new Dataset("population_estimates_2013_2023.csv", "staging.population_estimate_rows", List.of(
                    "province", "population", "pregnant_women", "0_28_days", "28_days_11_months",
                    "6_months_11_months", "1_year", "0_4_year", "1_year_4_years", "5_14_years",
                    "15_24_years", "30_49_years", "30_64_years", "50_64_years", "65_years")),
            new Dataset("population_distribution_2024.csv", "staging.population_distribution_rows", List.of(
                    "province", "household", "population_both_sexes", "population_male", "population_female",
                    "sex_ratio", "household_size", "is_area", "is_region", "is_province")),
            new Dataset("employment_by_sector.csv", "staging.employment_sector_rows", List.of(
                    "main_sector", "sub_sector", "both_sexes_number", "male_number", "female_number",
                    "both_sexes_percentage", "male_percentage", "female_percentage")),
            new Dataset("employment_status_by_age_2019_2024.csv", "staging.employment_status_rows", List.of(
                    "year", "age_group", "employed_persons", "employer_percent", "paid_employee_percent",
                    "own_account_worker_percent", "unpaid_family_worker_percent", "other_percent")),
            new Dataset("net_migration_1960_2025.csv", "staging.net_migration_rows", List.of(
                    "country_name", "country_code", "indicator_name", "indicator_code", "year", "value")),
            new Dataset("migrant_job_search_methods_by_sex.csv", "staging.job_search_method_rows", List.of(
                    "job_search_method", "sex", "number", "percentage")));

    private DataefStagingMigration() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            throw new IllegalArgumentException("Usage: java tools/DataefStagingMigration.java <dataef-dir> <output-sql>");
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
        String insert = "INSERT INTO " + dataset.table() + " (source_row, " + String.join(", ", dataset.columns()) + ") VALUES\n";
        for (int start = 0; start < rows.size(); start += BATCH_SIZE) {
            List<String> tuples = new ArrayList<>();
            for (int index = start; index < Math.min(start + BATCH_SIZE, rows.size()); index++) {
                List<String> row = rows.get(index);
                if (row.size() != header.size()) {
                    throw new IllegalStateException(dataset.fileName() + " row " + (index + 1) + " has " + row.size() + " fields");
                }
                String values = row.stream().map(DataefStagingMigration::literal).collect(Collectors.joining(", "));
                tuples.add("(" + (index + 1) + ", " + values + ")");
            }
            sql.append(insert).append(String.join(",\n", tuples)).append(";\n\n");
        }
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
