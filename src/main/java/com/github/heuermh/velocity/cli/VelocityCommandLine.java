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

import static com.google.common.base.Preconditions.checkNotNull;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.FileWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.jspecify.annotations.Nullable;

import com.google.common.base.Splitter;

import com.google.common.collect.Maps;

import org.apache.velocity.VelocityContext;

import org.apache.velocity.context.Context;

import org.apache.velocity.app.Velocity;
import org.apache.velocity.app.VelocityEngine;

import org.apache.velocity.tools.ToolManager;

import org.apache.velocity.tools.generic.AlternatorTool;
import org.apache.velocity.tools.generic.ClassTool;
import org.apache.velocity.tools.generic.CollectionTool;
import org.apache.velocity.tools.generic.ComparisonDateTool;
import org.apache.velocity.tools.generic.ContextTool;
import org.apache.velocity.tools.generic.ConversionTool;
import org.apache.velocity.tools.generic.DisplayTool;
import org.apache.velocity.tools.generic.EscapeTool;
import org.apache.velocity.tools.generic.FieldTool;
import org.apache.velocity.tools.generic.ImportTool;
import org.apache.velocity.tools.generic.JsonTool;
import org.apache.velocity.tools.generic.LinkTool;
import org.apache.velocity.tools.generic.LogTool;
import org.apache.velocity.tools.generic.LoopTool;
import org.apache.velocity.tools.generic.MarkupTool;
import org.apache.velocity.tools.generic.MathTool;
import org.apache.velocity.tools.generic.NumberTool;
import org.apache.velocity.tools.generic.RenderTool;
import org.apache.velocity.tools.generic.ResourceTool;
import org.apache.velocity.tools.generic.SortTool;
import org.apache.velocity.tools.generic.XmlTool;

import org.dishevelled.commandline.ArgumentList;
import org.dishevelled.commandline.CommandLine;
import org.dishevelled.commandline.CommandLineParseException;
import org.dishevelled.commandline.CommandLineParser;
import org.dishevelled.commandline.Switch;
import org.dishevelled.commandline.Usage;

import org.dishevelled.commandline.argument.AbstractArgument;
import org.dishevelled.commandline.argument.FileArgument;
import org.dishevelled.commandline.argument.StringArgument;
import org.dishevelled.commandline.argument.StringListArgument;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Command line interface to Apache Velocity.
 */
public final class VelocityCommandLine implements Runnable {
    /** Input template file. */
    private final File templateFile;

    /** Output file. */
    private final File outputFile;

    /** Charset. */
    private final Charset charset;

    /** Velocity context. */
    private final Context velocityContext;

    /** Velocity engine. */
    private final VelocityEngine velocityEngine;

    /** Logger. */
    private final Logger logger = LoggerFactory.getLogger(VelocityCommandLine.class);

    /** Usage string. */
    private static final String USAGE = "velocity -t template.wm\n  [-c foo=bar,baz=qux]\n  [-r /resource/path]\n  [-o output.txt]\n  [-e euc-jp]\n  [-g date,math]\n  [--verbose]";


    /**
     * Create a new command line interface to Apache Velocity
     * with an empty context.
     *
     * @since 2.2
     * @param resourcePath resource path, if any
     * @param templateFile input template file, must not be null
     * @param outputFile output file, if any
     * @param charset charset, must not be null
     */
    public VelocityCommandLine(@Nullable final File resourcePath,
                               final File templateFile,
                               @Nullable final File outputFile,
                               final Charset charset) {

        this(null, resourcePath, templateFile, outputFile, charset);
    }

    /**
     * Create a new command line interface to Apache Velocity.
     *
     * @param context context, if any
     * @param resourcePath resource path, if any
     * @param templateFile input template file, must not be null
     * @param outputFile output file, if any
     * @param charset charset, must not be null
     */
    public VelocityCommandLine(@Nullable final String context,
                               @Nullable final File resourcePath,
                               final File templateFile,
                               @Nullable final File outputFile,
                               final Charset charset) {

        this(context, resourcePath, templateFile, outputFile, null, charset);
    }

    /**
     * Create a new command line interface to Apache Velocity.
     *
     * @since 2.2
     * @param context context, if any
     * @param resourcePath resource path, if any
     * @param templateFile input template file, must not be null
     * @param outputFile output file, if any
     * @param tools list of tools to install, if any
     * @param charset charset, must not be null
     */
    public VelocityCommandLine(@Nullable final String context,
                               @Nullable final File resourcePath,
                               final File templateFile,
                               @Nullable final File outputFile,
                               @Nullable final List<String> tools,
                               final Charset charset) {

        checkNotNull(templateFile);
        checkNotNull(charset);
        this.templateFile = templateFile;
        this.outputFile = outputFile;
        this.charset = charset;

        final Properties config = new Properties();
        logger.info("Using {} as input and default encoding", charset);
        config.setProperty(Velocity.ENCODING_DEFAULT, charset.toString());
        config.setProperty(Velocity.INPUT_ENCODING, charset.toString());
        if (resourcePath != null) {
            logger.info("Using {} as resource path", resourcePath);
            config.setProperty(Velocity.RESOURCE_LOADERS, "file");
            config.setProperty(Velocity.FILE_RESOURCE_LOADER_PATH, resourcePath.toString());
        }

        velocityEngine = new VelocityEngine();
        velocityEngine.init(config);

        ToolManager toolManager = new ToolManager(true);
        velocityContext = toolManager.createContext();

        if (tools != null && !tools.isEmpty()) {
            installGenericTools(tools, velocityContext, velocityEngine);
        }

        if (context != null) {
            Map<String, Object> map = Maps.newHashMap(Splitter.on(",").withKeyValueSeparator("=").split(context));
            logger.info("Using {} as context", map);
            for (Map.Entry<String, Object> entry : map.entrySet()) {
                velocityContext.put(entry.getKey(), entry.getValue());
            }
        }
    }


    @Override
    public void run() {
        try (Writer writer = writer(outputFile, charset)) {
            logger.info("Merging template {} to {}", templateFile, outputFile == null ? "stdout" : outputFile);
            velocityEngine.mergeTemplate(templateFile.getName(), charset.name(), velocityContext, writer);
        }
        catch (IOException e) {
            logger.error("Could not merge template {}, caught IOException", templateFile, e);
            System.exit(1);
        }
    }


    /**
     * Create a new writer with the specified output file or stdout and charset file encoding.
     *
     * @param outputFile output file, if any
     * @param charset charset file encoding
     * @return a new writer with the specified output file and charset
     * @throws FileNotFoundException if output file specified but not found
     */
    private static Writer writer(final File outputFile, final Charset charset) throws FileNotFoundException {
        return new BufferedWriter(new OutputStreamWriter((outputFile == null) ? System.out : new FileOutputStream(outputFile), charset.newEncoder()));
    }

    /**
     * Install generic tools into the specified Velocity context.
     *
     * @param tools list of tools to install
     * @param velocityContext velocity context
     * @param velocityEngine velocity engine
     */
    private void installGenericTools(final List<String> tools, final Context velocityContext, final VelocityEngine velocityEngine) {
        for (String tool : tools) {
            Object instance = null;
            if ("alt".equals(tool) || "alternator".equals(tool)) {
                instance = new AlternatorTool();
            }
            else if ("class".equals(tool)) {
                instance = new ClassTool();
            }
            else if ("collection".equals(tool)) {
                instance = new CollectionTool();
            }
            else if ("context".equals(tool)) {
                instance = new ContextTool();
            }
            else if ("convert".equals(tool)) {
                instance = new ConversionTool();
            }
            else if ("date".equals(tool)) {
                instance = new ComparisonDateTool();
            }
            else if ("disp".equals(tool) || "display".equals(tool)) {
                instance = new DisplayTool();
            }
            else if ("esc".equals(tool)) {
                instance = new EscapeTool();
            }
            else if ("field".equals(tool)) {
                instance = new FieldTool();
            }
            else if ("import".equals(tool)) {
                // import tool must be configured to initialize its import support
                ImportTool importTool = new ImportTool();
                importTool.configure(Collections.<String, Object>emptyMap());
                instance = importTool;
            }
            else if ("json".equals(tool)) {
                instance = new JsonTool();
            }
            else if ("link".equals(tool)) {
                instance = new LinkTool();
            }
            else if ("log".equals(tool)) {
                instance = new LogTool();
            }
            else if ("loop".equals(tool)) {
                instance = new LoopTool();
            }
            else if ("mark".equals(tool)) {
                instance = new MarkupTool();
            }
            else if ("math".equals(tool)) {
                instance = new MathTool();
            }
            else if ("number".equals(tool)) {
                instance = new NumberTool();
            }
            else if ("render".equals(tool)) {
                // render tool must be given the context and engine to evaluate against
                RenderTool renderTool = new RenderTool();
                renderTool.setVelocityContext(velocityContext);
                renderTool.setVelocityEngine(velocityEngine);
                instance = renderTool;
            }
            else if ("sort".equals(tool) || "sorter".equals(tool)) {
                instance = new SortTool();
            }
            else if ("text".equals(tool)) {
                instance = new ResourceTool();
            }
            else if ("xml".equals(tool)) {
                instance = new XmlTool();
            }

            if (instance != null) {
                logger.info("Installing generic tool {} as ${}", instance.getClass().getName(), tool);
                velocityContext.put(tool, instance);
            }
            else {
                logger.warn("Unrecognized generic tool name {}, ignoring", tool);
            }
        }
    }

    /**
     * Charset argument.
     */
    private static class CharsetArgument extends AbstractArgument<Charset> {

        /**
         * Create a new charset argument.
         *
         * @param shortName short name
         * @param longName long name
         * @param description description
         * @param required true if required
         */
        CharsetArgument(final String shortName, final String longName, final String description, final boolean required) {
            super(shortName, longName, description, required);
        }

        @Override
        protected Charset convert(final String s) throws Exception {
            return Charset.forName(s);
        }
    }


    /**
     * Main.
     *
     * @param args command line arguments
     */
    public static void main(final String[] args) {
        Switch about = new Switch("a", "about", "display about message");
        Switch help = new Switch("h", "help", "display help message");
        Switch verbose = new Switch("v", "verbose", "display verbose log messages");

        // required arguments
        FileArgument templateFile = new FileArgument("t", "template", "template file", true);

        // optional arguments
        StringArgument context = new StringArgument("c", "context", "context as comma-separated key value pairs", false);
        FileArgument resourcePath = new FileArgument("r", "resource", "resource path", false);
        FileArgument outputFile = new FileArgument("o", "output", "output file, default stdout", false);
        StringListArgument tools = new StringListArgument("g", "tools", "comma-separated list of generic tools to install", false);
        CharsetArgument charset = new CharsetArgument("e", "encoding", "encoding, default UTF-8", false);

        ArgumentList arguments = new ArgumentList(about, help, templateFile, context, resourcePath, outputFile, charset, tools, verbose);
        CommandLine commandLine = new CommandLine(args);
        try
        {
            CommandLineParser.parse(commandLine, arguments);
            if (about.wasFound()) {
                About.about(System.out);
                System.exit(0);
            }
            if (help.wasFound()) {
                Usage.usage(USAGE, null, commandLine, arguments, System.out);
                System.exit(-2);
            }
            if (verbose.wasFound()) {
                Properties systemProperties = System.getProperties();
                systemProperties.setProperty("org.slf4j.simpleLogger.defaultLogLevel", "trace");
            }
            new VelocityCommandLine(context.getValue(),
                                    resourcePath.getValue(),
                                    templateFile.getValue(),
                                    outputFile.getValue(),
                                    tools.getValue(),
                                    charset.getValue(StandardCharsets.UTF_8)).run();
        }
        catch (CommandLineParseException e) {
            if (about.wasFound()) {
                About.about(System.out);
                System.exit(0);
            }
            if (help.wasFound()) {
                Usage.usage(USAGE, null, commandLine, arguments, System.out);
                System.exit(0);
            }
            Usage.usage(USAGE, e, commandLine, arguments, System.err);
            System.exit(-1);
        }
        catch (IllegalArgumentException e) {
            Usage.usage(USAGE, e, commandLine, arguments, System.err);
            System.exit(-1);
        }
    }
}
