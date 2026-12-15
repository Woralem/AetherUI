package dev.aetherui.client.render;

import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;
import org.w3c.dom.Node;

/** Short local GIFs. Decode on a worker, submit on the client thread. Transparent logical canvas. */
public final class GifClip {
    private static final int MAX_SOURCE=8<<20,MAX_PIXELS=8<<20,MAX_FRAMES=240;
    private final List<ByteBuffer> frames=new ArrayList<>();
    private final List<Long> end=new ArrayList<>();
    private final int width,height;
    private long duration;
    private GifClip(int width,int height){this.width=width;this.height=height;}
    public int width(){return width;}
    public int height(){return height;}
    public int count(){return frames.size();}
    public long durationMillis(){return duration;}
    public int frameAt(long millis){
        int result=Collections.binarySearch(end,Math.floorMod(millis,duration)+1);
        return result<0?-result-1:result;
    }
    public ByteBuffer frame(int index){return frames.get(index).asReadOnlyBuffer();}
    private static Node child(Node parent,String name){
        if(parent!=null)for(Node n=parent.getFirstChild();n!=null;n=n.getNextSibling())
            if(name.equals(n.getNodeName()))return n;
        return null;
    }
    private static String attr(Node n,String key,String fallback){
        if(n==null)return fallback;
        var value=n.getAttributes().getNamedItem(key);
        return value==null?fallback:value.getNodeValue();
    }
    private static int number(Node n,String key){return Integer.parseInt(attr(n,key,"0"));}
    public static GifClip read(InputStream input)throws IOException{
        byte[] source=input.readNBytes(MAX_SOURCE+1);
        if(source.length>MAX_SOURCE)throw new IOException("GIF source exceeds 8 MiB");
        var reader=ImageIO.getImageReadersByFormatName("gif").next();
        try(var stream=new MemoryCacheImageInputStream(new ByteArrayInputStream(source))){
            reader.setInput(stream,false,false);
            var root=reader.getStreamMetadata().getAsTree("javax_imageio_gif_stream_1.0");
            var size=child(root,"LogicalScreenDescriptor");
            int w=number(size,"logicalScreenWidth"),h=number(size,"logicalScreenHeight");
            if(w<=0||h<=0||w>4096||h>2160||(long)w*h>MAX_PIXELS)throw new IOException("Invalid GIF size");
            var out=new GifClip(w,h);
            int[] canvas=new int[w*h];
            for(int i=0;;i++){
                Node data;
                try{data=reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");}
                catch(IndexOutOfBoundsException end){break;}
                if(i>=MAX_FRAMES||(long)(i+1)*w*h>MAX_PIXELS)throw new IOException("GIF exceeds frame budget");
                var rect=child(data,"ImageDescriptor");
                int x=number(rect,"imageLeftPosition"),y=number(rect,"imageTopPosition");
                int fw=reader.getWidth(i),fh=reader.getHeight(i);
                if(fw<1||fh<1||x<0||y<0||x+fw>w||y+fh>h)throw new IOException("Bad GIF frame bounds");
                var gce=child(data,"GraphicControlExtension");
                var disposal=attr(gce,"disposalMethod","none");
                int[] backup=disposal.equals("restoreToPrevious")?canvas.clone():null;
                var img=reader.read(i);
                for(int row=0;row<fh;row++)for(int col=0;col<fw;col++){
                    int argb=img.getRGB(col,row);
                    if((argb>>>24)!=0)canvas[(y+row)*w+x+col]=argb;
                }
                var rgba=ByteBuffer.allocate(w*h*4);
                for(int pixel:canvas)rgba.putInt(Integer.rotateLeft(pixel,8));
                out.frames.add(rgba.flip());
                out.duration+=Math.max(20,number(gce,"delayTime")*10);
                out.end.add(out.duration);
                if(backup!=null)canvas=backup;
                else if(disposal.equals("restoreToBackgroundColor"))
                    for(int row=y;row<y+fh;row++)Arrays.fill(canvas,row*w+x,row*w+x+fw,0);
            }
            if(out.count()==0)throw new IOException("GIF is empty");
            return out;
        }catch(RuntimeException bad){throw new IOException("Invalid GIF",bad);}
        finally{reader.dispose();}
    }
    /** Each playback uses a single reusable GPU texture. */
    public Playback player(){return new Playback();}
    public final class Playback implements AutoCloseable{
        private final FrameStream stream=new FrameStream(width,height);
        private int last=-1;
        private Playback(){}
        public FrameStream stream(){return stream;}
        public boolean seek(long millis){
            int next=frameAt(millis);
            if(next==last||!stream.offer(frames.get(next)))return false;
            last=next;return true;
        }
        @Override public void close(){stream.close();}
    }
}
