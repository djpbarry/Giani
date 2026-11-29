/*
 * Copyright (C) 2019 David Barry <david.barry at crick dot ac dot uk>
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.calm.giani.macro;

import ij.IJ;
import ij.macro.ExtensionDescriptor;
import ij.macro.MacroExtension;
import net.calm.giani.exec.GIANI;
import net.calm.giani.gianiparams.GianiDefaultParams;
import net.calm.iaclasslibrary.UtilClasses.GenUtils;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Handles calls to GIANI from the ImageJ Macro Language
 *
 * @author Dave Barry
 * @since 3.2.1
 */
public class GIANIMacroExecutor implements MacroExtension {
    private final String LOAD_PROPS = "loadPropertiesFile";
    private final String RUN = "run";
    private final String SET_PROP = "setProperty";
    private final String GET_PROP_LIST = "getPropertyList";
    private final Properties props;

    public GIANIMacroExecutor() {
        this.props = new GianiDefaultParams();
    }

    @Override
    public ExtensionDescriptor[] getExtensionFunctions() {
        return new ExtensionDescriptor[]{
                new ExtensionDescriptor(LOAD_PROPS, new int[]{
                        MacroExtension.ARG_STRING}, this),
                new ExtensionDescriptor(SET_PROP, new int[]{
                        MacroExtension.ARG_STRING, MacroExtension.ARG_STRING
                }, this),
                new ExtensionDescriptor(GET_PROP_LIST, new int[0], this),
                new ExtensionDescriptor(RUN, new int[0], this),};
    }

    @Override
    public String handleExtension(String name, Object[] args) {
        switch (name) {
            case LOAD_PROPS -> loadPropertiesFile(args);
            case SET_PROP -> setProperty(args);
            case GET_PROP_LIST -> {
                String output = "";
                for (String p : props.stringPropertyNames()) {
                    output = output + p + ",";
                }
                return output;
            }
            case RUN -> run();
            default -> IJ.log(String.format("Error: %s is not a valid command.", name));
        }
        return null;
    }

    void loadPropertiesFile(Object[] args) {
        if (!(args[0] instanceof String)) {
            invalidArguments();
            return;
        }
        try {
            GianiDefaultParams.loadProperties(props, null, new File((String) args[0]));
        } catch (Exception e) {
            GenUtils.logError(e, "Failed to load properties file.");
        }
    }

    void run() {
        if (!prepareOutputDirectory(props)) {
            return;
        }
        (new GIANI()).run(props);
    }

    /**
     * Makes sure the run has somewhere to write. The wizard and the command line
     * choose and create the output folder via
     * {@link GianiDefaultParams#setOutputDirectory}; {@code Ext.run()} used the
     * "Output Directory" value as given, so a folder that did not exist made every
     * output fail to save (found in the 3.19.0 live test), and a blank value wrote
     * into Fiji's working directory.
     * <ul>
     * <li>Blank: use the wizard's default, a new {@code <TITLE>_Output} folder
     * beside the input (numbered if one exists already).</li>
     * <li>Set but missing: create it, including parent folders.</li>
     * </ul>
     * Each case is logged.
     *
     * @return {@code false} if no usable output folder could be set up (the
     * reason is logged), in which case the run should not start
     */
    static boolean prepareOutputDirectory(Properties props) {
        String output = props.getProperty(GianiDefaultParams.OUTPUT_DIR_LABEL);
        if (output == null || output.isBlank()) {
            if (!GianiDefaultParams.setOutputDirectory(props, null, props.getProperty(GianiDefaultParams.INPUT_DIR_LABEL))) {
                IJ.log("ERROR: GIANI could not create a default output directory beside the input; set one with "
                        + "Ext.setProperty(\"" + GianiDefaultParams.OUTPUT_DIR_LABEL + "\", path).");
                return false;
            }
            IJ.log(String.format("GIANI: no \"%s\" was set; writing results to %s",
                    GianiDefaultParams.OUTPUT_DIR_LABEL, props.getProperty(GianiDefaultParams.OUTPUT_DIR_LABEL)));
            return true;
        }
        Path dir;
        try {
            dir = Path.of(output);
        } catch (InvalidPathException e) {
            IJ.log(String.format("ERROR: GIANI output directory \"%s\" is not a valid path: %s", output, e.getMessage()));
            return false;
        }
        if (Files.isDirectory(dir)) {
            return true;
        }
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            IJ.log(String.format("ERROR: GIANI could not create output directory %s: %s", dir.toAbsolutePath(), e));
            return false;
        }
        IJ.log(String.format("GIANI: created output directory %s", dir.toAbsolutePath()));
        return true;
    }

    /**
     * Sets one parameter. A deprecated parameter name is translated to its
     * current name (the same rule file loading uses), so a macro written
     * before a rename still sets the parameter the pipeline reads, rather than
     * a key nothing reads; a notice in the log names the new name.
     */
    void setProperty(Object[] args) {
        if (!(args[0] instanceof String && args[1] instanceof String)) {
            invalidArguments();
            return;
        }
        String requested = (String) args[0];
        String name = GianiDefaultParams.currentName(requested);
        if (!name.equals(requested)) {
            IJ.log(String.format("GIANI: parameter \"%s\" has been renamed \"%s\"; setting \"%s\". Please update your macro.",
                    requested, name, name));
        }
        props.setProperty(name, (String) args[1]);
    }

    /**
     * The parameters this extension will run with. Package-private, for tests.
     */
    Properties getProperties() {
        return props;
    }

    void invalidArguments() {
        IJ.log("Arguments are invalid");
    }
}
