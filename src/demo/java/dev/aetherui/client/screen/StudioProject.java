package dev.aetherui.client.screen;

import com.google.gson.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayDeque;

record StudioProject(int format,String title,String action,int palette,int gap,int volume,
                     boolean enabled,boolean animations,int x,int y){
    private static final Gson JSON=new GsonBuilder().setPrettyPrinting().create();
    StudioProject{
        if(format!=1 || title==null || action==null || title.codePointCount(0,title.length())>256 ||
            action.codePointCount(0,action.length())>256 || palette<0 || palette>=StudioModel.COLORS.length ||
            gap<4 || gap>22 || volume<0 || volume>100 || x< -52 || x>52 || y< -48 || y>48)
            throw new IllegalArgumentException("Invalid Studio project");
    }
    static StudioProject snapshot(StudioModel m,boolean animations,int x,int y){
        return new StudioProject(1,m.title.get(),m.action.get(),m.palette.get(),m.gap.get(),
            m.volume.get(),m.enabled.get(),animations,x,y);
    }
    void restore(StudioModel m){
        m.title.set(title);m.action.set(action);m.palette.set(palette);m.gap.set(gap);
        m.volume.set(volume);m.enabled.set(enabled);
    }
    static StudioProject load(Path file)throws IOException{
        if(Files.size(file)>32768)throw new IOException("Oversized project");
        var obj=JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        for(var f:StudioProject.class.getRecordComponents()){
            var value=obj.getAsJsonPrimitive(f.getName());
            if(value==null || !(f.getType()==int.class?value.isNumber():
                f.getType()==boolean.class?value.isBoolean():value.isString()))
                throw new IOException("Invalid field "+f.getName());
        }
        return JSON.fromJson(obj,StudioProject.class);
    }
    void save(Path file)throws IOException{
        Path tmp=Files.createTempFile(file.toAbsolutePath().getParent(),"aether-studio-",".tmp");
        try{
            Files.writeString(tmp,JSON.toJson(this));
            try{Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException e){Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);}
        }finally{Files.deleteIfExists(tmp);}
    }
    static final class History{
        private final ArrayDeque<StudioProject> undo=new ArrayDeque<>(),redo=new ArrayDeque<>();
        private StudioProject last;
        History(StudioProject initial){last=initial;}
        void record(StudioProject project){
            if(last.equals(project))return;
            if(undo.size()==64)undo.removeLast();
            undo.push(last);redo.clear();last=project;
        }
        StudioProject step(boolean forward){
            var from=forward?redo:undo;
            if(!from.isEmpty()){
                (forward?undo:redo).push(last);
                last=from.pop();
            }
            return last;
        }
    }
}
