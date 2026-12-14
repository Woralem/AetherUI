import java.awt.Font;
import java.awt.font.FontRenderContext;
import java.awt.font.TextAttribute;
import java.nio.file.*;
import java.util.Map;

/** Optional, offline only. Extract GPOS pair adjustments from the same font as the MTSDF page. */
class Kerning {
    public static void main(String[] args) throws Exception {
        var context = new FontRenderContext(null, true, true);
        var face = Font.createFont(Font.TRUETYPE_FONT, Path.of(args[0]).toFile())
            .deriveFont(2048f).deriveFont(Map.of(TextAttribute.KERNING, TextAttribute.KERNING_ON));
        int[] codes = Files.lines(Path.of(args[1])).mapToInt(s -> Integer.parseInt(s.split(",")[0]))
            .filter(Character::isBmpCodePoint).toArray();
        try (var out = Files.newBufferedWriter(Path.of(args[2]))) {
            for (int a : codes) {
                double advance = face.createGlyphVector(context, Character.toString(a)).getGlyphPosition(1).getX();
                for (int b : codes) {
                    char[] pair = {(char)a,(char)b};
                    var glyphs = face.layoutGlyphVector(context, pair, 0, 2, Font.LAYOUT_LEFT_TO_RIGHT);
                    if (glyphs.getNumGlyphs()!=2) continue;
                    long units = Math.round(glyphs.getGlyphPosition(1).getX()-advance);
                    if (units!=0) out.write(a+","+b+","+(units/2048f)+"\n");
                }
            }
        }
    }
}
