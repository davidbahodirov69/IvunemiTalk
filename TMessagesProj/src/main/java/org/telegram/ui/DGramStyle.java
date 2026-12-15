package org.telegram.ui;

final class DGramStyle {
    String[] colors;
    int angle,stop,alpha;
    DGramStyle(String raw){
        String[] p=raw.split("/",-1);
        if(p.length!=4)throw new IllegalArgumentException();
        colors=p[0].split(",",-1);
        if(colors.length>4)throw new IllegalArgumentException();
        for(String c:colors)if(!c.matches("#[0-9A-Fa-f]{6}"))throw new IllegalArgumentException();
        angle=num(p[1],0,359);stop=num(p[2],5,95);alpha=num(p[3],40,100);
    }
    static int num(String s,int lo,int hi){
        if(!s.matches("[0-9]{1,3}"))throw new IllegalArgumentException();
        int v=Integer.parseInt(s);
        if(v<lo||v>hi)throw new IllegalArgumentException();
        return v;
    }
    static DGramStyle[] parse(String raw){
        if(raw==null || raw.length()>640 || !raw.startsWith("DGRAM1|"))throw new IllegalArgumentException();
        String[] p=raw.substring(7).split("\\|",-1);
        if(p.length!=9)throw new IllegalArgumentException();
        DGramStyle[] result=new DGramStyle[9];
        for(int i=0;i<9;i++)result[i]=new DGramStyle(p[i]);
        return result;
    }
    @Override public String toString(){
        StringBuilder b=new StringBuilder(colors[0]);
        for(int i=1;i<colors.length;i++)b.append(',').append(colors[i]);
        return b+"/"+angle+"/"+stop+"/"+alpha;
    }
}
