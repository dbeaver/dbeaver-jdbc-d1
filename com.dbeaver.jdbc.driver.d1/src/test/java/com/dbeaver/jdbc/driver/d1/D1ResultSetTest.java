/*
 * DBeaver Cloudflare D1 JDBC Driver
 * Copyright (C) 2026 DBeaver Corp and others
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.dbeaver.jdbc.driver.d1;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.SQLException;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Calendar;
import java.util.Locale;
import java.util.TimeZone;

import static org.junit.jupiter.api.Assertions.*;

@Tag("unit")
class D1ResultSetTest {
    @Test
    void preservesConversionsAndNullTrackingWithSharedJdbcBase() throws SQLException {
        try (var result = D1Statement.createResultSet(null,
            new String[] {"amount", "missing", "enabled", "disabled", "bytes"},
            new Object[][] {{new BigDecimal("123.45"), null, -2, 0, new byte[] {1, 2}}})) {
            assertThrows(SQLException.class, () -> result.getObject(1));
            assertTrue(result.next());
            assertEquals(new BigDecimal("123.45"), result.getBigDecimal("AMOUNT"));
            assertEquals(123, result.getInt(1));
            assertEquals(123L, result.getLong(1));
            assertEquals(123.45, result.getDouble(1));
            assertEquals("123.45", result.getString(1));
            assertFalse(result.wasNull());
            assertEquals(0, result.getInt("missing"));
            assertTrue(result.wasNull());
            assertTrue(result.getBoolean("enabled"));
            assertFalse(result.wasNull());
            assertFalse(result.getBoolean("disabled"));
            assertArrayEquals(new byte[] {1, 2}, result.getBytes("bytes"));
            assertThrows(SQLException.class, () -> result.getObject(0));
            assertThrows(SQLException.class, () -> result.findColumn("unknown"));
            assertFalse(result.next());
            assertThrows(SQLException.class, () -> result.getObject(1));
        }
    }

    @Test
    void preservesCalendarWhenReadingTimestampByLabel() throws SQLException {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"));
        try (var result = D1Statement.createResultSet(null, new String[] {"created"},
            new Object[][] {{"2026-01-02 03:04:05.123456789"}})) {
            assertTrue(result.next());
            Timestamp expected = Timestamp.from(Instant.parse("2026-01-01T22:04:05.123456789Z"));
            assertEquals(expected, result.getTimestamp(1, calendar));
            assertEquals(expected, result.getTimestamp("created", calendar));
        }
    }

    @Test
    void preservesCalendarWhenReadingDateAndTimeByIndexAndLabel() throws SQLException {
        Calendar plusFive = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"));
        Calendar minusSeven = Calendar.getInstance(TimeZone.getTimeZone("GMT-07:00"));
        try (var result = D1Statement.createResultSet(null, new String[] {"d", "t_ms", "t", "missing"},
            new Object[][] {{"2026-01-02", "01:02:03.004", "21:45:56", null}})) {
            assertTrue(result.next());

            Date expectedDatePlusFive = new Date(Instant.parse("2026-01-01T19:00:00Z").toEpochMilli());
            Date expectedDateMinusSeven = new Date(Instant.parse("2026-01-02T07:00:00Z").toEpochMilli());
            assertEquals(expectedDatePlusFive, result.getDate(1, plusFive));
            assertEquals(expectedDatePlusFive, result.getDate("d", plusFive));
            assertEquals(expectedDateMinusSeven, result.getDate(1, minusSeven));
            assertEquals(expectedDateMinusSeven, result.getDate("d", minusSeven));
            assertEquals(Date.valueOf("2026-01-02"), result.getDate(1, null));
            assertEquals(Date.valueOf("2026-01-02"), result.getDate("d", null));

            Time expectedMsPlusFive = new Time(Instant.parse("1969-12-31T20:02:03.004Z").toEpochMilli());
            Time expectedMsMinusSeven = new Time(Instant.parse("1970-01-01T08:02:03.004Z").toEpochMilli());
            assertEquals(expectedMsPlusFive, result.getTime(2, plusFive));
            assertEquals(expectedMsPlusFive, result.getTime("t_ms", plusFive));
            assertEquals(expectedMsMinusSeven, result.getTime(2, minusSeven));
            assertEquals(expectedMsMinusSeven, result.getTime("t_ms", minusSeven));

            Time expectedWholePlusFive = new Time(Instant.parse("1970-01-01T16:45:56Z").toEpochMilli());
            Time expectedWholeMinusSeven = new Time(Instant.parse("1970-01-02T04:45:56Z").toEpochMilli());
            assertEquals(expectedWholePlusFive, result.getTime(3, plusFive));
            assertEquals(expectedWholePlusFive, result.getTime("t", plusFive));
            assertEquals(expectedWholeMinusSeven, result.getTime(3, minusSeven));
            assertEquals(expectedWholeMinusSeven, result.getTime("t", minusSeven));
            assertEquals(Time.valueOf("21:45:56"), result.getTime(3, null));
            assertEquals(Time.valueOf("21:45:56"), result.getTime("t", null));

            assertNull(result.getDate("missing", plusFive));
            assertTrue(result.wasNull());
            assertNull(result.getTime("missing", plusFive));
            assertTrue(result.wasNull());
        }
    }

    @Test
    void preservesPreGregorianDatesAndTimestampsWithCalendar() throws SQLException {
        Calendar defaultCal = Calendar.getInstance();
        Calendar plusFive = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"));
        Calendar expectedCal = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00"), Locale.ROOT);
        expectedCal.clear();
        expectedCal.set(1500, Calendar.JANUARY, 1);
        Date expected1500PlusFive = new Date(expectedCal.getTimeInMillis());
        expectedCal.clear();
        expectedCal.set(1500, Calendar.JANUARY, 1, 12, 34, 56);
        Timestamp expectedTs1500PlusFive = new Timestamp(expectedCal.getTimeInMillis());
        expectedTs1500PlusFive.setNanos(123456789);

        try (var result = D1Statement.createResultSet(null, new String[] {"d1500", "d0001", "ts1500", "ts0001"},
            new Object[][] {{"1500-01-01", "0001-01-01", "1500-01-01 12:34:56.123456789", "0001-01-01 00:00:00.0"}})) {
            assertTrue(result.next());

            assertEquals(Date.valueOf("1500-01-01"), result.getDate(1, defaultCal));
            assertEquals(Date.valueOf("1500-01-01"), result.getDate("d1500", defaultCal));
            assertEquals(Date.valueOf("0001-01-01"), result.getDate(2, defaultCal));
            assertEquals(Date.valueOf("0001-01-01"), result.getDate("d0001", defaultCal));
            assertEquals(expected1500PlusFive, result.getDate("d1500", plusFive));

            assertEquals(Timestamp.valueOf("1500-01-01 12:34:56.123456789"), result.getTimestamp(3, defaultCal));
            assertEquals(Timestamp.valueOf("0001-01-01 00:00:00.0"), result.getTimestamp(4, defaultCal));
            assertEquals(expectedTs1500PlusFive, result.getTimestamp("ts1500", plusFive));
        }
    }

    @Test
    void doesNotShiftCalendarValuesAcrossDefaultTimeZoneGaps() throws SQLException {
        TimeZone previous = TimeZone.getDefault();
        Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"));
            try (var result = D1Statement.createResultSet(null, new String[] {"ts", "ts_ns"},
                new Object[][] {{"2026-03-29 02:30:00", "2026-03-29 02:30:00.123456789"}})) {
                assertTrue(result.next());
                assertEquals(
                    Timestamp.from(Instant.parse("2026-03-29T02:30:00Z")),
                    result.getTimestamp(1, utc)
                );
                assertEquals(
                    Timestamp.from(Instant.parse("2026-03-29T02:30:00Z")),
                    result.getTimestamp("ts", utc)
                );
                assertEquals(
                    Timestamp.from(Instant.parse("2026-03-29T02:30:00.123456789Z")),
                    result.getTimestamp("ts_ns", utc)
                );
            }

            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Apia"));
            try (var result = D1Statement.createResultSet(null, new String[] {"d"},
                new Object[][] {{"2011-12-30"}})) {
                assertTrue(result.next());
                Date expected = new Date(Instant.parse("2011-12-30T00:00:00Z").toEpochMilli());
                assertEquals(expected, result.getDate(1, utc));
                assertEquals(expected, result.getDate("d", utc));
            }
        } finally {
            TimeZone.setDefault(previous);
        }
    }

    @Test
    void preservesInferredMetadataAndClosedState() throws SQLException {
        var result = D1Statement.createResultSet(null, new String[] {"amount"},
            new Object[][] {{new BigDecimal("123.45")}});
        try (result) {
            var metadata = result.getMetaData();
            assertEquals(1, metadata.getColumnCount());
            assertEquals("amount", metadata.getColumnName(1));
            assertEquals("amount", metadata.getColumnLabel(1));
            assertEquals("NUMERIC", metadata.getColumnTypeName(1));
            assertEquals(BigDecimal.class.getName(), metadata.getColumnClassName(1));
            assertEquals(5, metadata.getPrecision(1));
            assertEquals(2, metadata.getScale(1));
            assertTrue(metadata.isSigned(1));
            assertFalse(result.isClosed());
        }
        assertTrue(result.isClosed());
        assertThrows(SQLException.class, result::next);
        assertThrows(SQLException.class, () -> result.getObject(1));
    }
}
