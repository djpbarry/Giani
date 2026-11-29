/*
 * Copyright (C) 2026 David Barry <david.barry at crick dot ac dot uk>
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
import ij.macro.Functions;
import ij.plugin.PlugIn;
import net.calm.giani.gianiparams.GianiDefaultParams;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The {@code Plugins > GIANI > GIANI Macro Extensions} command. An ImageJ macro
 * extension has to be registered from inside the running macro, by a plug-in
 * that calls {@link Functions#registerExtensions}; a macro therefore starts
 * with {@code run("GIANI Macro Extensions");} and can then call
 * {@code Ext.loadPropertiesFile(...)}, {@code Ext.setProperty(...)},
 * {@code Ext.getPropertyList()} and {@code Ext.run()}.
 * <p>
 * Ported from CALM's {@code GIANI_Macro_Extensions} (3.19.0). Until then
 * {@code plugins.config} pointed straight at {@link GIANIMacroExecutor}, which
 * is not a {@code PlugIn}, so the extension could never be registered.
 */
public class GIANIMacroExtensions implements PlugIn {

    /** The menu label, which is also what a macro passes to {@code run(...)}. */
    public static final String COMMAND = "GIANI Macro Extensions";

    @Override
    public void run(String arg) {
        if (!IJ.macroRunning()) {
            IJ.error(COMMAND, "GIANI's macro extensions are used from within a macro.\n"
                    + "Instructions have been written to the Log window.");
            IJ.log(instructions());
            return;
        }
        Functions.registerExtensions(new GIANIMacroExecutor());
    }

    /**
     * How to use the extensions, followed by every parameter name (sorted), as
     * shown in the Log when the command is run from the menu.
     */
    public static String instructions() {
        List<String> names = new ArrayList<>(new GianiDefaultParams().stringPropertyNames());
        Collections.sort(names);
        StringBuilder text = new StringBuilder()
                .append("To use GIANI's macro extensions, put this line at the start of your macro:\n")
                .append("\n")
                .append("run(\"").append(COMMAND).append("\");\n")
                .append("\n")
                .append("This enables the following macro functions:\n")
                .append("\n")
                .append("Ext.loadPropertiesFile(path);\n")
                .append("-- Loads a GIANI parameter file (properties.xml).\n")
                .append("Ext.getPropertyList();\n")
                .append("-- Returns a comma-separated list of all parameter names.\n")
                .append("Ext.setProperty(name, value);\n")
                .append("-- Sets one parameter; the value is always given as a string. A parameter's\n")
                .append("   old name (from an earlier GIANI version) is accepted and translated.\n")
                .append("Ext.run();\n")
                .append("-- Runs GIANI with the current parameters.\n")
                .append("\n")
                .append("Parameter names that can be set with Ext.setProperty:\n")
                .append("\n");
        for (String name : names) {
            text.append(name).append('\n');
        }
        return text.toString();
    }
}
