package com.nsawam.cannery.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class RecordParserTest {

    private static final RecordLocation LOCATION = new RecordLocation(Path.of("data", "LINE_A_shift01.log"), 7);

    @Test
    void parsesAStandardRun() {
        ProductionRecord record = RecordParser.parse(LOCATION, "LINE_A,LINE_A-S1-7,STANDARD,152");

        assertEquals(new StandardRun("LINE_A", "LINE_A-S1-7", 152), record);
    }

    @Test
    void parsesAQualityHoldRun() {
        ProductionRecord record = RecordParser.parse(LOCATION, "LINE_B,LINE_B-S2-3,QUALITY_HOLD,40");

        assertEquals(new QualityHoldRun("LINE_B", "LINE_B-S2-3", 40), record);
    }

    @Test
    void acceptsAZeroCaseCount() {
        ProductionRecord record = RecordParser.parse(LOCATION, "LINE_A,LINE_A-S1-7,STANDARD,0");

        assertEquals(0, record.cases());
    }

    @Test
    void rejectsAnUnknownRunTypeAndNamesIt() {
        UnknownRunTypeException error = assertThrows(UnknownRunTypeException.class,
                () -> RecordParser.parse(LOCATION, "LINE_A,LINE_A-S1-61,REWORK,500"));

        assertEquals("REWORK", error.runType());
        assertEquals(LOCATION, error.location());
        assertEquals("LINE_A_shift01.log line 7: unknown run type \"REWORK\"", error.getMessage());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            missing cases           | LINE_A,LINE_A-S1-7,STANDARD             | expected 4 fields but found 3
            empty cases             | LINE_A,LINE_A-S1-7,STANDARD,            | cases is not a whole number: ""
            extra field             | LINE_A,LINE_A-S1-7,STANDARD,152,9       | expected 4 fields but found 5
            empty line              | ''                                      | expected 4 fields but found 1
            blank production line   | ' ,LINE_A-S1-7,STANDARD,152'            | production line is blank
            blank run id            | LINE_A,,STANDARD,152                    | run id is blank
            letter in cases         | LINE_A,LINE_A-S1-7,STANDARD,15O         | cases is not a whole number: "15O"
            decimal cases           | LINE_A,LINE_A-S1-7,STANDARD,15.5        | cases is not a whole number: "15.5"
            negative cases          | LINE_A,LINE_A-S1-7,STANDARD,-50         | cases cannot be negative: -50
            """)
    void rejectsAMalformedLineWithItsLocationAndProblem(String scenario, String text, String problem) {
        MalformedRecordException error = assertThrows(MalformedRecordException.class,
                () -> RecordParser.parse(LOCATION, text));

        assertEquals(LOCATION, error.location());
        assertEquals("LINE_A_shift01.log line 7: " + problem, error.getMessage());
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
            space before line       | ' LINE_A,LINE_A-S1-7,STANDARD,152'  | production line | ' LINE_A'
            space after run id      | 'LINE_A,LINE_A-S1-7 ,STANDARD,152'  | run id          | 'LINE_A-S1-7 '
            space before run type   | 'LINE_A,LINE_A-S1-7, STANDARD,152'  | run type        | ' STANDARD'
            space before cases      | 'LINE_A,LINE_A-S1-7,STANDARD, 152'  | cases           | ' 152'
            tab after cases         | 'LINE_A,LINE_A-S1-7,STANDARD,152\t' | cases           | '152\t'
            """)
    void rejectsAFieldWithWhitespaceAtTheStartOrEnd(String scenario, String text, String field, String value) {
        MalformedRecordException error = assertThrows(MalformedRecordException.class,
                () -> RecordParser.parse(LOCATION, text));

        assertEquals(LOCATION, error.location());
        assertEquals("LINE_A_shift01.log line 7: " + field + " has whitespace at the start or end: \"" + value + "\"",
                error.getMessage());
    }
}
