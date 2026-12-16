package org.telegram.ui;

public final class DGramStyleTest {
    private static void reject(String raw){
        try { DGramStyle.parse(raw); throw new AssertionError("invalid input accepted"); }
        catch (IllegalArgumentException expected) {}
    }
    public static void main(String[] args){
        StringBuilder b=new StringBuilder("DGRAM1");
        for(int i=0;i<9;i++)b.append("|#08080B,#EC86B1,#F5B8D0,#FFFFFF/359/5/40");
        String raw=b.toString();
        StringBuilder copy=new StringBuilder("DGRAM1");
        for(DGramStyle style:DGramStyle.parse(raw))copy.append('|').append(style);
        if(!raw.equals(copy.toString()))throw new AssertionError("round trip");
        reject(null);reject("");reject(raw+"|");reject(raw+raw);
        reject(raw.replace("DGRAM1","DGRAM2"));reject(raw.replace("#FFFFFF","http://example.invalid"));
        reject(raw.replace("#FFFFFF","#FFFFFF,#000000"));
        reject(raw.replace("359","360"));reject(raw.replace("/5/","/0/"));
        reject(raw.replace("/40","/39"));reject(raw.replace("/40","/101"));
        System.out.println("DGram palette round trip and 11 rejection cases passed");
    }
}
