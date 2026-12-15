import java.io.*;
import java.nio.file.*;
import java.util.zip.DeflaterOutputStream;

/** Pack the two checked-in MTSDF pages. No native tools, installed fonts or AWT at build time. */
public final class BakeAtlas {
    public static void main(String[] args) throws IOException {
        var data = Path.of(args[0]);
        var dest = Path.of(args[1],"assets/aether-ui/interface.bin");
        Files.createDirectories(dest.getParent());
        try (var out = new DataOutputStream(new BufferedOutputStream(new DeflaterOutputStream(Files.newOutputStream(dest))))) {
            out.writeInt(1024); out.writeInt(2048);
            for (String face : new String[]{"Medium","Bold"}) {
                boolean bold = face.equals("Bold");
                for (String line : Files.readAllLines(data.resolve(face+".csv"))) {
                    String[] v = line.split(",");
                    out.writeShort(Integer.parseInt(v[0]));
                    out.writeBoolean(bold);
                    for (int j=1;j<10;j++) out.writeFloat(Float.parseFloat(v[j]) + (bold && (j==7 || j==9) ? 1024 : 0));
                }
            }
            out.writeShort(0);
            for (String face : new String[]{"Medium","Bold"}) {
                Path file=data.resolve(face+".bin");
                if (Files.size(file)!=1024*1024*4) throw new IOException("Invalid atlas page");
                Files.copy(file,out);
            }
            for (String face : new String[]{"Medium","Bold"}) {
                var pairs = Files.readAllLines(data.resolve(face+".kern"));
                out.writeInt(pairs.size());
                for (String pair : pairs) {
                    String[] v = pair.split(",");
                    out.writeShort(Integer.parseInt(v[0]));
                    out.writeShort(Integer.parseInt(v[1]));
                    out.writeFloat(Float.parseFloat(v[2]));
                }
            }
        }
    }
}
