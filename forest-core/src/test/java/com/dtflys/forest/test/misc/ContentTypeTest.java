package com.dtflys.forest.test.misc;

import com.dtflys.forest.backend.ContentType;
import junit.framework.TestCase;

public class ContentTypeTest extends TestCase {

    public void testParsedSubType() {
        ContentType type = new ContentType("application/problem+json; charset=UTF-8");
        assertEquals("application", type.getType());
        assertEquals("problem+json", type.getSubType());
    }

    public void testExplicitSubType() {
        assertEquals("plain", new ContentType("text", "plain").getSubType());
        assertNull(new ContentType("text").getSubType());
    }
}
