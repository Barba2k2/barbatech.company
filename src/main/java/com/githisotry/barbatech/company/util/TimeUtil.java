package com.githisotry.barbatech.company.util;

import java.time.*;

public final class TimeUtil {
    private TimeUtil() {}

    public static Duration clamp(Duration d, Duration min, Duration max) {
        if (d.compareTo(min) < 0) return min
        if (d.compareTo(max) > 0) return max
        return d
    }

    public static ZonedDateTime toZone(OffsetDateTime odt, ZoneId zone) {
        return odt.atZoneSameInstant(zone)
    }
}
