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

import ij.plugin.PlugIn;
import net.calm.giani.gianiparams.GianiDefaultParams;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Fiji runs each {@code plugins.config} command by instantiating the named class
 * as an {@link PlugIn}. Until 3.19.0 the macro-extension line named
 * {@code GIANIMacroExecutor}, which is not a {@code PlugIn}, so the extension
 * could never be registered and no test noticed. These tests read the real
 * file.
 */
class PluginsConfigTest {

    private static final Path CONFIG = Path.of("src", "main", "resources", "plugins.config");
    private static final Pattern ENTRY = Pattern.compile("^\\s*([^,]+),\\s*\"([^\"]+)\",\\s*([\\w.$]+)\\s*$");

    /** label -> class name, in file order. */
    private static Map<String, String> entries() throws IOException {
        Map<String, String> entries = new LinkedHashMap<>();
        List<String> malformed = new ArrayList<>();
        for (String line : Files.readAllLines(CONFIG, StandardCharsets.UTF_8)) {
            if (line.isBlank() || line.trim().startsWith("#")) {
                continue;
            }
            Matcher m = ENTRY.matcher(line);
            if (m.matches()) {
                entries.put(m.group(2), m.group(3));
            } else {
                malformed.add(line);
            }
        }
        assertTrue(malformed.isEmpty(), "unparseable plugins.config lines: " + malformed);
        return entries;
    }

    @Test
    void everyCommandNamesAnExistingPlugIn() throws Exception {
        Map<String, String> entries = entries();
        assertFalse(entries.isEmpty());
        for (Map.Entry<String, String> entry : entries.entrySet()) {
            Class<?> type;
            try {
                // initialize = false: check the class without running static initialisers.
                type = Class.forName(entry.getValue(), false, getClass().getClassLoader());
            } catch (ClassNotFoundException e) {
                fail("'" + entry.getKey() + "' names a class that does not exist: " + entry.getValue());
                return;
            }
            assertTrue(PlugIn.class.isAssignableFrom(type),
                    "'" + entry.getKey() + "' names " + type.getName() + ", which is not an ij.plugin.PlugIn");
        }
    }

    /** The labels are what macros pass to run(...), so they must not drift. */
    @Test
    void wizardAndMacroExtensionCommandsAreRegisteredUnderTheirMacroNames() throws Exception {
        Map<String, String> entries = entries();
        assertEquals("net.calm.giani.exec.GIANI", entries.get("GIANI"));
        assertEquals(GIANIMacroExtensions.class.getName(), entries.get(GIANIMacroExtensions.COMMAND));
        assertEquals("GIANI Macro Extensions", GIANIMacroExtensions.COMMAND,
                "CALM-era macros start with run(\"GIANI Macro Extensions\");");
    }

    @Test
    void instructionsNameTheActivationLineEveryFunctionAndCurrentParameterNames() {
        String text = GIANIMacroExtensions.instructions();
        assertTrue(text.contains("run(\"GIANI Macro Extensions\");"));
        for (String function : List.of("Ext.loadPropertiesFile(", "Ext.getPropertyList(", "Ext.setProperty(", "Ext.run(")) {
            assertTrue(text.contains(function), "missing " + function);
        }
        assertFalse(text.contains("Ext.GIANI."), "ImageJ extension functions are called as Ext.<name>, not Ext.GIANI.<name>");
        assertTrue(text.contains(GianiDefaultParams.CHAN_FOR_MEASURE + "\n"));
        assertTrue(text.contains(GianiDefaultParams.INPUT_DIR_LABEL + "\n"));
    }
}
