package dev.aetherui.client.render;

import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class GifTest {
    private byte[] gif()throws IOException{
        var bytes=new ByteArrayOutputStream();
        var writer=ImageIO.getImageWritersByFormatName("gif").next();
        try(var out=ImageIO.createImageOutputStream(bytes)){
            writer.setOutput(out);writer.prepareWriteSequence(null);
            for(int color:new int[]{0xff22aa99,0xffba1356}){
                var image=new BufferedImage(2,2,BufferedImage.TYPE_INT_RGB);
                image.setRGB(0,0,color);
                writer.writeToSequence(new IIOImage(image,null,null),null);
            }
            writer.endWriteSequence();
        }finally{writer.dispose();}
        return bytes.toByteArray();
    }
    @Test void decodeAndReuse(){
        assertDoesNotThrow(()->{
            var clip=GifClip.read(new ByteArrayInputStream(gif()));
            assertEquals(2,clip.count());assertEquals(40,clip.durationMillis());
            assertEquals(0x22aa99ff,clip.frame(0).getInt());
            assertEquals(0xba1356ff,clip.frame(1).getInt());
            assertEquals(0,clip.frameAt(19));assertEquals(1,clip.frameAt(20));
            assertEquals(0,clip.frameAt(40));
            try(var player=clip.player()){
                assertTrue(player.seek(1));assertFalse(player.seek(18));
                assertTrue(player.seek(20));assertEquals(2,player.stream().submitted());
                assertEquals(1,player.stream().replaced());
            }
        });
    }
    @Test void rejectsInvalidAndOversized()throws IOException{
        assertThrows(IOException.class,()->GifClip.read(new ByteArrayInputStream(new byte[20])));
        byte[] data=gif();data[6]=(byte)255;data[7]=(byte)255;
        assertThrows(IOException.class,()->GifClip.read(new ByteArrayInputStream(data)));
    }
}
