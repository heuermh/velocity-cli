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
import static org.junit.Assert.assertNotNull;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;

import org.junit.rules.TemporaryFolder;

/**
 * Unit test for VelocityCommandLine.
 */
public final class VelocityCommandLineTest {
    private File resourcePath;
    private File outputFile;

    @Rule
    public final TemporaryFolder temporaryFolder = new TemporaryFolder();


    @Before
    public void setUp() throws IOException {
        resourcePath = temporaryFolder.newFolder("templates");
        outputFile = new File(temporaryFolder.getRoot(), "output.txt");
    }


    /**
     * Copy the named test resource into the resource path temporary folder.
     *
     * @param name test resource name
     * @return the copied template file
     */
    private File copyResource(final String name) throws IOException {
        File file = new File(resourcePath, name);
        try (InputStream inputStream = getClass().getResourceAsStream(name)) {
            assertNotNull("missing test resource " + name, inputStream);
            Files.copy(inputStream, file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        }
        return file;
    }

    /**
     * Read the output file using the specified charset.
     *
     * @param charset charset
     * @return the contents of the output file
     */
    private String readOutput(final Charset charset) throws IOException {
        return new String(Files.readAllBytes(outputFile.toPath()), charset);
    }


    @Test(expected=NullPointerException.class)
    public void testConstructorNullTemplateFile() {
        new VelocityCommandLine(resourcePath, null, outputFile, StandardCharsets.UTF_8);
    }

    @Test(expected=NullPointerException.class)
    public void testConstructorNullCharset() throws IOException {
        new VelocityCommandLine(resourcePath, copyResource("static.vm"), outputFile, null);
    }

    @Test(expected=IllegalArgumentException.class)
    public void testConstructorInvalidContext() throws IOException {
        new VelocityCommandLine("name", resourcePath, copyResource("context.vm"), outputFile, StandardCharsets.UTF_8);
    }

    @Test
    public void testConstructor() throws IOException {
        File templateFile = copyResource("static.vm");
        assertNotNull(new VelocityCommandLine(null, templateFile, null, StandardCharsets.UTF_8));
        assertNotNull(new VelocityCommandLine(resourcePath, templateFile, outputFile, StandardCharsets.UTF_8));
        assertNotNull(new VelocityCommandLine(null, null, templateFile, null, StandardCharsets.UTF_8));
        assertNotNull(new VelocityCommandLine("name=world", resourcePath, templateFile, outputFile, StandardCharsets.UTF_8));
        assertNotNull(new VelocityCommandLine(null, null, templateFile, null, null, StandardCharsets.UTF_8));
        assertNotNull(new VelocityCommandLine("name=world", resourcePath, templateFile, outputFile, Collections.<String>emptyList(), StandardCharsets.UTF_8));
    }

    @Test
    public void testStaticTemplate() throws IOException {
        new VelocityCommandLine(resourcePath, copyResource("static.vm"), outputFile, StandardCharsets.UTF_8).run();
        assertEquals("Hello, world!\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testContext() throws IOException {
        new VelocityCommandLine("name=world,greeting=Goodbye", resourcePath, copyResource("context.vm"), outputFile, StandardCharsets.UTF_8).run();
        assertEquals("Hello, world!\nGoodbye, world.\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testEmptyContextLeavesReferencesUnrendered() throws IOException {
        new VelocityCommandLine(resourcePath, copyResource("context.vm"), outputFile, StandardCharsets.UTF_8).run();
        assertEquals("Hello, $name!\n$greeting, $name.\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testTools() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("tools.vm"), outputFile, Arrays.asList("math", "esc"), StandardCharsets.UTF_8).run();
        assertEquals("3\n&lt;b&gt;\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testToolNotInstalled() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("missingTool.vm"), outputFile, Arrays.asList("esc"), StandardCharsets.UTF_8).run();
        assertEquals("$math.add(1, 2)\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testUnrecognizedToolIgnored() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("missingTool.vm"), outputFile, Arrays.asList("not-a-tool"), StandardCharsets.UTF_8).run();
        assertEquals("$math.add(1, 2)\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testCollectionTool() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("collectionTool.vm"), outputFile, Arrays.asList("collection"), StandardCharsets.UTF_8).run();
        assertEquals("3\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testImportTool() throws IOException {
        String path = copyResource("imported.txt").getAbsolutePath();
        new VelocityCommandLine("path=" + path, resourcePath, copyResource("importTool.vm"), outputFile, Arrays.asList("import"), StandardCharsets.UTF_8).run();
        assertEquals("imported\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testLoopTool() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("loopTool.vm"), outputFile, Arrays.asList("loop"), StandardCharsets.UTF_8).run();
        // newline following a line-ending #end directive is gobbled
        assertEquals("123!", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testMarkupTool() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("markTool.vm"), outputFile, Arrays.asList("mark"), StandardCharsets.UTF_8).run();
        // markup tool pretty-prints its output
        assertEquals("<span>hi</span>", readOutput(StandardCharsets.UTF_8).replaceAll("\\s", ""));
    }

    @Test
    public void testLinkTool() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("linkTool.vm"), outputFile, Arrays.asList("link"), StandardCharsets.UTF_8).run();
        assertEquals("http://example.com/a?q=b+c\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testJsonTool() throws IOException {
        String path = copyResource("data.json").getAbsolutePath();
        new VelocityCommandLine("path=" + path, resourcePath, copyResource("jsonTool.vm"), outputFile, Arrays.asList("json"), StandardCharsets.UTF_8).run();
        assertEquals("3\nfrom file\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testXmlTool() throws IOException {
        String path = copyResource("data.xml").getAbsolutePath();
        new VelocityCommandLine("path=" + path, resourcePath, copyResource("xmlTool.vm"), outputFile, Arrays.asList("xml"), StandardCharsets.UTF_8).run();
        assertEquals("hello\nfrom file\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testRenderTool() throws IOException {
        new VelocityCommandLine("name=world", resourcePath, copyResource("renderTool.vm"), outputFile, Arrays.asList("render"), StandardCharsets.UTF_8).run();
        assertEquals("Hello, world!\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testAlternatorToolAliases() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("alternatorTool.vm"), outputFile, Arrays.asList("alt", "alternator"), StandardCharsets.UTF_8).run();
        assertEquals("odd even odd\nodd even odd\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testDisplayToolAliases() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("displayTool.vm"), outputFile, Arrays.asList("disp", "display"), StandardCharsets.UTF_8).run();
        assertEquals("a, b and c\na, b and c\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testSortToolAliases() throws IOException {
        new VelocityCommandLine(null, resourcePath, copyResource("sortTool.vm"), outputFile, Arrays.asList("sort", "sorter"), StandardCharsets.UTF_8).run();
        assertEquals("[a, b, c]\n[a, b, c]\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testParseFromResourcePath() throws IOException {
        copyResource("included.vm");
        new VelocityCommandLine("name=world", resourcePath, copyResource("parse.vm"), outputFile, StandardCharsets.UTF_8).run();
        assertEquals("header\nincluded world\nfooter\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testUtf8Encoding() throws IOException {
        new VelocityCommandLine("name=world", resourcePath, copyResource("utf8.vm"), outputFile, StandardCharsets.UTF_8).run();
        assertEquals("café world\n", readOutput(StandardCharsets.UTF_8));
    }

    @Test
    public void testIso88591Encoding() throws IOException {
        new VelocityCommandLine("name=world", resourcePath, copyResource("latin1.vm"), outputFile, StandardCharsets.ISO_8859_1).run();
        assertEquals("café world\n", readOutput(StandardCharsets.ISO_8859_1));
    }

    @Test
    public void testStdout() throws IOException {
        PrintStream stdout = System.out;
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        try {
            System.setOut(new PrintStream(buffer, true, "UTF-8"));
            new VelocityCommandLine("name=world,greeting=Goodbye", resourcePath, copyResource("context.vm"), null, StandardCharsets.UTF_8).run();
        }
        finally {
            System.setOut(stdout);
        }
        assertEquals("Hello, world!\nGoodbye, world.\n", new String(buffer.toByteArray(), StandardCharsets.UTF_8));
    }
}
