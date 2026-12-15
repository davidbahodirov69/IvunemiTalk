package org.telegram.ui;

/** Stable MainTabsActivity view identifiers, independent of Telegram's pager positions. */
final class DGramTabOrder {
    static final String DEFAULT = "0463";
    static String order(String raw) {
        String result="";
        for(int i=0;i<raw.length();i++){
            char c=raw.charAt(i);
            if(DEFAULT.indexOf(c)>=0 && result.indexOf(c)<0) result+=c;
        }
        return result.length()==DEFAULT.length()?result:DEFAULT;
    }
    static int visibility(int bits) {
        int allowed=bits & ((1<<0)|(1<<4)|(1<<6)|(1<<3));
        return allowed==0 ? 1 : allowed;
    }
    static String move(String raw,int position,int delta) {
        char[] ids=order(raw).toCharArray();
        int to=position+delta;
        if(position>=0 && position<ids.length && to>=0 && to<ids.length){
            char old=ids[to]; ids[to]=ids[position]; ids[position]=old;
        }
        return new String(ids);
    }
}
