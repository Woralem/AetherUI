package dev.aetherui.client.ui;

import com.google.gson.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static dev.aetherui.client.ui.Ui.*;

/** Declarative form for client-side settings. The schema and user values are separate. */
public final class SettingsForm {
    public record Option(String key,String label,String type,int min,int max,String initial) {
        public Option{
            if(key==null||!key.matches("[a-zA-Z][a-zA-Z0-9_.-]{0,63}")||label==null||label.isBlank()
                ||label.length()>80||initial==null||type==null)throw new IllegalArgumentException("Invalid field");
            if(!switch(type){
                case "flag"->initial.equals("true")||initial.equals("false");
                case "range"->max>min && (long)max-min<=Integer.MAX_VALUE &&
                    Integer.parseInt(initial)>=min && Integer.parseInt(initial)<=max;
                case "text"->initial.codePointCount(0,initial.length())<=256;
                default->false;
            })throw new IllegalArgumentException("Invalid option "+key);
        }
        public static Option flag(String key,String label,boolean value){return new Option(key,label,"flag",0,0,""+value);}
        public static Option range(String key,String label,int min,int max,int value){return new Option(key,label,"range",min,max,""+value);}
        public static Option text(String key,String label,String value){return new Option(key,label,"text",0,0,value);}
    }
    private final List<Option> options;
    private final Map<String,State<Boolean>> flags=new HashMap<>();
    private final Map<String,State<Integer>> ranges=new HashMap<>();
    private final Map<String,State<String>> texts=new HashMap<>();
    public SettingsForm(Option... fields){
        options=List.of(fields);
        var keys=new HashSet<String>();
        for(var o:options){
            if(!keys.add(o.key))throw new IllegalArgumentException("Duplicate key "+o.key);
            switch(o.type){
                case "flag"->flags.put(o.key,State.of(Boolean.parseBoolean(o.initial)));
                case "range"->ranges.put(o.key,State.of(Integer.parseInt(o.initial)));
                case "text"->texts.put(o.key,State.of(o.initial));
            }
        }
    }
    public State<Boolean> flag(String key){return Objects.requireNonNull(flags.get(key),key);}
    public State<Integer> range(String key){return Objects.requireNonNull(ranges.get(key),key);}
    public State<String> text(String key){return Objects.requireNonNull(texts.get(key),key);}
    public Node grid(float minWidth){
        return Ui.grid(minWidth,options.stream().map(o->{
            Node body=switch(o.type){
                case "flag"->column(spacer(),toggle(o.label,flag(o.key)),spacer());
                case "range"->column(row(label(o.label).grow(1),label(()->""+range(o.key).get()).width(52)).height(24),
                    slider(o.min,o.max,range(o.key))).gap(8);
                default->column(label(o.label).height(24),field(o.label,text(o.key)).height(36)).gap(4);
            };
            return body.id(o.key).panel().style(Style.DEFAULT.radius(12)).padding(12);
        }).toArray(Node[]::new)).gap(12);
    }
    public void reset(){load(new Properties());}
    public Properties values(){
        var values=new Properties();
        flags.forEach((k,v)->values.setProperty(k,""+v.get()));
        ranges.forEach((k,v)->values.setProperty(k,""+v.get()));
        texts.forEach((k,v)->values.setProperty(k,v.get()));
        return values;
    }
    /** Validate everything first, so a partial disk write cannot corrupt the live form. */
    public void load(Properties values){
        var valid=options.stream().map(o->new Option(o.key,o.label,o.type,o.min,o.max,values.getProperty(o.key,o.initial))).toList();
        for(var o:valid)switch(o.type){
            case "flag"->flag(o.key).set(Boolean.valueOf(o.initial));
            case "range"->range(o.key).set(Integer.valueOf(o.initial));
            case "text"->text(o.key).set(o.initial);
        }
    }
    public void save(Path path)throws IOException{
        Path parent=path.toAbsolutePath().getParent();
        Files.createDirectories(parent);
        var tmp=Files.createTempFile(parent,"aether-settings-",".tmp");
        try {
            try(var out=Files.newBufferedWriter(tmp)){values().store(out,"Aether");}
            try{Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}
            catch(AtomicMoveNotSupportedException ex){Files.move(tmp,path,StandardCopyOption.REPLACE_EXISTING);}
        } finally {Files.deleteIfExists(tmp);}
    }
    public static SettingsForm parse(String json){
        if(json.length()>65536)throw new IllegalArgumentException("Schema too large");
        Option[] fields=new Gson().fromJson(json,Option[].class);
        if(fields==null||fields.length==0||fields.length>128)throw new IllegalArgumentException("Invalid option count");
        return new SettingsForm(fields);
    }
    public String schema(){return new GsonBuilder().setPrettyPrinting().create().toJson(options);}
    public int size(){return options.size();}
    /** Returns an updated form on successful reload, or the previous instance on no change/error. */
    public static final class Live {
        private final Path schema;
        private final int max;
        private String previous;
        private long next;
        private final State<String> error=State.of("");
        public Live(Path schema,int max){this.schema=schema;this.max=max;}
        public State<String> error(){return error;}
        public SettingsForm poll(SettingsForm current){
            long now=System.nanoTime();
            if(next!=0 && now<next)return current;
            next=now+750_000_000;
            try {
                if(Files.notExists(schema)){previous=null;error.set("");return current;}
                if(Files.size(schema)>65536)throw new IOException("Schema too large");
                var body=Files.readString(schema);
                if(body.equals(previous)){error.set("");return current;}
                var form=parse(body);
                if(form.size()>max)throw new IllegalArgumentException("Too many options");
                form.load(current.values());
                previous=body;error.set("");return form;
            } catch(IOException|RuntimeException e){error.set(e.toString());return current;}
        }
    }
}
