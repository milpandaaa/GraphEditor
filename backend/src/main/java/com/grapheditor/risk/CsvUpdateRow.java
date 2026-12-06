package com.grapheditor.risk;

import java.time.OffsetDateTime;

public record CsvUpdateRow(
        int lineNumber,
        Integer prodTypeCode,
        Integer riskTypeCode,
        Double operability,
        Double lon,
        Double lat,
        Double radius,
        OffsetDateTime startInc,
        OffsetDateTime endInc,
        Integer procTypeCode,
        OffsetDateTime startProc,
        OffsetDateTime endProc,
        Boolean failure,
        Double temperature,
        Double humidity,
        Double precipitation,
        Double windSpeed,
        Double windDirection,
        Double visibility
) {
}
