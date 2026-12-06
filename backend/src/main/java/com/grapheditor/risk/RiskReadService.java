package com.grapheditor.risk;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
public class RiskReadService {

    private final JdbcTemplate jdbc;

    public RiskReadService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<DictionaryEntry> dictionary(String table) {
        String sql = switch (table) {
            case "dict_prod_type", "dict_risk_type", "dict_proc_type" ->
                    "SELECT code, name, description FROM risk_m." + table + " ORDER BY code";
            default -> throw new IllegalArgumentException(table);
        };
        return jdbc.query(sql, (rs, rowNum) -> new DictionaryEntry(
                rs.getInt("code"),
                rs.getString("name"),
                rs.getString("description")));
    }

    public void addDictionaryEntry(String table, int code, String name, String description) {
        if (!table.equals("dict_prod_type") && !table.equals("dict_risk_type") && !table.equals("dict_proc_type")) {
            throw new IllegalArgumentException(table);
        }
        jdbc.update(
                "INSERT INTO risk_m." + table + " (code, name, description) VALUES (?, ?, ?)",
                code,
                name,
                description == null || description.isBlank() ? null : description);
    }

    public List<EnterpriseOption> enterprises() {
        return jdbc.query(
                "SELECT id, name FROM risk_m.enterprise ORDER BY name",
                (rs, rowNum) -> new EnterpriseOption(rs.getInt("id"), rs.getString("name")));
    }

    public List<HierarchyRow> hierarchy(Integer enterpriseId) {
        String filter = enterpriseId == null ? "" : " WHERE e.id = ?";
        String sql = """
                SELECT e.id AS enterprise_id, e.name AS enterprise_name,
                       p.id AS production_id, pt.name AS production_type, p.rabotosposobn,
                       r.id AS risk_id, rt.name AS risk_type
                FROM risk_m.enterprise e
                LEFT JOIN risk_m.production p ON p.enterprise_id = e.id
                LEFT JOIN risk_m.dict_prod_type pt ON pt.code = p.prod_type_code
                LEFT JOIN risk_m.risk r ON r.prod_id = p.id
                LEFT JOIN risk_m.dict_risk_type rt ON rt.code = r.risk_type_code
                """ + filter + " ORDER BY e.name, p.id, rt.name";
        return enterpriseId == null
                ? jdbc.query(sql, this::hierarchyRow)
                : jdbc.query(sql, this::hierarchyRow, enterpriseId);
    }

    public List<IncidentRow> incidents(Integer enterpriseId) {
        String filter = enterpriseId == null ? "" : " WHERE pr.enterprise_id = ?";
        String sql = """
                SELECT i.id::text AS id, rt.name AS risk_type, i.start_inc, i.end_inc, i.radius,
                       ST_X(i.location) AS lon, ST_Y(i.location) AS lat,
                       (SELECT count(*) FROM risk_m.processes p WHERE p.inc_id = i.id) AS process_count
                FROM risk_m.incident i
                JOIN risk_m.risk r ON r.id = i.risk_id
                JOIN risk_m.production pr ON pr.id = r.prod_id
                JOIN risk_m.dict_risk_type rt ON rt.code = r.risk_type_code
                """ + filter + " ORDER BY i.start_inc";
        return enterpriseId == null
                ? jdbc.query(sql, this::incidentRow)
                : jdbc.query(sql, this::incidentRow, enterpriseId);
    }

    public SituationStats stats(Integer enterpriseId, Range temperature, Range humidity, Range wind, Range precipitation) {
        StringBuilder sql = new StringBuilder("""
                SELECT count(*) AS process_count,
                       count(DISTINCT p.inc_id) AS incident_count,
                       avg(EXTRACT(EPOCH FROM (p.end_proc - p.start_proc)) / 60.0) AS avg_minutes,
                       avg(CASE WHEN p.failure THEN 1.0 ELSE 0.0 END) AS failure_share,
                       avg(p.temperature) AS avg_temperature,
                       avg(p.humidity) AS avg_humidity,
                       avg(p.precipitation) AS avg_precipitation,
                       avg(p.wind_speed) AS avg_wind_speed,
                       avg(p.visibility) AS avg_visibility
                FROM risk_m.processes p
                LEFT JOIN risk_m.incident i ON i.id = p.inc_id
                LEFT JOIN risk_m.risk r ON r.id = COALESCE(p.risk_id, i.risk_id)
                LEFT JOIN risk_m.production pr ON pr.id = r.prod_id
                WHERE 1 = 1
                """);
        List<Object> args = new java.util.ArrayList<>();
        if (enterpriseId != null) {
            sql.append(" AND pr.enterprise_id = ?");
            args.add(enterpriseId);
        }
        appendRange(sql, args, "p.temperature", temperature);
        appendRange(sql, args, "p.humidity", humidity);
        appendRange(sql, args, "p.wind_speed", wind);
        appendRange(sql, args, "p.precipitation", precipitation);
        return jdbc.queryForObject(sql.toString(), (rs, rowNum) -> new SituationStats(
                rs.getLong("process_count"),
                rs.getLong("incident_count"),
                nullableDouble(rs, "avg_minutes"),
                nullableDouble(rs, "failure_share"),
                nullableDouble(rs, "avg_temperature"),
                nullableDouble(rs, "avg_humidity"),
                nullableDouble(rs, "avg_precipitation"),
                nullableDouble(rs, "avg_wind_speed"),
                nullableDouble(rs, "avg_visibility")
        ), args.toArray());
    }

    public String exportUpdates() {
        StringBuilder csv = new StringBuilder();
        csv.append(String.join(";", CsvUpdateParser.COLUMNS)).append('\n');
        jdbc.query("""
                SELECT pr.prod_type_code, r.risk_type_code, pr.rabotosposobn,
                       ST_X(i.location) AS lon, ST_Y(i.location) AS lat, i.radius, i.start_inc, i.end_inc,
                       p.proc_type_code, p.start_proc, p.end_proc, p.failure, p.temperature, p.humidity,
                       p.precipitation, p.wind_speed, p.wind_direction, p.visibility
                FROM risk_m.processes p
                JOIN risk_m.incident i ON i.id = p.inc_id
                JOIN risk_m.risk r ON r.id = i.risk_id
                JOIN risk_m.production pr ON pr.id = r.prod_id
                ORDER BY i.start_inc, p.start_proc
                """, rs -> {
            csv.append(rs.getInt("prod_type_code")).append(';')
                    .append(rs.getInt("risk_type_code")).append(';')
                    .append(number(rs.getObject("rabotosposobn"))).append(';')
                    .append(number(rs.getObject("lon"))).append(';')
                    .append(number(rs.getObject("lat"))).append(';')
                    .append(number(rs.getObject("radius"))).append(';')
                    .append(text(rs.getObject("start_inc", OffsetDateTime.class))).append(';')
                    .append(text(rs.getObject("end_inc", OffsetDateTime.class))).append(';')
                    .append(rs.getInt("proc_type_code")).append(';')
                    .append(text(rs.getObject("start_proc", OffsetDateTime.class))).append(';')
                    .append(text(rs.getObject("end_proc", OffsetDateTime.class))).append(';')
                    .append(rs.getObject("failure") == null ? "" : rs.getBoolean("failure")).append(';')
                    .append(number(rs.getObject("temperature"))).append(';')
                    .append(number(rs.getObject("humidity"))).append(';')
                    .append(number(rs.getObject("precipitation"))).append(';')
                    .append(number(rs.getObject("wind_speed"))).append(';')
                    .append(number(rs.getObject("wind_direction"))).append(';')
                    .append(number(rs.getObject("visibility")))
                    .append('\n');
        });
        return csv.toString();
    }

    private HierarchyRow hierarchyRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new HierarchyRow(
                rs.getInt("enterprise_id"),
                rs.getString("enterprise_name"),
                rs.getObject("production_id") == null ? null : rs.getLong("production_id"),
                rs.getString("production_type"),
                rs.getObject("rabotosposobn") == null ? null : rs.getDouble("rabotosposobn"),
                rs.getString("risk_id"),
                rs.getString("risk_type"));
    }

    private IncidentRow incidentRow(java.sql.ResultSet rs, int rowNum) throws java.sql.SQLException {
        return new IncidentRow(
                rs.getString("id"),
                rs.getString("risk_type"),
                format(rs.getObject("start_inc", OffsetDateTime.class)),
                format(rs.getObject("end_inc", OffsetDateTime.class)),
                rs.getObject("radius") == null ? null : rs.getDouble("radius"),
                rs.getDouble("lon"),
                rs.getDouble("lat"),
                rs.getLong("process_count"));
    }

    private static void appendRange(StringBuilder sql, List<Object> args, String column, Range range) {
        if (range.min() != null) {
            sql.append(" AND ").append(column).append(" >= ?");
            args.add(range.min());
        }
        if (range.max() != null) {
            sql.append(" AND ").append(column).append(" <= ?");
            args.add(range.max());
        }
    }

    private static Double nullableDouble(java.sql.ResultSet rs, String column) throws java.sql.SQLException {
        double value = rs.getDouble(column);
        return rs.wasNull() ? null : value;
    }

    private static String number(Object value) {
        if (value == null) {
            return "";
        }
        if (value instanceof Number number) {
            return java.math.BigDecimal.valueOf(number.doubleValue()).stripTrailingZeros().toPlainString();
        }
        return value.toString();
    }

    private static String text(OffsetDateTime value) {
        return value == null ? "" : value.toString();
    }

    private static String format(OffsetDateTime value) {
        if (value == null) {
            return "";
        }
        return value.withOffsetSameInstant(ZoneOffset.ofHours(3))
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));
    }

    public record DictionaryEntry(int code, String name, String description) {
    }

    public record EnterpriseOption(int id, String name) {
    }

    public record HierarchyRow(
            int enterpriseId,
            String enterpriseName,
            Long productionId,
            String productionType,
            Double operability,
            String riskId,
            String riskType
    ) {
    }

    public record IncidentRow(
            String id,
            String riskType,
            String startInc,
            String endInc,
            Double radius,
            double lon,
            double lat,
            long processCount
    ) {
    }

    public record Range(Double min, Double max) {
    }

    public record SituationStats(
            long processCount,
            long incidentCount,
            Double averageMinutes,
            Double failureShare,
            Double averageTemperature,
            Double averageHumidity,
            Double averagePrecipitation,
            Double averageWindSpeed,
            Double averageVisibility
    ) {
    }
}
