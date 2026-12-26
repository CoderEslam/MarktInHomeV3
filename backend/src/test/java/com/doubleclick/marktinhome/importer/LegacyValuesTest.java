package com.doubleclick.marktinhome.importer;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LegacyValuesTest {

    private static final JsonNodeFactory F = JsonNodeFactory.instance;

    @Test
    void parsesListStrings() {
        assertEquals(List.of("a", "b", "c"), LegacyValues.parseList("[a, b, c]"));
        assertEquals(List.of(), LegacyValues.parseList("[]"));
        assertEquals(List.of("https://x/a.png?b=1", "https://x/c.png"),
                LegacyValues.parseList("[https://x/a.png?b=1, https://x/c.png]"));
        assertEquals(List.of(), LegacyValues.parseList(null));
        assertEquals(List.of("lamp light"), LegacyValues.parseList("lamp light"));
    }

    @Test
    void colorHexDropsAlpha() {
        assertEquals("#FF0000", LegacyValues.colorHex(-65536));
        assertEquals("#00FF00", LegacyValues.colorHex(-16711936));
    }

    @Test
    void negativeMillisAreTheSameTime() {
        assertNotNull(LegacyValues.time(F.numberNode(1650000000000L)));
        assertEquals(LegacyValues.time(F.numberNode(1650000000000L)), LegacyValues.time(F.numberNode(-1650000000000L)));
        assertNull(LegacyValues.time(null));
        assertNull(LegacyValues.time(F.stringNode("soon")));
    }

    @Test
    void readsTextAndNumbers() {
        JsonNode o = JsonMapper.shared().readTree(
                "{\"a\":\"  hi \",\"b\":\" \",\"n\":12.5,\"s\":\"80.5\",\"x\":\"abc\",\"i\":7}");
        assertEquals("hi", LegacyValues.text(o, "a"));
        assertNull(LegacyValues.text(o, "b"));
        assertNull(LegacyValues.text(o, "missing"));
        assertEquals("7", LegacyValues.text(o, "i"));
        assertEquals(new BigDecimal("12.5"), LegacyValues.number(o, "n"));
        assertEquals(new BigDecimal("80.5"), LegacyValues.number(o, "s"));
        assertNull(LegacyValues.number(o, "x"));
        assertNull(LegacyValues.number(o, "missing"));
    }

    @Test
    void hugeNumbersAreNotNumbers() {
        assertNull(LegacyValues.number(F.stringNode("1e999999999")));
        assertNull(LegacyValues.number(F.stringNode("-1e999999999")));
        assertNull(LegacyValues.number(F.stringNode("1000000000000001")));
        assertNull(LegacyValues.number(F.numberNode(new BigDecimal("1E+20"))));
        assertEquals(0, new BigDecimal("1E+15").compareTo(LegacyValues.number(F.stringNode("1e15"))));
        assertNull(LegacyValues.time(F.stringNode("1e999999999")));
    }
}
