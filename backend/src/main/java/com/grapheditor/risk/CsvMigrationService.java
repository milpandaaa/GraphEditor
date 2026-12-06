package com.grapheditor.risk;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CsvMigrationService {

    private final JdbcTemplate jdbc;

    public CsvMigrationService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public MigrationProtocol migrate(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new MigrationException("Выберите CSV-файл пакета обновлений.");
        }
        String text;
        try {
            text = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new MigrationException("Не удалось прочитать CSV-файл.");
        }
        CsvUpdateParser.ParsedCsv parsed = CsvUpdateParser.parse(text);
        Enterprise enterprise = requireEnterprise();
        MigrationProtocol protocol = new MigrationProtocol();
        protocol.setFileName(file.getOriginalFilename() == null ? "updates.csv" : file.getOriginalFilename());
        protocol.setEnterpriseName(enterprise.name());
        protocol.getErrors().addAll(parsed.errors());
        protocol.setRowsRead(parsed.rows().size() + parsed.errors().size());

        List<CsvUpdateRow> accepted = new ArrayList<>();
        for (CsvUpdateRow row : parsed.rows()) {
            String error = validate(row);
            if (error == null) {
                accepted.add(row);
            } else {
                protocol.getErrors().add("Строка " + row.lineNumber() + ": " + error);
            }
        }
        protocol.setRowsAccepted(accepted.size());

        Map<String, Long> productions = new HashMap<>();
        Map<String, UUID> risks = new HashMap<>();
        Map<String, UUID> incidents = new HashMap<>();
        for (CsvUpdateRow row : accepted) {
            long productionId = upsertProduction(enterprise.id(), row, productions, protocol);
            UUID riskId = insertRiskIfAbsent(productionId, row, risks, protocol);
            UUID incidentId = null;
            if (row.procTypeCode() >= 10) {
                incidentId = upsertIncident(riskId, row, incidents, protocol);
            }
            upsertProcess(riskId, incidentId, row, protocol);
            protocol.getMessages().add("Строка " + row.lineNumber() + ": перенесена.");
        }
        protocol.setIntegrity(integrity());
        return protocol;
    }

    public MigrationProtocol.IntegrityReport integrity() {
        return new MigrationProtocol.IntegrityReport(
                count("SELECT count(*) FROM risk_m.production"),
                count("SELECT count(*) FROM risk_m.risk"),
                count("SELECT count(*) FROM risk_m.incident"),
                count("SELECT count(*) FROM risk_m.processes"),
                count("""
                        SELECT count(*) FROM risk_m.processes
                        WHERE NOT (
                            (proc_type_code < 10 AND risk_id IS NOT NULL AND inc_id IS NULL)
                            OR (proc_type_code >= 10 AND risk_id IS NULL AND inc_id IS NOT NULL)
                        )
                        """),
                count("""
                        SELECT count(*) FROM risk_m.incident i
                        WHERE NOT EXISTS (SELECT 1 FROM risk_m.risk r WHERE r.id = i.risk_id)
                        """),
                count("""
                        SELECT count(*) FROM risk_m.processes p
                        WHERE (p.proc_type_code < 10 AND p.risk_id IS NULL)
                           OR (p.proc_type_code >= 10 AND p.inc_id IS NULL)
                        """)
        );
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0 : value;
    }

    private String validate(CsvUpdateRow row) {
        if (row.prodTypeCode() == null || row.riskTypeCode() == null || row.procTypeCode() == null) {
            return "нужны prod_type_code, risk_type_code и proc_type_code.";
        }
        if (row.startProc() == null) {
            return "нужна дата и время начала процесса.";
        }
        if (!exists("SELECT count(*) FROM risk_m.dict_prod_type WHERE code = ?", row.prodTypeCode())) {
            return "код вида производства " + row.prodTypeCode() + " отсутствует в словаре.";
        }
        if (!exists("SELECT count(*) FROM risk_m.dict_risk_type WHERE code = ?", row.riskTypeCode())) {
            return "код вида риска " + row.riskTypeCode() + " отсутствует в словаре.";
        }
        if (!exists("SELECT count(*) FROM risk_m.dict_proc_type WHERE code = ?", row.procTypeCode())) {
            return "код вида процесса " + row.procTypeCode() + " отсутствует в словаре.";
        }
        if (row.operability() != null && (row.operability() < 0 || row.operability() > 100)) {
            return "работоспособность должна быть от 0 до 100.";
        }
        if (row.procTypeCode() >= 10 && (row.lon() == null || row.lat() == null || row.startInc() == null)) {
            return "для процесса устранения или техобслуживания нужны долгота, широта и время возникновения инцидента.";
        }
        if (row.lon() != null && (row.lon() < -180 || row.lon() > 180)) {
            return "долгота должна быть от -180 до 180.";
        }
        if (row.lat() != null && (row.lat() < -90 || row.lat() > 90)) {
            return "широта должна быть от -90 до 90.";
        }
        if (row.radius() != null && row.radius() < 0) {
            return "радиус не может быть отрицательным.";
        }
        if (row.endInc() != null && row.startInc() != null && row.endInc().isBefore(row.startInc())) {
            return "ликвидация инцидента раньше его возникновения.";
        }
        if (row.endProc() != null && row.endProc().isBefore(row.startProc())) {
            return "окончание процесса раньше его начала.";
        }
        if (row.humidity() != null && (row.humidity() < 0 || row.humidity() > 100)) {
            return "влажность должна быть от 0 до 100.";
        }
        if (row.precipitation() != null && row.precipitation() < 0) {
            return "интенсивность осадков не может быть отрицательной.";
        }
        if (row.windSpeed() != null && row.windSpeed() < 0) {
            return "скорость ветра не может быть отрицательной.";
        }
        if (row.windDirection() != null && (row.windDirection() < 0 || row.windDirection() >= 360)) {
            return "направление ветра должно быть от 0 включительно до 360 исключительно.";
        }
        if (row.visibility() != null && row.visibility() < 0) {
            return "дальность видимости не может быть отрицательной.";
        }
        return null;
    }

    private boolean exists(String sql, int code) {
        Long count = jdbc.queryForObject(sql, Long.class, code);
        return count != null && count > 0;
    }

    private long upsertProduction(int enterpriseId, CsvUpdateRow row, Map<String, Long> cache, MigrationProtocol protocol) {
        String key = enterpriseId + ":" + row.prodTypeCode();
        Long cached = cache.get(key);
        if (cached != null && row.operability() == null) {
            return cached;
        }
        List<Long> found = jdbc.query(
                "SELECT id FROM risk_m.production WHERE enterprise_id = ? AND prod_type_code = ?",
                (rs, rowNum) -> rs.getLong(1),
                enterpriseId,
                row.prodTypeCode());
        if (found.isEmpty()) {
            Long id = jdbc.queryForObject(
                    """
                            INSERT INTO risk_m.production (enterprise_id, prod_type_code, rabotosposobn)
                            VALUES (?, ?, ?)
                            RETURNING id
                            """,
                    Long.class,
                    enterpriseId,
                    row.prodTypeCode(),
                    row.operability());
            cache.put(key, id);
            protocol.productionInserted();
            return id;
        }
        long id = found.get(0);
        if (row.operability() != null) {
            jdbc.update("UPDATE risk_m.production SET rabotosposobn = ? WHERE id = ?", row.operability(), id);
            protocol.productionUpdated();
        }
        cache.put(key, id);
        return id;
    }

    private UUID insertRiskIfAbsent(long productionId, CsvUpdateRow row, Map<String, UUID> cache, MigrationProtocol protocol) {
        String key = productionId + ":" + row.riskTypeCode();
        UUID cached = cache.get(key);
        if (cached != null) {
            return cached;
        }
        List<UUID> found = jdbc.query(
                "SELECT id FROM risk_m.risk WHERE prod_id = ? AND risk_type_code = ?",
                (rs, rowNum) -> rs.getObject(1, UUID.class),
                productionId,
                row.riskTypeCode());
        if (!found.isEmpty()) {
            cache.put(key, found.get(0));
            return found.get(0);
        }
        UUID id = jdbc.queryForObject(
                """
                        INSERT INTO risk_m.risk (prod_id, risk_type_code)
                        VALUES (?, ?)
                        RETURNING id
                        """,
                UUID.class,
                productionId,
                row.riskTypeCode());
        cache.put(key, id);
        protocol.riskInserted();
        return id;
    }

    private UUID upsertIncident(UUID riskId, CsvUpdateRow row, Map<String, UUID> cache, MigrationProtocol protocol) {
        String key = riskId + ":" + row.startInc() + ":" + round(row.lon()) + ":" + round(row.lat());
        UUID cached = cache.get(key);
        if (cached != null) {
            updateIncident(cached, row, protocol);
            return cached;
        }
        List<UUID> found = jdbc.query(
                """
                        SELECT id FROM risk_m.incident
                        WHERE risk_id = ?
                          AND start_inc = ?
                          AND round(ST_X(location)::numeric, 6) = round(?::numeric, 6)
                          AND round(ST_Y(location)::numeric, 6) = round(?::numeric, 6)
                        """,
                (rs, rowNum) -> rs.getObject(1, UUID.class),
                riskId,
                row.startInc(),
                row.lon(),
                row.lat());
        if (found.isEmpty()) {
            UUID id = jdbc.queryForObject(
                    """
                            INSERT INTO risk_m.incident (risk_id, location, radius, start_inc, end_inc)
                            VALUES (?, ST_SetSRID(ST_MakePoint(?, ?), 4326), ?, ?, ?)
                            RETURNING id
                            """,
                    UUID.class,
                    riskId,
                    row.lon(),
                    row.lat(),
                    row.radius(),
                    row.startInc(),
                    row.endInc());
            cache.put(key, id);
            protocol.incidentInserted();
            return id;
        }
        UUID id = found.get(0);
        cache.put(key, id);
        updateIncident(id, row, protocol);
        return id;
    }

    private void updateIncident(UUID id, CsvUpdateRow row, MigrationProtocol protocol) {
        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        if (row.radius() != null) {
            sets.add("radius = ?");
            args.add(row.radius());
        }
        if (row.endInc() != null) {
            sets.add("end_inc = ?");
            args.add(row.endInc());
        }
        if (sets.isEmpty()) {
            return;
        }
        args.add(id);
        jdbc.update("UPDATE risk_m.incident SET " + String.join(", ", sets) + " WHERE id = ?", args.toArray());
        protocol.incidentUpdated();
    }

    private void upsertProcess(UUID riskId, UUID incidentId, CsvUpdateRow row, MigrationProtocol protocol) {
        boolean elimination = row.procTypeCode() >= 10;
        SqlParameterValue parentRisk = uuidParameter(elimination ? null : riskId);
        SqlParameterValue parentIncident = uuidParameter(elimination ? incidentId : null);
        List<UUID> found = jdbc.query(
                """
                        SELECT id FROM risk_m.processes
                        WHERE proc_type_code = ?
                          AND start_proc = ?
                          AND (
                            (? AND inc_id = ?)
                            OR (NOT ? AND risk_id = ? AND inc_id IS NULL)
                          )
                        """,
                (rs, rowNum) -> rs.getObject(1, UUID.class),
                row.procTypeCode(),
                row.startProc(),
                elimination,
                parentIncident,
                elimination,
                parentRisk);
        if (found.isEmpty()) {
            jdbc.update(
                    """
                            INSERT INTO risk_m.processes (
                                proc_type_code, risk_id, inc_id, start_proc, end_proc, failure,
                                temperature, humidity, precipitation, wind_speed, wind_direction, visibility
                            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                            """,
                    row.procTypeCode(),
                    parentRisk,
                    parentIncident,
                    row.startProc(),
                    row.endProc(),
                    row.failure(),
                    row.temperature(),
                    row.humidity(),
                    row.precipitation(),
                    row.windSpeed(),
                    row.windDirection(),
                    row.visibility());
            protocol.processInserted();
            return;
        }
        List<String> sets = new ArrayList<>();
        List<Object> args = new ArrayList<>();
        add(sets, args, "end_proc", row.endProc());
        add(sets, args, "failure", row.failure());
        add(sets, args, "temperature", row.temperature());
        add(sets, args, "humidity", row.humidity());
        add(sets, args, "precipitation", row.precipitation());
        add(sets, args, "wind_speed", row.windSpeed());
        add(sets, args, "wind_direction", row.windDirection());
        add(sets, args, "visibility", row.visibility());
        if (sets.isEmpty()) {
            return;
        }
        args.add(found.get(0));
        jdbc.update("UPDATE risk_m.processes SET " + String.join(", ", sets) + " WHERE id = ?", args.toArray());
        protocol.processUpdated();
    }

    private static void add(List<String> sets, List<Object> args, String column, Object value) {
        if (value != null) {
            sets.add(column + " = ?");
            args.add(value);
        }
    }

    private static SqlParameterValue uuidParameter(UUID value) {
        return new SqlParameterValue(Types.OTHER, value);
    }

    private static String round(double value) {
        return String.format(java.util.Locale.ROOT, "%.6f", value);
    }

    private Enterprise requireEnterprise() {
        List<Enterprise> found = jdbc.query(
                """
                        SELECT id, name FROM risk_m.enterprise
                        WHERE name ILIKE '%лорен косметик%'
                        ORDER BY id
                        LIMIT 1
                        """,
                (rs, rowNum) -> new Enterprise(rs.getInt(1), rs.getString(2)));
        if (found.isEmpty()) {
            found = jdbc.query(
                    "SELECT id, name FROM risk_m.enterprise ORDER BY id",
                    (rs, rowNum) -> new Enterprise(rs.getInt(1), rs.getString(2)));
        }
        if (found.isEmpty()) {
            throw new MigrationException("В базе нет предприятия, к которому можно отнести пакет обновлений.");
        }
        if (found.size() > 1 && !found.get(0).name().toLowerCase(java.util.Locale.ROOT).contains("лорен")) {
            throw new MigrationException("В базе несколько предприятий. Для пакета обновлений нужна одна стартовая запись.");
        }
        return found.get(0);
    }

    private record Enterprise(int id, String name) {
    }
}
