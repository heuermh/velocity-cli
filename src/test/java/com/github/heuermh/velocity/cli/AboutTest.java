/*
 * The authors of this file license it to you under the
 * Apache License, Version 2.0 (the "License"); you may not
 * use this file except in compliance with the License.  You
 * may obtain a copy of the License at
 *
 *  http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing,
 * software distributed under the License is distributed on an
 * "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied.  See the License for the
 * specific language governing permissions and limitations
 * under the License.
 */
package com.github.heuermh.velocity.cli;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;

import java.nio.charset.StandardCharsets;

import org.junit.Test;

/**
 * Unit test for About.
 */
public final class AboutTest {

    @Test
    public void testProperties() {
        About about = new About();
        assertEquals("velocity-cli", about.artifactId());
        assertNotNull(about.buildTimestamp());
        assertNotNull(about.commit());
        assertNotNull(about.version());
        assertFalse(about.version().contains("${"));
        assertTrue(about.copyright().startsWith("Copyright (c)"));
        assertTrue(about.license().contains("Apache License, Version 2.0"));
    }

    @Test
    public void testToString() {
        About about = new About();
        String value = about.toString();
        assertTrue(value.startsWith(about.artifactId() + " " + about.version() + "\n"));
        assertTrue(value.contains("Commit: " + about.commit()));
        assertTrue(value.contains("Build: " + about.buildTimestamp()));
        assertTrue(value.contains(about.copyright()));
        assertTrue(value.contains(about.license()));
    }

    @Test(expected=NullPointerException.class)
    public void testAboutNullPrintStream() {
        About.about(null);
    }

    @Test
    public void testAbout() throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        About.about(new PrintStream(buffer, true, "UTF-8"));
        assertEquals(new About().toString(), new String(buffer.toByteArray(), StandardCharsets.UTF_8));
    }
}
