package com.githisotry.barbatech.company.model;


import java.time.OffsetDateTime;
import java.util.List;

public record SummaryResponse(
        Period period,
        Config config,
        List<AuthorSummary> authors
) {
    public record Period(OffsetDateTime since, OffsetDateTime until) {}
    public record Config(int gapMinutes, int minSessionMinutes, Integer maxSessionHours, boolean excludeMerges) {}
}
