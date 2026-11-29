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
        (new GIANI()).run(props);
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
