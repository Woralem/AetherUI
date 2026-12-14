package dev.aetherui.client.screen;

import java.nio.file.*;
import javax.tools.ToolProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class ExportTest {
    @Test void studioExportCompiles(@TempDir Path dir) throws Exception {
        var model = new StudioModel(true);
        model.title.set("Пример \"А\" \\ путь");
        model.action.set("Старт");
        model.palette.set(2);
        model.gap.set(21);
        String source=model.export(false);
        assertTrue(source.contains("gap(21)"));
        assertTrue(source.contains("0xff12866d"));
        Path file=Files.writeString(dir.resolve("AudioScreen.java"),source);
        int result=ToolProvider.getSystemJavaCompiler().run(null,null,null,
            "-classpath",System.getProperty("example.classpath"),"-proc:none","-encoding","UTF-8",
            "-d",dir.toString(),file.toString());
        assertEquals(0,result);
    }
}
