package model;

import be.betterplugins.bettersleeping.model.ConfigContainer;
import be.betterplugins.core.messaging.logging.BPLogger;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.mockito.MockedStatic;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

public class ConfigContainerTest
{

    // Not languages: a file with only placeholders and an unlisted copy of the English messages
    private static final List<String> NO_LANGUAGE = Arrays.asList("template.yml", "custom.yml");

    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    /**
     * Get the language that is used when the given value is set in config.yml
     */
    private String loadLanguage(String language) throws IOException
    {
        File dataFolder = folder.newFolder();
        Files.write(new File(dataFolder, "config.yml").toPath(), ("language: \"" + language + "\"\n").getBytes(StandardCharsets.UTF_8));

        JavaPlugin plugin = mock(JavaPlugin.class);
        when(plugin.getName()).thenReturn("BetterSleeping4");
        when(plugin.getDataFolder()).thenReturn(dataFolder);
        when(plugin.getResource(anyString())).thenAnswer(invocation ->
            ConfigContainer.class.getResourceAsStream("/" + invocation.getArgument(0)));

        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class))
        {
            bukkit.when(Bukkit::getLogger).thenReturn(Logger.getLogger("test"));
            return new ConfigContainer(plugin, mock(BPLogger.class)).getConfig().getString("language");
        }
    }

    @Test
    public void testPolish() throws IOException
    {
        assertEquals("pl-PL", loadLanguage("pl-PL"));
    }

    @Test
    public void testUkrainian() throws IOException
    {
        assertEquals("ua-UA", loadLanguage("ua-UA"));
    }

    /**
     * Every language file in the jar should be selectable
     */
    @Test
    public void testAllLanguageFiles() throws IOException
    {
        File[] files = new File("src/main/resources/lang").listFiles((dir, name) -> name.endsWith(".yml") && !NO_LANGUAGE.contains(name));
        assertNotNull(files);

        for (File file : files)
        {
            String language = file.getName().replace(".yml", "");
            assertEquals(language, loadLanguage(language));
        }
    }

    @Test
    public void testUnknownLanguage() throws IOException
    {
        assertEquals("en-US", loadLanguage("xx-XX"));
    }

}
