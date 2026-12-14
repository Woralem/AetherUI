package dev.aetherui.client.screen;

import java.util.*;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Immutable snapshot supplied by a market mod on the client thread. All prices are per item. */
public record MarketData(String name, String category, String itemId, Map<Period,Summary> summary,
                         List<Sample> history, List<Lot> lots, int total) {
    public enum Period { HOUR, DAY, WEEK }
    public record Summary(double median,double minimum,double average,int lots,Double changePercent) {}
    public record Sample(double hoursAgo,double median,double minimum) {}
    public record Lot(int price,int stock,int x,int y,int z,String seller,String sign,int minutesAgo) {
        public String coords(){return x+" "+y+" "+z;}
        public String age(boolean ru){
            if(minutesAgo>=1440)return minutesAgo/1440+(ru?" дн":" d");
            if(minutesAgo>=60)return minutesAgo/60+(ru?" ч":" h");
            return minutesAgo+(ru?" мин":" min");
        }
        public long cost(boolean stack){return price*(stack?64L:1);}
        boolean matches(String q){
            return q.isEmpty() || seller.toLowerCase(Locale.ROOT).contains(q) ||
                sign.toLowerCase(Locale.ROOT).contains(q) || coords().contains(q);
        }
    }
    public MarketData {
        Objects.requireNonNull(name);
        Objects.requireNonNull(category);
        Objects.requireNonNull(itemId);
        summary=Map.copyOf(summary);
        lots=List.copyOf(lots);
        if(total<lots.size())throw new IllegalArgumentException("Total smaller than loaded lots");
        history=history.stream().sorted(Comparator.comparingDouble(Sample::hoursAgo).reversed()).toList();
        double previous=Double.POSITIVE_INFINITY;
        for(Sample p:history) {
            if(!(p.hoursAgo>=0 && p.hoursAgo<previous && p.minimum>=0 && p.median>=p.minimum && Double.isFinite(p.median)))
                throw new IllegalArgumentException("Invalid or duplicate price sample");
            previous=p.hoursAgo;
        }
    }
    public List<Sample> window(int hours) {
        return history.stream().filter(p->p.hoursAgo<=hours).toList();
    }
    public enum Sort {
        PRICE(Comparator.comparingInt(Lot::price)), STOCK(Comparator.comparingInt(Lot::stock)),
        LOCATION(Comparator.comparingInt(Lot::x).thenComparingInt(Lot::y).thenComparingInt(Lot::z)),
        SELLER(Comparator.comparing(Lot::seller,String.CASE_INSENSITIVE_ORDER)),
        SIGN(Comparator.comparing(Lot::sign,String.CASE_INSENSITIVE_ORDER)),
        AGE(Comparator.comparingInt(Lot::minutesAgo));
        private final Comparator<Lot> comparator;
        Sort(Comparator<Lot> comparator){this.comparator=comparator;}
    }
    public List<Lot> filter(String input,Sort sort,boolean descending){
        String q=input.strip().toLowerCase(Locale.ROOT);
        return lots.stream().filter(l->l.matches(q))
            .sorted(descending?sort.comparator.reversed():sort.comparator).toList();
    }
    static String number(double n,int factor,boolean ru){
        String s=BigDecimal.valueOf(n).multiply(BigDecimal.valueOf(factor))
            .setScale(2,RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();
        return ru?s.replace('.',','):s;
    }

    /** Only the visible rows and sign fragments. The weekly curve is digitized approximately. */
    public static MarketData example(boolean ru) {
        double[] median={45,45,45,45,43,40,40,40,40,39,39,39,39,39,39.5,39.5,39.5,40};
        int[] low={40,40,40,40,36,32,32,32,32,23,23,23,23,29,29,29,30,30};
        var samples=new ArrayList<Sample>();
        for(int i=0;i<median.length;i++)
            samples.add(new Sample(168.0*(median.length-1-i)/(median.length-1),median[i],low[i]));
        return new MarketData(ru?"Незеритовый слиток":"Netherite ingot",ru?"Ценности":"Valuables","netherite_ingot",
            Map.of(Period.DAY,new Summary(40,30,40.5,10,4.0),Period.WEEK,new Summary(39,30,39.08,25,null)),
            samples,List.of(
                new Lot(30,3,73,1,7,"sahar01","Незеритовый / слиток",300),
                new Lot(30,1,54,2,7,"CHAOS_248","Незеритовый / слит…",1),
                new Lot(32,4,49,2,-1,"SaladGamer","Незерит слиток / ===",4320),
                new Lot(32,17,53,0,-7,"Shoblaebla","НЕЗЕРИТ / 1шт. - 32 а…",4320),
                new Lot(32,5,45,1,-7,"zipvain","Незеритовый / слито…",1440),
                new Lot(32,6,47,1,6,"catharxiss","незеритовый / слиток",120),
                new Lot(34,5,45,2,7,"soobinnie","незерит / 1 шт - 34",4320),
                new Lot(34,27,53,2,-1,"KrotsMorn","Незеритовый / слито…",2880),
                new Lot(38,5,46,1,-14,"Its_Kalta","Незеритовый / слиток",120),
                new Lot(39,3,58,0,-7,"Sink_Q","Незеритовый / слито…",1440),
                new Lot(39,12,47,0,-7,"ALEXMIKS_","Незеритовый / слиток",300),
                new Lot(39,11,54,1,1,"ANTIWKIN","незеритовые / слит…",1),
                new Lot(40,4,55,3,-14,"Amakute","Незерит / 1 слиток -",4320),
                new Lot(40,18,47,0,-6,"SnrMoisha","Незеритовый / слиток",300),
                new Lot(40,5,52,0,-14,"mozgisgnili","Незеритовый / Слиток",120)
            ),27);
    }
}
