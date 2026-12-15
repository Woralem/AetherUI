package dev.aetherui.client.ui;

import java.io.*;
import java.nio.file.*;
import java.util.Properties;

/** Palette inherited by descendants. Properties colours use CSS RRGGBB or RRGGBBAA. */
public record Theme(int accent,int panel,int control,int text,int muted,int surface) {
    public static final Theme GRAPHITE=new Theme(0xff267e73,0xff22252a,0xff30343a,0xfff4f5f7,0xffb3bac3,0xff141619);
    public static final Theme IRIS=new Theme(0xff805df6,0xff202339,0xff2c2d44,0xfff8f8ff,0xffa7a9c4,0xff111320);
    public static final Theme LAGOON=new Theme(0xff148e88,0xff173038,0xff23474f,0xffeafffb,0xff99c6ca,0xff0b1e25);
    public static final Theme SAKURA=new Theme(0xffc14d86,0xff352139,0xff553151,0xfffff5fa,0xffdeafc9,0xff22152a);
    private static final State<Theme> GLOBAL=State.of(IRIS);
    public static Theme global(){return GLOBAL.get();}
    public static void global(Theme theme){GLOBAL.set(theme);}
    public Theme derive(Reader source) throws IOException {
        var props=new Properties(); props.load(source);
        for(String name:props.stringPropertyNames()) switch(name) {
            case "accent","panel","control","text","muted","surface" -> {}
            default -> throw new IllegalArgumentException("Unknown theme key "+name);
        }
        return new Theme(color(props,"accent",accent),color(props,"panel",panel),color(props,"control",control),
            color(props,"text",text),color(props,"muted",muted),color(props,"surface",surface));
    }
    private static int color(Properties p,String key,int fallback) {
        String s=p.getProperty(key);
        if(s==null)return fallback;
        s=s.trim();
        if(!s.matches("#?[0-9a-fA-F]{6}([0-9a-fA-F]{2})?"))throw new IllegalArgumentException("Invalid "+key);
        return ColorPicker.parse(s);
    }

    /** Optional development helper. Poll on client ticks. Invalid edits preserve the last good palette. */
    public static final class Live {
        private final Path file;
        private final Theme defaults;
        private final State<Theme> current;
        private long next;
        private final State<String> error=State.of("");
        public Live(Path file,Theme defaults) {
            this.file=file;this.defaults=defaults;current=State.of(defaults);
            reload();
        }
        public State<Theme> state(){return current;}
        public String error(){return error.get();}
        public void poll(){
            long now=System.nanoTime();
            if(next!=0 && now<next)return;
            next=now+750_000_000L;
            reload();
        }
        public boolean reload() {
            if(!Files.exists(file)){current.set(defaults);error.set("");return true;}
            try(var reader=Files.newBufferedReader(file)) {
                current.set(defaults.derive(reader));error.set("");return true;
            } catch(IOException|IllegalArgumentException e){error.set(e.toString());return false;}
        }
    }
}
