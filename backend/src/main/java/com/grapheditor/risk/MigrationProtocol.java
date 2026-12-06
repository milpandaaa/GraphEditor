package com.grapheditor.risk;

import java.util.ArrayList;
import java.util.List;

public class MigrationProtocol {

    private String fileName = "";
    private String enterpriseName = "";
    private int rowsRead;
    private int rowsAccepted;
    private int productionsInserted;
    private int productionsUpdated;
    private int risksInserted;
    private int incidentsInserted;
    private int incidentsUpdated;
    private int processesInserted;
    private int processesUpdated;
    private final List<String> messages = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private IntegrityReport integrity = IntegrityReport.empty();

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getEnterpriseName() {
        return enterpriseName;
    }

    public void setEnterpriseName(String enterpriseName) {
        this.enterpriseName = enterpriseName;
    }

    public int getRowsRead() {
        return rowsRead;
    }

    public void setRowsRead(int rowsRead) {
        this.rowsRead = rowsRead;
    }

    public int getRowsAccepted() {
        return rowsAccepted;
    }

    public void setRowsAccepted(int rowsAccepted) {
        this.rowsAccepted = rowsAccepted;
    }

    public int getProductionsInserted() {
        return productionsInserted;
    }

    public int getProductionsUpdated() {
        return productionsUpdated;
    }

    public int getRisksInserted() {
        return risksInserted;
    }

    public int getIncidentsInserted() {
        return incidentsInserted;
    }

    public int getIncidentsUpdated() {
        return incidentsUpdated;
    }

    public int getProcessesInserted() {
        return processesInserted;
    }

    public int getProcessesUpdated() {
        return processesUpdated;
    }

    public List<String> getMessages() {
        return messages;
    }

    public List<String> getErrors() {
        return errors;
    }

    public IntegrityReport getIntegrity() {
        return integrity;
    }

    public void setIntegrity(IntegrityReport integrity) {
        this.integrity = integrity;
    }

    void productionInserted() {
        productionsInserted++;
    }

    void productionUpdated() {
        productionsUpdated++;
    }

    void riskInserted() {
        risksInserted++;
    }

    void incidentInserted() {
        incidentsInserted++;
    }

    void incidentUpdated() {
        incidentsUpdated++;
    }

    void processInserted() {
        processesInserted++;
    }

    void processUpdated() {
        processesUpdated++;
    }

    public record IntegrityReport(
            long productions,
            long risks,
            long incidents,
            long processes,
            long brokenProcessParents,
            long incidentsWithoutRisk,
            long processesWithoutParent
    ) {
        public static IntegrityReport empty() {
            return new IntegrityReport(0, 0, 0, 0, 0, 0, 0);
        }

        public boolean isConsistent() {
            return brokenProcessParents == 0 && incidentsWithoutRisk == 0 && processesWithoutParent == 0;
        }
    }
}
