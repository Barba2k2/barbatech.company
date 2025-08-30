package com.githisotry.barbatech.company.model;

import java.time.LocalDate;

public record AuthorDaily(
        String authorKey,
        LocalDate date,
        double hours,
        int sessions
) {}
