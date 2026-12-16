package org.telegram.messenger;

import java.util.Locale;

/** Presentation hint only. A document never becomes a Telegram photo on the wire. */
public final class DGramOriginal {
    private DGramOriginal(){}
    public static String mime(String name){
        if(name==null)return null;
        int dot=name.lastIndexOf('.');
        if(dot<0)return null;
        switch(name.substring(dot+1).toLowerCase(Locale.ROOT)){
            case "jpg": case "jpeg": return "image/jpeg";
            case "png": return "image/png";
            case "heic": return "image/heic";
            case "heif": return "image/heif";
            default:return null;
        }
    }
    public static boolean matches(String name,String mime){
        String kind=mime==null?"":mime.toLowerCase(Locale.ROOT).split(";",2)[0].trim();
        String ext=mime(name);
        if(ext==null && name!=null && name.contains("."))return false;
        if(kind.isEmpty() || kind.equals("application/octet-stream") || kind.equals("binary/octet-stream"))return ext!=null;
        if(kind.equals("image/jpg") || kind.equals("image/pjpeg"))kind="image/jpeg";
        if(kind.equals("image/heic") || kind.equals("image/heif"))
            return ext==null || ext.equals("image/heif") || ext.equals("image/heic");
        return ("image/jpeg".equals(kind)||"image/png".equals(kind)) && (ext==null || ext.equals(kind));
    }
    public static float aspect(int width,int height){
        if(width<=0 || height<=0)return 1f;
        return Math.max(.35f,Math.min(3f,width/(float)height));
    }
    public static int end(boolean[] images,int start){
        int limit=start+1;
        while(limit<images.length && images[limit]==images[start])limit++;
        return limit;
    }
}
